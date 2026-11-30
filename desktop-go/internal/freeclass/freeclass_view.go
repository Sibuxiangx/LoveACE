package freeclass

import (
	"fmt"
	"sort"
	"strconv"
	"strings"

	"github.com/Sibuxiangx/loveace-desktop/internal/design"
	"github.com/Sibuxiangx/loveace-desktop/internal/palette"
	"github.com/egoist/mygo/ui"
)

// sideWidth is the left column: the query.
const sideWidth = 340

// View is the 空闲教室 page, in two columns: the query on the left, the room's detail above the
// results on the right.
func (f *Feature) View(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	ui.Column(c).Fill().Children(func() {
		design.DragStrip(c)
		f.pageHeader(c, t)
		ui.Row(c).Grow(1).Gap(design.CardGap).Padding(0, design.PageSide, design.PageSide, design.PageSide).AlignItems(ui.Stretch).Children(func() {
			f.queryCard(c, t, s)
			ui.Column(c).Grow(1).MinWidth(0).Gap(design.CardGap).Children(func() {
				if f.st.selected != nil {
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
			ui.Text(c, "空闲教室").FontSize(22).Bold().TextColor(t.Text)
			ui.Text(c, "按周次、星期和节次查空闲教室，按楼与楼层查看").FontSize(12).TextColor(t.TextMuted)
		})
		if f.Reading() {
			design.ShapeLoader(c, t.Accent, 40)
		} else {
			design.IconButton(c, t, design.IconRefresh, "刷新", f.Refresh)
		}
	})
}

// queryCard is the card on the left: the search actions, and the form's options in a scroll.
func (f *Feature) queryCard(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	ui.Column(c).Width(sideWidth).Background(t.Surface).Radius(design.CardRadius).Padding(design.CardPad).Gap(12).Children(func() {
		design.CardHeader(c, design.RowBadge{Shape: design.Cookie8, Icon: design.IconWeekView,
			Fill: design.UIColor(s.SecondaryContainer), Tint: design.UIColor(s.OnSecondaryContainer)}, "查询条件", t.Text, func() {})
		ui.Row(c).FillWidth().Wrap().Gap(8).Children(func() {
			design.PillButton(c, "fc-search", design.IconWeekView, "查询空教室",
				design.UIColor(s.Primary), design.UIColor(s.OnPrimary), f.Search)
			design.PillButton(c, "fc-now", design.IconLocation, "现在有空的教室",
				design.UIColor(s.SecondaryContainer), design.UIColor(s.OnSecondaryContainer), f.Now)
		})
		if f.st.searchErr != "" && !f.st.searching {
			ui.Text(c, f.st.searchErr).FontSize(12).TextColor(t.Danger).MaxLines(3)
		}
		ui.Scroll(c).Grow(1).Children(func() {
			ui.Column(c).FillWidth().Gap(12).Children(func() {
				f.weekOptions(c, t, s)
				f.weekdayOptions(c, t, s)
				f.sectionOptions(c, t, s)
				f.scopeOptions(c, t, s)
			})
		})
	})
}

// label is a small heading above a group of options.
func label(c *ui.Context, t *ui.Theme, text string) {
	ui.Text(c, text).FontSize(12).TextColor(t.TextMuted)
}

func (f *Feature) weekOptions(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	label(c, t, "教学周")
	cur := f.st.Meta.Value().CurrentWeek
	ui.Row(c).FillWidth().Wrap().Gap(6).Children(func() {
		for w := 1; w <= 24; w++ {
			key := "week-" + strconv.Itoa(w)
			if design.Choice(c, t, s, key, strconv.Itoa(w), f.st.week == w) {
				f.SetWeek(w)
			}
		}
	})
	if cur > 0 {
		ui.Text(c, fmt.Sprintf("学校当前为第 %d 周", cur)).FontSize(12).TextColor(t.TextMuted)
	}
}

func (f *Feature) weekdayOptions(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	label(c, t, "星期")
	ui.Row(c).FillWidth().Wrap().Gap(6).Children(func() {
		for wd := 1; wd <= 7; wd++ {
			if design.Choice(c, t, s, "wd-"+strconv.Itoa(wd), WeekdayName(wd), f.st.weekday == wd) {
				f.SetWeekday(wd)
			}
		}
	})
}

func (f *Feature) sectionOptions(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	label(c, t, "节次（可多选）")
	ui.Row(c).FillWidth().Wrap().Gap(6).Children(func() {
		for sec := 1; sec <= 10; sec++ {
			if design.Choice(c, t, s, "sec-"+strconv.Itoa(sec), strconv.Itoa(sec), f.st.sections[sec]) {
				f.ToggleSection(sec)
			}
		}
	})
}

// scopeOptions are the campus, building and type choices, and whether stopped rooms show.
func (f *Feature) scopeOptions(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	label(c, t, "校区")
	ui.Row(c).FillWidth().Wrap().Gap(6).Children(func() {
		for _, opt := range []struct{ code, text string }{{"", "全部"}, {"2", "西校"}, {"1", "东校"}} {
			if design.Choice(c, t, s, "campus-"+opt.code, opt.text, f.st.campus == opt.code) {
				f.SetCampus(opt.code)
			}
		}
	})

	label(c, t, "教学楼")
	buildings := ScopeBuildings(f.st.Buildings.Value(), f.st.campus, "", true)
	ui.Row(c).FillWidth().Wrap().Gap(6).Children(func() {
		if design.Choice(c, t, s, "bld-", "全部教学楼", f.st.building == "") {
			f.SetBuilding("")
		}
		for _, b := range buildings {
			text := b.Name
			if b.Stopped {
				text += "（停用）"
			}
			if design.Choice(c, t, s, "bld-"+b.CampusNo+"-"+b.No, text, f.st.building == b.No) {
				f.SetBuilding(b.No)
			}
		}
	})

	label(c, t, "教室类型")
	ui.Row(c).FillWidth().Wrap().Gap(6).Children(func() {
		if design.Choice(c, t, s, "type-", "全部类型", f.st.typeCode == "") {
			f.SetType("")
		}
		for _, opt := range f.st.Meta.Value().Types {
			if design.Choice(c, t, s, "type-"+opt.Code, opt.Name, f.st.typeCode == opt.Code) {
				f.SetType(opt.Code)
			}
		}
	})

	if design.Choice(c, t, s, "stopped", "显示停用教室", f.st.showStopped) {
		f.SetShowStopped(!f.st.showStopped)
	}
}

// results is the card on the right: the buildings with their free rooms by floor.
func (f *Feature) results(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	free := 0
	for _, g := range f.st.groups {
		free += g.FreeCount
	}
	ui.Column(c).Grow(1).MinWidth(0).Background(t.Surface).Radius(design.CardRadius).Padding(design.CardPad).Gap(12).Children(func() {
		design.CardHeader(c, design.RowBadge{Shape: design.Flower5, Icon: design.IconWeekView,
			Fill: design.UIColor(s.TertiaryContainer), Tint: design.UIColor(s.OnTertiaryContainer)}, "空闲教室", t.Text, func() {
			if f.st.searched && !f.st.searching {
				ui.Text(c, fmt.Sprintf("空闲 %d 间", free)).FontSize(12).TextColor(t.TextMuted)
			}
		})
		ui.Scroll(c).Grow(1).Children(func() {
			ui.Column(c).FillWidth().Gap(12).Children(func() {
				switch {
				case !f.st.Buildings.Loaded():
					design.Loading(c, t.TextMuted, "教学楼")
				case f.st.Buildings.Err() != "":
					design.Note(c, f.st.Buildings.Err(), t.Danger)
				case f.st.searching:
					design.Loading(c, t.TextMuted, "空闲教室")
				case !f.st.searched:
					design.Empty(c, design.IconWeekView, "选择周次、星期和节次后查询", t.TextMuted)
				case len(f.st.groups) == 0:
					design.Empty(c, design.IconWeekView, "没有可显示的教室", t.TextMuted)
				default:
					for _, g := range f.st.groups {
						f.building(c, t, s, g)
					}
				}
			})
		})
	})
}

// building is one building of the results: its name and free count, then its floors.
func (f *Feature) building(c *ui.Context, t *ui.Theme, s palette.Scheme, g Group) {
	ui.Column(c).FillWidth().Gap(8).Children(func() {
		ui.Row(c).FillWidth().AlignItems(ui.Center).Gap(8).Children(func() {
			ui.Text(c, design.JoinNonEmpty(g.Building.CampusName, g.Building.Name)).FontSize(14).Bold().TextColor(t.Text).MaxLines(1)
			design.Chip(c, fmt.Sprintf("空闲 %d/%d", g.FreeCount, g.TotalCount), nil,
				design.UIColor(s.PrimaryContainer), design.UIColor(s.OnPrimaryContainer))
			if g.Building.Stopped {
				design.Chip(c, "停用楼", nil, design.UIColor(s.ErrorContainer), design.UIColor(s.OnErrorContainer))
			}
		})
		for _, fl := range g.Floors {
			ui.Text(c, floorLabel(fl.Floor)).FontSize(12).TextColor(t.TextMuted)
			ui.Row(c).FillWidth().Wrap().Gap(6).Children(func() {
				for _, r := range fl.Rooms {
					f.roomChip(c, t, s, r)
				}
			})
		}
	})
}

// roomChip is one room, free or occupied now, and stopped rooms marked. Choosing it shows its detail.
func (f *Feature) roomChip(c *ui.Context, t *ui.Theme, s palette.Scheme, r Room) {
	text := r.Code
	if r.Status02 {
		text += " · 状态02"
	} else if r.Stopped() {
		text += " · 停用"
	}
	fill, fg := design.UIColor(s.SurfaceContainerHighest), design.UIColor(s.OnSurface)
	if f.st.free[RoomKey(r)] {
		fill, fg = design.UIColor(s.PrimaryContainer), design.UIColor(s.OnPrimaryContainer)
	}
	btn := ui.ButtonBase(c.Key(RoomKey(r))).Radius(999).Padding(6, 12).Background(fill)
	btn.Children(func() {
		ui.Text(c, text).FontSize(12).Bold().TextColor(fg)
	})
	if btn.Clicked() {
		f.Select(r)
	}
}

// floorLabel names a floor; floor 0 is the rooms whose floor does not read.
func floorLabel(floor int) string {
	if floor == 0 {
		return "其他（推测不出楼层）"
	}
	return fmt.Sprintf("%d 层", floor)
}

// detail is the selected room: where it is, why it is stopped, and whether it is busy in the chosen
// sections and week.
func (f *Feature) detail(c *ui.Context, t *ui.Theme, s palette.Scheme) {
	r := *f.st.selected
	ui.Column(c).FillWidth().Background(t.Surface).Radius(design.CardRadius).Padding(design.CardPad).Gap(8).Children(func() {
		design.CardHeader(c, design.RowBadge{Shape: design.Cookie8, Icon: design.IconWeekView,
			Fill: design.UIColor(s.PrimaryContainer), Tint: design.UIColor(s.OnPrimaryContainer)}, r.Title, t.Text, func() {})
		ui.Text(c, roomCaption(r)).FontSize(12).TextColor(t.TextMuted).MaxLines(2)
		if r.Stopped() {
			ui.Text(c, "停用："+StopText(r)).FontSize(12).TextColor(t.Danger).MaxLines(2)
		}
		switch {
		case f.st.occReading:
			design.Loading(c, t.TextMuted, "占用情况")
		case f.st.occ.Err() != "":
			design.Note(c, f.st.occ.Err(), t.Danger)
		case !f.st.occ.Loaded():
			// the occupancy is not read yet
		case len(f.sectionList()) == 0:
			ui.Text(c, "选择周次、星期和节次后，这里会显示占用情况。").FontSize(12).TextColor(t.TextMuted)
		default:
			for _, sec := range f.sectionList() {
				busy := BusyWeeks(f.st.occ.Value(), f.st.weekday, sec)
				ui.Text(c, SlotLine(f.st.weekday, sec, f.st.week, busy)).FontSize(12).TextColor(t.Text).MaxLines(2)
			}
		}
		design.PillButton(c, "fc-close", design.IconClose, "关闭", design.UIColor(s.SurfaceContainerHighest), design.UIColor(s.OnSurface), f.Dismiss)
	})
}

// roomCaption is a room's building, campus, number, seats and type, as the school gives them.
func roomCaption(r Room) string {
	parts := []string{r.BuildingName, r.CampusName, "编号 " + r.Code}
	if r.Seats > 0 {
		parts = append(parts, fmt.Sprintf("%d 座", r.Seats))
	}
	if r.TypeName != "" {
		parts = append(parts, r.TypeName)
	}
	return strings.Join(nonEmpty(parts), " · ")
}

func nonEmpty(parts []string) []string {
	var out []string
	for _, p := range parts {
		if strings.TrimSpace(p) != "" {
			out = append(out, p)
		}
	}
	return out
}

// sectionList is the chosen sections in order.
func (f *Feature) sectionList() []int {
	var out []int
	for sec, on := range f.st.sections {
		if on {
			out = append(out, sec)
		}
	}
	sort.Ints(out)
	return out
}
