// Package buildinfo holds the version of this build and the system it runs on.
// CI sets Version and Build with -ldflags, through MYGO_LDFLAGS; a build without them
// keeps the development values, and update checks stay off.
package buildinfo

import "runtime"

// Version is the display version, such as 2.0.0.
var Version = "0.0.0-dev"

// Build is the release build number, which grows with Version, such as
// 20000 for 2.0.0. It is a string because -ldflags only sets strings; zero
// or an unparsable value means a development build.
var Build = "0"

// Platform names the system this build runs on as the telemetry and the manifest
// name it: windows, macos or linux. Any other system reports desktop.
func Platform() string { return platformFor(runtime.GOOS) }

// OS names the system version family for telemetry, such as Windows or macOS.
func OS() string { return osFor(runtime.GOOS) }

func platformFor(goos string) string {
	switch goos {
	case "windows":
		return "windows"
	case "darwin":
		return "macos"
	case "linux":
		return "linux"
	default:
		return "desktop"
	}
}

func osFor(goos string) string {
	switch goos {
	case "windows":
		return "Windows"
	case "darwin":
		return "macOS"
	case "linux":
		return "Linux"
	default:
		return goos
	}
}
