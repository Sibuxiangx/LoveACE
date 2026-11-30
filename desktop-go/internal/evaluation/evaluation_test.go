package evaluation

import (
	"errors"
	"fmt"
	"strings"
	"testing"
	"time"

	"github.com/Sibuxiangx/loveace-desktop/internal/account"
	"github.com/Sibuxiangx/loveace-desktop/internal/host"
	"github.com/Sibuxiangx/loveace-desktop/internal/read"
	"github.com/Sibuxiangx/loveace-go/core/services/jwc"
	"github.com/Sibuxiangx/loveace-go/core/teachereval"
)

// fakeHost is the shell with no account signed in, so the page reads and writes nothing. These
// tests drive the state directly, as a result would land on the main thread.
type fakeHost struct{}

func (fakeHost) Account() *account.Account { return nil }
func (fakeHost) Update(fn func())          { fn() }
func (fakeHost) Open(host.Page)            {}

func loaded(courses ...jwc.TeacherEvaluationCourse) read.State[jwc.TeacherEvaluationCourseList] {
	return read.Done(jwc.TeacherEvaluationCourseList{Courses: courses}, "")
}

func TestCanStartNeedsAnOpenIndexWithPendingCourses(t *testing.T) {
	pending := jwc.TeacherEvaluationCourse{Name: "甲"}
	done := jwc.TeacherEvaluationCourse{Name: "乙", IsEvaluated: true}
	closed := read.Done(jwc.TeacherEvaluationCourseList{IsClosed: true, Courses: []jwc.TeacherEvaluationCourse{pending}}, "")
	cases := []struct {
		name             string
		idx              read.State[jwc.TeacherEvaluationCourseList]
		running, reading bool
		want             bool
	}{
		{"not read yet", read.State[jwc.TeacherEvaluationCourseList]{}, false, false, false},
		{"read failed", read.Done(jwc.TeacherEvaluationCourseList{}, "连不上"), false, false, false},
		{"closed", closed, false, false, false},
		{"nothing pending", loaded(done), false, false, false},
		{"one pending", loaded(pending, done), false, false, true},
		{"batch running", loaded(pending), true, false, false},
		{"index reading", loaded(pending), false, true, false},
	}
	for _, c := range cases {
		if got := CanStart(c.idx, c.running, c.reading); got != c.want {
			t.Errorf("%s: CanStart = %v, want %v", c.name, got, c.want)
		}
	}
}

func TestAskNeverStartsABatchAndDismissHidesIt(t *testing.T) {
	f := New(fakeHost{})
	f.Ask()
	if f.st.confirm {
		t.Fatalf("asking before the index is read must not show the confirm button")
	}
	f.st.Index = loaded(jwc.TeacherEvaluationCourse{Name: "甲"})
	f.Ask()
	if !f.st.confirm {
		t.Fatalf("asking with a pending course must show the confirm button")
	}
	f.Start()
	if f.st.running {
		t.Fatalf("with no account signed in, the batch must not start")
	}
	f.Dismiss()
	if f.st.confirm {
		t.Fatalf("dismiss must hide the confirm button")
	}
}

func TestEstimateFollowsTheLaunchStagger(t *testing.T) {
	if got := Estimate(1); got != 140*time.Second {
		t.Errorf("Estimate(1) = %v, want the submit wait alone", got)
	}
	if got := Estimate(3); got != 152*time.Second {
		t.Errorf("Estimate(3) = %v, want the submit wait plus two launch intervals", got)
	}
	if got := Estimate(0); got != 0 {
		t.Errorf("Estimate(0) = %v, want 0", got)
	}
}

func TestOutcomeNamesHowTheBatchEnded(t *testing.T) {
	sum := teachereval.Summary{Succeeded: 2, Failed: 1}
	if got := Outcome(sum, nil); got != "评教结束：成功 2 门，失败 1 门" {
		t.Errorf("finished = %q", got)
	}
	if got := Outcome(sum, teachereval.ErrCancelled); !strings.HasPrefix(got, "已停止") {
		t.Errorf("cancelled = %q, want the stop line", got)
	}
	if got := Outcome(sum, &teachereval.TaskError{Kind: "closed", Msg: "评价已关闭"}); got != "评教任务结束：评价已关闭" {
		t.Errorf("task error = %q", got)
	}
	if got := Outcome(sum, errors.New("boom")); got != "评教任务异常中断" {
		t.Errorf("unknown error = %q", got)
	}
}

func TestApplyRowPutsAChangeInItsPositionOnly(t *testing.T) {
	rows := []teachereval.Row{
		{Position: 0, Status: teachereval.StatusPending},
		{Position: 1, Status: teachereval.StatusPending},
	}
	applyRow(rows, teachereval.Row{Position: 1, Status: teachereval.StatusSuccess})
	if rows[1].Status != teachereval.StatusSuccess || rows[0].Status != teachereval.StatusPending {
		t.Fatalf("rows = %+v, want only position 1 changed", rows)
	}
	applyRow(rows, teachereval.Row{Position: 5, Status: teachereval.StatusFailed})
	applyRow(rows, teachereval.Row{Position: -1, Status: teachereval.StatusFailed})
	if len(rows) != 2 || rows[0].Status != teachereval.StatusPending || rows[1].Status != teachereval.StatusSuccess {
		t.Fatalf("rows = %+v, a position outside the batch must be ignored", rows)
	}
}

func TestAppendLogKeepsTheNewestLines(t *testing.T) {
	var logs []string
	at := time.Date(2026, 11, 23, 9, 0, 0, 0, time.UTC)
	total := logLimit + 5
	for i := 0; i < total; i++ {
		logs = appendLog(logs, at, fmt.Sprintf("line %d", i))
	}
	if len(logs) != logLimit {
		t.Fatalf("kept %d lines, want %d", len(logs), logLimit)
	}
	if !strings.HasSuffix(logs[0], "line 5") || !strings.HasSuffix(logs[len(logs)-1], fmt.Sprintf("line %d", total-1)) {
		t.Fatalf("kept %q .. %q, want the newest lines", logs[0], logs[len(logs)-1])
	}
}
