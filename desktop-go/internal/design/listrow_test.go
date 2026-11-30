package design

import (
	"math"
	"testing"
	"time"

	"github.com/egoist/mygo/ui"
)

// A clickable row and a plain row of one list share their inner padding, so their badges and titles
// line up whatever the trailing text is. The trailing texts here differ in width, as a score of two
// digits and "暂无成绩" do.
func TestListRowTitlesAlignWhetherClickableOrNot(t *testing.T) {
	s := SchemeOf(PresetByID(DefaultPreset), false)
	badge := RowBadge{Shape: Cookie8, Fill: UIColor(s.SurfaceContainerHighest), Tint: UIColor(s.OnSurface)}
	tt := ui.NewTester(func(c *ui.Context) {
		th := ThemeOf(c, s, false)
		c.SetTheme(th)
		ui.Column(c).FillWidth().Children(func() {
			ListRow(c, th, "plain", badge, "甲课程", "", func() { Chip(c, "暂无成绩", nil, UIColor(s.SurfaceContainerHighest), UIColor(s.OnSurface)) }, nil)
			ListRow(c, th, "clickable", badge, "乙课程", "", func() { Chip(c, "82", nil, UIColor(s.PrimaryContainer), UIColor(s.OnPrimaryContainer)) }, func() {})
		})
	}, 960, 680)
	tt.Advance(2 * time.Second)
	tt.Frame()

	plain, ok := tt.Find("甲课程")
	if !ok {
		t.Fatal("plain row's title not found")
	}
	clickable, ok := tt.Find("乙课程")
	if !ok {
		t.Fatal("clickable row's title not found")
	}
	if math.Abs(float64(plain.X-clickable.X)) > 0.5 {
		t.Errorf("title x: plain row %.1f, clickable row %.1f; want the same", plain.X, clickable.X)
	}
}
