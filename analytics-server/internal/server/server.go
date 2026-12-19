package server

import (
	"context"
	"crypto/hmac"
	"crypto/sha256"
	"crypto/subtle"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"io"
	"log"
	"net"
	"net/http"
	"regexp"
	"strconv"
	"strings"
	"sync"
	"time"

	"github.com/Sibuxiangx/loveace-analytics-server/internal/config"
	"github.com/Sibuxiangx/loveace-analytics-server/internal/diagnostics"
	"github.com/Sibuxiangx/loveace-analytics-server/internal/r2"
	"github.com/Sibuxiangx/loveace-analytics-server/internal/store"
	"github.com/Sibuxiangx/loveace-analytics-server/web"
)

var (
	allowedPlatforms = map[string]bool{
		"android": true, "ios": true, "desktop": true,
		"windows": true, "macos": true, "linux": true,
		"miniprogram": true, "web": true,
	}
	allowedEvents = map[string]bool{
		"app_start":                 true,
		"login_success":             true,
		"login_failed":              true,
		"session_expired":           true,
		"session_reconnect_success": true,
		"session_reconnect_failed":  true,
		"screen_view":               true,
		"feature_action":            true,
		"ota_check":                 true,
		"ota_update_click":          true,
	}
	allowedPropKeys = map[string]bool{
		"launch_source":   true,
		"duration_ms":     true,
		"reason":          true,
		"feature":         true,
		"screen":          true,
		"action":          true,
		"result":          true,
		"current_version": true,
		"latest_version":  true,
		"target_version":  true,
	}
	gradePrefixRe = regexp.MustCompile(`^\d{4}$`)
)

type Store interface {
	InsertEvents(ctx context.Context, rows []store.EventRow) error
	RollupEvents(ctx context.Context, batchSize, maxBatches int) (store.RollupResult, error)
	ArchiveOldEventsZstd(ctx context.Context, r2Client *r2.Client, bucket string, retentionDays, batchSize, maxBatches int) (store.ArchiveResult, error)
	LoadDashboardData(ctx context.Context, periodRange string) (store.DashboardData, error)
}

type biCacheEntry struct {
	body      []byte
	expiresAt time.Time
}

type Server struct {
	cfg      config.Config
	store    Store
	r2Client *r2.Client

	mu       sync.Mutex
	nonces   map[string]int64
	rates    map[string]map[int64]int
	biCache  map[string]biCacheEntry
	maintMu  sync.Mutex
}

func New(cfg config.Config, st Store, r2Client *r2.Client) *Server {
	return &Server{
		cfg:      cfg,
		store:    st,
		r2Client: r2Client,
		nonces:   make(map[string]int64),
		rates:    make(map[string]map[int64]int),
		biCache:  make(map[string]biCacheEntry),
	}
}

func (s *Server) StartJanitor(ctx context.Context) {
	t := time.NewTicker(time.Minute)
	defer t.Stop()
	for {
		select {
		case <-ctx.Done():
			return
		case <-t.C:
			s.sweepMemory()
		}
	}
}

func (s *Server) sweepMemory() {
	now := time.Now().Unix()
	minWindow := (now/60)*60 - 120
	s.mu.Lock()
	defer s.mu.Unlock()
	for k, exp := range s.nonces {
		if exp < now {
			delete(s.nonces, k)
		}
	}
	for key, windows := range s.rates {
		for w := range windows {
			if w < minWindow {
				delete(windows, w)
			}
		}
		if len(windows) == 0 {
			delete(s.rates, key)
		}
	}
	nowT := time.Now()
	for k, entry := range s.biCache {
		if nowT.After(entry.expiresAt) {
			delete(s.biCache, k)
		}
	}
}

func (s *Server) Handler() http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("GET /healthz", s.handleHealthz)
	mux.HandleFunc("GET /{$}", s.handleDashboardHTML)
	mux.HandleFunc("GET /bi", s.handleDashboardHTML)
	mux.HandleFunc("GET /bi/data", s.handleDashboardData)
	mux.HandleFunc("POST /v1/events", s.handleIngestEvents)
	mux.HandleFunc("POST /v1/diagnostics", s.handleUploadDiagnostics)
	mux.HandleFunc("POST /admin/maintenance/run", s.handleAdminMaintenance)
	mux.HandleFunc("/", func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, http.StatusNotFound, map[string]any{"ok": false, "error": "not_found"})
	})
	return mux
}

func (s *Server) handleHealthz(w http.ResponseWriter, _ *http.Request) {
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

func (s *Server) handleDashboardHTML(w http.ResponseWriter, _ *http.Request) {
	w.Header().Set("Content-Type", "text/html; charset=utf-8")
	w.Header().Set("Cache-Control", "public, max-age=300")
	w.WriteHeader(http.StatusOK)
	_, _ = w.Write(web.BIHTML)
}

func (s *Server) handleDashboardData(w http.ResponseWriter, r *http.Request) {
	rng := r.URL.Query().Get("range")
	if rng != "week" && rng != "month" {
		rng = "day"
	}

	if s.cfg.BICacheTTLSeconds > 0 {
		s.mu.Lock()
		entry, ok := s.biCache[rng]
		s.mu.Unlock()
		if ok && time.Now().Before(entry.expiresAt) {
			w.Header().Set("Content-Type", "application/json; charset=utf-8")
			w.Header().Set("Cache-Control", fmt.Sprintf("public, max-age=%d", s.cfg.BICacheTTLSeconds))
			w.Header().Set("X-LoveACE-Cache", "HIT")
			w.WriteHeader(http.StatusOK)
			_, _ = w.Write(entry.body)
			return
		}
	}

	start := time.Now()
	data, err := s.store.LoadDashboardData(r.Context(), rng)
	if err != nil {
		log.Printf("bi/data error: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]any{"ok": false, "error": "internal_error"})
		return
	}
	raw, err := json.Marshal(data)
	if err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]any{"ok": false, "error": "internal_error"})
		return
	}
	if s.cfg.BICacheTTLSeconds > 0 {
		s.mu.Lock()
		s.biCache[rng] = biCacheEntry{
			body:      raw,
			expiresAt: time.Now().Add(time.Duration(s.cfg.BICacheTTLSeconds) * time.Second),
		}
		s.mu.Unlock()
		w.Header().Set("Cache-Control", fmt.Sprintf("public, max-age=%d", s.cfg.BICacheTTLSeconds))
	} else {
		w.Header().Set("Cache-Control", "no-store")
	}
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.Header().Set("Server-Timing", fmt.Sprintf("bi;dur=%d", time.Since(start).Milliseconds()))
	w.Header().Set("X-LoveACE-Cache", "MISS")
	w.WriteHeader(http.StatusOK)
	_, _ = w.Write(raw)
}

type eventIn struct {
	Name       string         `json:"name"`
	Time       string         `json:"time"`
	Properties map[string]any `json:"properties"`
}

type eventsIn struct {
	ClientID    string    `json:"client_id"`
	Platform    string    `json:"platform"`
	AppVersion  string    `json:"app_version"`
	Build       *string   `json:"build"`
	OSVersion   *string   `json:"os_version"`
	DeviceModel *string   `json:"device_model"`
	GradePrefix *string   `json:"grade_prefix"`
	StudentHash *string   `json:"student_hash"`
	Events      []eventIn `json:"events"`
}

func (s *Server) handleIngestEvents(w http.ResponseWriter, r *http.Request) {
	body, tooLarge, err := readBodyLimited(r.Body, s.cfg.MaxBodyBytes)
	if err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "invalid_payload"})
		return
	}
	if tooLarge {
		writeJSON(w, http.StatusRequestEntityTooLarge, map[string]any{"ok": false, "error": "request_body_too_large"})
		return
	}
	if status, code := s.authenticate(r, body); status != 0 {
		writeJSON(w, status, map[string]any{"ok": false, "error": code})
		return
	}

	var payload eventsIn
	if err := json.Unmarshal(body, &payload); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "invalid_payload"})
		return
	}
	if code := validateEventsPayload(&payload, s.cfg.MaxEventsPerRequest); code != "" {
		writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": code})
		return
	}
	if len(payload.Events) == 0 {
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "accepted": 0})
		return
	}
	if s.cfg.IPHashSalt == "" {
		writeJSON(w, http.StatusServiceUnavailable, map[string]any{"ok": false, "error": "server_misconfigured"})
		return
	}

	ip := clientIP(r)
	var ipHash *string
	ipKey := "unknown"
	if ip != "" {
		h := sha256Hex(s.cfg.IPHashSalt + ":" + ip)
		ipHash = &h
		ipKey = h
	}
	rateKeys := []string{"ip:" + ipKey, "client:" + payload.ClientID}
	if payload.StudentHash != nil && *payload.StudentHash != "" {
		rateKeys = append(rateKeys, "student:"+*payload.StudentHash)
	}
	if !s.allowRate(rateKeys) {
		writeJSON(w, http.StatusTooManyRequests, map[string]any{"ok": false, "error": "rate_limited"})
		return
	}
	if !s.recordNonce(r.Header.Get("X-LoveACE-Nonce")) {
		writeJSON(w, http.StatusUnauthorized, map[string]any{"ok": false, "error": "replay_detected"})
		return
	}

	ua := cleanPtr(r.Header.Get("User-Agent"), 512)
	nowUTC := time.Now().UTC().Format("2006-01-02 15:04:05")
	rows := make([]store.EventRow, 0, len(payload.Events))
	for _, ev := range payload.Events {
		t, _ := parseEventTime(ev.Time)
		propsJSON, _ := json.Marshal(sanitizeProperties(ev.Properties))
		rows = append(rows, store.EventRow{
			ClientID:    payload.ClientID,
			Platform:    payload.Platform,
			AppVersion:  payload.AppVersion,
			Build:       trimPtr(payload.Build, 64),
			OSVersion:   trimPtr(payload.OSVersion, 128),
			DeviceModel: trimPtr(payload.DeviceModel, 128),
			GradePrefix: payload.GradePrefix,
			StudentHash: payload.StudentHash,
			EventName:   ev.Name,
			EventTime:   t.UTC().Format("2006-01-02T15:04:05.000Z"),
			Properties:  string(propsJSON),
			IPHash:      ipHash,
			UserAgent:   ua,
			CreatedAt:   nowUTC,
		})
	}
	if err := s.store.InsertEvents(r.Context(), rows); err != nil {
		log.Printf("insert events error: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]any{"ok": false, "error": "internal_error"})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "accepted": len(rows)})
}

func (s *Server) handleUploadDiagnostics(w http.ResponseWriter, r *http.Request) {
	body, tooLarge, err := readBodyLimited(r.Body, diagnostics.MaxBytes)
	if err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "invalid_schema"})
		return
	}
	if tooLarge {
		writeJSON(w, http.StatusRequestEntityTooLarge, map[string]any{"ok": false, "error": "payload_too_large"})
		return
	}
	if status, code := s.authenticate(r, body); status != 0 {
		writeJSON(w, status, map[string]any{"ok": false, "error": code})
		return
	}
	parsed, parseErr := diagnostics.Parse(body)
	if parseErr != "" {
		writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": parseErr})
		return
	}
	if s.cfg.IPHashSalt == "" || !s.r2Client.Enabled() {
		writeJSON(w, http.StatusServiceUnavailable, map[string]any{"ok": false, "error": "server_misconfigured"})
		return
	}

	ip := clientIP(r)
	ipKey := "unknown"
	if ip != "" {
		ipKey = sha256Hex(s.cfg.IPHashSalt + ":" + ip)
	}
	if !s.allowRate([]string{"ip:" + ipKey}) {
		writeJSON(w, http.StatusTooManyRequests, map[string]any{"ok": false, "error": "rate_limited"})
		return
	}
	if !s.recordNonce(r.Header.Get("X-LoveACE-Nonce")) {
		writeJSON(w, http.StatusUnauthorized, map[string]any{"ok": false, "error": "replay_detected"})
		return
	}

	stored, err := diagnostics.Store(r.Context(), s.r2Client, s.cfg.DiagnosticsBucket, s.cfg.DiagnosticsPublicBase, body, parsed, time.Now())
	if err != nil {
		log.Printf("store diagnostics error: %v", err)
		writeJSON(w, http.StatusBadGateway, map[string]any{"ok": false, "error": "storage_failed"})
		return
	}
	writeJSON(w, http.StatusCreated, map[string]any{
		"ok":        true,
		"id":        stored.ID,
		"url":       stored.URL,
		"llmUrl":    stored.LLMURL,
		"expiresAt": stored.ExpiresAt,
	})
}

func (s *Server) handleAdminMaintenance(w http.ResponseWriter, r *http.Request) {
	if s.cfg.APIKey == "" || !constTimeEqual(r.Header.Get("Authorization"), "Bearer "+s.cfg.APIKey) {
		writeJSON(w, http.StatusUnauthorized, map[string]any{"ok": false, "error": "unauthorized"})
		return
	}
	q := r.URL.Query()
	rollupBatch := parsePosInt(q.Get("rollup_batch_size"), s.cfg.RollupBatchSize)
	rollupMax := parsePosInt(q.Get("rollup_batches"), s.cfg.RollupMaxBatches)
	archiveBatch := parsePosInt(q.Get("archive_batch_size"), s.cfg.ArchiveBatchSize)
	archiveMax := parsePosInt(q.Get("archive_batches"), s.cfg.ArchiveMaxBatches)
	retention := s.cfg.RawRetentionDays
	if q.Get("archive_all") == "true" {
		retention = 0
	}
	runArchive := q.Get("archive") != "false"

	rollupRes, archiveRes, err := s.RunMaintenance(r.Context(), rollupBatch, rollupMax, runArchive, retention, archiveBatch, archiveMax)
	if err != nil {
		log.Printf("admin maintenance error: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]any{"ok": false, "error": err.Error()})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"ok":      true,
		"rollup":  rollupRes,
		"archive": archiveRes,
	})
}

func (s *Server) RunMaintenance(ctx context.Context, rollupBatch, rollupMax int, runArchive bool, retentionDays, archiveBatch, archiveMax int) (store.RollupResult, store.ArchiveResult, error) {
	s.maintMu.Lock()
	defer s.maintMu.Unlock()

	rollupRes, err := s.store.RollupEvents(ctx, rollupBatch, rollupMax)
	if err != nil {
		return rollupRes, store.ArchiveResult{}, err
	}
	var archiveRes store.ArchiveResult
	if runArchive && s.r2Client.Enabled() {
		archiveRes, err = s.store.ArchiveOldEventsZstd(ctx, s.r2Client, s.cfg.ArchiveBucket, retentionDays, archiveBatch, archiveMax)
		if err != nil {
			return rollupRes, archiveRes, err
		}
	}
	return rollupRes, archiveRes, nil
}

func (s *Server) RunDailyCleanupAndArchive(ctx context.Context) {
	if s.r2Client.Enabled() {
		if n, err := diagnostics.CleanupExpired(ctx, s.r2Client, s.cfg.DiagnosticsBucket, time.Now()); err != nil {
			log.Printf("diagnostics cleanup error: %v", err)
		} else if n > 0 {
			log.Printf("diagnostics cleanup deleted %d expired objects", n)
		}
	}
	rollupRes, archiveRes, err := s.RunMaintenance(ctx, s.cfg.RollupBatchSize, s.cfg.RollupMaxBatches, true, s.cfg.RawRetentionDays, s.cfg.ArchiveBatchSize, s.cfg.ArchiveMaxBatches)
	if err != nil {
		log.Printf("daily archive error: %v", err)
		return
	}
	log.Printf("daily maintenance done: rollup=%d (lastId=%d) archived=%d rows in %d zst objects (%dB -> %dB)",
		rollupRes.Processed, rollupRes.LastID, archiveRes.ArchivedRows, archiveRes.ArchivedObjects, archiveRes.RawBytes, archiveRes.CompressedBytes)
}

// ---- Auth, Nonce, Rate Limit ----

func (s *Server) authenticate(r *http.Request, body []byte) (int, string) {
	if s.cfg.APIKey == "" || s.cfg.SigningSecret == "" {
		return http.StatusServiceUnavailable, "server_misconfigured"
	}
	if !constTimeEqual(r.Header.Get("Authorization"), "Bearer "+s.cfg.APIKey) {
		return http.StatusUnauthorized, "invalid_api_key"
	}
	tsRaw := r.Header.Get("X-LoveACE-Timestamp")
	nonce := r.Header.Get("X-LoveACE-Nonce")
	sig := r.Header.Get("X-LoveACE-Signature")
	if tsRaw == "" || nonce == "" || sig == "" {
		return http.StatusUnauthorized, "missing_auth_header"
	}
	ts, err := strconv.ParseInt(tsRaw, 10, 64)
	if err != nil {
		return http.StatusUnauthorized, "invalid_timestamp"
	}
	diff := time.Now().Unix() - ts
	if diff < 0 {
		diff = -diff
	}
	if diff > s.cfg.TimestampSkewSeconds {
		return http.StatusUnauthorized, "expired_timestamp"
	}
	bodyHash := sha256HexBytes(body)
	expected := hmacSHA256Hex(s.cfg.SigningSecret, tsRaw+"."+nonce+"."+bodyHash)
	if !constTimeEqual(sig, expected) {
		return http.StatusUnauthorized, "invalid_signature"
	}
	return 0, ""
}

func (s *Server) allowRate(keys []string) bool {
	limit := s.cfg.RateLimitPerMinute
	if limit <= 0 {
		return true
	}
	window := (time.Now().Unix() / 60) * 60
	s.mu.Lock()
	defer s.mu.Unlock()
	for _, k := range keys {
		if m := s.rates[k]; m != nil && m[window] >= limit {
			return false
		}
	}
	for _, k := range keys {
		if s.rates[k] == nil {
			s.rates[k] = make(map[int64]int)
		}
		s.rates[k][window]++
	}
	return true
}

func (s *Server) recordNonce(nonce string) bool {
	now := time.Now().Unix()
	s.mu.Lock()
	defer s.mu.Unlock()
	if exp, exists := s.nonces[nonce]; exists && exp >= now {
		return false
	}
	s.nonces[nonce] = now + s.cfg.NonceTTLSeconds
	return true
}

// ---- Validation & Helpers ----

func validateEventsPayload(p *eventsIn, maxEvents int) string {
	if len(p.ClientID) < 8 || len(p.ClientID) > 128 {
		return "invalid_client_id"
	}
	if !allowedPlatforms[p.Platform] {
		return "invalid_platform"
	}
	if len(p.AppVersion) < 1 || len(p.AppVersion) > 64 {
		return "invalid_app_version"
	}
	if p.Build != nil && len(*p.Build) > 64 {
		return "invalid_build"
	}
	if p.OSVersion != nil && len(*p.OSVersion) > 128 {
		return "invalid_os_version"
	}
	if p.DeviceModel != nil && len(*p.DeviceModel) > 128 {
		return "invalid_device_model"
	}
	if p.GradePrefix != nil && !gradePrefixRe.MatchString(*p.GradePrefix) {
		return "invalid_grade_prefix"
	}
	if p.StudentHash != nil && (len(*p.StudentHash) < 32 || len(*p.StudentHash) > 64) {
		return "invalid_student_hash"
	}
	if p.Events == nil {
		return "invalid_events"
	}
	if len(p.Events) > maxEvents {
		return "too_many_events"
	}
	for _, ev := range p.Events {
		if !allowedEvents[ev.Name] {
			return "unknown_event"
		}
		if _, err := parseEventTime(ev.Time); err != nil {
			return "invalid_event_time"
		}
	}
	return ""
}

func parseEventTime(s string) (time.Time, error) {
	if t, err := time.Parse(time.RFC3339Nano, s); err == nil {
		return t, nil
	}
	return time.Parse("2006-01-02T15:04:05", s)
}

func sanitizeProperties(props map[string]any) map[string]any {
	clean := make(map[string]any)
	for k, v := range props {
		if !allowedPropKeys[k] {
			continue
		}
		switch val := v.(type) {
		case string:
			if len(val) > 128 {
				val = val[:128]
			}
			clean[k] = val
		case float64, bool, nil:
			clean[k] = val
		}
	}
	return clean
}

func clientIP(r *http.Request) string {
	if cf := strings.TrimSpace(r.Header.Get("CF-Connecting-IP")); cf != "" {
		return cf
	}
	if xff := strings.TrimSpace(r.Header.Get("X-Forwarded-For")); xff != "" {
		parts := strings.Split(xff, ",")
		if len(parts) > 0 {
			return strings.TrimSpace(parts[0])
		}
	}
	host, _, err := net.SplitHostPort(r.RemoteAddr)
	if err == nil {
		return host
	}
	return r.RemoteAddr
}

func readBodyLimited(r io.Reader, limit int64) ([]byte, bool, error) {
	b, err := io.ReadAll(io.LimitReader(r, limit+1))
	if err != nil {
		return nil, false, err
	}
	if int64(len(b)) > limit {
		return nil, true, nil
	}
	return b, false, nil
}

func trimPtr(p *string, max int) *string {
	if p == nil {
		return nil
	}
	s := *p
	if len(s) > max {
		s = s[:max]
	}
	return &s
}

func cleanPtr(s string, max int) *string {
	if s == "" {
		return nil
	}
	if len(s) > max {
		s = s[:max]
	}
	return &s
}

func parsePosInt(v string, fallback int) int {
	n, err := strconv.Atoi(strings.TrimSpace(v))
	if err != nil || n <= 0 {
		return fallback
	}
	return n
}

func sha256Hex(s string) string {
	return sha256HexBytes([]byte(s))
}

func sha256HexBytes(b []byte) string {
	sum := sha256.Sum256(b)
	return hex.EncodeToString(sum[:])
}

func hmacSHA256Hex(secret, msg string) string {
	mac := hmac.New(sha256.New, []byte(secret))
	_, _ = mac.Write([]byte(msg))
	return hex.EncodeToString(mac.Sum(nil))
}

func constTimeEqual(a, b string) bool {
	return subtle.ConstantTimeCompare([]byte(a), []byte(b)) == 1
}

func writeJSON(w http.ResponseWriter, status int, v any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(v)
}
