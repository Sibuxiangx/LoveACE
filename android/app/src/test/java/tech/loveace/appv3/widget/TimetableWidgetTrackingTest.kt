package tech.loveace.appv3.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.loveace.appv3.data.model.ScheduleCourse
import tech.loveace.appv3.data.model.ScheduleCourseId
import tech.loveace.appv3.data.model.ScheduleTimePlace
import java.time.LocalDate

class TimetableWidgetTrackingTest {

    private fun sampleCourseEntry(
        name: String,
        startSession: Int,
        endSession: Int,
        colorIndex: Int = 0,
    ): WidgetCourseEntry = WidgetCourseEntry(
        courseName = name,
        location = "通慧楼 101",
        teacherName = "张老师",
        sessionStart = startSession,
        sessionEnd = endSession,
        timeText = sessionTimeRange(startSession, endSession),
        sessionText = "$startSession-${endSession}节",
        colorIndex = colorIndex,
        startMinute = sessionStartMinute(startSession) ?: 0,
        endMinute = sessionEndMinute(endSession) ?: 24 * 60,
    )

    @Test
    fun schoolScheduleCoversOnlyPeriodsOneThroughTen() {
        assertEquals(8 * 60, sessionStartMinute(1))
        assertEquals(19 * 60 + 55, sessionStartMinute(10))
        assertEquals(20 * 60 + 40, sessionEndMinute(10))
        assertNull(sessionStartMinute(11))
        assertNull(sessionEndMinute(11))
        assertNull(sessionStartMinute(12))
        assertNull(sessionEndMinute(12))
    }

    @Test
    fun gridMaxSessionClampsBetweenEightAndTen() {
        val emptyGrid = buildWidgetGrid(emptyMap())
        assertEquals(8, widgetGridMaxSession(emptyGrid))

        val eveningGrid = buildWidgetGrid(
            mapOf(1 to listOf(sampleCourseEntry("晚课", 9, 10))),
        )
        assertEquals(10, widgetGridMaxSession(eveningGrid))

        val outOfRangeGrid = buildWidgetGrid(
            mapOf(1 to listOf(sampleCourseEntry("超界测试", 9, 12))),
        )
        assertEquals(10, widgetGridMaxSession(outOfRangeGrid))
        assertNull(outOfRangeGrid["1-11"])
        assertNull(outOfRangeGrid["1-12"])
    }

    @Test
    fun findCurrentOrUpcomingSessionTracksAndClampsProperly() {
        // Before first period (07:15)
        assertEquals(1, findCurrentOrUpcomingSession(nowMinute = 7 * 60 + 15, maxSession = 10))
        // During period 1 (08:00 - 08:45)
        assertEquals(1, findCurrentOrUpcomingSession(nowMinute = 8 * 60, maxSession = 10))
        assertEquals(1, findCurrentOrUpcomingSession(nowMinute = 8 * 60 + 44, maxSession = 10))
        // Break between period 1 and 2 (08:45 - 08:55)
        assertEquals(2, findCurrentOrUpcomingSession(nowMinute = 8 * 60 + 45, maxSession = 10))
        // Break between period 2 and 3 (09:50)
        assertEquals(3, findCurrentOrUpcomingSession(nowMinute = 9 * 60 + 50, maxSession = 10))
        // Lunch break (12:30) -> next afternoon period 5 (14:00)
        assertEquals(5, findCurrentOrUpcomingSession(nowMinute = 12 * 60 + 30, maxSession = 10))
        // During period 5 (14:20)
        assertEquals(5, findCurrentOrUpcomingSession(nowMinute = 14 * 60 + 20, maxSession = 10))
        // Dinner break (18:15) -> evening period 9 (19:00)
        assertEquals(9, findCurrentOrUpcomingSession(nowMinute = 18 * 60 + 15, maxSession = 10))
        // During period 10 (20:10)
        assertEquals(10, findCurrentOrUpcomingSession(nowMinute = 20 * 60 + 10, maxSession = 10))
        // After period 10 ends (20:40, 23:00) -> clamped to maxSession
        assertEquals(10, findCurrentOrUpcomingSession(nowMinute = 20 * 60 + 40, maxSession = 10))
        assertEquals(10, findCurrentOrUpcomingSession(nowMinute = 23 * 60, maxSession = 10))
        assertEquals(8, findCurrentOrUpcomingSession(nowMinute = 23 * 60, maxSession = 8))
    }

    @Test
    fun findDayTrackStateHandlesActiveBetweenBeforeAndAfter() {
        val courses = listOf(
            sampleCourseEntry("高数", 1, 2),
            sampleCourseEntry("英语", 3, 4),
            sampleCourseEntry("数据结构", 5, 6),
            sampleCourseEntry("体育", 9, 10),
        )

        // Before first class (07:30) -> index 0 as next
        val morning = findDayTrackState(courses, nowMinute = 7 * 60 + 30)
        assertEquals(0, morning.targetIndex)
        assertNull(morning.activeIndex)
        assertEquals(0, morning.nextIndex)

        // Active during 3-4 (10:30) -> index 1 as active
        val active = findDayTrackState(courses, nowMinute = 10 * 60 + 30)
        assertEquals(1, active.targetIndex)
        assertEquals(1, active.activeIndex)
        assertNull(active.nextIndex)

        // Lunch break (12:30) -> index 2 as next
        val lunch = findDayTrackState(courses, nowMinute = 12 * 60 + 30)
        assertEquals(2, lunch.targetIndex)
        assertNull(lunch.activeIndex)
        assertEquals(2, lunch.nextIndex)

        // After all classes (21:30) -> clamped to lastIndex (3)
        val night = findDayTrackState(courses, nowMinute = 21 * 60 + 30)
        assertEquals(3, night.targetIndex)
        assertNull(night.activeIndex)
        assertNull(night.nextIndex)

        // Empty list
        val empty = findDayTrackState(emptyList(), nowMinute = 10 * 60)
        assertEquals(0, empty.targetIndex)
        assertNull(empty.activeIndex)
        assertNull(empty.nextIndex)
    }

    @Test
    fun findDayTrackStatePrefersTimedClassOverUntimedExam() {
        val untimedExam = WidgetCourseEntry(
            courseName = "实验考核",
            location = "实验楼",
            sessionStart = 0,
            sessionEnd = 0,
            timeText = "时间待定",
            sessionText = "考试",
            startMinute = 0,
            endMinute = 24 * 60,
            isExam = true,
        )
        val afternoon = sampleCourseEntry("操作系统", 5, 6)
        val track = findDayTrackState(listOf(untimedExam, afternoon), nowMinute = 14 * 60 + 20)
        assertEquals(1, track.targetIndex)
        assertEquals(1, track.activeIndex)
    }

    @Test
    fun buildWeekSessionBandsKeepsStandardAndThreePeriodBlocksIntact() {
        val standardGrid = buildWidgetGrid(
            mapOf(
                1 to listOf(sampleCourseEntry("高数", 1, 2), sampleCourseEntry("线代", 5, 6)),
                3 to listOf(sampleCourseEntry("网球", 3, 4), sampleCourseEntry("选修", 9, 10)),
            ),
        )
        val standardBands = buildWeekSessionBands(standardGrid, maxSession = 10)
        assertEquals(
            listOf(
                WeekSessionBand(1, 2),
                WeekSessionBand(3, 4),
                WeekSessionBand(5, 6),
                WeekSessionBand(7, 8),
                WeekSessionBand(9, 10),
            ),
            standardBands,
        )
        assertEquals(2, findTargetWeekBandIndex(standardBands, targetSession = 5))
        assertEquals(4, findTargetWeekBandIndex(standardBands, targetSession = 10))

        // Three-period block (5-7) should remain unified in one 3-row band
        val threePeriodGrid = buildWidgetGrid(
            mapOf(
                2 to listOf(sampleCourseEntry("专业实验", 5, 7)),
                4 to listOf(sampleCourseEntry("晚课", 9, 10)),
            ),
        )
        val threeBands = buildWeekSessionBands(threePeriodGrid, maxSession = 10)
        assertEquals(
            listOf(
                WeekSessionBand(1, 2),
                WeekSessionBand(3, 4),
                WeekSessionBand(5, 7),
                WeekSessionBand(8, 8),
                WeekSessionBand(9, 10),
            ),
            threeBands,
        )
        assertEquals(2, findTargetWeekBandIndex(threeBands, targetSession = 6))
        assertEquals(2, findTargetWeekBandIndex(threeBands, targetSession = 7))
        assertEquals(3, findTargetWeekBandIndex(threeBands, targetSession = 8))

        // Even-start 3-period block (2-4) splits period 1 alone so 2-4 stays intact
        val evenThreeGrid = buildWidgetGrid(
            mapOf(2 to listOf(sampleCourseEntry("电路实验", 2, 4))),
        )
        val evenThreeBands = buildWeekSessionBands(evenThreeGrid, maxSession = 8)
        assertEquals(
            listOf(
                WeekSessionBand(1, 1),
                WeekSessionBand(2, 4),
                WeekSessionBand(5, 6),
                WeekSessionBand(7, 8),
            ),
            evenThreeBands,
        )
    }

    @Test
    fun scrollPlansOnlyTriggerWhenSpaceConstrainedAndTargetNotAtTop() {
        val courses = listOf(
            sampleCourseEntry("1-2节", 1, 2),
            sampleCourseEntry("3-4节", 3, 4),
            sampleCourseEntry("5-6节", 5, 6),
            sampleCourseEntry("7-8节", 7, 8),
        )
        // Compact height (180dp < required ~328dp) at 14:20 -> scroll to index 2
        val compactAfternoon = computeDayScrollPlan(
            courses = courses,
            nowMinute = 14 * 60 + 20,
            isEnding = false,
            availableHeightDp = 180,
        )
        assertEquals(2, compactAfternoon.targetIndex)
        assertTrue(compactAfternoon.shouldScroll)

        // Compact height at 08:20 -> target is index 0, no delayed scroll needed
        val compactMorning = computeDayScrollPlan(
            courses = courses,
            nowMinute = 8 * 60 + 20,
            isEnding = false,
            availableHeightDp = 180,
        )
        assertEquals(0, compactMorning.targetIndex)
        assertFalse(compactMorning.shouldScroll)

        // Tall enough widget (400dp >= required 328dp) -> no scroll needed
        val tallAfternoon = computeDayScrollPlan(
            courses = courses,
            nowMinute = 14 * 60 + 20,
            isEnding = false,
            availableHeightDp = 400,
        )
        assertEquals(0, tallAfternoon.targetIndex)
        assertFalse(tallAfternoon.shouldScroll)

        // Week widget compact vs spacious
        val grid = buildWidgetGrid(mapOf(1 to courses))
        val maxSession = widgetGridMaxSession(grid)
        val bands = buildWeekSessionBands(grid, maxSession)

        val compactWeek = computeWeekScrollPlan(
            bands = bands,
            maxSession = maxSession,
            nowMinute = 16 * 60 + 30,
            isEnding = false,
            availableHeightDp = 220,
        )
        assertEquals(7, compactWeek.targetSession)
        assertEquals(3, compactWeek.targetBandIndex)
        assertTrue(compactWeek.shouldScroll)

        val spaciousWeek = computeWeekScrollPlan(
            bands = bands,
            maxSession = maxSession,
            nowMinute = 16 * 60 + 30,
            isEnding = false,
            availableHeightDp = 500,
        )
        assertEquals(0, spaciousWeek.targetBandIndex)
        assertFalse(spaciousWeek.shouldScroll)
    }

    @Test
    fun computeWidgetStateTransitionsAcrossDayBoundary() {
        val semester = WidgetSemesterData(
            semesters = listOf(
                WidgetSemesterItem(
                    code = "2026-2027-1",
                    name = "秋季学期",
                    startDate = "2026-08-31",
                    weeks = 18,
                ),
            ),
        )
        val monday = LocalDate.of(2026, 9, 7) // Week 2, Monday
        val course = ScheduleCourse(
            id = ScheduleCourseId(coureNumber = "CS101", coureSequenceNumber = "01"),
            courseName = "程序设计",
            attendClassTeacher = "李老师",
            timeAndPlaceList = listOf(
                ScheduleTimePlace(
                    classWeek = "1111111111111111",
                    classDay = 1,
                    classSessions = 5,
                    continuingSession = 2,
                    teachingBuildingName = "求索楼",
                    classroomName = "202",
                ),
            ),
        )

        val duringDay = computeWidgetState(
            data = semester,
            exams = emptyList(),
            courses = listOf(course),
            today = monday,
            nowMin = 14 * 60 + 10,
        )
        assertTrue(duringDay is WidgetState.InSession)
        assertEquals(1, (duringDay as WidgetState.InSession).todayCourses.size)

        val afterFinished = computeWidgetState(
            data = semester,
            exams = emptyList(),
            courses = listOf(course),
            today = monday,
            nowMin = 16 * 60,
        )
        assertTrue(afterFinished is WidgetState.NoCourseToday)
        assertTrue((afterFinished as WidgetState.NoCourseToday).todayFinished)
    }
}
