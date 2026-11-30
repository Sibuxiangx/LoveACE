// Package update checks the manifest v2 for a newer Windows build, and downloads and verifies
// its installer. It holds the logic only: the app shell shows the dialogs and starts the
// installer.
package update

import (
	"context"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net/http"
	"os"
	"os/exec"
	"strconv"
	"strings"
	"time"

	"github.com/Sibuxiangx/loveace-desktop/internal/buildinfo"
	"github.com/Sibuxiangx/loveace-go/core/config"
	"github.com/Sibuxiangx/loveace-go/core/services/manifest"
)

// platform is the key of the manifest's platforms map that this app reads.
const platform = "windows"

// installerType is the artifact type of the installer.
const installerType = "exe"

// fetchTimeout bounds one manifest request, as loveace-go's manifest service does.
const fetchTimeout = 8 * time.Second

// maxManifestBytes bounds one manifest response, as loveace-go's manifest service does.
const maxManifestBytes = 2 * 1024 * 1024

// manifestURLs are tried in order. They are the URLs loveace-go's manifest service uses.
var manifestURLs = []string{config.ManifestURLPrimary, config.ManifestURLFallback}

// Errors of a check and of a download. None of them carries the manifest's content.
var (
	// ErrDevBuild is returned for a development build, which does not check for updates.
	ErrDevBuild = errors.New("update: development build")
	// ErrNoPackage is returned when the manifest has no Windows installer for the newer release.
	ErrNoPackage = errors.New("update: no windows installer in manifest")
	// ErrNoChecksum is returned when the installer's sha256 is missing, so it cannot be trusted.
	ErrNoChecksum = errors.New("update: installer has no sha256")
	// ErrChecksum is returned when a downloaded installer does not match its sha256. The file
	// is removed.
	ErrChecksum = errors.New("update: installer sha256 mismatch")
)

// Offer is a newer build that the manifest offers for Windows.
type Offer struct {
	Version   string
	Build     int64
	Summary   string
	Changelog []string
	// Forced is set when the running build is below the minimum supported build. The app
	// must not be used until it is updated.
	Forced bool
	// URL is the installer's address.
	URL string
	// SHA256 is the installer's checksum, in hex.
	SHA256 string
}

// Check fetches the manifest and returns the offer for the running build, or nil when the
// build is up to date. A development build returns ErrDevBuild and sends no request.
func Check(ctx context.Context) (*Offer, error) {
	// Only Windows has an update flow so far; other systems get theirs later.
	if buildinfo.Platform() != platform {
		return nil, nil
	}
	return checkBuild(ctx, buildinfo.Build, manifestURLs)
}

// checkBuild is Check for the build string and manifest URLs given.
func checkBuild(ctx context.Context, build string, urls []string) (*Offer, error) {
	current, ok := parseBuild(build)
	if !ok {
		return nil, ErrDevBuild
	}
	m, err := fetchManifest(ctx, urls)
	if err != nil {
		return nil, err
	}
	return selectOffer(m, current)
}

// parseBuild reads a build number. Zero, a negative number and anything unparsable are not a
// release build.
func parseBuild(s string) (int64, bool) {
	n, err := strconv.ParseInt(strings.TrimSpace(s), 10, 64)
	if err != nil || n <= 0 {
		return 0, false
	}
	return n, true
}

// fetchManifest returns the first manifest that loads from urls, in order.
func fetchManifest(ctx context.Context, urls []string) (*manifest.V2, error) {
	lastErr := errors.New("update: no manifest URL")
	for _, rawURL := range urls {
		m, err := fetchOne(ctx, rawURL)
		if err == nil {
			return m, nil
		}
		lastErr = err
	}
	return nil, lastErr
}

// fetchOne loads one manifest and checks its schema version.
func fetchOne(ctx context.Context, rawURL string) (*manifest.V2, error) {
	ctx, cancel := context.WithTimeout(ctx, fetchTimeout)
	defer cancel()
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, rawURL, nil)
	if err != nil {
		return nil, err
	}
	req.Header.Set("Accept", "application/json")
	resp, err := http.DefaultClient.Do(req)
	if err != nil {
		return nil, err
	}
	defer resp.Body.Close()
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		return nil, fmt.Errorf("update: manifest status %d", resp.StatusCode)
	}
	body, err := io.ReadAll(io.LimitReader(resp.Body, maxManifestBytes+1))
	if err != nil {
		return nil, err
	}
	if len(body) > maxManifestBytes {
		return nil, errors.New("update: manifest too large")
	}
	var m manifest.V2
	if err := json.Unmarshal(body, &m); err != nil {
		return nil, fmt.Errorf("update: manifest decode: %w", err)
	}
	if m.SchemaVersion != 2 {
		return nil, fmt.Errorf("update: manifest schema %d", m.SchemaVersion)
	}
	return &m, nil
}

// selectOffer returns the offer for the Windows platform when its newest release is newer than
// current, and nil when it is not. The release must carry an installer with a sha256.
func selectOffer(m *manifest.V2, current int64) (*Offer, error) {
	p, ok := m.Platforms[platform]
	if !ok || len(p.Releases) == 0 {
		return nil, ErrNoPackage
	}
	rel := p.Releases[0]
	if rel.Build == nil || *rel.Build <= current {
		return nil, nil
	}
	var art *manifest.Artifact
	for i := range rel.Artifacts {
		if rel.Artifacts[i].Type == installerType {
			art = &rel.Artifacts[i]
			break
		}
	}
	if art == nil || art.URL == "" {
		return nil, ErrNoPackage
	}
	if art.Checksums.SHA256 == nil || *art.Checksums.SHA256 == "" {
		return nil, ErrNoChecksum
	}
	return &Offer{
		Version:   rel.Version,
		Build:     *rel.Build,
		Summary:   rel.Summary,
		Changelog: rel.Changelog,
		Forced:    p.MinimumSupportedBuild != nil && current < *p.MinimumSupportedBuild,
		URL:       art.URL,
		SHA256:    *art.Checksums.SHA256,
	}, nil
}

// Download saves the installer of offer into dir and checks its sha256. A file that does not
// match is removed and ErrChecksum is returned. It returns the path of the verified file.
func Download(ctx context.Context, offer *Offer, dir string) (string, error) {
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, offer.URL, nil)
	if err != nil {
		return "", err
	}
	resp, err := http.DefaultClient.Do(req)
	if err != nil {
		return "", err
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		return "", fmt.Errorf("update: installer status %d", resp.StatusCode)
	}
	f, err := os.CreateTemp(dir, "loveace-update-*.exe")
	if err != nil {
		return "", err
	}
	path := f.Name()
	h := sha256.New()
	_, err = io.Copy(io.MultiWriter(f, h), resp.Body)
	if cerr := f.Close(); err == nil {
		err = cerr
	}
	if err != nil {
		_ = os.Remove(path)
		return "", err
	}
	if !strings.EqualFold(hex.EncodeToString(h.Sum(nil)), offer.SHA256) {
		_ = os.Remove(path)
		return "", ErrChecksum
	}
	return path, nil
}

// Start runs the installer at path and does not wait for it. The caller quits the app next.
func Start(path string) error {
	return exec.Command(path).Start()
}
