package scores

import (
	"testing"

	"github.com/Sibuxiangx/loveace-desktop/internal/account"
	"github.com/Sibuxiangx/loveace-desktop/internal/host"
	"github.com/Sibuxiangx/loveace-desktop/internal/read"
	"github.com/Sibuxiangx/loveace-go/core/services/jwc"
)

// fakeHost is the shell with no account signed in, so the page reads nothing. These tests drive
// the state directly, as a read's result would land on the main thread.
type fakeHost struct{}

func (fakeHost) Account() *account.Account { return nil }
func (fakeHost) Update(fn func())          { fn() }
func (fakeHost) Open(host.Page)            {}

func TestCurrentTermPrefersMarkedThenFirst(t *testing.T) {
	terms := []jwc.TermItem{{TermCode: "a"}, {TermCode: "b", IsCurrent: true}, {TermCode: "c"}}
	if got, ok := CurrentTerm(terms); !ok || got.TermCode != "b" {
		t.Fatalf("CurrentTerm = %+v %v, want the marked term b", got, ok)
	}
	if got, ok := CurrentTerm([]jwc.TermItem{{TermCode: "a"}, {TermCode: "c"}}); !ok || got.TermCode != "a" {
		t.Fatalf("CurrentTerm = %+v %v, want the first term when none is marked", got, ok)
	}
	if _, ok := CurrentTerm(nil); ok {
		t.Fatalf("CurrentTerm of no terms must report none")
	}
}

func TestFailingReadsNumericScoresOnly(t *testing.T) {
	cases := map[string]bool{
		"59.9": true,
		" 58 ": true,
		"60":   false,
		"优":    false,
		"合格":   false,
		"":     false,
	}
	for score, want := range cases {
		if got := Failing(score); got != want {
			t.Errorf("Failing(%q) = %v, want %v", score, got, want)
		}
	}
}

func TestCanPickNeedsCurrentTermAndPublishedScore(t *testing.T) {
	published := jwc.ScoreRecord{Score: "85"}
	unpublished := jwc.ScoreRecord{Score: "  "}
	if CanPick(false, published) {
		t.Errorf("a past term must not pick")
	}
	if CanPick(true, unpublished) {
		t.Errorf("an unpublished score must not pick")
	}
	if !CanPick(true, published) {
		t.Errorf("a published score in the current term must pick")
	}
}

func TestPickGatesThenToggles(t *testing.T) {
	f := New(fakeHost{})
	f.st.Terms = read.Done([]jwc.TermItem{{TermCode: "2025-1", IsCurrent: true}}, "")
	f.st.selected = "2025-1"
	f.st.Scores = read.Done(jwc.TermScoreResponse{Records: []jwc.ScoreRecord{
		{CourseNameCN: "甲", Score: "90"},
		{CourseNameCN: "乙", Score: ""},
	}}, "")

	f.Pick(1)
	if _, ok := f.Picked(); ok {
		t.Fatalf("an unpublished score must not be picked")
	}
	f.Pick(0)
	if rec, ok := f.Picked(); !ok || rec.CourseNameCN != "甲" {
		t.Fatalf("Picked = %+v %v, want 甲", rec, ok)
	}
	f.Pick(0)
	if _, ok := f.Picked(); ok {
		t.Fatalf("picking the same score again should hide its detail")
	}
}
