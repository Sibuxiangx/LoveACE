package tech.loveace.appv3.widget

import android.appwidget.AppWidgetManager
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.core.os.BundleCompat

/** 日课表时间追踪结果 */
internal data class DayTrackResult(
    val targetIndex: Int,
    val activeIndex: Int?,
    val nextIndex: Int?,
)

/** 日课表自动定位计划 */
internal data class DayScrollPlan(
    val targetIndex: Int,
    val shouldScroll: Boolean,
    val activeIndex: Int?,
    val nextIndex: Int?,
)

/** 周课表按连续节次分组的横向时间带（行高为 1..3 节，避免跨节课程块被拆断） */
internal data class WeekSessionBand(
    val startSession: Int,
    val endSession: Int,
) {
    val rowCount: Int get() = endSession - startSession + 1
}

/** 周课表自动定位计划 */
internal data class WeekScrollPlan(
    val targetBandIndex: Int,
    val targetSession: Int,
    val shouldScroll: Boolean,
)

private const val DAY_HEADER_ESTIMATE_DP = 72
private const val DAY_CARD_ESTIMATE_DP = 64
private const val WEEK_HEADER_ESTIMATE_DP = 46
private const val WEEK_ROW_HEIGHT_DP = 36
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

/**
 * 将 1..maxSession（最多 10 节）切分为高度为 1..3 节的连续时间带，
 * 保证 2~3 节连堂课完整留在同一行内、不会在 ListView 行边界被截断。
 */
internal fun buildWeekSessionBands(
    grid: Map<String, WidgetGridCell>,
    maxSession: Int,
): List<WeekSessionBand> {
    val cappedMax = maxSession.coerceIn(1, MAX_WIDGET_SESSION)
    val spans = grid.values
        .asSequence()
        .map { it.entry.sessionStart.coerceAtLeast(1) to it.entry.sessionEnd.coerceAtMost(cappedMax) }
        .filter { (s, e) -> e >= s && (e - s + 1) in 2..3 }
        .distinct()
        .toList()

    val bands = mutableListOf<WeekSessionBand>()
    var start = 1
    while (start <= cappedMax) {
        val hasCrossFromStart = spans.any { (cStart, cEnd) -> cStart <= start && cEnd >= start + 1 }
        val crossesNextBoundary = spans.any { (cStart, cEnd) -> cStart == start + 1 && cEnd > start + 1 }
        var end = if (start % 2 == 1 && !(!hasCrossFromStart && crossesNextBoundary)) {
            minOf(cappedMax, start + 1)
        } else {
            start
        }

        var changed = true
        while (changed) {
            changed = false
            for ((cStart, cEnd) in spans) {
                if (cStart in start..end && cEnd > end && (cEnd - start + 1) <= 3) {
                    end = cEnd
                    changed = true
                }
            }
        }
        bands.add(WeekSessionBand(start, end))
        start = end + 1
    }
    return bands
}

internal fun findTargetWeekBandIndex(
    bands: List<WeekSessionBand>,
    targetSession: Int,
): Int {
    if (bands.isEmpty()) return 0
    val idx = bands.indexOfFirst { targetSession in it.startSession..it.endSession }
    return when {
        idx >= 0 -> idx
        targetSession < bands.first().startSession -> 0
        else -> bands.lastIndex
    }
}

internal fun estimateDayRequiredHeightDp(courseCount: Int, isEnding: Boolean): Int {
    val footer = if (isEnding) ENDING_FOOTER_ESTIMATE_DP else 0
    return DAY_HEADER_ESTIMATE_DP + footer + courseCount.coerceAtLeast(0) * DAY_CARD_ESTIMATE_DP
}

internal fun estimateWeekRequiredHeightDp(maxSession: Int, isEnding: Boolean): Int {
    val footer = if (isEnding) ENDING_FOOTER_ESTIMATE_DP else 0
    return WEEK_HEADER_ESTIMATE_DP + footer + maxSession.coerceIn(1, MAX_WIDGET_SESSION) * WEEK_ROW_HEIGHT_DP
}

internal fun isHeightConstrained(availableHeightDp: Int?, requiredHeightDp: Int): Boolean {
    if (availableHeightDp == null) return true
    return availableHeightDp < requiredHeightDp
}

internal fun computeDayScrollPlan(
    courses: List<WidgetCourseEntry>,
    nowMinute: Int,
    isEnding: Boolean,
    availableHeightDp: Int?,
): DayScrollPlan {
    val track = findDayTrackState(courses, nowMinute)
    val constrained = isHeightConstrained(
        availableHeightDp = availableHeightDp,
        requiredHeightDp = estimateDayRequiredHeightDp(courses.size, isEnding),
    )
    return DayScrollPlan(
        targetIndex = if (constrained) track.targetIndex else 0,
        shouldScroll = constrained && track.targetIndex > 0,
        activeIndex = track.activeIndex,
        nextIndex = track.nextIndex,
    )
}

internal fun computeWeekScrollPlan(
    bands: List<WeekSessionBand>,
    maxSession: Int,
    nowMinute: Int,
    isEnding: Boolean,
    availableHeightDp: Int?,
): WeekScrollPlan {
    val targetSession = findCurrentOrUpcomingSession(nowMinute, maxSession)
    val bandIdx = findTargetWeekBandIndex(bands, targetSession)
    val constrained = isHeightConstrained(
        availableHeightDp = availableHeightDp,
        requiredHeightDp = estimateWeekRequiredHeightDp(maxSession, isEnding),
    )
    return WeekScrollPlan(
        targetBandIndex = if (constrained) bandIdx else 0,
        targetSession = targetSession,
        shouldScroll = constrained && bandIdx > 0,
    )
}

/**
 * 从 AppWidget options 中提取当前方向下可用高度（dp）。
 * 竖屏时高度对应 MAX_HEIGHT（横屏对应 MIN_HEIGHT），未上报尺寸时返回 null。
 */
internal fun resolveWidgetHeightDp(options: Bundle?, isLandscape: Boolean): Int? {
    if (options == null) return null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val sizes = BundleCompat.getParcelableArrayList(
            options,
            AppWidgetManager.OPTION_APPWIDGET_SIZES,
            SizeF::class.java,
        )
        if (!sizes.isNullOrEmpty()) {
            val picked = if (isLandscape) {
                sizes.filter { it.width >= it.height }.minByOrNull { it.height }
                    ?: sizes.minByOrNull { it.height }
            } else {
                sizes.filter { it.height >= it.width }.maxByOrNull { it.height }
                    ?: sizes.maxByOrNull { it.height }
            }
            val height = picked?.height?.toInt() ?: 0
            if (height > 0) return height
        }
    }
    val primaryKey = if (isLandscape) {
        AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
    } else {
        AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
    }
    val fallbackKey = if (isLandscape) {
        AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
    } else {
        AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
    }
    val primary = options.getInt(primaryKey, 0)
    if (primary > 0) return primary
    val fallback = options.getInt(fallbackKey, 0)
    return fallback.takeIf { it > 0 }
}
