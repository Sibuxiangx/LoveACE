package host

import (
	"context"
	"errors"
	"testing"
	"time"

	"github.com/Sibuxiangx/loveace-desktop/internal/account"
)

// fakeHost is the shell with an account signed in, whose main thread runs at once.
type fakeHost struct{ acc *account.Account }

func (h fakeHost) Account() *account.Account { return h.acc }
func (fakeHost) Update(fn func())            { fn() }
func (fakeHost) Open(Page)                   {}

// A read started with its own timeout is ended by that timeout, so a slow school system gets the
// time it was given.
func TestStartWithinEndsTheReadAtItsTimeout(t *testing.T) {
	acc := &account.Account{}
	done := make(chan error, 1)
	StartWithin(fakeHost{acc: acc}, acc, 50*time.Millisecond, func(ctx context.Context, apply func(func())) {
		<-ctx.Done()
		done <- ctx.Err()
	})
	select {
	case err := <-done:
		if !errors.Is(err, context.DeadlineExceeded) {
			t.Fatalf("ctx.Err() = %v, want deadline exceeded", err)
		}
	case <-time.After(5 * time.Second):
		t.Fatal("the read was not ended by its 50ms timeout")
	}
}
