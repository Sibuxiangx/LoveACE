// Package competition is the 竞赛信息 page: the awards of the student's innovation and
// competition projects, and the credits the school counts for them. The read goes through
// loveace-go's competition service.
package competition

import (
	"context"
	"fmt"
	"strings"

	"github.com/Sibuxiangx/loveace-desktop/internal/host"
	"github.com/Sibuxiangx/loveace-desktop/internal/read"
	competitionsvc "github.com/Sibuxiangx/loveace-go/core/services/competition"
)

// State is the page's data: the awards and the credit summary the school gives.
type State struct {
	Info    read.State[competitionsvc.FullResponse]
	reading bool
	// selected is the index of the award whose detail is shown; -1 for none.
	selected int
}

// Feature is the 竞赛信息 page and the host it reads through.
type Feature struct {
	h  host.Host
	st State
}

// New is the page for the host h.
func New(h host.Host) *Feature {
	return &Feature{h: h, st: State{selected: -1}}
}

// Reset clears the page when the account signs out.
func (f *Feature) Reset() {
	f.st = State{selected: -1}
}

// Open reads the awards the first time the page is shown. Later shows keep what was read.
func (f *Feature) Open() {
	if !f.st.Info.Loaded() {
		f.Load()
	}
}

// Load reads the awards in the background. A read already running is not started again.
func (f *Feature) Load() {
	acc := f.h.Account()
	if acc == nil || f.st.reading {
		return
	}
	f.st.reading = true
	host.Start(f.h, acc, func(ctx context.Context, apply func(func())) {
		got, err := read.Retry(ctx, competitionsvc.New(acc.Sess).Info)
		var v competitionsvc.FullResponse
		if err == nil && got != nil {
			v = *got
		}
		apply(func() {
			f.st.reading = false
			f.st.Info = read.Done(v, read.ErrText(err))
			f.st.selected = -1
		})
	})
}

// Reading is whether the awards are being read, for the page's refresh button.
func (f *Feature) Reading() bool {
	return f.st.reading
}

// Select shows the detail of award i. Choosing the selected award again hides its detail.
func (f *Feature) Select(i int) {
	if f.st.selected == i {
		f.st.selected = -1
		return
	}
	f.st.selected = i
}

// Selected is the award whose detail is shown, and whether one is shown.
func (f *Feature) Selected() (competitionsvc.AwardProject, bool) {
	awards := f.st.Info.Value().Awards
	if f.st.selected < 0 || f.st.selected >= len(awards) {
		return competitionsvc.AwardProject{}, false
	}
	return awards[f.st.selected], true
}

// Tone is the colour family of an award's status.
type Tone int

const (
	Neutral Tone = iota
	Success
	Warning
	Error
)

// StatusTone reads an award's status the way Android does. The first rule that matches
// decides: 通过 or 认定 is a success, 审核 or 待 is pending, 驳回 or 拒 is an error, and any
// other status is neutral. So 审核通过 is a success.
func StatusTone(status string) Tone {
	switch {
	case strings.Contains(status, "通过"), strings.Contains(status, "认定"):
		return Success
	case strings.Contains(status, "审核"), strings.Contains(status, "待"):
		return Warning
	case strings.Contains(status, "驳回"), strings.Contains(status, "拒"):
		return Error
	}
	return Neutral
}

// Category is one credit category of the summary, with its credits.
type Category struct {
	Label   string
	Credits float64
}

// Categories are the credit categories the school gave a value for, in Android's order.
// A category the school left out is not listed.
func Categories(sum *competitionsvc.CreditsSummary) []Category {
	if sum == nil {
		return nil
	}
	all := []struct {
		label string
		v     *float64
	}{
		{"学科竞赛", sum.DisciplineCompetitionCredits},
		{"科学研究", sum.ScientificResearchCredits},
		{"可转竞赛", sum.TransferableCompetitionCredits},
		{"创新实践", sum.InnovationPracticeCredits},
		{"能力认证", sum.AbilityCertificationCredits},
		{"其他项目", sum.OtherProjectCredits},
	}
	var out []Category
	for _, c := range all {
		if c.v != nil {
			out = append(out, Category{Label: c.label, Credits: *c.v})
		}
	}
	return out
}

// Line is one labelled line of an award's detail.
type Line struct {
	Label, Value string
}

// Details are the lines of an award's detail, in Android's order. A field the school left
// empty, or a rank the school did not give (0), is not listed.
func Details(a competitionsvc.AwardProject) []Line {
	var out []Line
	if a.ApplicantName != "" {
		out = append(out, Line{"申请人", fmt.Sprintf("%s（%s）", a.ApplicantName, a.ApplicantID)})
	}
	if a.Order > 0 {
		out = append(out, Line{"排名", fmt.Sprintf("第 %d 名", a.Order)})
	}
	if a.VerificationStatus != "" {
		out = append(out, Line{"审核状态", a.VerificationStatus})
	}
	if a.ProjectID != "" {
		out = append(out, Line{"项目编号", a.ProjectID})
	}
	return out
}
