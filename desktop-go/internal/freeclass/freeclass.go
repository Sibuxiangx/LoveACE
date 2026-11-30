// Package freeclass is the 空闲教室 page: the rooms the school leaves free in a week, a weekday and a
// set of sections, grouped by building and floor, and the occupancy of one room. The reads go through
// loveace-go's JWC service; the merging of rows and the floor and stop readings are the client's.
package freeclass

import (
	"context"
	"fmt"
	"sort"
	"strconv"
	"sync"
	"time"

	"github.com/Sibuxiangx/loveace-desktop/internal/host"
	"github.com/Sibuxiangx/loveace-desktop/internal/read"
	"github.com/Sibuxiangx/loveace-go/core/services/jwc"
)

// roomWorkers is how many buildings' room lists are read at once, as Android does.
const roomWorkers = 4

// Option is a classroom type of the query form.
type Option struct {
	Code, Name string
}

// Meta is the query form's options: the current teaching week (0 when the page gives none), and the
// classroom types.
type Meta struct {
	CurrentWeek int
	Types       []Option
}

// State is the page's data: the options the school gives, the query, and the results.
type State struct {
	Buildings      read.State[[]Building]
	Meta           read.State[Meta]
	optionsReading bool

	week        int
	weekday     int
	sections    map[int]bool
	campus      string
	building    string
	typeCode    string
	showStopped bool

	searching bool
	searchErr string
	searched  bool
	free      map[string]bool
	groups    []Group

	selected   *Room
	occ        read.State[[]string]
	occReading bool
}

// Feature is the 空闲教室 page and the host it reads through.
type Feature struct {
	h  host.Host
	st State
	// gen numbers the searches and occGen the occupancy reads, so a result of an older one is dropped.
	gen    int
	occGen int
	// rooms are the rooms of each building, read once for the session.
	rooms map[string][]Room
}

// New is the page for the host h, with the query set to today, the first week and no section.
func New(h host.Host) *Feature {
	return &Feature{h: h, st: newState()}
}

func newState() State {
	return State{week: 1, weekday: today(), sections: map[int]bool{}}
}

// today is the weekday now, 1 for Monday to 7 for Sunday.
func today() int {
	if wd := int(time.Now().Weekday()); wd != 0 {
		return wd
	}
	return 7
}

// Reset clears the page on sign-out.
func (f *Feature) Reset() {
	f.gen++
	f.occGen++
	f.rooms = nil
	f.st = newState()
}

// Open reads the options the first time the page is shown. Later shows keep what was read.
func (f *Feature) Open() {
	if !f.st.Buildings.Loaded() && !f.st.optionsReading {
		f.loadOptions()
	}
}

// Refresh is the page's refresh button: the options if they were never read or failed; else the
// search again, when there is a result to refresh.
func (f *Feature) Refresh() {
	if !f.st.Buildings.Loaded() || f.st.Buildings.Err() != "" || !f.st.Meta.Loaded() || f.st.Meta.Err() != "" {
		f.loadOptions()
		return
	}
	if f.st.searched {
		f.Search()
	}
}

// Reading is whether the page is reading the options or a search, for the refresh button.
func (f *Feature) Reading() bool {
	return f.st.optionsReading || f.st.searching
}

// loadOptions reads the buildings and the form's options. They are separate reads: one failing does
// not hide the other.
func (f *Feature) loadOptions() {
	acc := f.h.Account()
	if acc == nil || f.st.optionsReading {
		return
	}
	f.st.optionsReading = true
	host.Start(f.h, acc, func(ctx context.Context, apply func(func())) {
		got, err := read.Retry(ctx, acc.Jwc.FreeClassroomBuildings)
		var buildings []Building
		for _, b := range got {
			buildings = append(buildings, Building{
				CampusNo: b.CampusNumber, CampusName: b.CampusName,
				No: b.BuildingNumber, Name: b.BuildingName, Stopped: b.Stopped,
			})
		}
		apply(func() {
			f.st.Buildings = read.Done(buildings, read.ErrText(err))
		})

		meta, merr := read.Retry(ctx, acc.Jwc.FreeClassroomMeta)
		var m Meta
		if merr == nil && meta != nil {
			m = metaOf(*meta)
		}
		apply(func() {
			f.st.optionsReading = false
			f.st.Meta = read.Done(m, read.ErrText(merr))
			if merr == nil && m.CurrentWeek > 0 {
				f.st.week = m.CurrentWeek
			}
		})
	})
}

func metaOf(m jwc.FreeClassroomMeta) Meta {
	out := Meta{}
	if m.CurrentWeek != nil {
		out.CurrentWeek = int(*m.CurrentWeek)
	}
	for _, t := range m.Types {
		out.Types = append(out.Types, Option{Code: t.Code, Name: t.Name})
	}
	return out
}

// SetWeek chooses the teaching week of the query.
func (f *Feature) SetWeek(week int) {
	f.st.week = week
}

// SetWeekday chooses the weekday of the query.
func (f *Feature) SetWeekday(weekday int) {
	f.st.weekday = weekday
}

// ToggleSection adds or removes a section of the query.
func (f *Feature) ToggleSection(section int) {
	if f.st.sections[section] {
		delete(f.st.sections, section)
		return
	}
	f.st.sections[section] = true
}

// SetCampus chooses the campus of the query, "" for all. A building of another campus is cleared.
func (f *Feature) SetCampus(campus string) {
	f.st.campus = campus
	f.st.building = ""
}

// SetBuilding chooses the building of the query, "" for all.
func (f *Feature) SetBuilding(no string) {
	f.st.building = no
}

// SetType chooses the classroom type of the query, "" for all.
func (f *Feature) SetType(code string) {
	f.st.typeCode = code
}

// SetShowStopped shows or hides the stopped rooms. A result already shown is searched again.
func (f *Feature) SetShowStopped(show bool) {
	f.st.showStopped = show
	if f.st.searched {
		f.Search()
	}
}

// ShowStopped is whether the stopped rooms are shown.
func (f *Feature) ShowStopped() bool {
	return f.st.showStopped
}

// searchQuery is one search's conditions, copied when the search starts.
type searchQuery struct {
	week        int
	slots       []slot
	campus      string
	building    string
	typeCode    string
	showStopped bool
}

type slot struct {
	weekday, section int
}

// Search finds the rooms free in the query's week and sections. Rooms of the scope's buildings are
// read once for the session; a search that starts before another one ends supersedes it.
func (f *Feature) Search() {
	if len(f.st.sections) == 0 {
		f.st.searchErr = "先选一个节次，再查询"
		return
	}
	acc := f.h.Account()
	if acc == nil {
		return
	}
	f.gen++
	gen := f.gen
	f.st.searching = true
	f.st.searchErr = ""
	f.st.selected = nil
	f.occGen++
	f.st.occ = read.State[[]string]{}
	f.st.occReading = false

	q := f.query()
	scope := ScopeBuildings(f.st.Buildings.Value(), q.campus, q.building, q.showStopped)
	missing := f.missing(scope)
	svc := acc.Jwc
	host.Start(f.h, acc, func(ctx context.Context, apply func(func())) {
		free, freeErr := searchFree(ctx, svc, q)
		apply(func() {
			if gen != f.gen {
				return
			}
			f.st.free = free
			f.st.searchErr = freeErr
		})

		loaded, failed := loadRooms(ctx, svc, missing)
		apply(func() {
			if gen != f.gen {
				return
			}
			if f.rooms == nil {
				f.rooms = map[string][]Room{}
			}
			for k, v := range loaded {
				f.rooms[k] = v
			}
			f.st.groups = Distribute(scope, f.st.free, f.rooms, q.showStopped, q.typeCode)
			f.st.searched = true
			f.st.searching = false
			if failed > 0 {
				f.st.searchErr = joinMsg(f.st.searchErr, fmt.Sprintf("%d 栋楼的教室加载失败", failed))
			}
		})
	})
}

// Now searches the rooms free now: the school's current section, today, and the current week.
func (f *Feature) Now() {
	acc := f.h.Account()
	if acc == nil {
		return
	}
	host.Start(f.h, acc, func(ctx context.Context, apply func(func())) {
		section, err := read.Retry(ctx, acc.Jwc.FreeClassroomCurrentSection)
		apply(func() {
			if err != nil {
				f.st.searchErr = "读取当前节次失败：" + read.ErrText(err)
				return
			}
			f.st.sections = map[int]bool{int(section): true}
			f.st.weekday = today()
			f.Search()
		})
	})
}

// query copies the form into one search's conditions. Sections are sorted by section number.
func (f *Feature) query() searchQuery {
	var slots []slot
	for s := range f.st.sections {
		slots = append(slots, slot{weekday: f.st.weekday, section: s})
	}
	sort.Slice(slots, func(i, j int) bool { return slots[i].section < slots[j].section })
	return searchQuery{
		week:        f.st.week,
		slots:       slots,
		campus:      f.st.campus,
		building:    f.st.building,
		typeCode:    f.st.typeCode,
		showStopped: f.st.showStopped,
	}
}

// missing lists the buildings of scope whose rooms are not read yet.
func (f *Feature) missing(scope []Building) []Building {
	var out []Building
	for _, b := range scope {
		if _, ok := f.rooms[BuildingKey(b.CampusNo, b.No)]; !ok {
			out = append(out, b)
		}
	}
	return out
}

// searchFree is the rooms free in the query's slots, from each campus of the query (both when the
// query has none), merged. A campus that fails leaves its rooms out and says why.
func searchFree(ctx context.Context, svc *jwc.Service, q searchQuery) (map[string]bool, string) {
	campuses := []string{"2", "1"}
	if q.campus != "" {
		campuses = []string{q.campus}
	}
	weeks := []string{strconv.Itoa(q.week)}
	var slots []string
	for _, s := range q.slots {
		slots = append(slots, fmt.Sprintf("%d/%d", s.weekday, s.section))
	}
	free := map[string]bool{}
	var msg string
	for _, cp := range campuses {
		rows, err := read.Retry(ctx, func(ctx context.Context) ([]jwc.FreeClassroom, error) {
			return svc.FreeClassroomSearch(ctx, jwc.FreeClassroomQuery{
				Weeks:          weeks,
				Slots:          slots,
				CampusNumber:   cp,
				BuildingNumber: q.building,
				TypeCode:       q.typeCode,
			})
		})
		if err != nil {
			msg = joinMsg(msg, read.ErrText(err))
			continue
		}
		for _, r := range Merge(FromSearch(rows)) {
			free[RoomKey(r)] = true
		}
	}
	return free, msg
}

// loadRooms reads the whole room list of each building, a few buildings at a time. It returns the
// lists that loaded, and how many buildings failed.
func loadRooms(ctx context.Context, svc *jwc.Service, buildings []Building) (map[string][]Room, int) {
	out := map[string][]Room{}
	var mu sync.Mutex
	failed := 0
	sem := make(chan struct{}, roomWorkers)
	var wg sync.WaitGroup
	for _, b := range buildings {
		wg.Add(1)
		sem <- struct{}{}
		go func(b Building) {
			defer wg.Done()
			defer func() { <-sem }()
			rows, err := read.Retry(ctx, func(ctx context.Context) ([]jwc.FreeClassroom, error) {
				return svc.FreeClassroomRooms(ctx, b.CampusNo, b.No, b.Name)
			})
			mu.Lock()
			defer mu.Unlock()
			if err != nil {
				failed++
				return
			}
			out[BuildingKey(b.CampusNo, b.No)] = Merge(FromSearch(rows))
		}(b)
	}
	wg.Wait()
	return out, failed
}

// joinMsg joins two messages, skipping an empty one.
func joinMsg(a, b string) string {
	switch {
	case a == "":
		return b
	case b == "":
		return a
	}
	return a + "；" + b
}

// Select shows a room's detail and reads its occupancy. Choosing another room drops the occupancy of
// the one before.
func (f *Feature) Select(r Room) {
	acc := f.h.Account()
	if acc == nil {
		return
	}
	room := r
	f.st.selected = &room
	f.occGen++
	gen := f.occGen
	f.st.occ = read.State[[]string]{}
	f.st.occReading = true
	host.Start(f.h, acc, func(ctx context.Context, apply func(func())) {
		tokens, err := read.Retry(ctx, func(ctx context.Context) ([]string, error) {
			return acc.Jwc.FreeClassroomOccupancy(ctx, room.CampusNo, room.BuildingNo, room.BuildingName, room.Number)
		})
		apply(func() {
			if gen != f.occGen {
				return
			}
			f.st.occReading = false
			f.st.occ = read.Done(tokens, read.ErrText(err))
		})
	})
}

// Dismiss closes the room's detail.
func (f *Feature) Dismiss() {
	f.occGen++
	f.st.selected = nil
	f.st.occReading = false
	f.st.occ = read.State[[]string]{}
}
