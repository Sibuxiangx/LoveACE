package scores

import (
	"fmt"
	"strconv"
	"strings"

	"github.com/Sibuxiangx/loveace-desktop/internal/design"
	"github.com/Sibuxiangx/loveace-desktop/internal/palette"
	"github.com/Sibuxiangx/loveace-go/core/services/jwc"
	"github.com/egoist/mygo/ui"
)

// sideWidth is the left column: the term choice, and the detail of the picked score.
const sideWidth = 340

// View is the 学期成绩 page, in two columns: the terms and the picked score's detail on the left,
// the term's scores on the right.
func (f *Feature) View(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	ui.Column(c).Fill().Children(func() {
		design.DragStrip(c)
		f.pageHeader(c, t)
		ui.Row(c).Grow(1).Gap(design.CardGap).Padding(0, design.PageSide, design.PageSide, design.PageSide).AlignItems(ui.Stretch).Children(func() {
			ui.Column(c).Width(sideWidth).Gap(design.CardGap).Children(func() {
				f.terms(c, t, s)
				f.detail(c, t, s)
			})
			f.list(c, t, s)
		})
	})
}

// pageHeader is the title, and the refresh button, which turns into a loader while the page reads.
func (f *Feature) pageHeader(c *ui.Context, t *ui.Theme) {
	ui.Row(c).AlignItems(ui.Center).Padding(4, design.PageSide, 16, design.PageSide).Gap(12).Children(func() {
		ui.Column(c).Grow(1).Gap(2).Children(func() {
			ui.Text(c, "学期成绩").FontSize(22).Bold().TextColor(t.Text)
			ui.Text(c, "各学期课程成绩；当前学期已出分的课程可点选查看明细").FontSize(12).TextColor(t.TextMuted)
		})
		if f.Reading() {
			design.ShapeLoader(c, t.Accent, 40)
		} else {
			design.IconButton(c, t, design.IconRefresh, "刷新", f.Load)
		}
	})
}

// terms is the card of term choices, as wrapped pills. Choosing one shows its scores.
func (f *Feature) terms(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	ui.Column(c).MinWidth(0).Background(t.Surface).Radius(design.CardRadius).Padding(design.CardPad).Gap(12).Children(func() {
		design.CardHeader(c, design.RowBadge{Shape: design.Cookie8, Icon: design.IconGrade,
			Fill: design.UIColor(s.SecondaryContainer), Tint: design.UIColor(s.OnSecondaryContainer)}, "学期", t.Text, func() {})
		switch {
		case !f.st.Terms.Loaded():
			design.Loading(c, t.TextMuted, "学期")
		case f.st.Terms.Err() != "":
			design.Note(c, f.st.Terms.Err(), t.Danger)
		case len(f.st.Terms.Value()) == 0:
			design.Empty(c, design.IconGrade, "学校没有返回学期列表", t.TextMuted)
		default:
			ui.Row(c).FillWidth().Wrap().Gap(8).Children(func() {
				for _, term := range f.st.Terms.Value() {
					if design.Choice(c, t, s, term.TermCode, term.TermName, term.TermCode == f.st.selected) {
						f.SelectTerm(term.TermCode)
					}
				}
			})
		}
	})
}

// detail is the picked score: the course, and the detail items the school gives for it.
func (f *Feature) detail(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	ui.Column(c).Grow(1).MinWidth(0).Background(t.Surface).Radius(design.CardRadius).Padding(design.CardPad).Gap(12).Children(func() {
		design.CardHeader(c, design.RowBadge{Shape: design.Flower5, Icon: design.IconGrade,
			Fill: design.UIColor(s.TertiaryContainer), Tint: design.UIColor(s.OnTertiaryContainer)}, "成绩明细", t.Text, func() {})
		ui.Scroll(c).Grow(1).Children(func() {
			ui.Column(c).FillWidth().Gap(12).Children(func() {
				rec, ok := f.Picked()
				if !ok {
					design.Empty(c, design.IconGrade, "当前学期已出分的课程可点选查看明细", t.TextMuted)
					return
				}
				ui.Text(c, rec.CourseNameCN).FontSize(16).Bold().TextColor(t.Text).MaxLines(2)
				d := f.st.Detail
				switch {
				case !d.Loaded():
					design.Loading(c, t.TextMuted, "成绩明细")
				case d.Err() != "":
					design.Note(c, d.Err(), t.Danger)
				case len(d.Value().Items) == 0:
					design.Empty(c, design.IconGrade, "暂无成绩明细", t.TextMuted)
				default:
					for _, item := range d.Value().Items {
						detailItem(c, t, item)
					}
				}
			})
		})
	})
}

// detailItem is one detail block of a score: its type, then the usual, midterm, final, category
// and remark values, with a dash where the school gave nothing.
func detailItem(c *ui.Context, t *ui.Theme, item jwc.ScoreDetailItem) {
	ui.Column(c).FillWidth().Gap(6).Children(func() {
		ui.Text(c, item.ScoreType).FontSize(14).Bold().TextColor(t.Text)
		detailLine(c, t, "平时", item.UsualScore)
		detailLine(c, t, "期中", item.MidtermScore)
		detailLine(c, t, "期末", item.FinalScore)
		detailLine(c, t, "分类总成绩", item.CategoryScore)
		if strings.TrimSpace(item.Remark) != "" {
			detailLine(c, t, "备注", item.Remark)
		}
	})
}

// detailLine is one label and its value on one row.
func detailLine(c *ui.Context, t *ui.Theme, label, value string) {
	ui.Row(c).FillWidth().Gap(8).Children(func() {
		ui.Text(c, label).FontSize(12).TextColor(t.TextMuted)
		ui.Spacer(c)
		ui.Text(c, valueOrDash(value)).FontSize(14).TextColor(t.Text)
	})
}

// list is the scores of the selected term, in the school's order. A current-term score that is
// published can be picked for its detail.
func (f *Feature) list(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	recs := f.st.Scores.Value().Records
	current := f.isCurrentSelected()
	ui.Column(c).Grow(1).MinWidth(0).Background(t.Surface).Radius(design.CardRadius).Padding(design.CardPad).Gap(12).Children(func() {
		design.CardHeader(c, design.RowBadge{Shape: design.Flower5, Icon: design.IconGrade,
			Fill: design.UIColor(s.SecondaryContainer), Tint: design.UIColor(s.OnSecondaryContainer)}, "成绩", t.Text, func() {
			if f.st.Scores.Loaded() && f.st.Scores.Err() == "" {
				ui.Text(c, fmt.Sprintf("共 %d 门", len(recs))).FontSize(12).TextColor(t.TextMuted)
			}
		})
		ui.Scroll(c).Grow(1).Children(func() {
			ui.Column(c).FillWidth().Gap(2).Children(func() {
				switch {
				case !f.st.Terms.Loaded():
					design.Loading(c, t.TextMuted, "成绩")
				case f.st.Terms.Err() != "":
					design.Note(c, f.st.Terms.Err(), t.Danger)
				case f.st.selected == "":
					design.Empty(c, design.IconGrade, "没有可查看的学期", t.TextMuted)
				case !f.st.Scores.Loaded():
					design.Loading(c, t.TextMuted, "成绩")
				case f.st.Scores.Err() != "":
					design.Note(c, f.st.Scores.Err(), t.Danger)
				case len(recs) == 0:
					design.Empty(c, design.IconGrade, "该学期暂无成绩", t.TextMuted)
				default:
					for i, r := range recs {
						f.scoreRow(c, t, s, i, r, current)
					}
				}
			})
		})
	})
}

// scoreRow is one course: its name, a caption of credits, course type and exam type, and the
// score as a chip. A row is clickable when its score has a detail.
func (f *Feature) scoreRow(c *ui.Context, t *ui.Theme, s palette.Scheme, i int, r jwc.ScoreRecord, current bool) {
	var onClick func()
	if CanPick(current, r) {
		onClick = func() { f.Pick(i) }
	}
	design.ListRow(c, t, strconv.Itoa(i),
		design.RowBadge{Shape: design.Cookie8, Icon: design.IconGrade, Fill: design.UIColor(s.SurfaceContainerHighest), Tint: design.UIColor(s.OnSurface)},
		r.CourseNameCN, scoreCaption(r), func() { scoreChip(c, s, r) }, onClick)
}

// scoreChip is the score as a chip: red when failing, the tonal container when published, and
// the neutral surface when the school has not published it.
func scoreChip(c *ui.Context, s palette.Scheme, r jwc.ScoreRecord) {
	text := strings.TrimSpace(r.Score)
	fill, fg := s.SurfaceContainerHighest, s.OnSurface
	switch {
	case !Published(r):
		text = "暂无成绩"
	case Failing(r.Score):
		fill, fg = s.ErrorContainer, s.OnErrorContainer
	default:
		fill, fg = s.PrimaryContainer, s.OnPrimaryContainer
	}
	design.Chip(c, text, nil, design.UIColor(fill), design.UIColor(fg))
}

// scoreCaption is the line under a course's name: its credits, course type and exam type, the
// ones the school gave.
func scoreCaption(r jwc.ScoreRecord) string {
	var parts []string
	if r.Credits != "" {
		parts = append(parts, r.Credits+" 学分")
	}
	if r.CourseType != nil {
		parts = append(parts, *r.CourseType)
	}
	if r.ExamType != nil {
		parts = append(parts, *r.ExamType)
	}
	return design.JoinNonEmpty(parts...)
}

// valueOrDash is a detail value, or a dash when the school gave none.
func valueOrDash(v string) string {
	if strings.TrimSpace(v) == "" {
		return "-"
	}
	return v
}
