package buildinfo

import "testing"

func TestPlatformNames(t *testing.T) {
	cases := map[string]struct{ platform, os string }{
		"windows": {"windows", "Windows"},
		"darwin":  {"macos", "macOS"},
		"linux":   {"linux", "Linux"},
		"freebsd": {"desktop", "freebsd"},
	}
	for goos, want := range cases {
		if got := platformFor(goos); got != want.platform {
			t.Errorf("platformFor(%q) = %q, want %q", goos, got, want.platform)
		}
		if got := osFor(goos); got != want.os {
			t.Errorf("osFor(%q) = %q, want %q", goos, got, want.os)
		}
	}
}
