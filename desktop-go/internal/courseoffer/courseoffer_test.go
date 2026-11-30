package courseoffer

import (
	"testing"

	"github.com/Sibuxiangx/loveace-desktop/internal/account"
	"github.com/Sibuxiangx/loveace-desktop/internal/host"
	"github.com/Sibuxiangx/loveace-go/core/services/jwc"
)

// fakeHost is the shell with no account signed in, so the page reads nothing. These tests drive the
// state directly, as a result would land on the main thread.
type fakeHost struct{}

func (fakeHost) Account() *account.Account { return nil }
func (fakeHost) Update(fn func())          { fn() }
func (fakeHost) Open(host.Page)            {}

func ptr(s string) *string { return &s }

func rec(code, section string) jwc.CourseScheduleRecord {
	return jwc.CourseScheduleRecord{Kch: ptr(code), Kxh: ptr(section)}
}

func TestDefaultTermPrefersTheCurrentOne(t *testing.T) {
	terms := []jwc.TermItem{{TermCode: "a"}, {TermCode: "b", IsCurrent: true}, {TermCode: "c"}}
	if got, ok := DefaultTerm(terms); !ok || got.TermCode != "b" {
		t.Fatalf("DefaultTerm = %+v %v, want the current term b", got, ok)
	}
	if got, ok := DefaultTerm([]jwc.TermItem{{TermCode: "a"}}); !ok || got.TermCode != "a" {
		t.Fatalf("DefaultTerm = %+v %v, want the first term when none is current", got, ok)
	}
	if _, ok := DefaultTerm(nil); ok {
		t.Fatalf("DefaultTerm of no terms must report none")
	}
}

func TestAppendKeepsRepeatedRowsOnceAndClosesOnAnEmptyPage(t *testing.T) {
	first, total := Append(nil, []jwc.CourseScheduleRecord{rec("C1", "01"), rec("C2", "01")}, 5)
	if len(first) != 2 || total != 5 {
		t.Fatalf("first page = %d rows, total %d; want 2 rows, total 5", len(first), total)
	}
	second, total := Append(first, []jwc.CourseScheduleRecord{rec("C2", "01"), rec("C3", "01")}, 5)
	if len(second) != 3 || second[2].Kch == nil || *second[2].Kch != "C3" || total != 5 {
		t.Fatalf("second page = %d rows, total %d; want the repeated row kept once", len(second), total)
	}
	closed, total := Append(second, nil, 5)
	if len(closed) != 3 || total != 3 {
		t.Fatalf("empty page = %d rows, total %d; want the total closed to 3", len(closed), total)
	}
}

func TestHasMoreStopsAtTheSchoolTotal(t *testing.T) {
	st := State{searched: true, records: []jwc.CourseScheduleRecord{rec("C1", "01")}, total: 2, nextPage: 2}
	if !HasMore(st) {
		t.Fatalf("one of two rows read must have more")
	}
	st.total = 1
	if HasMore(st) {
		t.Fatalf("all rows read must have no more")
	}
	st.total = 2
	st.loadingMore = true
	if HasMore(st) {
		t.Fatalf("a page that is loading must not start another")
	}
}

func TestQueryOfTrimsTheTextFilters(t *testing.T) {
	q := QueryOf(Form{Term: "2025-1", Name: "  高数 ", Code: " C1", Teacher: "张 ", Weekday: 2, Section: 3})
	if q.CourseName != "高数" || q.CourseCode != "C1" || q.Teacher != "张" || q.Weekday != 2 || q.Section != 3 {
		t.Fatalf("query = %+v, want trimmed text and the chosen weekday and section", q)
	}
}

func TestSearchNeedsATerm(t *testing.T) {
	f := New(fakeHost{})
	f.Search()
	if f.st.searched || f.st.searching {
		t.Fatalf("a search with no term must not start: searched=%v searching=%v", f.st.searched, f.st.searching)
	}
}

func TestSelectTogglesARowInRange(t *testing.T) {
	f := New(fakeHost{})
	f.st.records = []jwc.CourseScheduleRecord{rec("C1", "01"), rec("C2", "01")}
	f.Select(1)
	if got, ok := f.Selected(); !ok || *got.Kch != "C2" {
		t.Fatalf("Selected = %+v %v, want C2", got, ok)
	}
	f.Select(1)
	if _, ok := f.Selected(); ok {
		t.Fatalf("selecting the same row again should hide its detail")
	}
	f.Select(9)
	if _, ok := f.Selected(); ok {
		t.Fatalf("a row out of range must not be selected")
	}
}
