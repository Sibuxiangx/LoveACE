package server

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"net/http"
	"net/http/httptest"
	"strconv"
	"testing"
	"time"

	"github.com/Sibuxiangx/loveace-analytics-server/internal/config"
	"github.com/Sibuxiangx/loveace-analytics-server/internal/r2"
	"github.com/Sibuxiangx/loveace-analytics-server/internal/store"
)

type mockStore struct {
	inserted []store.EventRow
}

func (m *mockStore) InsertEvents(_ context.Context, rows []store.EventRow) error {
	m.inserted = append(m.inserted, rows...)
	return nil
}
func (m *mockStore) RollupEvents(_ context.Context, _, _ int) (store.RollupResult, error) {
	return store.RollupResult{Processed: 0, LastID: 1, Ready: true}, nil
}
func (m *mockStore) ArchiveOldEventsZstd(_ context.Context, _ *r2.Client, _ string, _, _, _ int) (store.ArchiveResult, error) {
	return store.ArchiveResult{}, nil
}
func (m *mockStore) LoadDashboardData(_ context.Context, rng string) (store.DashboardData, error) {
	return store.DashboardData{Period: store.PeriodInfo{Range: rng}}, nil
}

func signReq(t *testing.T, method, path string, body []byte, apiKey, secret, nonce string) *http.Request {
	t.Helper()
	ts := strconv.FormatInt(time.Now().Unix(), 10)
	sig := hmacSHA256Hex(secret, fmt.Sprintf("%s.%s.%s", ts, nonce, sha256HexBytes(body)))
	req := httptest.NewRequest(method, path, bytes.NewReader(body))
	req.Header.Set("Authorization", "Bearer "+apiKey)
	req.Header.Set("X-LoveACE-Timestamp", ts)
	req.Header.Set("X-LoveACE-Nonce", nonce)
	req.Header.Set("X-LoveACE-Signature", sig)
	req.Header.Set("Content-Type", "application/json")
	return req
}

func TestIngestAuthReplayAndSuccess(t *testing.T) {
	cfg := config.Config{
		APIKey:               "k1",
		SigningSecret:        "s1",
		IPHashSalt:           "salt1",
		MaxBodyBytes:         32768,
		MaxEventsPerRequest:  50,
		NonceTTLSeconds:      600,
		RateLimitPerMinute:   60,
		TimestampSkewSeconds: 300,
		BICacheTTLSeconds:    60,
	}
	ms := &mockStore{}
	srv := New(cfg, ms, nil)
	h := srv.Handler()

	payload := map[string]any{
		"client_id":   "client-12345678",
		"platform":    "android",
		"app_version": "1.2.4",
		"events": []map[string]any{
			{"name": "app_start", "time": time.Now().UTC().Format(time.RFC3339), "properties": map[string]any{"screen": "HomeRoute"}},
		},
	}
	raw, _ := json.Marshal(payload)

	// 1. Valid request succeeds
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, signReq(t, http.MethodPost, "/v1/events", raw, "k1", "s1", "nonce-1"))
	if rec.Code != http.StatusOK {
		t.Fatalf("status = %d body=%s", rec.Code, rec.Body.String())
	}
	if len(ms.inserted) != 1 {
		t.Fatalf("inserted = %d, want 1", len(ms.inserted))
	}

	// 2. Replaying same nonce -> 401 replay_detected
	rec2 := httptest.NewRecorder()
	h.ServeHTTP(rec2, signReq(t, http.MethodPost, "/v1/events", raw, "k1", "s1", "nonce-1"))
	if rec2.Code != http.StatusUnauthorized {
		t.Fatalf("replay status = %d, want 401", rec2.Code)
	}

	// 3. miniprogram and web platforms are accepted; unknown platforms are rejected.
	for i, tc := range []struct {
		platform string
		want     int
	}{
		{"miniprogram", http.StatusOK},
		{"web", http.StatusOK},
		{"qq", http.StatusBadRequest},
	} {
		p := map[string]any{
			"client_id":   "go-dev-12345678",
			"platform":    tc.platform,
			"app_version": "go-backend",
			"events": []map[string]any{
				{"name": "login_success", "time": time.Now().UTC().Format(time.RFC3339)},
			},
		}
		b, _ := json.Marshal(p)
		rr := httptest.NewRecorder()
		h.ServeHTTP(rr, signReq(t, http.MethodPost, "/v1/events", b, "k1", "s1", "nonce-plat-"+string(rune('a'+i))))
		if rr.Code != tc.want {
			t.Fatalf("platform %s status = %d, want %d body=%s", tc.platform, rr.Code, tc.want, rr.Body.String())
		}
	}

	// 4. Healthz & BI HTML
	recH := httptest.NewRecorder()
	h.ServeHTTP(recH, httptest.NewRequest(http.MethodGet, "/healthz", nil))
	if recH.Code != http.StatusOK {
		t.Fatalf("healthz status = %d", recH.Code)
	}
}
