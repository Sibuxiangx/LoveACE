package tech.loveace.appv3.widget

/** 日课表时间追踪结果 */
internal data class DayTrackResult(
    val targetIndex: Int,
    val activeIndex: Int?,
    val nextIndex: Int?,
)

/** 日课表展示条目（供 Glance LazyColumn 直接渲染） */
internal data class DayDisplayItem(
    val originalIndex: Int,
    val course: WidgetCourseEntry,
    val isActive: Boolean,
    val isNext: Boolean,
)

/** 日课表展示计划：空间不足时将已结束课程折叠、当前/下一节置顶在 index 0 */
internal data class DayDisplayPlan(
    val items: List<DayDisplayItem>,
    val collapsedPastCount: Int,
    val isConstrained: Boolean,
    val canToggleAll: Boolean,
    val showingAll: Boolean,
)

/** 学校 1..10 节作息对应的 3 个自然时段 */
internal enum class WeekPeriod(
    val key: String,
    val label: String,
    val startSession: Int,
    val endSession: Int,
) {
    MORNING("morning", "上午", 1, 4),
    AFTERNOON("afternoon", "下午", 5, 8),
    EVENING("evening", "晚上", 9, 10),
}

/** 周课表时段切换模式 */
internal enum class WeekPeriodMode(val key: String) {
    AUTO("auto"),
    ALL("all"),
    MORNING("morning"),
    AFTERNOON("afternoon"),
    EVENING("evening");

    companion object {
        fun fromKey(key: String?): WeekPeriodMode =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}

/** 周课表单个时段块（对应 Glance LazyColumn 的 1 个轻量 item） */
internal data class WeekPeriodBlock(
    val period: WeekPeriod,
    val startSession: Int,
    val endSession: Int,
    val isCurrent: Boolean,
) {
    val rowCount: Int get() = endSession - startSession + 1
}

/** 周课表展示计划：空间不足时将当前时段块置顶到 index 0，同时保留其余时段可向下滑动 */
internal data class WeekDisplayPlan(
    val blocks: List<WeekPeriodBlock>,
    val currentPeriod: WeekPeriod,
    val trackedSession: Int,
    val isConstrained: Boolean,
    val activeMode: WeekPeriodMode,
)

private const val DAY_HEADER_ESTIMATE_DP = 76
private const val DAY_CARD_ESTIMATE_DP = 64
private const val WEEK_HEADER_ESTIMATE_DP = 52
private const val WEEK_ROW_HEIGHT_DP = 34
private const val WEEK_SECTION_HEADER_DP = 18
private const val ENDING_FOOTER_ESTIMATE_DP = 16

/**
 * 计算日视图当前应追踪的课程行下标：
 * 1. 正在上课/考试的条目优先；
 * 2. 课间或首节课前定位到下一节待上条目（首节课前自然落在 0）；
 * 3. 今日全部结束后钳位到最后一节课。
 */
internal fun findDayTrackState(
    courses: List<WidgetCourseEntry>,
    nowMinute: Int,
): DayTrackResult {
    if (courses.isEmpty()) return DayTrackResult(targetIndex = 0, activeIndex = null, nextIndex = null)

    val timedEntries = courses.withIndex().filter { (_, c) ->
        !(c.startMinute == 0 && c.endMinute >= 24 * 60)
    }

    if (timedEntries.isNotEmpty()) {
        val active = timedEntries.firstOrNull { (_, c) ->
            nowMinute in c.startMinute until c.endMinute
        }
        if (active != null) {
            return DayTrackResult(targetIndex = active.index, activeIndex = active.index, nextIndex = null)
        }
        val upcoming = timedEntries.firstOrNull { (_, c) -> c.endMinute > nowMinute }
        if (upcoming != null) {
            return DayTrackResult(targetIndex = upcoming.index, activeIndex = null, nextIndex = upcoming.index)
        }
        return DayTrackResult(targetIndex = courses.lastIndex, activeIndex = null, nextIndex = null)
    }

    return DayTrackResult(targetIndex = 0, activeIndex = 0, nextIndex = null)
}

/**
 * 根据学校作息（全天 1..10 节）返回当前正在进行的节次，或下一节即将开始的节次。
 * 早于第 1 节返回 1；晚于最后 1 节钳位到 maxSession（不超过 10）。
 */
internal fun findCurrentOrUpcomingSession(
    nowMinute: Int,
    maxSession: Int,
): Int {
    val cappedMax = maxSession.coerceIn(1, MAX_WIDGET_SESSION)
    for (session in 1..cappedMax) {
        val endMin = sessionEndMinute(session) ?: continue
        if (endMin > nowMinute) return session
    }
    return cappedMax
}

internal fun findCurrentWeekPeriod(nowMinute: Int, maxSession: Int): WeekPeriod {
    val cappedMax = maxSession.coerceIn(1, MAX_WIDGET_SESSION)
    val session = findCurrentOrUpcomingSession(nowMinute, cappedMax)
    return when {
        session <= 4 -> WeekPeriod.MORNING
        session <= 8 || cappedMax <= 8 -> WeekPeriod.AFTERNOON
        else -> WeekPeriod.EVENING
    }
}

internal fun estimateDayRequiredHeightDp(courseCount: Int, isEnding: Boolean): Int {
    val footer = if (isEnding) ENDING_FOOTER_ESTIMATE_DP else 0
    return DAY_HEADER_ESTIMATE_DP + footer + courseCount.coerceAtLeast(0) * DAY_CARD_ESTIMATE_DP
}

internal fun estimateWeekRequiredHeightDp(maxSession: Int, isEnding: Boolean): Int {
    val cappedMax = maxSession.coerceIn(1, MAX_WIDGET_SESSION)
    val sectionCount = if (cappedMax > 8) 3 else 2
    val footer = if (isEnding) ENDING_FOOTER_ESTIMATE_DP else 0
    return WEEK_HEADER_ESTIMATE_DP + footer +
        cappedMax * WEEK_ROW_HEIGHT_DP +
        sectionCount * WEEK_SECTION_HEADER_DP
}

internal fun isHeightConstrained(availableHeightDp: Int?, requiredHeightDp: Int): Boolean {
    if (availableHeightDp == null || availableHeightDp <= 0) return true
    return availableHeightDp < requiredHeightDp
}

internal fun buildDayDisplayPlan(
    courses: List<WidgetCourseEntry>,
    nowMinute: Int,
    isEnding: Boolean,
    availableHeightDp: Int?,
    showAllOverride: Boolean = false,
): DayDisplayPlan {
    val track = findDayTrackState(courses, nowMinute)
    val constrained = isHeightConstrained(
        availableHeightDp = availableHeightDp,
        requiredHeightDp = estimateDayRequiredHeightDp(courses.size, isEnding),
    )
    val canToggleAll = constrained && track.targetIndex > 0
    val shouldCollapse = canToggleAll && !showAllOverride
    val startIndex = if (shouldCollapse) track.targetIndex else 0

    val items = courses.drop(startIndex).mapIndexed { offset, course ->
        val origIdx = startIndex + offset
        DayDisplayItem(
            originalIndex = origIdx,
            course = course,
            isActive = origIdx == track.activeIndex,
            isNext = origIdx == track.nextIndex,
        )
    }

    return DayDisplayPlan(
        items = items,
        collapsedPastCount = if (shouldCollapse) track.targetIndex else 0,
        isConstrained = constrained,
        canToggleAll = canToggleAll,
        showingAll = !shouldCollapse,
    )
}

internal fun buildWeekDisplayPlan(
    maxSession: Int,
    nowMinute: Int,
    isEnding: Boolean,
    availableHeightDp: Int?,
    mode: WeekPeriodMode = WeekPeriodMode.AUTO,
): WeekDisplayPlan {
    val cappedMax = maxSession.coerceIn(1, MAX_WIDGET_SESSION)
    val trackedSession = findCurrentOrUpcomingSession(nowMinute, cappedMax)
    val currentPeriod = findCurrentWeekPeriod(nowMinute, cappedMax)
    val constrained = isHeightConstrained(
        availableHeightDp = availableHeightDp,
        requiredHeightDp = estimateWeekRequiredHeightDp(cappedMax, isEnding),
    )

    val chronological = buildList {
        add(
            WeekPeriodBlock(
                period = WeekPeriod.MORNING,
                startSession = 1,
                endSession = minOf(4, cappedMax),
                isCurrent = currentPeriod == WeekPeriod.MORNING,
            )
        )
        if (cappedMax >= 5) {
            add(
                WeekPeriodBlock(
                    period = WeekPeriod.AFTERNOON,
                    startSession = 5,
                    endSession = minOf(8, cappedMax),
                    isCurrent = currentPeriod == WeekPeriod.AFTERNOON,
                )
            )
        }
        if (cappedMax >= 9) {
            add(
                WeekPeriodBlock(
                    period = WeekPeriod.EVENING,
                    startSession = 9,
                    endSession = minOf(10, cappedMax),
                    isCurrent = currentPeriod == WeekPeriod.EVENING,
                )
            )
        }
    }

    val effectiveMode = if (!constrained && mode == WeekPeriodMode.AUTO) {
        WeekPeriodMode.ALL
    } else {
        mode
    }

    val ordered = if (effectiveMode == WeekPeriodMode.ALL) {
        chronological
    } else {
        val leadPeriod = when (effectiveMode) {
            WeekPeriodMode.MORNING -> WeekPeriod.MORNING
            WeekPeriodMode.AFTERNOON -> WeekPeriod.AFTERNOON
            WeekPeriodMode.EVENING -> WeekPeriod.EVENING
            else -> currentPeriod
        }
        val leadIdx = chronological.indexOfFirst { it.period == leadPeriod }.takeIf { it >= 0 } ?: 0
        chronological.drop(leadIdx) + chronological.take(leadIdx)
    }

    return WeekDisplayPlan(
        blocks = ordered,
        currentPeriod = currentPeriod,
        trackedSession = trackedSession,
        isConstrained = constrained,
        activeMode = effectiveMode,
    )
}
