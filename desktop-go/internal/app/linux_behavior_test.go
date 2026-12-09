package app

import (
	"strings"
	"testing"
)

func TestSmartWindowUnavailable(t *testing.T) {
	if got := smartWindowUnavailable("linux", func() bool { return false }); !strings.Contains(got, "WebKitGTK") {
		t.Fatalf("missing Linux WebKitGTK: %q", got)
	}
	if got := smartWindowUnavailable("linux", func() bool { return true }); got != "" {
		t.Fatalf("available Linux WebView: %q", got)
	}
	if got := smartWindowUnavailable("windows", func() bool {
		t.Fatal("Linux-only guard called on Windows")
		return false
	}); got != "" {
		t.Fatalf("Windows WebView: %q", got)
	}
}

func TestLinuxUpdateMessage(t *testing.T) {
	if got := linuxUpdateMessage(true); !strings.Contains(got, "替换旧文件") {
		t.Fatalf("AppImage update instructions: %q", got)
	}
	if got := linuxUpdateMessage(false); !strings.Contains(got, "软件包管理器") {
		t.Fatalf("native package update instructions: %q", got)
	}
}
