package login

import (
	"errors"
	"runtime"
	"strings"
	"testing"

	"github.com/Sibuxiangx/loveace-desktop/internal/settings"
)

func TestRememberedPasswordReadFailure(t *testing.T) {
	const id = "20240000"
	f := &Feature{st: &settings.Settings{RememberID: id}}
	if f.applyRemembered(id, "", false, errors.New("keyring offline")) {
		t.Fatal("attempted to sign in without a password")
	}
	if f.st.RememberID != id || f.form.password != "" {
		t.Fatal("changed the remembered record on a temporary failure")
	}
	if runtime.GOOS == "linux" && (f.form.id != id || !strings.Contains(f.form.status, "手动登录")) {
		t.Fatal("Linux manual sign-in guidance missing")
	}
}

func TestRememberedPasswordSaveFailure(t *testing.T) {
	const oldID, newID = "20240000", "20240001"
	f := &Feature{st: &settings.Settings{RememberID: oldID}, form: loginForm{remember: true}}
	failure := errors.New("keyring offline")
	err := f.keepCredentials(newID, "test password", func(id, password string) error {
		if id != newID || password != "test password" {
			t.Fatal("wrong record passed to the system store")
		}
		return failure
	})
	if !errors.Is(err, failure) || f.st.RememberID != oldID {
		t.Fatal("lost old record or failed to signal the save failure")
	}
}
