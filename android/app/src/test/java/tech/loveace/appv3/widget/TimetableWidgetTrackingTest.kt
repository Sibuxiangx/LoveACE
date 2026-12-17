package tech.loveace.appv3.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableWidgetTrackingTest {

    private fun sampleCourse(
        name: String,
        dayOfWeek: Int = 1,
        sessionStart: Int,
        sessionEnd: Int,
        startMinute: Int,
        endMinute: Int,
    ) = WidgetCourseEntry(
        courseName = name,
        location = "西教101",
        teacherName = "张老师",
        dayOfWeek = dayOfWeek,
        sessionStart = sessionStart,
        sessionEnd = sessionEnd,
        timeText = "",
        colorIndex = 0,
        startMinute = startMinute,
        endMinute = endMinute,
    )

    @Test
    fun schoolScheduleOnlyHasSessions1To10() {
        assertEquals(10, MAX_WIDGET_SESSION)
        assertEquals(8 * 60, sessionStartMinute(1))
        assertEquals(20 * 60 + 50, sessionEndMinute(10))
        assertNull(sessionStartMinute(11))
        assertNull(sessionEndMinute(11))
        assertNull(sessionStartMinute(12))
    }

    @Test
    fun widgetGridMaxSessionClampsTo10() {
        val grid = buildWidgetGrid(
            mapOf(
                1 to listOf(
                    sampleCourse("晚课", sessionStart = 9, sessionEnd = 10, startMinute = 19 * 60 + 10, endMinute = 20 * 60 + 50),
                )
            )
        )
        assertEquals(10, widgetGridMaxSession(grid))
    }

    @Test
    fun dayTrackStateHandlesBeforeDuringBetweenAndAfter() {
        val courses = listOf(
            sampleCourse("早八", sessionStart = 1, sessionEnd = 2, startMinute = 8 * 60, endMinute = 9 * 60 + 40),
            sampleCourse("下午课", sessionStart = 5, sessionEnd = 6, startMinute = 14 * 60 + 20, endMinute = 16 * 60),
            sampleCourse("晚课", sessionStart = 9, sessionEnd = 10, startMinute = 19 * 60 + 10, endMinute = 20 * 60 + 50),
        )

        val before = findDayTrackState(courses, 7 * 60 + 30)
        assertEquals(0, before.targetIndex)
        assertNull(before.activeIndex)
        assertEquals(0, before.nextIndex)

        val duringSecond = findDayTrackState(courses, 14 * 60 + 30)
        assertEquals(1, duringSecond.targetIndex)
        assertEquals(1, duringSecond.activeIndex)
        assertNull(duringSecond.nextIndex)

        val between = findDayTrackState(courses, 17 * 60)
        assertEquals(2, between.targetIndex)
        assertNull(between.activeIndex)
        assertEquals(2, between.nextIndex)

        val afterAll = findDayTrackState(courses, 22 * 60)
        assertEquals(2, afterAll.targetIndex)
        assertNull(afterAll.activeIndex)
        assertNull(afterAll.nextIndex)
    }

    @Test
    fun dayDisplayPlanCollapsesPastCoursesWhenConstrained() {
        val courses = listOf(
            sampleCourse("早八", sessionStart = 1, sessionEnd = 2, startMinute = 8 * 60, endMinute = 9 * 60 + 40),
            sampleCourse("三四节", sessionStart = 3, sessionEnd = 4, startMinute = 10 * 60, endMinute = 11 * 60 + 40),
            sampleCourse("下午课", sessionStart = 5, sessionEnd = 6, startMinute = 14 * 60 + 20, endMinute = 16 * 60),
            sampleCourse("晚课", sessionStart = 9, sessionEnd = 10, startMinute = 19 * 60 + 10, endMinute = 20 * 60 + 50),
        )

        // Small widget at 14:30 -> collapses 2 morning courses, puts afternoon course at index 0
        val tight = buildDayDisplayPlan(
            courses = courses,
            nowMinute = 14 * 60 + 30,
            isEnding = false,
            availableHeightDp = 180,
            showAllOverride = false,
        )
        assertTrue(tight.isConstrained)
        assertTrue(tight.canToggleAll)
        assertFalse(tight.showingAll)
        assertEquals(2, tight.collapsedPastCount)
        assertEquals(listOf("下午课", "晚课"), tight.items.map { it.course.courseName })
        assertTrue(tight.items[0].isActive)

        // User taps "展开全部" -> shows all 4 courses while keeping toggle available
        val expanded = buildDayDisplayPlan(
            courses = courses,
            nowMinute = 14 * 60 + 30,
            isEnding = false,
            availableHeightDp = 180,
            showAllOverride = true,
        )
        assertTrue(expanded.canToggleAll)
        assertTrue(expanded.showingAll)
        assertEquals(0, expanded.collapsedPastCount)
        assertEquals(4, expanded.items.size)

        // Large widget -> shows all 4 courses without collapsing
        val tall = buildDayDisplayPlan(
            courses = courses,
            nowMinute = 14 * 60 + 30,
            isEnding = false,
            availableHeightDp = 500,
            showAllOverride = false,
        )
        assertFalse(tall.isConstrained)
        assertFalse(tall.canToggleAll)
        assertEquals(4, tall.items.size)
    }

    @Test
    fun weekDisplayPlanOrdersCurrentPeriodFirstWhenConstrained() {
        // Afternoon (14:30) on small widget -> [AFTERNOON(5-8), EVENING(9-10), MORNING(1-4)]
        val tightAfternoon = buildWeekDisplayPlan(
            maxSession = 10,
            nowMinute = 14 * 60 + 30,
            isEnding = false,
            availableHeightDp = 240,
            mode = WeekPeriodMode.AUTO,
        )
        assertTrue(tightAfternoon.isConstrained)
        assertEquals(WeekPeriod.AFTERNOON, tightAfternoon.currentPeriod)
        assertEquals(5, tightAfternoon.trackedSession)
        assertEquals(
            listOf(WeekPeriod.AFTERNOON, WeekPeriod.EVENING, WeekPeriod.MORNING),
            tightAfternoon.blocks.map { it.period },
        )
        assertTrue(tightAfternoon.blocks[0].isCurrent)

        // Evening (19:30) on small widget -> [EVENING(9-10), MORNING(1-4), AFTERNOON(5-8)]
        val tightEvening = buildWeekDisplayPlan(
            maxSession = 10,
            nowMinute = 19 * 60 + 30,
            isEnding = false,
            availableHeightDp = 240,
            mode = WeekPeriodMode.AUTO,
        )
        assertEquals(
            listOf(WeekPeriod.EVENING, WeekPeriod.MORNING, WeekPeriod.AFTERNOON),
            tightEvening.blocks.map { it.period },
        )

        // User manually taps "上午" -> MORNING first
        val manualMorning = buildWeekDisplayPlan(
            maxSession = 10,
            nowMinute = 19 * 60 + 30,
            isEnding = false,
            availableHeightDp = 240,
            mode = WeekPeriodMode.MORNING,
        )
        assertEquals(
            listOf(WeekPeriod.MORNING, WeekPeriod.AFTERNOON, WeekPeriod.EVENING),
            manualMorning.blocks.map { it.period },
        )

        // Tall widget -> natural chronological order [MORNING, AFTERNOON, EVENING]
        val tall = buildWeekDisplayPlan(
            maxSession = 10,
            nowMinute = 19 * 60 + 30,
            isEnding = false,
            availableHeightDp = 520,
            mode = WeekPeriodMode.AUTO,
        )
        assertFalse(tall.isConstrained)
        assertEquals(WeekPeriodMode.ALL, tall.activeMode)
        assertEquals(
            listOf(WeekPeriod.MORNING, WeekPeriod.AFTERNOON, WeekPeriod.EVENING),
            tall.blocks.map { it.period },
        )
    }

    @Test
    fun weekDisplayPlanOmitsEveningWhenMaxSessionIs8() {
        val plan = buildWeekDisplayPlan(
            maxSession = 8,
            nowMinute = 19 * 60 + 30,
            isEnding = false,
            availableHeightDp = 240,
            mode = WeekPeriodMode.AUTO,
        )
        assertEquals(WeekPeriod.AFTERNOON, plan.currentPeriod)
        assertEquals(listOf(WeekPeriod.AFTERNOON, WeekPeriod.MORNING), plan.blocks.map { it.period })
    }
}
