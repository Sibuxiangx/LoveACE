package update

import (
	"context"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"errors"
	"net/http"
	"net/http/httptest"
	"os"
	"path/filepath"
	"strings"
	"sync/atomic"
	"testing"

	"github.com/Sibuxiangx/loveace-go/core/services/manifest"
)

// current is the running build the tests use.
const current = "20000"

// sumHex is the sha256 of b, in hex, computed the way the installer is checked.
func sumHex(b []byte) string {
	sum := sha256.Sum256(b)
	return hex.EncodeToString(sum[:])
}

// exeArtifact is an installer artifact with the given checksum.
func exeArtifact(url string, sha *string) manifest.Artifact {
	return manifest.Artifact{Type: "exe", URL: url, Checksums: manifest.Checksums{SHA256: sha}}
}

// windowsManifest is a v2 manifest whose windows platform has one release with build and
// artifacts, and the minimum supported build minBuild (nil for none).
func windowsManifest(build int64, minBuild *int64, artifacts ...manifest.Artifact) *manifest.V2 {
	return &manifest.V2{
		SchemaVersion: 2,
		Platforms: map[string]manifest.PlatformManifest{
			"windows": {
				MinimumSupportedBuild: minBuild,
				Releases: []manifest.Release{{
					Version:   "2.0.1",
					Build:     new(build),
					Summary:   "修复若干问题",
					Changelog: []string{"改进 A"},
					Artifacts: artifacts,
				}},
			},
		},
	}
}

// serveJSON serves v as JSON, and counts the requests in hits.
func serveJSON(t *testing.T, v any, hits *atomic.Int32) *httptest.Server {
	t.Helper()
	body, err := json.Marshal(v)
	if err != nil {
		t.Fatal(err)
	}
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if hits != nil {
			hits.Add(1)
		}
		w.Header().Set("Content-Type", "application/json")
		_, _ = w.Write(body)
	}))
	t.Cleanup(srv.Close)
	return srv
}

func TestDevBuildSkipsCheck(t *testing.T) {
	for _, build := range []string{"0", "", "abc", "-3"} {
		var hits atomic.Int32
		srv := serveJSON(t, windowsManifest(20010, nil, exeArtifact("https://x/a.exe", new("aa"))), &hits)
		offer, err := checkBuild(context.Background(), build, []string{srv.URL})
		if !errors.Is(err, ErrDevBuild) {
			t.Fatalf("build %q: err = %v, want ErrDevBuild", build, err)
		}
		if offer != nil {
			t.Fatalf("build %q: offer = %+v, want nil", build, offer)
		}
		if n := hits.Load(); n != 0 {
			t.Fatalf("build %q: %d requests sent, want none", build, n)
		}
	}
}

func TestSelectOfferComparesBuilds(t *testing.T) {
	exe := exeArtifact("https://x/a.exe", new(sumHex([]byte("installer"))))
	for _, tc := range []struct {
		name      string
		build     int64
		wantOffer bool
	}{
		{"newer release is offered", 20001, true},
		{"equal build is not offered", 20000, false},
		{"older build is not offered", 19999, false},
	} {
		t.Run(tc.name, func(t *testing.T) {
			offer, err := selectOffer(windowsManifest(tc.build, nil, exe), 20000)
			if err != nil {
				t.Fatalf("err = %v", err)
			}
			if got := offer != nil; got != tc.wantOffer {
				t.Fatalf("offer present = %v, want %v", got, tc.wantOffer)
			}
		})
	}
}

func TestSelectOfferIgnoresOtherPlatforms(t *testing.T) {
	m := &manifest.V2{
		SchemaVersion: 2,
		Platforms: map[string]manifest.PlatformManifest{
			"darwin": {Releases: []manifest.Release{{
				Build:     new(int64(20010)),
				Artifacts: []manifest.Artifact{exeArtifact("https://x/a.exe", new("aa"))},
			}}},
		},
	}
	if _, err := selectOffer(m, 20000); !errors.Is(err, ErrNoPackage) {
		t.Fatalf("err = %v, want ErrNoPackage", err)
	}
}

func TestSelectOfferNeedsExeArtifact(t *testing.T) {
	zip := manifest.Artifact{Type: "zip", URL: "https://x/a.zip", Checksums: manifest.Checksums{SHA256: new("aa")}}
	if _, err := selectOffer(windowsManifest(20010, nil, zip), 20000); !errors.Is(err, ErrNoPackage) {
		t.Fatalf("err = %v, want ErrNoPackage", err)
	}
}

func TestSelectOfferRejectsMissingChecksum(t *testing.T) {
	for name, sha := range map[string]*string{"absent": nil, "empty": new("")} {
		t.Run(name, func(t *testing.T) {
			m := windowsManifest(20010, nil, exeArtifact("https://x/a.exe", sha))
			offer, err := selectOffer(m, 20000)
			if !errors.Is(err, ErrNoChecksum) {
				t.Fatalf("err = %v, want ErrNoChecksum", err)
			}
			if offer != nil {
				t.Fatalf("offer = %+v, want nil", offer)
			}
		})
	}
}

func TestSelectOfferForced(t *testing.T) {
	exe := exeArtifact("https://x/a.exe", new("aa"))
	for _, tc := range []struct {
		name   string
		minBld *int64
		want   bool
	}{
		{"minimum above current forces", new(int64(20005)), true},
		{"minimum equal to current does not force", new(int64(20000)), false},
		{"minimum below current does not force", new(int64(19990)), false},
		{"no minimum does not force", nil, false},
	} {
		t.Run(tc.name, func(t *testing.T) {
			offer, err := selectOffer(windowsManifest(20010, tc.minBld, exe), 20000)
			if err != nil {
				t.Fatalf("err = %v", err)
			}
			if offer == nil {
				t.Fatal("offer = nil, want an offer")
			}
			if offer.Forced != tc.want {
				t.Fatalf("Forced = %v, want %v", offer.Forced, tc.want)
			}
		})
	}
}

func TestCheckBuildFetchesOffer(t *testing.T) {
	exe := exeArtifact("https://x/a.exe", new("aa"))
	srv := serveJSON(t, windowsManifest(20010, nil, exe), nil)
	offer, err := checkBuild(context.Background(), current, []string{srv.URL})
	if err != nil {
		t.Fatalf("err = %v", err)
	}
	if offer == nil || offer.Build != 20010 || offer.Version != "2.0.1" || offer.URL != "https://x/a.exe" {
		t.Fatalf("offer = %+v", offer)
	}
	if len(offer.Changelog) != 1 || offer.Summary == "" {
		t.Fatalf("offer text = %+v", offer)
	}
}

func TestCheckBuildFallsBackToSecondURL(t *testing.T) {
	broken := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
		http.Error(w, "down", http.StatusServiceUnavailable)
	}))
	t.Cleanup(broken.Close)
	srv := serveJSON(t, windowsManifest(20010, nil, exeArtifact("https://x/a.exe", new("aa"))), nil)
	offer, err := checkBuild(context.Background(), current, []string{broken.URL, srv.URL})
	if err != nil {
		t.Fatalf("err = %v", err)
	}
	if offer == nil {
		t.Fatal("offer = nil, want the fallback manifest's offer")
	}
}

func TestCheckBuildRejectsSchemaVersion(t *testing.T) {
	m := windowsManifest(20010, nil, exeArtifact("https://x/a.exe", new("aa")))
	m.SchemaVersion = 3
	srv := serveJSON(t, m, nil)
	offer, err := checkBuild(context.Background(), current, []string{srv.URL})
	if err == nil {
		t.Fatal("err = nil, want a schema rejection")
	}
	if offer != nil {
		t.Fatalf("offer = %+v, want nil", offer)
	}
}

func TestDownloadAcceptsMatchingChecksum(t *testing.T) {
	content := []byte("installer bytes")
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
		_, _ = w.Write(content)
	}))
	t.Cleanup(srv.Close)
	dir := t.TempDir()
	// The checksum is upper case, which the check accepts.
	offer := &Offer{URL: srv.URL + "/a.exe", SHA256: strings.ToUpper(sumHex(content))}
	path, err := Download(context.Background(), offer, dir)
	if err != nil {
		t.Fatalf("err = %v", err)
	}
	if filepath.Dir(path) != dir {
		t.Fatalf("path %q is not in %q", path, dir)
	}
	got, err := os.ReadFile(path)
	if err != nil {
		t.Fatal(err)
	}
	if string(got) != string(content) {
		t.Fatalf("file content = %q, want %q", got, content)
	}
}

func TestDownloadRemovesFileOnChecksumMismatch(t *testing.T) {
	content := []byte("tampered installer")
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
		_, _ = w.Write(content)
	}))
	t.Cleanup(srv.Close)
	dir := t.TempDir()
	offer := &Offer{URL: srv.URL + "/a.exe", SHA256: sumHex([]byte("the published installer"))}
	path, err := Download(context.Background(), offer, dir)
	if !errors.Is(err, ErrChecksum) {
		t.Fatalf("err = %v, want ErrChecksum", err)
	}
	if path != "" {
		t.Fatalf("path = %q, want none", path)
	}
	entries, err := os.ReadDir(dir)
	if err != nil {
		t.Fatal(err)
	}
	if len(entries) != 0 {
		t.Fatalf("%d file(s) left in the download dir, want none", len(entries))
	}
}
