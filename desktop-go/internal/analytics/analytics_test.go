package analytics

import (
	"bytes"
	"crypto/hmac"
	"crypto/md5"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"io"
	"net/http"
	"net/http/httptest"
	"testing"
	"time"

	"github.com/Sibuxiangx/loveace-desktop/internal/buildinfo"
)

const (
	testSecret = "test-signing-secret"
	testKey    = "test-api-key"
	testSalt   = "test-salt"
	testID     = "2024123456"
	testClient = "test-client-id"
	// fixedNonce is a version 4 UUID shape, fixed for the tests.
	fixedNonce = "6f1c2c9e-3a4b-4d5e-8f60-718293a4b5c6"
	// fixedTS is 2026-11-30T00:00:00Z as Unix seconds.
	fixedTS = "1795996800"
)

var fixedNow = time.Date(2026, 11, 30, 0, 0, 0, 0, time.UTC)

// received is one request the test server got.
type received struct {
	header http.Header
	body   []byte
}

// newTestSender returns a sender posting to a test server that runs handler. Its clock
// and nonce are fixed. The server closes at the end of the test.
func newTestSender(t *testing.T, handler http.HandlerFunc) *sender {
	t.Helper()
	srv := httptest.NewServer(handler)
	t.Cleanup(srv.Close)
	s := start(config{endpoint: srv.URL, apiKey: testKey, secret: testSecret, salt: testSalt},
		func() string { return testClient })
	if s == nil {
		t.Fatal("start returned no sender for a configured build")
	}
	s.now = func() time.Time { return fixedNow }
	s.nonce = func() string { return fixedNonce }
	return s
}

// sendOne tracks one event, takes it off the queue and sends it, and returns the request the
// server got.
func sendOne(t *testing.T, s *sender, name string, props map[string]string, got chan received) received {
	t.Helper()
	s.track(name, props)
	s.send(<-s.events)
	select {
	case r := <-got:
		return r
	case <-time.After(5 * time.Second):
		t.Fatal("the server got no request")
		return received{}
	}
}

func recordingHandler(got chan received) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		body, _ := io.ReadAll(r.Body)
		got <- received{header: r.Header, body: body}
		w.WriteHeader(http.StatusAccepted)
	}
}

func TestSignatureFollowsWorkerFormula(t *testing.T) {
	got := make(chan received, 1)
	s := newTestSender(t, recordingHandler(got))

	r := sendOne(t, s, "app_start", map[string]string{"launch_source": "launcher"}, got)

	if ts := r.header.Get("X-LoveACE-Timestamp"); ts != fixedTS {
		t.Errorf("timestamp = %q, want %q", ts, fixedTS)
	}
	if n := r.header.Get("X-LoveACE-Nonce"); n != fixedNonce {
		t.Errorf("nonce = %q, want %q", n, fixedNonce)
	}
	if a := r.header.Get("Authorization"); a != "Bearer "+testKey {
		t.Errorf("Authorization = %q", a)
	}
	if ct := r.header.Get("Content-Type"); ct != "application/json" {
		t.Errorf("Content-Type = %q", ct)
	}

	// HMAC-SHA256(secret, ts + "." + nonce + "." + hex(SHA-256(body))), computed here
	// without the sender's helpers.
	bodySum := sha256.Sum256(r.body)
	mac := hmac.New(sha256.New, []byte(testSecret))
	mac.Write([]byte(fixedTS + "." + fixedNonce + "." + hex.EncodeToString(bodySum[:])))
	want := hex.EncodeToString(mac.Sum(nil))
	if sig := r.header.Get("X-LoveACE-Signature"); sig != want {
		t.Errorf("signature = %q, want %q", sig, want)
	}
}

func TestBodyKeepsStudentIDOutAndSetsPrefixAndHash(t *testing.T) {
	got := make(chan received, 1)
	s := newTestSender(t, recordingHandler(got))
	s.setUser(testID)

	r := sendOne(t, s, "login_success", nil, got)

	if bytes.Contains(r.body, []byte(testID)) {
		t.Fatalf("body contains the student ID: %s", r.body)
	}
	var doc struct {
		ClientID    string  `json:"client_id"`
		Platform    string  `json:"platform"`
		AppVersion  string  `json:"app_version"`
		Build       *string `json:"build"`
		OSVersion   string  `json:"os_version"`
		DeviceModel *string `json:"device_model"`
		GradePrefix *string `json:"grade_prefix"`
		StudentHash *string `json:"student_hash"`
		Events      []struct {
			Name       string            `json:"name"`
			Time       string            `json:"time"`
			Properties map[string]string `json:"properties"`
		} `json:"events"`
	}
	if err := json.Unmarshal(r.body, &doc); err != nil {
		t.Fatal(err)
	}
	if doc.ClientID != testClient || doc.Platform != buildinfo.Platform() || doc.OSVersion != buildinfo.OS() {
		t.Errorf("identity fields: client %q platform %q os %q", doc.ClientID, doc.Platform, doc.OSVersion)
	}
	if doc.DeviceModel != nil {
		t.Errorf("device_model = %q, want null", *doc.DeviceModel)
	}
	if doc.Build != nil {
		t.Errorf("build = %q, want null for the test build", *doc.Build)
	}
	if doc.GradePrefix == nil || *doc.GradePrefix != "2024" {
		t.Errorf("grade_prefix = %v, want 2024", doc.GradePrefix)
	}
	sum := md5.Sum([]byte(testID + testSalt))
	wantHash := hex.EncodeToString(sum[:])
	if doc.StudentHash == nil || *doc.StudentHash != wantHash {
		t.Errorf("student_hash = %v, want %s", doc.StudentHash, wantHash)
	}
	if len(doc.Events) != 1 || doc.Events[0].Name != "login_success" {
		t.Fatalf("events = %+v", doc.Events)
	}
	if doc.Events[0].Time != "2026-11-30T00:00:00Z" {
		t.Errorf("event time = %q, want RFC3339 UTC", doc.Events[0].Time)
	}
}

func TestGradePrefix(t *testing.T) {
	tests := []struct {
		id   string
		want *string
	}{
		{"2024123456", new("2024")},
		{"ABCD1234", nil},
		{"202", nil},
		{"20a4123456", nil},
		{"２０２４123456", nil},
		{"", nil},
	}
	for _, tt := range tests {
		got := gradePrefix(tt.id)
		switch {
		case got == nil && tt.want == nil:
		case got == nil || tt.want == nil || *got != *tt.want:
			t.Errorf("gradePrefix(%q) = %v, want %v", tt.id, got, tt.want)
		}
	}
}

func TestStudentHashNeedsSalt(t *testing.T) {
	s := &sender{config: config{salt: ""}}
	s.setUser(testID)
	if s.hash != nil {
		t.Errorf("hash without a salt = %q, want nil", *s.hash)
	}
	if s.grade == nil || *s.grade != "2024" {
		t.Errorf("grade = %v, want 2024", s.grade)
	}
	s.clearUser()
	if s.grade != nil || s.hash != nil {
		t.Errorf("clearUser left grade %v and hash %v", s.grade, s.hash)
	}
}

func TestNoSenderWithoutKeyOrSecret(t *testing.T) {
	cases := []config{
		{endpoint: "https://example.test/v1/events", apiKey: "", secret: testSecret},
		{endpoint: "https://example.test/v1/events", apiKey: testKey, secret: ""},
		{endpoint: "", apiKey: testKey, secret: testSecret},
	}
	for _, c := range cases {
		if s := start(c, func() string { return testClient }); s != nil {
			t.Errorf("start(%+v) made a sender, want none", c)
		}
	}
}

func TestTrackKeepsOnlyAllowedProperties(t *testing.T) {
	s := newTestSender(t, func(http.ResponseWriter, *http.Request) {})
	s.track("feature_action", map[string]string{"feature": "智能排课", "action": "open", "secret": "x"})
	ev := <-s.events
	if len(ev.Properties) != 2 || ev.Properties["feature"] != "智能排课" || ev.Properties["action"] != "open" {
		t.Errorf("properties = %v", ev.Properties)
	}
}

func TestTrackDoesNotBlockWhenServerStalls(t *testing.T) {
	entered := make(chan struct{}, 1)
	release := make(chan struct{})
	s := newTestSender(t, func(w http.ResponseWriter, r *http.Request) {
		select {
		case entered <- struct{}{}:
		default:
		}
		<-release
	})
	// Cleanups run last in first out: this one runs before the server closes.
	t.Cleanup(func() { close(release) })
	go s.run()

	s.track("app_start", map[string]string{"launch_source": "launcher"})
	select {
	case <-entered:
	case <-time.After(5 * time.Second):
		t.Fatal("the upload never started")
	}

	// The upload goroutine holds the first event in the stalled request, so the queue
	// takes queueSize more and drops the rest.
	begin := time.Now()
	for range 500 {
		s.track("screen_view", map[string]string{"screen": "首页"})
	}
	if d := time.Since(begin); d > time.Second {
		t.Errorf("500 Track calls took %v while the server stalled", d)
	}
	if n := len(s.events); n != queueSize {
		t.Errorf("queued %d events, want %d (the rest dropped)", n, queueSize)
	}
}
