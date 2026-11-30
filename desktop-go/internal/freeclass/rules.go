package freeclass

import (
	"fmt"
	"regexp"
	"sort"
	"strconv"
	"strings"

	"github.com/Sibuxiangx/loveace-go/core/services/jwc"
)

// The rules below are the client side of the free-classroom query: the school lists a room once per
// row, so rows of one room are merged here, and the stopped and floor readings are the clients'.

var (
	parenStopRe         = regexp.MustCompile(`[（(][^）)]*停用[^）)]*[）)]`)
	trailingDashDigitRe = regexp.MustCompile(`-\d$`)
	nameCodeRe          = regexp.MustCompile(`(\d{3,4})\s*$`)
	numberDashCodeRe    = regexp.MustCompile(`-(\d{3,4})(-[A-Za-z])?$`)
	numberCodeRe        = regexp.MustCompile(`(\d{3,4})$`)
)

// virtualSeats is above any real room's seats: a virtual room (an online exam room) has far more.
const virtualSeats = 1000

// maxFloor is the highest floor a room number can read as.
const maxFloor = 12

// IsVirtual is whether a row is a virtual room, which is not a classroom.
func IsVirtual(name string, seats int) bool {
	return strings.Contains(name, "虚拟") || seats > virtualSeats
}

// CleanName drops the 停用 notes in brackets, and keeps the rest of the name.
func CleanName(name string) string {
	return strings.TrimSpace(parenStopRe.ReplaceAllString(name, ""))
}

// CodeOf is the room number: the 3 or 4 digits at the end of the name, else of the school's number,
// else the school's number as it is.
func CodeOf(number, name string) string {
	base := trailingDashDigitRe.ReplaceAllString(CleanName(name), "")
	if m := nameCodeRe.FindStringSubmatch(base); m != nil {
		return m[1]
	}
	if m := numberDashCodeRe.FindStringSubmatch(number); m != nil {
		return m[1]
	}
	if m := numberCodeRe.FindStringSubmatch(number); m != nil {
		return m[1]
	}
	return number
}

// FloorOf reads the floor of a room number: the first digit of a 3-digit number, the first two of a
// 4-digit one. It is 0 when no floor from 1 to 12 reads.
func FloorOf(code string) int {
	if code == "" || strings.Trim(code, "0123456789") != "" {
		return 0
	}
	var floor int
	switch len(code) {
	case 3:
		floor, _ = strconv.Atoi(code[:1])
	case 4:
		floor, _ = strconv.Atoi(code[:2])
	default:
		return 0
	}
	if floor < 1 || floor > maxFloor {
		return 0
	}
	return floor
}

// RawRoom is one row as the school lists it: a room, or one of its rows in a search.
type RawRoom struct {
	CampusNo, CampusName, BuildingNo, BuildingName string
	Number, Name, StatusCode, TypeCode, TypeName   string
	Seats                                          int
}

// Room is one classroom after its rows are merged.
type Room struct {
	CampusNo, CampusName, BuildingNo, BuildingName string
	// Number is the number the detail page uses.
	Number string
	Title  string
	Code   string
	// Floor is 0 when the floor does not read.
	Floor int
	// Seats is 0 when the school gives none.
	Seats              int
	TypeCode, TypeName string
	// NameStop is set when a row's name says 停用; Status02 and Status03 are the school's status codes.
	NameStop bool
	Status02 bool
	Status03 bool
}

// Stopped is whether any row marks the room stopped.
func (r Room) Stopped() bool {
	return r.NameStop || r.Status02 || r.Status03
}

// StatusHidden is whether the room is hidden unless stopped rooms are shown: status 02 or 03.
func (r Room) StatusHidden() bool {
	return r.Status02 || r.Status03
}

// RoomKey identifies one room across its rows and across searches.
func RoomKey(r Room) string {
	return r.CampusNo + "|" + r.BuildingNo + "|" + r.Code
}

// BuildingKey identifies one building.
func BuildingKey(campusNo, buildingNo string) string {
	return campusNo + "|" + buildingNo
}

// Merge folds the rows of one room into a room, and drops virtual rooms. Rows of one room share a
// campus, a building and a number. A room is stopped if any row is, and its title and number come
// from a row whose name is not stopped.
func Merge(rows []RawRoom) []Room {
	var order []string
	groups := map[string][]RawRoom{}
	for _, row := range rows {
		if IsVirtual(row.Name, row.Seats) {
			continue
		}
		key := row.CampusNo + "|" + row.BuildingNo + "|" + CodeOf(row.Number, row.Name)
		if _, ok := groups[key]; !ok {
			order = append(order, key)
		}
		groups[key] = append(groups[key], row)
	}
	out := make([]Room, 0, len(order))
	for _, key := range order {
		list := groups[key]
		first := list[0]
		preferred := first
		for _, r := range list {
			if !strings.Contains(r.Name, "停用") {
				preferred = r
				break
			}
		}
		code := key[strings.LastIndex(key, "|")+1:]
		room := Room{
			CampusNo:     first.CampusNo,
			CampusName:   first.CampusName,
			BuildingNo:   first.BuildingNo,
			BuildingName: first.BuildingName,
			Number:       preferred.Number,
			Title:        CleanName(preferred.Name),
			Code:         code,
			Floor:        FloorOf(code),
		}
		if room.Title == "" {
			room.Title = preferred.Number
		}
		for _, r := range list {
			if room.Seats == 0 {
				room.Seats = r.Seats
			}
			if room.TypeCode == "" {
				room.TypeCode = r.TypeCode
			}
			if room.TypeName == "" {
				room.TypeName = r.TypeName
			}
			if strings.Contains(r.Name, "停用") {
				room.NameStop = true
			}
			switch r.StatusCode {
			case "02":
				room.Status02 = true
			case "03":
				room.Status03 = true
			}
		}
		out = append(out, room)
	}
	return out
}

// Building is a teaching building of one campus.
type Building struct {
	CampusNo, CampusName, No, Name string
	Stopped                        bool
}

// ScopeBuildings is the buildings a query covers, in campus and then name order. A stopped building
// is left out unless stopped rooms are shown.
func ScopeBuildings(buildings []Building, campus, building string, showStopped bool) []Building {
	var out []Building
	for _, b := range buildings {
		if campus != "" && b.CampusNo != campus {
			continue
		}
		if building != "" && b.No != building {
			continue
		}
		if !showStopped && b.Stopped {
			continue
		}
		out = append(out, b)
	}
	sort.SliceStable(out, func(i, j int) bool {
		if out[i].CampusNo != out[j].CampusNo {
			return out[i].CampusNo < out[j].CampusNo
		}
		return out[i].Name < out[j].Name
	})
	return out
}

// Floor is the rooms of one floor, in room number order. Floor 0 holds the rooms whose floor does not
// read; it comes last.
type Floor struct {
	Floor int
	Rooms []Room
}

// Group is one building of the results: how many of its shown rooms are free, and its rooms by floor.
type Group struct {
	Building   Building
	FreeCount  int
	TotalCount int
	Floors     []Floor
}

// Distribute groups the rooms of each building in scope, and counts the free ones. A room hidden by
// its status is left out unless stopped rooms are shown; a room type filter applies when set. A
// building with no shown room is left out.
func Distribute(scope []Building, free map[string]bool, rooms map[string][]Room, showStopped bool, typeCode string) []Group {
	var out []Group
	for _, b := range scope {
		all, ok := rooms[BuildingKey(b.CampusNo, b.No)]
		if !ok {
			continue
		}
		var visible []Room
		for _, r := range all {
			if !showStopped && r.StatusHidden() {
				continue
			}
			if typeCode != "" && r.TypeCode != typeCode {
				continue
			}
			visible = append(visible, r)
		}
		if len(visible) == 0 {
			continue
		}
		g := Group{Building: b, TotalCount: len(visible), Floors: floorGroups(visible)}
		for _, r := range visible {
			if free[RoomKey(r)] {
				g.FreeCount++
			}
		}
		out = append(out, g)
	}
	return out
}

// floorGroups sorts rooms by floor, with the unknown floor last, and each floor's rooms by number.
func floorGroups(rooms []Room) []Floor {
	byFloor := map[int][]Room{}
	var floors []int
	for _, r := range rooms {
		if _, ok := byFloor[r.Floor]; !ok {
			floors = append(floors, r.Floor)
		}
		byFloor[r.Floor] = append(byFloor[r.Floor], r)
	}
	rank := func(f int) int {
		if f == 0 {
			return maxFloor + 1
		}
		return f
	}
	sort.SliceStable(floors, func(i, j int) bool { return rank(floors[i]) < rank(floors[j]) })
	out := make([]Floor, 0, len(floors))
	for _, f := range floors {
		list := byFloor[f]
		sort.SliceStable(list, func(i, j int) bool { return list[i].Code < list[j].Code })
		out = append(out, Floor{Floor: f, Rooms: list})
	}
	return out
}

// BusyWeeks are the weeks in which a room is occupied in one slot. The school gives occupancy as
// "weekday_week_section" tokens.
func BusyWeeks(tokens []string, weekday, section int) []int {
	var weeks []int
	for _, token := range tokens {
		parts := strings.Split(token, "_")
		if len(parts) != 3 || parts[0] != strconv.Itoa(weekday) || parts[2] != strconv.Itoa(section) {
			continue
		}
		if week, err := strconv.Atoi(parts[1]); err == nil {
			weeks = append(weeks, week)
		}
	}
	sort.Ints(weeks)
	return weeks
}

// FormatWeeks writes weeks as ranges: [1 2 3 4 5 6 9 10] reads "1–6、9–10".
func FormatWeeks(weeks []int) string {
	if len(weeks) == 0 {
		return ""
	}
	sorted := append([]int(nil), weeks...)
	sort.Ints(sorted)
	var parts []string
	start, prev := sorted[0], sorted[0]
	flush := func() {
		if start == prev {
			parts = append(parts, strconv.Itoa(start))
		} else {
			parts = append(parts, fmt.Sprintf("%d–%d", start, prev))
		}
	}
	for _, w := range sorted[1:] {
		if w == prev || w == prev+1 {
			prev = w
			continue
		}
		flush()
		start, prev = w, w
	}
	flush()
	return strings.Join(parts, "、")
}

// WeekdayName is the Chinese name of a weekday, 1 for Monday to 7 for Sunday.
func WeekdayName(weekday int) string {
	names := []string{"", "周一", "周二", "周三", "周四", "周五", "周六", "周日"}
	if weekday < 1 || weekday > 7 {
		return ""
	}
	return names[weekday]
}

// SlotLine says whether a room is free in one slot of the chosen week: all weeks free, or the weeks
// it is busy in.
func SlotLine(weekday, section, week int, busy []int) string {
	head := fmt.Sprintf("%s 第 %d 节：", WeekdayName(weekday), section)
	if len(busy) == 0 {
		return head + "全周空闲"
	}
	state := "空闲"
	for _, w := range busy {
		if w == week {
			state = "占用"
			break
		}
	}
	if state == "占用" {
		return head + fmt.Sprintf("第 %d 周占用 · 占用周次 %s", week, FormatWeeks(busy))
	}
	return head + fmt.Sprintf("第 %d 周空闲 · 占用周次 %s", week, FormatWeeks(busy))
}

// StopText says why a room is stopped, in the words of the stop reasons it has; "" when none.
func StopText(r Room) string {
	var parts []string
	if r.NameStop {
		parts = append(parts, "房间名称含\"停用\"")
	}
	if r.Status02 {
		parts = append(parts, "状态码 02")
	}
	if r.Status03 {
		parts = append(parts, "状态码 03")
	}
	return strings.Join(parts, "；")
}

// FromSearch maps the school's search rows onto the raw rows that merge.
func FromSearch(rows []jwc.FreeClassroom) []RawRoom {
	out := make([]RawRoom, 0, len(rows))
	for _, r := range rows {
		out = append(out, RawRoom{
			CampusNo: r.CampusNumber, CampusName: r.CampusName,
			BuildingNo: r.BuildingNumber, BuildingName: r.BuildingName,
			Number: r.ClassroomNumber, Name: r.ClassroomName,
			StatusCode: r.StatusCode, TypeCode: r.TypeCode, TypeName: r.TypeName,
			Seats: seatsOf(r.Seats),
		})
	}
	return out
}

func seatsOf(seats *int64) int {
	if seats == nil {
		return 0
	}
	return int(*seats)
}
