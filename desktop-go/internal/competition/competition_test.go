package competition

import (
	"testing"

	"github.com/Sibuxiangx/loveace-desktop/internal/account"
	"github.com/Sibuxiangx/loveace-desktop/internal/host"
	"github.com/Sibuxiangx/loveace-desktop/internal/read"
	competitionsvc "github.com/Sibuxiangx/loveace-go/core/services/competition"
)

// fakeHost is the shell with no account signed in, so the page reads nothing. These tests drive
// the state directly, as a read's result would land on the main thread.
type fakeHost struct{}

func (fakeHost) Account() *account.Account { return nil }
func (fakeHost) Update(fn func())          { fn() }
func (fakeHost) Open(host.Page)            {}

func TestStatusToneFollowsAndroidOrder(t *testing.T) {
	cases := []struct {
		status string
		want   Tone
	}{
		{"通过", Success},
		{"认定", Success},
		{"审核通过", Success},
		{"待审核", Warning},
		{"审核中", Warning},
		{"驳回", Error},
		{"拒绝", Error},
		{"", Neutral},
		{"其它", Neutral},
	}
	for _, c := range cases {
		if got := StatusTone(c.status); got != c.want {
			t.Errorf("StatusTone(%q) = %v, want %v", c.status, got, c.want)
		}
	}
}

func TestCategoriesListsOnlyGivenInAndroidOrder(t *testing.T) {
	sum := &competitionsvc.CreditsSummary{
		DisciplineCompetitionCredits:   new(1.5),
		TransferableCompetitionCredits: new(float64(2)),
		OtherProjectCredits:            new(0.5),
	}
	got := Categories(sum)
	want := []Category{{"学科竞赛", 1.5}, {"可转竞赛", 2}, {"其他项目", 0.5}}
	if len(got) != len(want) {
		t.Fatalf("Categories = %+v, want %+v", got, want)
	}
	for i := range want {
		if got[i] != want[i] {
			t.Errorf("Categories[%d] = %+v, want %+v", i, got[i], want[i])
		}
	}
	if Categories(nil) != nil {
		t.Errorf("Categories(nil) should be nil")
	}
}

func TestDetailsSkipsEmptyFieldsAndZeroRank(t *testing.T) {
	got := Details(competitionsvc.AwardProject{ProjectID: "P1", Order: 0, ApplicantName: ""})
	if len(got) != 1 || got[0].Label != "项目编号" || got[0].Value != "P1" {
		t.Fatalf("Details = %+v, want only the project id", got)
	}
	got = Details(competitionsvc.AwardProject{ApplicantName: "张三", ApplicantID: "2024", Order: 2})
	if len(got) != 2 || got[0].Label != "申请人" || got[1].Label != "排名" {
		t.Fatalf("Details = %+v, want applicant then rank", got)
	}
}

func TestSelectTogglesAndSelectedFollowsAwards(t *testing.T) {
	f := New(fakeHost{})
	f.st.Info = read.Done(competitionsvc.FullResponse{Awards: []competitionsvc.AwardProject{
		{ProjectName: "甲"}, {ProjectName: "乙"},
	}}, "")

	if _, ok := f.Selected(); ok {
		t.Fatalf("nothing should be selected at first")
	}
	f.Select(1)
	if a, ok := f.Selected(); !ok || a.ProjectName != "乙" {
		t.Fatalf("Selected = %+v %v, want 乙", a, ok)
	}
	f.Select(1)
	if _, ok := f.Selected(); ok {
		t.Fatalf("selecting the same award again should clear the selection")
	}
	f.Select(5)
	if _, ok := f.Selected(); ok {
		t.Fatalf("an index past the awards must not select anything")
	}
}
