package freeclass

import (
	"strings"
	"testing"

	"github.com/Sibuxiangx/loveace-desktop/internal/account"
	"github.com/Sibuxiangx/loveace-desktop/internal/host"
)

// fakeHost is the shell with no account signed in, so the page reads nothing. These tests drive the
// state directly, as a result would land on the main thread.
type fakeHost struct{}

func (fakeHost) Account() *account.Account { return nil }
func (fakeHost) Update(fn func())          { fn() }
func (fakeHost) Open(host.Page)            {}

func TestCodeAndFloorReadTheRoomNumber(t *testing.T) {
	cases := []struct {
		number, name string
		code         string
		floor        int
	}{
		{"XJTH3-102", "通慧楼 102", "102", 1},
		{"1001", "", "1001", 10},
		{"201", "示例教室201（停用）", "201", 2},
	}
	for _, c := range cases {
		code := CodeOf(c.number, c.name)
		if code != c.code {
			t.Errorf("CodeOf(%q, %q) = %q, want %q", c.number, c.name, code, c.code)
		}
		if got := FloorOf(code); got != c.floor {
			t.Errorf("FloorOf(%q) = %d, want %d", code, got, c.floor)
		}
	}
	if got := FloorOf("9"); got != 0 {
		t.Errorf("FloorOf of a short number = %d, want 0", got)
	}
}

func TestMergeFoldsRowsOfOneRoomDropsVirtualAndKeepsStops(t *testing.T) {
	rows := []RawRoom{
		{CampusNo: "2", BuildingNo: "36", BuildingName: "示例教学楼", Number: "201", Name: "示例教室201",
			StatusCode: "02", TypeCode: "32", TypeName: "示例普通教室", Seats: 60},
		{CampusNo: "2", BuildingNo: "36", BuildingName: "示例教学楼", Number: "201", Name: "示例教室201（停用）",
			StatusCode: "01"},
		{CampusNo: "2", BuildingNo: "36", BuildingName: "示例教学楼", Number: "X1", Name: "在线考试虚拟考场", Seats: 50000},
	}
	rooms := Merge(rows)
	if len(rooms) != 1 {
		t.Fatalf("merged %d rooms, want 1 (the virtual room must be dropped)", len(rooms))
	}
	r := rooms[0]
	if r.Number != "201" || r.Title != "示例教室201" || r.Code != "201" {
		t.Errorf("room = %+v, want the unstopped row's number and title", r)
	}
	if r.Seats != 60 || r.TypeCode != "32" {
		t.Errorf("seats/type = %d/%q, want the first row that gives them", r.Seats, r.TypeCode)
	}
	if !r.Status02 || !r.NameStop || !r.Stopped() || !r.StatusHidden() {
		t.Errorf("stops = %+v, want status 02 and the name stop kept from the rows", r)
	}
}

func TestDistributeCountsFreeRoomsAndHidesStatusStoppedRooms(t *testing.T) {
	a := Room{CampusNo: "2", BuildingNo: "36", Code: "201", Floor: 2, Status02: true, TypeCode: "32"}
	b := Room{CampusNo: "2", BuildingNo: "36", Code: "105", Floor: 1, TypeCode: "32"}
	c := Room{CampusNo: "2", BuildingNo: "36", Code: "202", Floor: 2, TypeCode: "41"}
	rooms := map[string][]Room{BuildingKey("2", "36"): {a, b, c}}
	free := map[string]bool{RoomKey(a): true, RoomKey(b): true}
	scope := []Building{{CampusNo: "2", No: "36", Name: "示例教学楼"}}

	groups := Distribute(scope, free, rooms, false, "")
	if len(groups) != 1 || groups[0].TotalCount != 2 || groups[0].FreeCount != 1 {
		t.Fatalf("groups = %+v, want 2 shown rooms with 1 free (room 201 is hidden)", groups)
	}
	if len(groups[0].Floors) != 2 || groups[0].Floors[0].Floor != 1 || groups[0].Floors[1].Floor != 2 {
		t.Errorf("floors = %+v, want floors 1 and 2 in order", groups[0].Floors)
	}

	shown := Distribute(scope, free, rooms, true, "")
	if shown[0].TotalCount != 3 || shown[0].FreeCount != 2 {
		t.Errorf("with stopped rooms shown = %+v, want 3 rooms with 2 free", shown[0])
	}

	typed := Distribute(scope, free, rooms, false, "32")
	if typed[0].TotalCount != 1 || typed[0].FreeCount != 1 {
		t.Errorf("type 32 = %+v, want only room 105", typed[0])
	}
}

func TestBusyWeeksAndSlotLineReadTheOccupancy(t *testing.T) {
	tokens := []string{"2_1_7", "2_9_7", "2_10_7", "3_1_7"}
	busy := BusyWeeks(tokens, 2, 7)
	if len(busy) != 3 || busy[0] != 1 || busy[1] != 9 || busy[2] != 10 {
		t.Fatalf("busy weeks = %v, want [1 9 10]", busy)
	}
	if line := SlotLine(2, 7, 9, busy); !strings.Contains(line, "第 9 周占用") {
		t.Errorf("busy line = %q, want the week busy", line)
	}
	if line := SlotLine(2, 7, 5, busy); !strings.Contains(line, "第 5 周空闲") {
		t.Errorf("free line = %q, want the week free", line)
	}
	if line := SlotLine(2, 8, 5, nil); line != "周二 第 8 节：全周空闲" {
		t.Errorf("all-free line = %q", line)
	}
}

func TestFormatWeeksCompressesRanges(t *testing.T) {
	cases := map[string][]int{
		"1–6、9–10": {1, 2, 3, 4, 5, 6, 9, 10},
		"7":        {7},
		"":         nil,
	}
	for want, weeks := range cases {
		if got := FormatWeeks(weeks); got != want {
			t.Errorf("FormatWeeks(%v) = %q, want %q", weeks, got, want)
		}
	}
}

func TestScopeBuildingsDropsStoppedAndSortsByCampusThenName(t *testing.T) {
	all := []Building{
		{CampusNo: "2", No: "36", Name: "示例教学楼"},
		{CampusNo: "1", No: "12", Name: "东楼", Stopped: true},
		{CampusNo: "1", No: "07", Name: "A楼"},
	}
	got := ScopeBuildings(all, "", "", false)
	if len(got) != 2 || got[0].Name != "A楼" || got[1].Name != "示例教学楼" {
		t.Fatalf("scope = %+v, want the open buildings, east campus first", got)
	}
	if shown := ScopeBuildings(all, "", "", true); len(shown) != 3 {
		t.Errorf("with stopped shown = %d buildings, want 3", len(shown))
	}
}

func TestSearchNeedsASection(t *testing.T) {
	f := New(fakeHost{})
	f.Search()
	if f.st.searchErr != "先选一个节次，再查询" || f.st.searching {
		t.Fatalf("state = searching %v, error %q; want the section prompt and no search", f.st.searching, f.st.searchErr)
	}
}

func TestSelectWithoutAccountChoosesNothing(t *testing.T) {
	f := New(fakeHost{})
	f.Select(Room{Code: "201"})
	if f.st.selected != nil {
		t.Fatalf("selected = %+v, want nothing with no account", f.st.selected)
	}
}
