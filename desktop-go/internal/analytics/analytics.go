// Package analytics sends anonymous usage events to the analytics service. It speaks the
// protocol of analytics-worker (POST /v1/events) and of the Android app: a JSON batch
// of one event per request, signed with HMAC-SHA256. The endpoint, the API key, the
// signing secret and the hash salt are set at build time with -ldflags; without an API
// key or a signing secret nothing is sent.
//
// Track never blocks. It queues the event for a background goroutine and drops it when
// the queue is full. A failed upload is logged with a fixed text and not retried.
package analytics

import (
	"bytes"
	"crypto/hmac"
	"crypto/md5"
	"crypto/rand"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"io"
	"log"
	"net/http"
	"strconv"
	"sync"
	"sync/atomic"
	"time"

	"github.com/Sibuxiangx/loveace-desktop/internal/buildinfo"
	"github.com/Sibuxiangx/loveace-desktop/internal/userdata"
)

// The build sets these with -ldflags -X.
var (
	endpoint      = "https://analyst-api.linota.cn/v1/events"
	apiKey        = ""
	signingSecret = ""
	hashSalt      = ""
)

const (
	queueSize   = 64
	sendTimeout = 10 * time.Second
	idFile      = "analytics.json"
	// maxResponseBytes bounds how much of a response is read and thrown away.
	maxResponseBytes = 64 << 10
)

// allowedProperties are the property keys this app sends, a subset of the keys the
// server keeps. Track drops every other key.
var allowedProperties = map[string]bool{
	"launch_source": true,
	"reason":        true,
	"feature":       true,
	"screen":        true,
	"action":        true,
}

var (
	startOnce sync.Once
	// current is the sender Start made. It stays nil when the build has no keys, and
	// then every function of this package does nothing.
	current atomic.Pointer[sender]
)

// Start makes the sender and starts its upload goroutine. It runs once; call it at
// launch, when the user data directory is known.
func Start() {
	startOnce.Do(func() {
		s := start(config{endpoint: endpoint, apiKey: apiKey, secret: signingSecret, salt: hashSalt}, loadClientID)
		if s == nil {
			return
		}
		current.Store(s)
		go s.run()
	})
}

// SetUser records the signed-in student ID as the first four digits and a salted hash.
// The ID itself is never sent.
func SetUser(studentID string) {
	if s := current.Load(); s != nil {
		s.setUser(studentID)
	}
}

// ClearUser forgets the student of SetUser. The shell calls it on sign-out.
func ClearUser() {
	if s := current.Load(); s != nil {
		s.clearUser()
	}
}

// Track queues an event called name with the given properties.
func Track(name string, props map[string]string) {
	if s := current.Load(); s != nil {
		s.track(name, props)
	}
}

// config is what the sender needs from the build.
type config struct {
	endpoint string
	apiKey   string
	secret   string
	salt     string
}

// sender holds the state of the uploads: the client ID, the student of the last
// SetUser, and the queue of events.
type sender struct {
	config
	clientID string
	client   *http.Client
	now      func() time.Time
	nonce    func() string
	events   chan event

	mu    sync.Mutex // guards grade and hash
	grade *string
	hash  *string
}

// event is one queued event, with the student fields of the request it goes in.
type event struct {
	Name       string            `json:"name"`
	Time       string            `json:"time"`
	Properties map[string]string `json:"properties"`

	grade *string
	hash  *string
}

// request is the JSON body of one POST.
type request struct {
	ClientID    string  `json:"client_id"`
	Platform    string  `json:"platform"`
	AppVersion  string  `json:"app_version"`
	Build       *string `json:"build"`
	OSVersion   string  `json:"os_version"`
	DeviceModel *string `json:"device_model"`
	GradePrefix *string `json:"grade_prefix"`
	StudentHash *string `json:"student_hash"`
	Events      []event `json:"events"`
}

// start makes a sender for c, with clientID as its client ID. It returns nil when c
// lacks the endpoint, the API key or the signing secret. It does not start the
// upload goroutine.
func start(c config, clientID func() string) *sender {
	if c.endpoint == "" || c.apiKey == "" || c.secret == "" {
		return nil
	}
	return &sender{
		config:   c,
		clientID: clientID(),
		client:   &http.Client{Timeout: sendTimeout},
		now:      time.Now,
		nonce:    newUUID,
		events:   make(chan event, queueSize),
	}
}

// run uploads the queued events, one request each, until the process ends.
func (s *sender) run() {
	for ev := range s.events {
		s.send(ev)
	}
}

// track queues ev. A full queue drops it, so the caller never waits.
func (s *sender) track(name string, props map[string]string) {
	ev := event{
		Name:       name,
		Time:       s.now().UTC().Format(time.RFC3339),
		Properties: make(map[string]string, len(props)),
	}
	for k, v := range props {
		if allowedProperties[k] {
			ev.Properties[k] = v
		}
	}
	s.mu.Lock()
	ev.grade, ev.hash = s.grade, s.hash
	s.mu.Unlock()

	select {
	case s.events <- ev:
	default:
	}
}

func (s *sender) setUser(studentID string) {
	grade := gradePrefix(studentID)
	var hash *string
	if s.salt != "" {
		sum := md5.Sum([]byte(studentID + s.salt))
		h := hex.EncodeToString(sum[:])
		hash = &h
	}
	s.mu.Lock()
	s.grade, s.hash = grade, hash
	s.mu.Unlock()
}

func (s *sender) clearUser() {
	s.mu.Lock()
	s.grade, s.hash = nil, nil
	s.mu.Unlock()
}

// send posts ev in a signed request. The signature covers the bytes sent.
func (s *sender) send(ev event) {
	body, err := json.Marshal(request{
		ClientID:    s.clientID,
		Platform:    buildinfo.Platform(),
		AppVersion:  buildinfo.Version,
		Build:       buildNumber(),
		OSVersion:   buildinfo.OS(),
		GradePrefix: ev.grade,
		StudentHash: ev.hash,
		Events:      []event{ev},
	})
	if err != nil {
		log.Print("analytics: encode failed")
		return
	}
	req, err := http.NewRequest(http.MethodPost, s.endpoint, bytes.NewReader(body))
	if err != nil {
		log.Print("analytics: request failed")
		return
	}
	ts := strconv.FormatInt(s.now().Unix(), 10)
	nonce := s.nonce()
	bodySum := sha256.Sum256(body)
	req.Header.Set("Authorization", "Bearer "+s.apiKey)
	req.Header.Set("Content-Type", "application/json")
	req.Header.Set("X-LoveACE-Timestamp", ts)
	req.Header.Set("X-LoveACE-Nonce", nonce)
	req.Header.Set("X-LoveACE-Signature", sign(s.secret, ts+"."+nonce+"."+hex.EncodeToString(bodySum[:])))

	resp, err := s.client.Do(req)
	if err != nil {
		log.Print("analytics: upload failed")
		return
	}
	defer resp.Body.Close()
	_, _ = io.Copy(io.Discard, io.LimitReader(resp.Body, maxResponseBytes))
	if resp.StatusCode < 200 || resp.StatusCode > 299 {
		log.Print("analytics: upload failed")
	}
}

// sign is the hex HMAC-SHA256 of message under secret.
func sign(secret, message string) string {
	mac := hmac.New(sha256.New, []byte(secret))
	mac.Write([]byte(message))
	return hex.EncodeToString(mac.Sum(nil))
}

// buildNumber is the build as the server takes it: a string of digits, as the
// Android app sends its version code. A development build, zero or unparsable,
// sends null.
func buildNumber() *string {
	n, err := strconv.Atoi(buildinfo.Build)
	if err != nil || n <= 0 {
		return nil
	}
	s := strconv.Itoa(n)
	return &s
}

// gradePrefix is the first four digits of studentID, or nil when they are not four
// ASCII digits.
func gradePrefix(studentID string) *string {
	if len(studentID) < 4 {
		return nil
	}
	prefix := studentID[:4]
	for i := range len(prefix) {
		if prefix[i] < '0' || prefix[i] > '9' {
			return nil
		}
	}
	return &prefix
}

// loadClientID reads the random client ID from the user data directory, and makes and
// saves one the first time.
func loadClientID() string {
	var f struct {
		ClientID string `json:"client_id"`
	}
	if err := userdata.ReadJSON(idFile, &f); err != nil {
		log.Print("analytics: read client ID failed")
	}
	if f.ClientID != "" {
		return f.ClientID
	}
	f.ClientID = newUUID()
	if err := userdata.WriteJSON(idFile, f); err != nil {
		log.Print("analytics: save client ID failed")
	}
	return f.ClientID
}

// newUUID is a random version 4 UUID.
func newUUID() string {
	var b [16]byte
	_, _ = rand.Read(b[:]) // crypto/rand.Read does not fail (Go 1.24 and later)
	b[6] = b[6]&0x0f | 0x40
	b[8] = b[8]&0x3f | 0x80
	return fmt.Sprintf("%x-%x-%x-%x-%x", b[0:4], b[4:6], b[6:8], b[8:10], b[10:16])
}
