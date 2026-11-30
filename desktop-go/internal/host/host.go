// Package host is the contract between the app shell and its pages: what a page may
// ask of the shell, and the background read every page runs against the school.
package host

import (
	"context"
	"time"

	"github.com/Sibuxiangx/loveace-desktop/internal/account"
)

// Page is a page of the app, as the navigation rail opens it.
type Page int

const (
	PageLogin Page = iota
	PageHome
	PageAAC
	PageLabor
	PagePlan
	PageCard
	PagePortal
	PageRepair
	PageElectricity
	PageExam
	PageTimetable
	PageSmart
	PageSettings
	PageScores
	PageCompetition
	PageEvaluation
	PageFreeClassroom
	PageCourseOffer
)

// Host is what a page asks of the app shell. The shell implements it; a page never
// holds the shell itself.
type Host interface {
	// Account is the signed-in school account, nil while signed out.
	Account() *account.Account
	// Update runs fn on the main thread and redraws the window.
	Update(fn func())
	// Open shows page p, as the navigation rail does.
	Open(p Page)
}

// readTimeout bounds one read of the school's systems, so a stalled read does not
// leave its card loading for ever.
const readTimeout = 30 * time.Second

// StartWithin runs run in the background for acc, with a read deadline of timeout. It is for a school
// system that answers slowly. Its apply reaches the page on the main thread, and is dropped when the
// account was signed out or changed during the read.
func StartWithin(h Host, acc *account.Account, timeout time.Duration, run func(ctx context.Context, apply func(func()))) {
	apply := guard(h, acc)
	go func() {
		ctx, cancel := context.WithTimeout(context.Background(), timeout)
		defer cancel()
		run(ctx, apply)
	}()
}

// Start runs run in the background for acc, bounded by readTimeout. Its apply reaches the page on the
// main thread, and is dropped when the account was signed out or changed during the read.
func Start(h Host, acc *account.Account, run func(ctx context.Context, apply func(func()))) {
	StartWithin(h, acc, readTimeout, run)
}

// StartWrite runs run in the background for acc until ctx ends. It has no read deadline, for a
// write that waits minutes between its steps; the caller cancels ctx when the work must stop. apply
// is guarded like Start's.
func StartWrite(h Host, acc *account.Account, ctx context.Context, run func(ctx context.Context, apply func(func()))) {
	apply := guard(h, acc)
	go run(ctx, apply)
}

// guard is the apply of a background run for acc: fn reaches the main thread only while acc is
// still the signed-in account.
func guard(h Host, acc *account.Account) func(func()) {
	return func(fn func()) {
		h.Update(func() {
			if h.Account() == acc {
				fn()
			}
		})
	}
}
