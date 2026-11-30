package evaluation

import (
	"fmt"
	"strconv"
	"strings"
	"time"

	"github.com/Sibuxiangx/loveace-desktop/internal/design"
	"github.com/Sibuxiangx/loveace-desktop/internal/palette"
	"github.com/Sibuxiangx/loveace-go/core/services/jwc"
	"github.com/Sibuxiangx/loveace-go/core/teachereval"
	"github.com/egoist/mygo/ui"
)

// sideWidth is the left column: the status, the batch controls, and the run's log.
const sideWidth = 340

// modes are the answer policies a batch can use, with Android's labels.
var modes = []struct {
	mode  jwc.TeacherEvalScoreMode
	label string
}{
	{jwc.TeacherEvalScoreRandom, "随机评分"},
	{jwc.TeacherEvalScoreMax, "非常满意"},
}

// View is the 自动教师评价 page, in two columns: the status, the batch controls and the log on the
// left, the courses on the right.
func (f *Feature) View(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	ui.Column(c).Fill().Children(func() {
		design.DragStrip(c)
		f.pageHeader(c, t)
		ui.Row(c).Grow(1).Gap(design.CardGap).Padding(0, design.PageSide, design.PageSide, design.PageSide).AlignItems(ui.Stretch).Children(func() {
			ui.Column(c).Width(sideWidth).Gap(design.CardGap).Children(func() {
				f.control(c, t, s)
				f.logCard(c, t, s)
			})
			f.courses(c, t, s)
		})
	})
}

// pageHeader is the title, and the refresh button, which turns into a loader while the index is read.
func (f *Feature) pageHeader(c *ui.Context, t *ui.Theme) {
	ui.Row(c).AlignItems(ui.Center).Padding(4, design.PageSide, 16, design.PageSide).Gap(12).Children(func() {
		ui.Column(c).Grow(1).Gap(2).Children(func() {
			ui.Text(c, "自动教师评价").FontSize(22).Bold().TextColor(t.Text)
			ui.Text(c, "替你向学校提交教学评价；每门课提交前有等待，提交后无法撤回").FontSize(12).TextColor(t.TextMuted)
		})
		if f.Reading() {
			design.ShapeLoader(c, t.Accent, 40)
		} else {
			design.IconButton(c, t, design.IconRefresh, "刷新", f.Load)
		}
	})
}

// control is the status card: the counts of the index, the score mode, and the batch's buttons.
func (f *Feature) control(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	idx := f.st.Index
	ui.Column(c).Background(t.Surface).Radius(design.CardRadius).Padding(design.CardPad).Gap(12).Children(func() {
		design.CardHeader(c, design.RowBadge{Shape: design.Cookie8, Icon: design.IconTaskAlt,
			Fill: design.UIColor(s.SecondaryContainer), Tint: design.UIColor(s.OnSecondaryContainer)}, "评教状态", t.Text, func() {})
		switch {
		case !idx.Loaded():
			design.Loading(c, t.TextMuted, "评教课程")
		case idx.Err() != "":
			design.Note(c, idx.Err(), t.Danger)
		case idx.Value().IsClosed:
			msg := idx.Value().ClosedMessage
			if strings.TrimSpace(msg) == "" {
				msg = "评价暂未开启"
			}
			design.Empty(c, design.IconInfo, msg, t.TextMuted)
		default:
			v := idx.Value()
			pending := Pending(v.Courses)
			ui.Row(c).FillWidth().Wrap().Gap(8).Children(func() {
				design.Chip(c, fmt.Sprintf("待评 %d 门", pending), nil,
					design.UIColor(s.PrimaryContainer), design.UIColor(s.OnPrimaryContainer))
				design.Chip(c, fmt.Sprintf("已评 %d 门", len(v.Courses)-pending), nil,
					design.UIColor(s.SurfaceContainerHighest), design.UIColor(s.OnSurface))
			})
		}
		ui.Text(c, "评分方式").FontSize(12).TextColor(t.TextMuted)
		ui.Row(c).FillWidth().Wrap().Gap(8).Children(func() {
			for _, m := range modes {
				if design.Choice(c, t, s, string(m.mode), m.label, f.st.mode == m.mode) {
					f.SetMode(m.mode)
				}
			}
		})
		f.actions(c, t, s)
	})
}

// actions is the batch's button: start, then confirm or cancel, then stop while it runs. The
// result of the last batch is shown under them.
func (f *Feature) actions(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	primary, onPrimary := design.UIColor(s.Primary), design.UIColor(s.OnPrimary)
	switch {
	case f.st.running:
		label := "停止"
		if f.st.stopping {
			label = "停止中"
		}
		design.PillButton(c, "eval-stop", design.IconClose, label,
			design.UIColor(s.ErrorContainer), design.UIColor(s.OnErrorContainer), f.Stop)
	case f.st.confirm:
		n := Pending(f.st.Index.Value().Courses)
		ui.Text(c, fmt.Sprintf("将提交 %d 门，约需 %s。提交后无法撤回。", n, durationText(Estimate(n)))).
			FontSize(12).TextColor(t.Text).MaxLines(3)
		ui.Row(c).Gap(8).Children(func() {
			design.PillButton(c, "eval-confirm", design.IconCheck, "确认开始", primary, onPrimary, f.Start)
			design.PillButton(c, "eval-cancel", design.IconCancel, "取消",
				design.UIColor(s.SurfaceContainerHighest), design.UIColor(s.OnSurface), f.Dismiss)
		})
	default:
		if CanStart(f.st.Index, f.st.running, f.st.indexReading) {
			design.PillButton(c, "eval-ask", design.IconAddTask, "开始批量评教", primary, onPrimary, f.Ask)
		}
	}
	if f.st.result != "" {
		ui.Text(c, f.st.result).FontSize(12).TextColor(t.Text).MaxLines(3)
	}
}

// logCard shows the progress lines of the batch, newest last.
func (f *Feature) logCard(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	ui.Column(c).Grow(1).MinWidth(0).Background(t.Surface).Radius(design.CardRadius).Padding(design.CardPad).Gap(8).Children(func() {
		design.CardHeader(c, design.RowBadge{Shape: design.Flower5, Icon: design.IconInfo,
			Fill: design.UIColor(s.TertiaryContainer), Tint: design.UIColor(s.OnTertiaryContainer)}, "运行日志", t.Text, func() {})
		ui.Scroll(c).Grow(1).Children(func() {
			ui.Column(c).FillWidth().Gap(4).Children(func() {
				if len(f.st.logs) == 0 {
					design.Empty(c, design.IconInfo, "开始后这里显示进度", t.TextMuted)
					return
				}
				for _, line := range f.st.logs {
					ui.Text(c, line).FontSize(12).TextColor(t.TextMuted)
				}
			})
		})
	})
}

// courses is the list on the right: the batch's courses with their progress while a batch exists,
// otherwise the school's courses with their evaluated state.
func (f *Feature) courses(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	idx := f.st.Index
	ui.Column(c).Grow(1).MinWidth(0).Background(t.Surface).Radius(design.CardRadius).Padding(design.CardPad).Gap(12).Children(func() {
		design.CardHeader(c, design.RowBadge{Shape: design.Flower5, Icon: design.IconTaskAlt,
			Fill: design.UIColor(s.SecondaryContainer), Tint: design.UIColor(s.OnSecondaryContainer)}, "课程", t.Text, func() {
			if idx.Loaded() && idx.Err() == "" && !idx.Value().IsClosed {
				ui.Text(c, fmt.Sprintf("共 %d 门", len(idx.Value().Courses))).FontSize(12).TextColor(t.TextMuted)
			}
		})
		ui.Scroll(c).Grow(1).Children(func() {
			ui.Column(c).FillWidth().Gap(2).Children(func() {
				switch {
				case f.st.rows != nil:
					for _, row := range f.st.rows {
						batchRow(c, t, s, row)
					}
				case !idx.Loaded():
					design.Loading(c, t.TextMuted, "评教课程")
				case idx.Err() != "":
					design.Note(c, idx.Err(), t.Danger)
				case idx.Value().IsClosed:
					design.Empty(c, design.IconInfo, "评价暂未开启", t.TextMuted)
				case len(idx.Value().Courses) == 0:
					design.Empty(c, design.IconTaskAlt, "学校没有评教课程", t.TextMuted)
				default:
					for i, course := range idx.Value().Courses {
						courseRow(c, t, s, i, course)
					}
				}
			})
		})
	})
}

// batchRow is one course of the batch, with its progress.
func batchRow(c *ui.Context, t *ui.Theme, s palette.Scheme, row teachereval.Row) {
	fill, fg := statusColors(row.Status, s)
	design.ListRow(c, t, strconv.Itoa(row.Position),
		design.RowBadge{Shape: design.Cookie8, Icon: design.IconTaskAlt,
			Fill: design.UIColor(s.SurfaceContainerHighest), Tint: design.UIColor(s.OnSurface)},
		courseTitle(row.Name, row.Teacher), row.Message,
		func() { design.Chip(c, statusLabel(row.Status), nil, fill, fg) }, nil)
}

// courseRow is one course of the school's index, before a batch.
func courseRow(c *ui.Context, t *ui.Theme, s palette.Scheme, i int, course jwc.TeacherEvaluationCourse) {
	label, fill, fg := "待评", design.UIColor(s.PrimaryContainer), design.UIColor(s.OnPrimaryContainer)
	if course.IsEvaluated {
		label, fill, fg = "已评", design.UIColor(s.SurfaceContainerHighest), design.UIColor(s.OnSurface)
	}
	design.ListRow(c, t, strconv.Itoa(i),
		design.RowBadge{Shape: design.Cookie8, Icon: design.IconTaskAlt,
			Fill: design.UIColor(s.SurfaceContainerHighest), Tint: design.UIColor(s.OnSurface)},
		courseTitle(course.Name, course.Teacher), "",
		func() { design.Chip(c, label, nil, fill, fg) }, nil)
}

// statusLabel is the words for a course's status in a batch.
func statusLabel(status string) string {
	switch status {
	case teachereval.StatusPending:
		return "排队"
	case teachereval.StatusPreparing:
		return "准备中"
	case teachereval.StatusWaiting:
		return "等待提交"
	case teachereval.StatusSubmitting:
		return "提交中"
	case teachereval.StatusVerifying:
		return "核实中"
	case teachereval.StatusSuccess:
		return "已完成"
	case teachereval.StatusFailed:
		return "失败"
	case teachereval.StatusCancelled:
		return "已取消"
	}
	return status
}

// statusColors is a course status's chip colours: success in the primary container, failure in the
// error container, anything else neutral.
func statusColors(status string, s palette.Scheme) (fill, fg ui.Color) {
	switch status {
	case teachereval.StatusSuccess:
		return design.UIColor(s.PrimaryContainer), design.UIColor(s.OnPrimaryContainer)
	case teachereval.StatusFailed:
		return design.UIColor(s.ErrorContainer), design.UIColor(s.OnErrorContainer)
	}
	return design.UIColor(s.SurfaceContainerHighest), design.UIColor(s.OnSurface)
}

// courseTitle is a course's name and teacher, as the school gives them.
func courseTitle(name, teacher string) string {
	title := design.JoinNonEmpty(name, teacher)
	if title == "" {
		return "未知课程"
	}
	return title
}

// durationText is a duration in whole minutes, rounded up.
func durationText(d time.Duration) string {
	minutes := (int(d.Seconds()) + 59) / 60
	return fmt.Sprintf("%d 分钟", minutes)
}
