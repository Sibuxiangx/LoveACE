package competition

import (
	"fmt"
	"strconv"

	"github.com/Sibuxiangx/loveace-desktop/internal/design"
	"github.com/Sibuxiangx/loveace-desktop/internal/palette"
	competitionsvc "github.com/Sibuxiangx/loveace-go/core/services/competition"
	"github.com/egoist/mygo/ui"
)

// sideWidth is the left column: the credit summary, and the detail of the selected award.
const sideWidth = 340

// View is the 竞赛信息 page, in two columns: the summary and the selected award's detail on the
// left, every award on the right.
func (f *Feature) View(c *ui.Context, t *ui.Theme, s palette.Scheme, x design.Extended) {
	ui.Column(c).Fill().Children(func() {
		design.DragStrip(c)
		f.pageHeader(c, t)
		ui.Row(c).Grow(1).Gap(design.CardGap).Padding(0, design.PageSide, design.PageSide, design.PageSide).AlignItems(ui.Stretch).Children(func() {
			ui.Column(c).Width(sideWidth).Gap(design.CardGap).Children(func() {
				f.summary(c, s)
				f.detail(c, t, s, x)
			})
			f.list(c, t, s, x)
		})
	})
}

// pageHeader is the title, and the refresh button, which turns into a loader while the awards
// are read.
func (f *Feature) pageHeader(c *ui.Context, t *ui.Theme) {
	ui.Row(c).AlignItems(ui.Center).Padding(4, design.PageSide, 16, design.PageSide).Gap(12).Children(func() {
		ui.Column(c).Grow(1).Gap(2).Children(func() {
			ui.Text(c, "竞赛信息").FontSize(22).Bold().TextColor(t.Text)
			ui.Text(c, "创新创业竞赛的获奖项目与学分").FontSize(12).TextColor(t.TextMuted)
		})
		if f.Reading() {
			design.ShapeLoader(c, t.Accent, 40)
		} else {
			design.IconButton(c, t, design.IconRefresh, "刷新", f.Load)
		}
	})
}

// summary is the credit total the school gives, and the credits of each category it gives.
func (f *Feature) summary(c *ui.Context, s palette.Scheme) {
	info := f.st.Info
	on := design.UIColor(s.OnPrimaryContainer)
	ui.Column(c).Background(design.UIColor(s.PrimaryContainer)).Radius(design.CardRadius).Padding(design.CardPad).Gap(10).Children(func() {
		ui.Text(c, "创新学分汇总").FontSize(12).TextColor(on)
		switch {
		case !info.Loaded():
			design.Loading(c, on, "竞赛信息")
		case info.Err() != "":
			design.Note(c, info.Err(), design.UIColor(s.Error))
		case info.Value().CreditsSummary == nil:
			design.Empty(c, design.IconPremium, "学校没有给出学分汇总", on)
		default:
			sum := info.Value().CreditsSummary
			ui.Row(c).AlignItems(ui.Center).Gap(4).Children(func() {
				ui.Text(c, fmt.Sprintf("%.1f", sum.TotalCredits())).FontSize(36).Bold().TextColor(design.UIColor(s.Primary))
				ui.Text(c, "学分").FontSize(14).TextColor(on)
			})
			ui.Row(c).FillWidth().Wrap().Gap(8).Children(func() {
				for _, cat := range Categories(sum) {
					design.Chip(c, fmt.Sprintf("%s %.1f", cat.Label, cat.Credits), nil,
						design.UIColor(s.SurfaceContainerHighest), design.UIColor(s.OnSurface))
				}
			})
		}
	})
}

// detail is the selected award: its name and status, and the lines the school gives for it.
func (f *Feature) detail(c *ui.Context, t *ui.Theme, s palette.Scheme, x design.Extended) {
	ui.Column(c).Grow(1).MinWidth(0).Background(t.Surface).Radius(design.CardRadius).Padding(design.CardPad).Gap(12).Children(func() {
		design.CardHeader(c, design.RowBadge{Shape: design.Cookie8, Icon: design.IconPremium,
			Fill: design.UIColor(s.SecondaryContainer), Tint: design.UIColor(s.OnSecondaryContainer)}, "获奖详情", t.Text, func() {})
		ui.Scroll(c).Grow(1).Children(func() {
			ui.Column(c).FillWidth().Gap(10).Children(func() {
				info := f.st.Info
				switch {
				case !info.Loaded():
					design.Loading(c, t.TextMuted, "竞赛信息")
				case info.Err() != "":
					design.Note(c, info.Err(), t.Danger)
				default:
					a, ok := f.Selected()
					if !ok {
						design.Empty(c, design.IconPremium, "点选一项查看详情", t.TextMuted)
						return
					}
					ui.Text(c, a.ProjectName).FontSize(16).Bold().TextColor(t.Text).MaxLines(3)
					if a.Status != "" {
						fill, fg := toneColors(StatusTone(a.Status), s, x)
						design.Chip(c, a.Status, nil, fill, fg)
					}
					for _, line := range Details(a) {
						ui.Column(c).Gap(2).Children(func() {
							ui.Text(c, line.Label).FontSize(12).TextColor(t.TextMuted)
							ui.Text(c, line.Value).FontSize(14).TextColor(t.Text)
						})
					}
				}
			})
		})
	})
}

// list is every award the school gives, in its order. A row selects the award for the detail.
func (f *Feature) list(c *ui.Context, t *ui.Theme, s palette.Scheme, x design.Extended) {
	info := f.st.Info
	ui.Column(c).Grow(1).MinWidth(0).Background(t.Surface).Radius(design.CardRadius).Padding(design.CardPad).Gap(12).Children(func() {
		design.CardHeader(c, design.RowBadge{Shape: design.Flower5, Icon: design.IconPremium,
			Fill: design.UIColor(s.TertiaryContainer), Tint: design.UIColor(s.OnTertiaryContainer)}, "获奖项目", t.Text, func() {
			if info.Loaded() && info.Err() == "" {
				ui.Text(c, fmt.Sprintf("共 %d 项", len(info.Value().Awards))).FontSize(12).TextColor(t.TextMuted)
			}
		})
		ui.Scroll(c).Grow(1).Children(func() {
			ui.Column(c).FillWidth().Gap(2).Children(func() {
				switch {
				case !info.Loaded():
					design.Loading(c, t.TextMuted, "竞赛信息")
				case info.Err() != "":
					design.Note(c, info.Err(), t.Danger)
				case len(info.Value().Awards) == 0:
					design.Empty(c, design.IconPremium, "学校没有获奖记录", t.TextMuted)
				default:
					for i, a := range info.Value().Awards {
						awardRow(c, t, s, x, i, a)
					}
				}
			})
		})
	})
}

// awardRow is one award: its name, a caption of level, grade, credits, bonus and date, and its
// status as a chip.
func awardRow(c *ui.Context, t *ui.Theme, s palette.Scheme, x design.Extended, i int, a competitionsvc.AwardProject) {
	var trailing func()
	if a.Status != "" {
		fill, fg := toneColors(StatusTone(a.Status), s, x)
		trailing = func() { design.Chip(c, a.Status, nil, fill, fg) }
	}
	design.ListRow(c, t, strconv.Itoa(i),
		design.RowBadge{Shape: design.Flower5, Icon: design.IconPremium, Fill: design.UIColor(s.TertiaryContainer), Tint: design.UIColor(s.OnTertiaryContainer)},
		a.ProjectName, awardCaption(a), trailing, nil)
}

// awardCaption is the line under an award's name: the level, grade, credits, bonus and date the
// school gave. Credits and bonus are listed only when above zero.
func awardCaption(a competitionsvc.AwardProject) string {
	parts := []string{a.Level, a.Grade}
	if a.Credits > 0 {
		parts = append(parts, strconv.FormatFloat(a.Credits, 'f', -1, 64)+" 学分")
	}
	if a.Bonus > 0 {
		parts = append(parts, strconv.FormatFloat(a.Bonus, 'f', -1, 64)+" 元")
	}
	parts = append(parts, a.AwardDate)
	return design.JoinNonEmpty(parts...)
}

// toneColors is the fill and text colour of a status chip of the tone.
func toneColors(tone Tone, s palette.Scheme, x design.Extended) (fill, fg ui.Color) {
	switch tone {
	case Success:
		return x.SuccessContainer, x.OnSuccessContainer
	case Warning:
		return x.WarningContainer, x.OnWarningContainer
	case Error:
		return design.UIColor(s.ErrorContainer), design.UIColor(s.OnErrorContainer)
	}
	return design.UIColor(s.SurfaceContainerHighest), design.UIColor(s.OnSurface)
}
