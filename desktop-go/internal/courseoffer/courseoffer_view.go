package courseoffer

import (
	"fmt"
	"strconv"

	"github.com/Sibuxiangx/loveace-desktop/internal/design"
	"github.com/Sibuxiangx/loveace-desktop/internal/palette"
	"github.com/Sibuxiangx/loveace-go/core/services/jwc"
	"github.com/egoist/mygo/ui"
)

// sideWidth is the left column: the form.
const sideWidth = 340

// View is the 开课查询 page, in two columns: the form on the left, the course's detail above the
// results on the right.
func (f *Feature) View(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	ui.Column(c).Fill().Children(func() {
		design.DragStrip(c)
		f.pageHeader(c, t)
		ui.Row(c).Grow(1).Gap(design.CardGap).Padding(0, design.PageSide, design.PageSide, design.PageSide).AlignItems(ui.Stretch).Children(func() {
			f.formCard(c, t, s)
			ui.Column(c).Grow(1).MinWidth(0).Gap(design.CardGap).Children(func() {
				if _, ok := f.Selected(); ok {
					f.detail(c, t, s)
				}
				f.results(c, t, s)
			})
		})
	})
}

// pageHeader is the title, and the refresh button, which turns into a loader while the page reads.
func (f *Feature) pageHeader(c *ui.Context, t *ui.Theme) {
	ui.Row(c).AlignItems(ui.Center).Padding(4, design.PageSide, 16, design.PageSide).Gap(12).Children(func() {
		ui.Column(c).Grow(1).Gap(2).Children(func() {
			ui.Text(c, "开课查询").FontSize(22).Bold().TextColor(t.Text)
			ui.Text(c, "按学期、课程、教师、星期和节次查询学校的开课记录").FontSize(12).TextColor(t.TextMuted)
		})
		if f.Reading() {
			design.ShapeLoader(c, t.Accent, 40)
		} else {
			design.IconButton(c, t, design.IconRefresh, "刷新", f.Refresh)
		}
	})
}

// formCard is the search form on the left: the term, the text filters, the weekday and the section.
func (f *Feature) formCard(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	ui.Column(c).Width(sideWidth).Background(t.Surface).Radius(design.CardRadius).Padding(design.CardPad).Gap(12).Children(func() {
		design.CardHeader(c, design.RowBadge{Shape: design.Cookie8, Icon: design.IconCourse,
			Fill: design.UIColor(s.SecondaryContainer), Tint: design.UIColor(s.OnSecondaryContainer)}, "查询条件", t.Text, func() {})
		design.PillButton(c, "co-search", design.IconCourse, "查询", design.UIColor(s.Primary), design.UIColor(s.OnPrimary), f.Search)
		ui.Scroll(c).Grow(1).Children(func() {
			ui.Column(c).FillWidth().Gap(12).Children(func() {
				f.termOptions(c, t, s)
				label(c, t, "课程名称")
				field(c, t, s, design.IconCourse, "课程名称", "可不填", &f.st.Form.Name)
				label(c, t, "课程号")
				field(c, t, s, design.IconCategory, "课程号", "可不填", &f.st.Form.Code)
				label(c, t, "教师")
				field(c, t, s, design.IconPerson, "教师", "可不填", &f.st.Form.Teacher)
				f.weekdayOptions(c, t, s)
				f.sectionOptions(c, t, s)
			})
		})
	})
}

func label(c *ui.Context, t *ui.Theme, text string) {
	ui.Text(c, text).FontSize(12).TextColor(t.TextMuted)
}

// termOptions are the school's terms, wrapped as pills. Choosing one sets the form's term.
func (f *Feature) termOptions(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	label(c, t, "学期")
	ui.Row(c).FillWidth().Wrap().Gap(6).Children(func() {
		for _, term := range f.st.Terms.Value() {
			if design.Choice(c, t, s, "term-"+term.TermCode, term.TermName, f.st.Form.Term == term.TermCode) {
				f.SetTerm(term.TermCode)
			}
		}
	})
}

func (f *Feature) weekdayOptions(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	label(c, t, "上课星期")
	names := []string{"不限", "周一", "周二", "周三", "周四", "周五", "周六", "周日"}
	ui.Row(c).FillWidth().Wrap().Gap(6).Children(func() {
		for wd := 0; wd <= 7; wd++ {
			if design.Choice(c, t, s, "wd-"+strconv.Itoa(wd), names[wd], f.st.Form.Weekday == int64(wd)) {
				f.st.Form.Weekday = int64(wd)
			}
		}
	})
}

func (f *Feature) sectionOptions(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	label(c, t, "开始节次")
	ui.Row(c).FillWidth().Wrap().Gap(6).Children(func() {
		for sec := 0; sec <= 10; sec++ {
			text := "不限"
			if sec > 0 {
				text = strconv.Itoa(sec)
			}
			if design.Choice(c, t, s, "sec-"+strconv.Itoa(sec), text, f.st.Form.Section == int64(sec)) {
				f.st.Form.Section = int64(sec)
			}
		}
	})
}

// results is the card on the right: the offerings read so far, and the next page when there is one.
func (f *Feature) results(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	ui.Column(c).Grow(1).MinWidth(0).Background(t.Surface).Radius(design.CardRadius).Padding(design.CardPad).Gap(12).Children(func() {
		design.CardHeader(c, design.RowBadge{Shape: design.Flower5, Icon: design.IconCourse,
			Fill: design.UIColor(s.TertiaryContainer), Tint: design.UIColor(s.OnTertiaryContainer)}, "开课", t.Text, func() {
			if f.st.searched && !f.st.searching && f.st.searchErr == "" {
				ui.Text(c, fmt.Sprintf("共 %d 门", f.st.total)).FontSize(12).TextColor(t.TextMuted)
			}
		})
		ui.Scroll(c).Grow(1).Children(func() {
			ui.Column(c).FillWidth().Gap(2).Children(func() {
				switch {
				case !f.st.Terms.Loaded():
					design.Loading(c, t.TextMuted, "学期")
				case f.st.Terms.Err() != "":
					design.Note(c, f.st.Terms.Err(), t.Danger)
				case !f.st.searched:
					design.Empty(c, design.IconCourse, "选择学期并查询", t.TextMuted)
				case f.st.searching:
					design.Loading(c, t.TextMuted, "开课")
				case f.st.searchErr != "":
					design.Note(c, f.st.searchErr, t.Danger)
				case len(f.st.records) == 0:
					design.Empty(c, design.IconCourse, "没有符合条件的开课", t.TextMuted)
				default:
					for i, r := range f.st.records {
						f.recordRow(c, t, s, i, r)
					}
					f.moreRow(c, t, s)
				}
			})
		})
	})
}

// moreRow is the foot of the list: the next page's button, its loader, or why it failed.
func (f *Feature) moreRow(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	switch {
	case f.st.loadingMore:
		design.Loading(c, t.TextMuted, "下一页")
	case f.st.moreErr != "":
		design.Note(c, f.st.moreErr, t.Danger)
		if HasMore(f.st) {
			design.PillButton(c, "co-more", design.IconRefresh, "重试加载", design.UIColor(s.SurfaceContainerHighest), design.UIColor(s.OnSurface), f.LoadMore)
		}
	case HasMore(f.st):
		design.PillButton(c, "co-more", design.IconChevron, "加载更多", design.UIColor(s.SecondaryContainer), design.UIColor(s.OnSecondaryContainer), f.LoadMore)
	}
}

// recordRow is one offering: its name, and a caption of teacher, credits and schedule.
func (f *Feature) recordRow(c *ui.Context, t *ui.Theme, s palette.Scheme, i int, r jwc.CourseScheduleRecord) {
	design.ListRow(c, t, strconv.Itoa(i),
		design.RowBadge{Shape: design.Cookie8, Icon: design.IconCourse,
			Fill: design.UIColor(s.SurfaceContainerHighest), Tint: design.UIColor(s.OnSurface)},
		title(r), caption(r), nil, func() { f.Select(i) })
}

// detail is the selected offering: its teacher, credits, department, schedule and weeks.
func (f *Feature) detail(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	r, _ := f.Selected()
	ui.Column(c).FillWidth().Background(t.Surface).Radius(design.CardRadius).Padding(design.CardPad).Gap(8).Children(func() {
		design.CardHeader(c, design.RowBadge{Shape: design.Cookie8, Icon: design.IconCourse,
			Fill: design.UIColor(s.PrimaryContainer), Tint: design.UIColor(s.OnPrimaryContainer)}, title(r), t.Text, func() {})
		detailLine(c, t, "教师", str(r.Skjs))
		detailLine(c, t, "学分", credits(r))
		detailLine(c, t, "开课院系", design.JoinNonEmpty(str(r.Kkxsjc), str(r.Kkxsh)))
		detailLine(c, t, "课程号", design.JoinNonEmpty(str(r.Kch), str(r.Kxh)))
		detailLine(c, t, "上课安排", r.ScheduleDescription())
		detailLine(c, t, "周次", str(r.Zcsm))
		detailLine(c, t, "考核方式", str(r.Kslxmc))
		design.PillButton(c, "co-close", design.IconClose, "关闭", design.UIColor(s.SurfaceContainerHighest), design.UIColor(s.OnSurface), f.Dismiss)
	})
}

func detailLine(c *ui.Context, t *ui.Theme, name, value string) {
	if value == "" {
		value = "-"
	}
	ui.Row(c).FillWidth().Gap(8).Children(func() {
		ui.Text(c, name).FontSize(12).TextColor(t.TextMuted)
		ui.Spacer(c)
		ui.Text(c, value).FontSize(14).TextColor(t.Text).MaxLines(2)
	})
}

// title is the course's name.
func title(r jwc.CourseScheduleRecord) string {
	if name := str(r.Kcm); name != "" {
		return name
	}
	return "未知课程"
}

// caption is a row's teacher, credits and schedule, the ones the school gave.
func caption(r jwc.CourseScheduleRecord) string {
	return design.JoinNonEmpty(str(r.Skjs), credits(r), r.ScheduleDescription())
}

// credits is the course's credits, or "" when the school gives none.
func credits(r jwc.CourseScheduleRecord) string {
	if r.Xf == nil {
		return ""
	}
	return strconv.FormatInt(*r.Xf, 10) + " 学分"
}

func str(p *string) string {
	if p == nil {
		return ""
	}
	return *p
}

// fieldInputWidth is the text width inside a field: the card's inner width, less the box's padding
// (2×16), the icon (24) and the gap after it (12).
const fieldInputWidth = sideWidth - 2*design.CardPad - 2*16 - 24 - 12

// field is a text field drawn as the login page draws its fields: a rounded box with an icon.
func field(c *ui.Context, t *ui.Theme, s palette.Scheme, icon *ui.SVG, text, placeholder string, value *string) {
	ui.Column(c).FillWidth().Background(design.UIColor(s.SurfaceContainerHighest)).Radius(design.TileRadius).Padding(10, 16).Children(func() {
		ui.Row(c).Height(32).Gap(12).AlignItems(ui.Center).Children(func() {
			ui.Icon(c, icon).TextColor(t.TextMuted)
			ui.TextInputBase(c, value).Label(text).Placeholder(placeholder).Width(fieldInputWidth)
		})
	})
}
