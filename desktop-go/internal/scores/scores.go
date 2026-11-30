// Package scores is the 学期成绩 page: the term's scores the school gives, and the score
// detail of a course in the current term. The reads go through loveace-go's JWC service.
package scores

import (
	"context"
	"strconv"
	"strings"

	"github.com/Sibuxiangx/loveace-desktop/internal/host"
	"github.com/Sibuxiangx/loveace-desktop/internal/read"
	"github.com/Sibuxiangx/loveace-go/core/services/jwc"
)

// passMark is the score below which a published score is failing.
const passMark = 60

// State is the page's data: the terms, the selected term's scores, and the detail of the
// picked score.
type State struct {
	Terms         read.State[[]jwc.TermItem]
	termsReading  bool
	selected      string // the term code whose scores are shown
	Scores        read.State[jwc.TermScoreResponse]
	scoresReading bool
	gen           int // bumped by each scores read; a read that lands with an old gen is dropped
	picked        int // index into the records whose detail is shown; -1 for none
	Detail        read.State[jwc.ScoreDetail]
	detailReading bool
	detailGen     int
}

// Feature is the 学期成绩 page and the host it reads through.
type Feature struct {
	h  host.Host
	st State
}

// New is the page for the host h.
func New(h host.Host) *Feature {
	return &Feature{h: h, st: State{picked: -1}}
}

// Reset clears the page when the account signs out.
func (f *Feature) Reset() {
	f.st = State{picked: -1}
}

// Open reads the terms, then the selected term's scores, the first time the page is shown.
// Later shows keep what was read; the refresh button and the focus refresh read again.
func (f *Feature) Open() {
	if f.needsTerms() {
		f.loadTerms()
		return
	}
	if !f.st.Scores.Loaded() && !f.st.scoresReading {
		f.loadScores()
	}
}

// Load refreshes the page: the terms if they were never read or failed, else the selected term's
// scores. A read already running is not started again.
func (f *Feature) Load() {
	if f.needsTerms() {
		f.loadTerms()
		return
	}
	if f.st.scoresReading {
		return
	}
	f.loadScores()
}

// Reading is whether the page is reading, for the page's refresh button.
func (f *Feature) Reading() bool {
	return f.st.termsReading || f.st.scoresReading
}

// SelectTerm shows the scores of the term with code. A read of the previous term still running
// is dropped when it lands.
func (f *Feature) SelectTerm(code string) {
	if code == f.st.selected {
		return
	}
	f.st.selected = code
	f.loadScores()
}

// Pick shows the detail of record i. Choosing the picked record again hides its detail. Only a
// published score in the current term has a detail, as on Android.
func (f *Feature) Pick(i int) {
	recs := f.st.Scores.Value().Records
	if i < 0 || i >= len(recs) || !CanPick(f.isCurrentSelected(), recs[i]) {
		return
	}
	if f.st.picked == i {
		f.st.picked = -1
		f.st.detailGen++
		f.st.detailReading = false
		f.st.Detail = read.State[jwc.ScoreDetail]{}
		return
	}
	f.st.picked = i
	f.loadDetail(i)
}

// Picked is the record whose detail is shown, and whether one is shown.
func (f *Feature) Picked() (jwc.ScoreRecord, bool) {
	recs := f.st.Scores.Value().Records
	if f.st.picked < 0 || f.st.picked >= len(recs) {
		return jwc.ScoreRecord{}, false
	}
	return recs[f.st.picked], true
}

// needsTerms is whether the terms still have to be read: they were never read, or they failed.
func (f *Feature) needsTerms() bool {
	return !f.st.Terms.Loaded() || f.st.Terms.Err() != ""
}

// isCurrentSelected is whether the selected term is the school's current term.
func (f *Feature) isCurrentSelected() bool {
	for _, term := range f.st.Terms.Value() {
		if term.TermCode == f.st.selected {
			return term.IsCurrent
		}
	}
	return false
}

// loadTerms reads the terms in the background, then shows the current term's scores, as Android
// does: the current term when the school marks one, else the first term.
func (f *Feature) loadTerms() {
	acc := f.h.Account()
	if acc == nil || f.st.termsReading {
		return
	}
	f.st.termsReading = true
	host.Start(f.h, acc, func(ctx context.Context, apply func(func())) {
		got, err := read.Retry(ctx, acc.Jwc.Terms)
		apply(func() {
			f.st.termsReading = false
			f.st.Terms = read.Done(got, read.ErrText(err))
			if err != nil {
				return
			}
			if cur, ok := CurrentTerm(got); ok {
				f.st.selected = cur.TermCode
				f.loadScores()
			}
		})
	})
}

// loadScores reads the selected term's scores in the background. The current term reads through
// the this-term service, every other term through the all-terms service.
func (f *Feature) loadScores() {
	acc := f.h.Account()
	if acc == nil || f.st.selected == "" {
		return
	}
	f.st.gen++
	gen := f.st.gen
	code := f.st.selected
	current := f.isCurrentSelected()
	f.st.scoresReading = true
	host.Start(f.h, acc, func(ctx context.Context, apply func(func())) {
		var got *jwc.TermScoreResponse
		var err error
		if current {
			got, err = read.Retry(ctx, acc.Jwc.ThisTermScores)
		} else {
			got, err = read.Retry(ctx, func(ctx context.Context) (*jwc.TermScoreResponse, error) {
				return acc.Jwc.TermScores(ctx, code)
			})
		}
		var v jwc.TermScoreResponse
		if err == nil && got != nil {
			v = *got
		}
		apply(func() {
			if gen != f.st.gen {
				return
			}
			f.st.scoresReading = false
			f.st.Scores = read.Done(v, read.ErrText(err))
			f.st.picked = -1
			f.st.detailGen++
			f.st.detailReading = false
			f.st.Detail = read.State[jwc.ScoreDetail]{}
		})
	})
}

// loadDetail reads the detail of record i in the background.
func (f *Feature) loadDetail(i int) {
	acc := f.h.Account()
	if acc == nil {
		return
	}
	f.st.detailGen++
	gen := f.st.detailGen
	rec := f.st.Scores.Value().Records[i]
	f.st.detailReading = true
	f.st.Detail = read.State[jwc.ScoreDetail]{}
	host.Start(f.h, acc, func(ctx context.Context, apply func(func())) {
		got, err := read.Retry(ctx, func(ctx context.Context) (*jwc.ScoreDetail, error) {
			return acc.Jwc.ScoreDetail(ctx, &rec)
		})
		var v jwc.ScoreDetail
		if err == nil && got != nil {
			v = *got
		}
		apply(func() {
			if gen != f.st.detailGen {
				return
			}
			f.st.detailReading = false
			f.st.Detail = read.Done(v, read.ErrText(err))
		})
	})
}

// CurrentTerm is the school's current term, or the first term when none is marked current. It is
// false when there are no terms.
func CurrentTerm(terms []jwc.TermItem) (jwc.TermItem, bool) {
	for _, term := range terms {
		if term.IsCurrent {
			return term, true
		}
	}
	if len(terms) > 0 {
		return terms[0], true
	}
	return jwc.TermItem{}, false
}

// Published is whether the school has published a score for the course. A blank score is not
// published.
func Published(r jwc.ScoreRecord) bool {
	return strings.TrimSpace(r.Score) != ""
}

// CanPick is whether a record has a detail to show: a published score in the current term.
func CanPick(current bool, r jwc.ScoreRecord) bool {
	return current && Published(r)
}

// Failing is whether a published score is below the pass mark. A score that is not a number
// (优, 良, 合格) is not failing.
func Failing(score string) bool {
	v, err := strconv.ParseFloat(strings.TrimSpace(score), 64)
	return err == nil && v < passMark
}
