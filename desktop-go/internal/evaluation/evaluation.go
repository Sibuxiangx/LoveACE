// Package evaluation is the 自动教师评价 page. It submits the student's pending teacher evaluations
// through loveace-go's teacher-evaluation engine. A batch is a write to the school: it starts only from
// the page's confirmed button, and a submitted evaluation is never withdrawn.
package evaluation

import (
	"context"
	"errors"
	"fmt"
	"time"

	"github.com/Sibuxiangx/loveace-desktop/internal/host"
	"github.com/Sibuxiangx/loveace-desktop/internal/read"
	"github.com/Sibuxiangx/loveace-go/core/services/jwc"
	"github.com/Sibuxiangx/loveace-go/core/teachereval"
)

// logLimit is how many progress lines the page keeps, the newest last.
const logLimit = 80

// State is the page's data: the school's evaluation index, and the batch run from it.
type State struct {
	Index        read.State[jwc.TeacherEvaluationCourseList]
	indexReading bool

	mode     jwc.TeacherEvalScoreMode
	confirm  bool // the start button was pressed; the confirm button runs the batch
	running  bool
	stopping bool
	eng      *teachereval.Engine
	cancel   context.CancelFunc

	rows   []teachereval.Row // the batch's courses, by position; nil before a batch
	logs   []string
	result string // how the last batch ended; "" while one runs and before any
}

// Feature is the 自动教师评价 page and the host it reads through.
type Feature struct {
	h  host.Host
	st State
	// seq numbers the batches over the page's life, so a batch's progress that lands after
	// another began, or after sign-out, is dropped.
	seq int
}

// New is the page for the host h.
func New(h host.Host) *Feature {
	return &Feature{h: h, st: State{mode: jwc.TeacherEvalScoreRandom}}
}

// Reset clears the page on sign-out, and stops a batch in progress: no further evaluation is
// submitted for the account that signed out.
func (f *Feature) Reset() {
	if f.st.cancel != nil {
		f.st.cancel()
	}
	if f.st.eng != nil {
		f.st.eng.Abort(teachereval.ErrCancelled)
	}
	f.st = State{mode: jwc.TeacherEvalScoreRandom}
}

// Open reads the evaluation index the first time the page is shown. Later shows keep what was
// read; the refresh button and the focus refresh read again.
func (f *Feature) Open() {
	if !f.st.Index.Loaded() {
		f.Load()
	}
}

// Load reads the evaluation index in the background. It does nothing while a batch runs: the batch
// owns the page's data until it ends, and then reads the index again itself.
func (f *Feature) Load() {
	acc := f.h.Account()
	if acc == nil || f.st.indexReading || f.st.running {
		return
	}
	f.st.indexReading = true
	host.Start(f.h, acc, func(ctx context.Context, apply func(func())) {
		got, err := read.Retry(ctx, acc.Jwc.TeacherEvalCourses)
		var v jwc.TeacherEvaluationCourseList
		if err == nil && got != nil {
			v = *got
		}
		apply(func() {
			f.st.indexReading = false
			f.st.Index = read.Done(v, read.ErrText(err))
		})
	})
}

// Reading is whether the page is reading the index, for the refresh button.
func (f *Feature) Reading() bool {
	return f.st.indexReading
}

// SetMode chooses the answer policy of the next batch. It cannot change while a batch runs.
func (f *Feature) SetMode(m jwc.TeacherEvalScoreMode) {
	if f.st.running {
		return
	}
	f.st.mode = m
}

// Ask shows the confirm button. A batch never starts from the first press.
func (f *Feature) Ask() {
	if CanStart(f.st.Index, f.st.running, f.st.indexReading) {
		f.st.confirm = true
	}
}

// Dismiss hides the confirm button again.
func (f *Feature) Dismiss() {
	f.st.confirm = false
}

// Start runs the batch the confirm button asked for. It is the only way to submit.
func (f *Feature) Start() {
	acc := f.h.Account()
	if acc == nil || !f.st.confirm || !CanStart(f.st.Index, f.st.running, f.st.indexReading) {
		return
	}
	f.st.confirm = false
	f.st.running = true
	f.st.stopping = false
	f.st.result = ""
	f.st.logs = nil
	f.st.rows = nil
	f.seq++
	id := f.seq
	ctx, cancel := context.WithCancel(context.Background())
	f.st.cancel = cancel
	obs := &progress{f: f, id: id}
	eng := teachereval.New(teachereval.NewJWCRemote(acc.Jwc), f.st.mode, teachereval.RealClock{}, obs)
	f.st.eng = eng
	host.StartWrite(f.h, acc, ctx, func(ctx context.Context, apply func(func())) {
		// Set before the engine runs, so every progress change it reports has a way to the page.
		obs.apply = apply
		sum, err := eng.Run(ctx)
		apply(func() { f.finish(id, sum, err) })
	})
}

// Stop asks the batch to end. A course that has not submitted yet will not submit; one that has is
// still confirmed. Submitted evaluations stay submitted.
func (f *Feature) Stop() {
	if !f.st.running || f.st.eng == nil {
		return
	}
	f.st.stopping = true
	f.st.eng.Abort(teachereval.ErrCancelled)
}

// finish ends the batch on the main thread, then reads the index again: the school's list changed.
func (f *Feature) finish(id int, sum teachereval.Summary, err error) {
	if id != f.seq {
		return
	}
	f.st.running = false
	f.st.stopping = false
	f.st.eng = nil
	f.st.cancel = nil
	f.st.result = Outcome(sum, err)
	f.Load()
}

// progress carries a batch's progress to the page. The engine calls it from its own goroutines, and
// each change goes to the main thread; a change of a batch that is no longer the page's is dropped.
type progress struct {
	f     *Feature
	id    int
	apply func(func())
}

func (p *progress) Init(rows []teachereval.Row) {
	p.apply(func() {
		if p.id == p.f.seq {
			p.f.st.rows = rows
		}
	})
}

func (p *progress) Update(row teachereval.Row) {
	p.apply(func() {
		if p.id == p.f.seq {
			applyRow(p.f.st.rows, row)
		}
	})
}

func (p *progress) Log(at time.Time, message string) {
	p.apply(func() {
		if p.id == p.f.seq {
			p.f.st.logs = appendLog(p.f.st.logs, at, message)
		}
	})
}

// Pending is how many of the courses are not evaluated yet.
func Pending(courses []jwc.TeacherEvaluationCourse) int {
	n := 0
	for _, c := range courses {
		if !c.IsEvaluated {
			n++
		}
	}
	return n
}

// CanStart is whether a batch may start: the index is read and open, a course is pending, and no
// batch or index read is in progress.
func CanStart(idx read.State[jwc.TeacherEvaluationCourseList], running, reading bool) bool {
	if running || reading || !idx.Loaded() || idx.Err() != "" {
		return false
	}
	v := idx.Value()
	return !v.IsClosed && Pending(v.Courses) > 0
}

// Estimate is how long a batch of n courses takes at the clients' pacing: the first course waits
// SubmitWait, and each later one starts LaunchInterval after the one before it.
func Estimate(n int) time.Duration {
	if n <= 0 {
		return 0
	}
	return teachereval.SubmitWait + time.Duration(n-1)*teachereval.LaunchInterval
}

// Outcome is the page's line for how a batch ended.
func Outcome(sum teachereval.Summary, err error) string {
	switch {
	case err == nil:
		return fmt.Sprintf("评教结束：成功 %d 门，失败 %d 门", sum.Succeeded, sum.Failed)
	case errors.Is(err, teachereval.ErrCancelled):
		return "已停止；已提交的评价无法撤回"
	case errors.Is(err, teachereval.ErrInterrupted):
		return "评教中断，未提交的课程没有提交"
	}
	var te *teachereval.TaskError
	if errors.As(err, &te) {
		return "评教任务结束：" + te.Msg
	}
	return "评教任务异常中断"
}

// applyRow puts a changed course into its place in the batch, by position. A position outside the
// batch is ignored.
func applyRow(rows []teachereval.Row, row teachereval.Row) {
	if row.Position < 0 || row.Position >= len(rows) {
		return
	}
	rows[row.Position] = row
}

// appendLog adds one timed line, and keeps only the newest logLimit lines.
func appendLog(logs []string, at time.Time, message string) []string {
	logs = append(logs, at.Format("15:04:05")+" "+message)
	if len(logs) > logLimit {
		logs = logs[len(logs)-logLimit:]
	}
	return logs
}
