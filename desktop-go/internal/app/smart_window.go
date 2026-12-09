package app

import (
	"runtime"

	"github.com/Sibuxiangx/loveace-desktop/internal/analytics"
	"github.com/Sibuxiangx/loveace-desktop/smartui"
	"github.com/egoist/mygo"
)

// The smart window's page is the app's frontend, served at "/" (see openSmartWindow).
func init() {
	mygo.SetFrontend(smartui.FS())
}

const linuxWebViewMessage = "智能排课需要系统 WebKitGTK。请安装本发行版的 WebKitGTK 运行库（Debian/Ubuntu: libwebkit2gtk-4.1-0；Fedora: webkit2gtk4.1；RHEL/Rocky 9: webkit2gtk3）后重启。"

func smartWindowUnavailable(goos string, available func() bool) string {
	if goos == "linux" && !available() {
		return linuxWebViewMessage
	}
	return ""
}

// openSmartWindow shows 智能排课 in its own window, maximized. A window already open is
// brought to the front.
func (a *app) openSmartWindow() {
	if a.smartWin != nil {
		a.smartWin.Focus()
		return
	}
	if message := smartWindowUnavailable(runtime.GOOS, mygo.WebViewAvailable); message != "" {
		go alert(mygo.MessageError, message)
		return
	}
	a.smartWin = mygo.NewWindow(mygo.WindowOptions{
		Title:     "智能排课",
		URL:       "/",
		Width:     1280,
		Height:    800,
		MinWidth:  960,
		MinHeight: 640,
		Maximized: true,
	})
	analytics.Track("feature_action", map[string]string{"feature": "智能排课", "action": "open"})
	a.smartWin.OnClosed(func() { a.smartWin = nil })
}
