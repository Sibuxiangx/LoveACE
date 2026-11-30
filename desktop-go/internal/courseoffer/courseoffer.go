// Package courseoffer is the 开课查询 page: the course offerings of a term, searched by name, code,
// teacher, weekday and start section. The school applies every filter; the page only pages through the
// results.
package courseoffer

import (
	"context"
	"strconv"
	"strings"

	"github.com/Sibuxiangx/loveace-desktop/internal/account"
	"github.com/Sibuxiangx/loveace-desktop/internal/host"
	"github.com/Sibuxiangx/loveace-desktop/internal/read"
	"github.com/Sibuxiangx/loveace-go/core/services/jwc"
)

// pageSize is the rows of one page, as Android reads them.
const pageSize = 20

// Form is the search form: the term, the text filters, and the weekday and section (0 for any).
type Form struct {
	Term    string
	Name    string
	Code    string
	Teacher string
	Weekday int64
	Section int64
}

// State is the page's data: the terms, the form, and the results read so far.
type State struct {
	Terms        read.State[[]jwc.TermItem]
	termsReading bool

	Form    Form
	applied jwc.CourseScheduleQuery

	records     []jwc.CourseScheduleRecord
	total       int64
	nextPage    int64
	searched    bool
	searching   bool
	loadingMore bool
	searchErr   string
	moreErr     string
	selected    int // the index of the row whose detail is shown; -1 for none
}

// Feature is the 开课查询 page and the host it reads through.
type Feature struct {
	h  host.Host
	st State
	// gen numbers the searches, so a page of an older search that lands later is dropped.
	gen int
}

// pageResult is one page as the school gives it.
type pageResult struct {
	records []jwc.CourseScheduleRecord
	total   int64
}

// New is the page for the host h.
func New(h host.Host) *Feature {
	return &Feature{h: h, st: newState()}
}

func newState() State {
	return State{nextPage: 1, selected: -1}
}

// Reset clears the page on sign-out.
func (f *Feature) Reset() {
	f.gen++
	f.st = newState()
}

// Open reads the terms the first time the page is shown. Later shows keep what was read.
func (f *Feature) Open() {
	if f.needsTerms() {
		f.loadTerms()
	}
}

// Refresh is the page's refresh button: the terms if they were never read or failed; else the search
// again, when there is a result to refresh.
func (f *Feature) Refresh() {
	if f.needsTerms() {
		f.loadTerms()
		return
	}
	if f.st.searched {
		f.Search()
	}
}

// Reading is whether the page is reading the terms or a search, for the refresh button.
func (f *Feature) Reading() bool {
	return f.st.termsReading || f.st.searching
}

func (f *Feature) needsTerms() bool {
	return !f.st.Terms.Loaded() || f.st.Terms.Err() != ""
}

// loadTerms reads the terms in the background. The form starts on the current term, else the first.
func (f *Feature) loadTerms() {
	acc := f.h.Account()
	if acc == nil || f.st.termsReading {
		return
	}
	f.st.termsReading = true
	host.Start(f.h, acc, func(ctx context.Context, apply func(func())) {
		got, err := read.Retry(ctx, acc.Jwc.CourseScheduleTerms)
		apply(func() {
			f.st.termsReading = false
			f.st.Terms = read.Done(got, read.ErrText(err))
			if err != nil || f.st.Form.Term != "" {
				return
			}
			if term, ok := DefaultTerm(got); ok {
				f.st.Form.Term = term.TermCode
			}
		})
	})
}

// Search runs the form. It needs a term: without one there is nothing to search. A search that starts
// before another one ends supersedes it.
func (f *Feature) Search() {
	acc := f.h.Account()
	if acc == nil || f.st.Form.Term == "" {
		return
	}
	f.gen++
	gen := f.gen
	q := QueryOf(f.st.Form)
	f.st.applied = q
	f.st.searched = true
	f.st.searching = true
	f.st.searchErr = ""
	f.st.moreErr = ""
	f.st.loadingMore = false
	f.st.records = nil
	f.st.total = 0
	f.st.nextPage = 1
	f.st.selected = -1
	host.Start(f.h, acc, func(ctx context.Context, apply func(func())) {
		page, err := readPage(ctx, acc, q, 1)
		apply(func() {
			if gen != f.gen {
				return
			}
			f.st.searching = false
			if err != nil {
				f.st.searchErr = read.ErrText(err)
				return
			}
			f.st.records, f.st.total = Append(nil, page.records, page.total)
			f.st.nextPage = 2
		})
	})
}

// LoadMore reads the next page of the search that is shown.
func (f *Feature) LoadMore() {
	acc := f.h.Account()
	if acc == nil || !HasMore(f.st) {
		return
	}
	gen := f.gen
	q := f.st.applied
	page := f.st.nextPage
	f.st.loadingMore = true
	f.st.moreErr = ""
	host.Start(f.h, acc, func(ctx context.Context, apply func(func())) {
		got, err := readPage(ctx, acc, q, page)
		apply(func() {
			if gen != f.gen {
				return
			}
			f.st.loadingMore = false
			if err != nil {
				f.st.moreErr = read.ErrText(err)
				return
			}
			f.st.records, f.st.total = Append(f.st.records, got.records, got.total)
			f.st.nextPage = page + 1
		})
	})
}

// readPage reads one page of the query from the school.
func readPage(ctx context.Context, acc *account.Account, q jwc.CourseScheduleQuery, page int64) (pageResult, error) {
	return read.Retry(ctx, func(ctx context.Context) (pageResult, error) {
		records, total, err := acc.Jwc.CourseSchedulePage(ctx, q, page, pageSize)
		return pageResult{records: records, total: total}, err
	})
}

// SetTerm chooses the term of the form. A search already shown is not changed until it is searched.
func (f *Feature) SetTerm(code string) {
	f.st.Form.Term = code
}

// Select shows the detail of row i. Choosing the row again hides its detail.
func (f *Feature) Select(i int) {
	if f.st.selected == i {
		f.st.selected = -1
		return
	}
	if i >= 0 && i < len(f.st.records) {
		f.st.selected = i
	}
}

// Selected is the course whose detail is shown, and whether one is shown.
func (f *Feature) Selected() (jwc.CourseScheduleRecord, bool) {
	if f.st.selected < 0 || f.st.selected >= len(f.st.records) {
		return jwc.CourseScheduleRecord{}, false
	}
	return f.st.records[f.st.selected], true
}

// QueryOf is the school query of a form: the text filters trimmed, the rest as the form has them.
func QueryOf(form Form) jwc.CourseScheduleQuery {
	return jwc.CourseScheduleQuery{
		TermCode:   form.Term,
		CourseCode: strings.TrimSpace(form.Code),
		CourseName: strings.TrimSpace(form.Name),
		Teacher:    strings.TrimSpace(form.Teacher),
		Weekday:    form.Weekday,
		Section:    form.Section,
	}
}

// DefaultTerm is the school's current term, else the first term. It is false when there are no terms.
func DefaultTerm(terms []jwc.TermItem) (jwc.TermItem, bool) {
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

// RecordKey identifies one offering across pages: the same course, section, time and room is one row.
func RecordKey(r jwc.CourseScheduleRecord) string {
	return strings.Join([]string{
		deref(r.Kch), deref(r.Kxh), intKey(r.Skxq), intKey(r.Skjc), intKey(r.Cxjc),
		deref(r.Zcsm), deref(r.Jxlm), deref(r.Jasm),
	}, "|")
}

// Append adds a page after the rows already read. A row the school repeats across pages is kept once.
// An empty page means the end, so the total closes to the rows read.
func Append(existing, incoming []jwc.CourseScheduleRecord, total int64) ([]jwc.CourseScheduleRecord, int64) {
	if len(incoming) == 0 {
		return existing, int64(len(existing))
	}
	seen := make(map[string]bool, len(existing)+len(incoming))
	merged := make([]jwc.CourseScheduleRecord, 0, len(existing)+len(incoming))
	for _, r := range existing {
		seen[RecordKey(r)] = true
		merged = append(merged, r)
	}
	for _, r := range incoming {
		key := RecordKey(r)
		if seen[key] {
			continue
		}
		seen[key] = true
		merged = append(merged, r)
	}
	return merged, total
}

// HasMore is whether another page can be read: a search is shown, nothing is loading, and the rows
// read are fewer than the school's total.
func HasMore(st State) bool {
	return st.searched && !st.searching && !st.loadingMore && len(st.records) > 0 && int64(len(st.records)) < st.total
}

func deref(p *string) string {
	if p == nil {
		return ""
	}
	return *p
}

func intKey(p *int64) string {
	if p == nil {
		return ""
	}
	return strconv.FormatInt(*p, 10)
}

// Dismiss hides the selected course's detail.
func (f *Feature) Dismiss() {
	f.st.selected = -1
}
