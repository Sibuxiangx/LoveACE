package app

import (
	"context"
	"errors"
	"fmt"
	"os"
	"runtime"
	"strings"
	"sync/atomic"

	"github.com/Sibuxiangx/loveace-desktop/internal/design"
	"github.com/Sibuxiangx/loveace-desktop/internal/update"
	"github.com/egoist/mygo"
	"github.com/egoist/mygo/ui"
)

// updateBusy is set while an update check or an install runs, so one flow runs at a time: a
// second click, or the startup check during a manual one, does nothing.
var updateBusy atomic.Bool

// startUpdateCheck checks for an update once, in the background, after the app starts. A failed
// check is silent; an offer opens its dialog.
func (a *app) startUpdateCheck() {
	if runtime.GOOS == "linux" || !updateBusy.CompareAndSwap(false, true) {
		return
	}
	go func() {
		defer updateBusy.Store(false)
		offer, err := update.Check(context.Background())
		if err != nil || offer == nil {
			return
		}
		a.promptUpdate(offer)
	}()
}

// checkUpdateManually is the settings page's 检查更新: it checks now and tells the user the
// result.
func (a *app) checkUpdateManually() {
	if runtime.GOOS == "linux" {
		go alert(mygo.MessageInfo, linuxUpdateMessage(os.Getenv("APPIMAGE") != ""))
		return
	}
	if !updateBusy.CompareAndSwap(false, true) {
		return
	}
	go func() {
		defer updateBusy.Store(false)
		offer, err := update.Check(context.Background())
		switch {
		case errors.Is(err, update.ErrDevBuild):
			alert(mygo.MessageInfo, "开发版不检查更新")
		case err != nil:
			alert(mygo.MessageError, "检查更新失败，请稍后重试")
		case offer == nil:
			alert(mygo.MessageInfo, "已是最新版本")
		default:
			a.promptUpdate(offer)
		}
	}()
}

func linuxUpdateMessage(appImage bool) string {
	if appImage {
		return "AppImage 不会自动更新。请下载新版 AppImage 后退出应用并替换旧文件。"
	}
	return "Linux 版不会自动更新。请下载新版 DEB 或 RPM，再使用系统的软件包管理器安装。"
}

// promptUpdate asks whether to install offer. A forced update has no 稍后: its other button
// quits the app.
func (a *app) promptUpdate(offer *update.Offer) {
	opts := mygo.MessageOptions{
		Type:         mygo.MessageInfo,
		Title:        "发现新版本",
		Message:      fmt.Sprintf("版本 %s（build %d）", offer.Version, offer.Build),
		Detail:       updateDetail(offer),
		Buttons:      []string{"立即更新", "稍后"},
		CancelButton: 1,
	}
	if offer.Forced {
		opts.Buttons = []string{"立即更新", "退出"}
	}
	res, err := mygo.Dialog.Message(opts)
	if err == nil && res.Button == 0 {
		a.installUpdate(offer)
		return
	}
	if offer.Forced {
		mygo.App.Quit()
	}
}

// updateDetail is the text under the update dialog's heading.
func updateDetail(offer *update.Offer) string {
	var lines []string
	if offer.Forced {
		lines = append(lines, "当前版本已停止支持，需要更新后才能继续使用。")
	}
	if offer.Summary != "" {
		lines = append(lines, offer.Summary)
	}
	for _, c := range offer.Changelog {
		lines = append(lines, "• "+c)
	}
	return strings.Join(lines, "\n")
}

// installUpdate downloads and checks the installer while a progress window shows, then starts
// it and quits the app. A failure shows its message and leaves the app running.
func (a *app) installUpdate(offer *update.Offer) {
	progress := a.openDownloadProgress()
	dir, err := mygo.App.Path(mygo.PathTemp)
	var path string
	if err == nil {
		path, err = update.Download(context.Background(), offer, dir)
	}
	progress.Close()
	switch {
	case errors.Is(err, update.ErrChecksum):
		mygo.Dialog.Error("下载校验失败", "安装包与清单的校验值不一致，已删除，请稍后重试。")
		return
	case err != nil:
		mygo.Dialog.Error("下载失败，请稍后重试", "")
		return
	}
	if err := update.Start(path); err != nil {
		mygo.Dialog.Error("无法启动安装程序，请稍后重试", "")
		return
	}
	mygo.App.Quit()
}

// openDownloadProgress shows a small window that reads 正在下载… until it is closed.
func (a *app) openDownloadProgress() *mygo.Window {
	return mygo.NewWindow(mygo.WindowOptions{
		Title:  "彩带小工具",
		Width:  320,
		Height: 120,
		Content: ui.View(func(c *ui.Context) {
			s, dark := a.appearance(c)
			t := design.ThemeOf(c, s, dark)
			c.SetTheme(t)
			c.Root().Background(t.Background)
			ui.Column(c).Fill().AlignItems(ui.Center).Justify(ui.Center).Children(func() {
				ui.Text(c, "正在下载更新…").FontSize(14).Bold().TextColor(t.Text)
			})
		}),
	})
}

// alert shows a message dialog with an OK button.
func alert(kind mygo.MessageType, text string) {
	_, _ = mygo.Dialog.Message(mygo.MessageOptions{Type: kind, Message: text})
}
