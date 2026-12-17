package tech.loveace.appv3.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import tech.loveace.appv3.R

private const val REQUEST_CODE_WEEK_ROOT = 2001
private const val REQUEST_CODE_WEEK_LIST = 2002

private val WEEK_WD_TODAY_IDS = intArrayOf(
    R.id.week_wd_today_0, R.id.week_wd_today_1, R.id.week_wd_today_2,
    R.id.week_wd_today_3, R.id.week_wd_today_4, R.id.week_wd_today_5, R.id.week_wd_today_6,
)

private val WEEK_WD_NORMAL_IDS = intArrayOf(
    R.id.week_wd_normal_0, R.id.week_wd_normal_1, R.id.week_wd_normal_2,
    R.id.week_wd_normal_3, R.id.week_wd_normal_4, R.id.week_wd_normal_5, R.id.week_wd_normal_6,
)

private val SESSION_BG_IDS = intArrayOf(R.id.wb_ses_bg_0, R.id.wb_ses_bg_1, R.id.wb_ses_bg_2)
private val SESSION_TEXT_IDS = intArrayOf(R.id.wb_ses_0, R.id.wb_ses_1, R.id.wb_ses_2)

private data class WeekCellIds(
    val card: Int,
    val accent: Int,
    val title: Int,
    val sub: Int,
    val teacher: Int = 0,
)

private data class WeekDayColumnIds(
    val slot0: WeekCellIds,
    val slot1: WeekCellIds,
    val slot2: WeekCellIds,
    val top2: WeekCellIds,
    val bot2: WeekCellIds,
    val span3: WeekCellIds,
)

private val WEEK_DAY_COLUMNS = arrayOf(
    WeekDayColumnIds(
        slot0 = WeekCellIds(R.id.wb_d1_slot0_card, R.id.wb_d1_slot0_accent, R.id.wb_d1_slot0_title, R.id.wb_d1_slot0_sub),
        slot1 = WeekCellIds(R.id.wb_d1_slot1_card, R.id.wb_d1_slot1_accent, R.id.wb_d1_slot1_title, R.id.wb_d1_slot1_sub),
        slot2 = WeekCellIds(R.id.wb_d1_slot2_card, R.id.wb_d1_slot2_accent, R.id.wb_d1_slot2_title, R.id.wb_d1_slot2_sub),
        top2 = WeekCellIds(R.id.wb_d1_top2_card, R.id.wb_d1_top2_accent, R.id.wb_d1_top2_title, R.id.wb_d1_top2_sub, R.id.wb_d1_top2_teacher),
        bot2 = WeekCellIds(R.id.wb_d1_bot2_card, R.id.wb_d1_bot2_accent, R.id.wb_d1_bot2_title, R.id.wb_d1_bot2_sub, R.id.wb_d1_bot2_teacher),
        span3 = WeekCellIds(R.id.wb_d1_span3_card, R.id.wb_d1_span3_accent, R.id.wb_d1_span3_title, R.id.wb_d1_span3_sub, R.id.wb_d1_span3_teacher),
    ),
    WeekDayColumnIds(
        slot0 = WeekCellIds(R.id.wb_d2_slot0_card, R.id.wb_d2_slot0_accent, R.id.wb_d2_slot0_title, R.id.wb_d2_slot0_sub),
        slot1 = WeekCellIds(R.id.wb_d2_slot1_card, R.id.wb_d2_slot1_accent, R.id.wb_d2_slot1_title, R.id.wb_d2_slot1_sub),
        slot2 = WeekCellIds(R.id.wb_d2_slot2_card, R.id.wb_d2_slot2_accent, R.id.wb_d2_slot2_title, R.id.wb_d2_slot2_sub),
        top2 = WeekCellIds(R.id.wb_d2_top2_card, R.id.wb_d2_top2_accent, R.id.wb_d2_top2_title, R.id.wb_d2_top2_sub, R.id.wb_d2_top2_teacher),
        bot2 = WeekCellIds(R.id.wb_d2_bot2_card, R.id.wb_d2_bot2_accent, R.id.wb_d2_bot2_title, R.id.wb_d2_bot2_sub, R.id.wb_d2_bot2_teacher),
        span3 = WeekCellIds(R.id.wb_d2_span3_card, R.id.wb_d2_span3_accent, R.id.wb_d2_span3_title, R.id.wb_d2_span3_sub, R.id.wb_d2_span3_teacher),
    ),
    WeekDayColumnIds(
        slot0 = WeekCellIds(R.id.wb_d3_slot0_card, R.id.wb_d3_slot0_accent, R.id.wb_d3_slot0_title, R.id.wb_d3_slot0_sub),
        slot1 = WeekCellIds(R.id.wb_d3_slot1_card, R.id.wb_d3_slot1_accent, R.id.wb_d3_slot1_title, R.id.wb_d3_slot1_sub),
        slot2 = WeekCellIds(R.id.wb_d3_slot2_card, R.id.wb_d3_slot2_accent, R.id.wb_d3_slot2_title, R.id.wb_d3_slot2_sub),
        top2 = WeekCellIds(R.id.wb_d3_top2_card, R.id.wb_d3_top2_accent, R.id.wb_d3_top2_title, R.id.wb_d3_top2_sub, R.id.wb_d3_top2_teacher),
        bot2 = WeekCellIds(R.id.wb_d3_bot2_card, R.id.wb_d3_bot2_accent, R.id.wb_d3_bot2_title, R.id.wb_d3_bot2_sub, R.id.wb_d3_bot2_teacher),
        span3 = WeekCellIds(R.id.wb_d3_span3_card, R.id.wb_d3_span3_accent, R.id.wb_d3_span3_title, R.id.wb_d3_span3_sub, R.id.wb_d3_span3_teacher),
    ),
    WeekDayColumnIds(
        slot0 = WeekCellIds(R.id.wb_d4_slot0_card, R.id.wb_d4_slot0_accent, R.id.wb_d4_slot0_title, R.id.wb_d4_slot0_sub),
        slot1 = WeekCellIds(R.id.wb_d4_slot1_card, R.id.wb_d4_slot1_accent, R.id.wb_d4_slot1_title, R.id.wb_d4_slot1_sub),
        slot2 = WeekCellIds(R.id.wb_d4_slot2_card, R.id.wb_d4_slot2_accent, R.id.wb_d4_slot2_title, R.id.wb_d4_slot2_sub),
        top2 = WeekCellIds(R.id.wb_d4_top2_card, R.id.wb_d4_top2_accent, R.id.wb_d4_top2_title, R.id.wb_d4_top2_sub, R.id.wb_d4_top2_teacher),
        bot2 = WeekCellIds(R.id.wb_d4_bot2_card, R.id.wb_d4_bot2_accent, R.id.wb_d4_bot2_title, R.id.wb_d4_bot2_sub, R.id.wb_d4_bot2_teacher),
        span3 = WeekCellIds(R.id.wb_d4_span3_card, R.id.wb_d4_span3_accent, R.id.wb_d4_span3_title, R.id.wb_d4_span3_sub, R.id.wb_d4_span3_teacher),
    ),
    WeekDayColumnIds(
        slot0 = WeekCellIds(R.id.wb_d5_slot0_card, R.id.wb_d5_slot0_accent, R.id.wb_d5_slot0_title, R.id.wb_d5_slot0_sub),
        slot1 = WeekCellIds(R.id.wb_d5_slot1_card, R.id.wb_d5_slot1_accent, R.id.wb_d5_slot1_title, R.id.wb_d5_slot1_sub),
        slot2 = WeekCellIds(R.id.wb_d5_slot2_card, R.id.wb_d5_slot2_accent, R.id.wb_d5_slot2_title, R.id.wb_d5_slot2_sub),
        top2 = WeekCellIds(R.id.wb_d5_top2_card, R.id.wb_d5_top2_accent, R.id.wb_d5_top2_title, R.id.wb_d5_top2_sub, R.id.wb_d5_top2_teacher),
        bot2 = WeekCellIds(R.id.wb_d5_bot2_card, R.id.wb_d5_bot2_accent, R.id.wb_d5_bot2_title, R.id.wb_d5_bot2_sub, R.id.wb_d5_bot2_teacher),
        span3 = WeekCellIds(R.id.wb_d5_span3_card, R.id.wb_d5_span3_accent, R.id.wb_d5_span3_title, R.id.wb_d5_span3_sub, R.id.wb_d5_span3_teacher),
    ),
    WeekDayColumnIds(
        slot0 = WeekCellIds(R.id.wb_d6_slot0_card, R.id.wb_d6_slot0_accent, R.id.wb_d6_slot0_title, R.id.wb_d6_slot0_sub),
        slot1 = WeekCellIds(R.id.wb_d6_slot1_card, R.id.wb_d6_slot1_accent, R.id.wb_d6_slot1_title, R.id.wb_d6_slot1_sub),
        slot2 = WeekCellIds(R.id.wb_d6_slot2_card, R.id.wb_d6_slot2_accent, R.id.wb_d6_slot2_title, R.id.wb_d6_slot2_sub),
        top2 = WeekCellIds(R.id.wb_d6_top2_card, R.id.wb_d6_top2_accent, R.id.wb_d6_top2_title, R.id.wb_d6_top2_sub, R.id.wb_d6_top2_teacher),
        bot2 = WeekCellIds(R.id.wb_d6_bot2_card, R.id.wb_d6_bot2_accent, R.id.wb_d6_bot2_title, R.id.wb_d6_bot2_sub, R.id.wb_d6_bot2_teacher),
        span3 = WeekCellIds(R.id.wb_d6_span3_card, R.id.wb_d6_span3_accent, R.id.wb_d6_span3_title, R.id.wb_d6_span3_sub, R.id.wb_d6_span3_teacher),
    ),
    WeekDayColumnIds(
        slot0 = WeekCellIds(R.id.wb_d7_slot0_card, R.id.wb_d7_slot0_accent, R.id.wb_d7_slot0_title, R.id.wb_d7_slot0_sub),
        slot1 = WeekCellIds(R.id.wb_d7_slot1_card, R.id.wb_d7_slot1_accent, R.id.wb_d7_slot1_title, R.id.wb_d7_slot1_sub),
        slot2 = WeekCellIds(R.id.wb_d7_slot2_card, R.id.wb_d7_slot2_accent, R.id.wb_d7_slot2_title, R.id.wb_d7_slot2_sub),
        top2 = WeekCellIds(R.id.wb_d7_top2_card, R.id.wb_d7_top2_accent, R.id.wb_d7_top2_title, R.id.wb_d7_top2_sub, R.id.wb_d7_top2_teacher),
        bot2 = WeekCellIds(R.id.wb_d7_bot2_card, R.id.wb_d7_bot2_accent, R.id.wb_d7_bot2_title, R.id.wb_d7_bot2_sub, R.id.wb_d7_bot2_teacher),
        span3 = WeekCellIds(R.id.wb_d7_span3_card, R.id.wb_d7_span3_accent, R.id.wb_d7_span3_title, R.id.wb_d7_span3_sub, R.id.wb_d7_span3_teacher),
    ),
)

private data class WeekGridModel(
    val semesterName: String,
    val currentWeek: Int,
    val totalWeeks: Int,
    val dayOfWeek: Int,
    val dateText: String,
    val weekDays: List<WeekDayInfo>,
    val isEnding: Boolean,
    val weekCourses: Map<Int, List<WidgetCourseEntry>>,
    val hasCourseData: Boolean,
)

object SemesterWeekWidget {

    fun hasWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return manager.getAppWidgetIds(ComponentName(context, SemesterWeekWidgetReceiver::class.java)).isNotEmpty()
    }

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, SemesterWeekWidgetReceiver::class.java))
        if (ids.isEmpty()) return
        val state = safeFetchWidgetState(context)
        val nowMinute = currentMinuteOfDay()
        val commands = ids.toList().mapNotNull { id ->
            val options = manager.getAppWidgetOptions(id)
            buildAndCommit(context, manager, id, options, state, nowMinute)
        }
        WidgetScrollScheduler.scheduleScrolls(context, manager, commands)
    }

    internal fun buildAndCommit(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        options: Bundle,
        state: WidgetState = safeFetchWidgetState(context),
        nowMinute: Int = currentMinuteOfDay(),
    ): Pair<WidgetScrollCommand, Long>? {
        val views = RemoteViews(context.packageName, R.layout.widget_semester_week)
        views.setOnClickPendingIntent(android.R.id.background, buildRootClickPendingIntent(context, REQUEST_CODE_WEEK_ROOT))
        views.setPendingIntentTemplate(R.id.week_band_list, buildListTemplatePendingIntent(context, REQUEST_CODE_WEEK_LIST))

        var hasList = false
        var scrollPlan = WeekScrollPlan(targetBandIndex = 0, targetSession = 1, shouldScroll = false)

        val gridModel = state.toWeekGridModel()
        when {
            gridModel != null -> {
                val grid = buildWidgetGrid(gridModel.weekCourses)
                if (!gridModel.hasCourseData && grid.isEmpty()) {
                    views.setViewVisibility(R.id.week_header_container, View.GONE)
                    views.setViewVisibility(R.id.week_ending_footer, View.GONE)
                    showStatusView(
                        context = context,
                        views = views,
                        icon = "📚",
                        title = "点击进入课程表",
                        subtitle = "尚未加载课程数据",
                        subtitleColorRes = R.color.widget_on_surface_variant,
                    )
                } else {
                    hasList = true
                    views.setViewVisibility(R.id.week_header_container, View.VISIBLE)
                    views.setTextViewText(R.id.week_number_text, "第${gridModel.currentWeek}周")
                    views.setTextViewText(R.id.week_date_text, gridModel.dateText)
                    views.setTextViewText(R.id.week_semester_text, gridModel.semesterName)
                    bindWeekdayIndicators(context, views, gridModel.weekDays, WEEK_WD_TODAY_IDS, WEEK_WD_NORMAL_IDS)
                    bindEndingFooter(views, gridModel.isEnding, gridModel.currentWeek, gridModel.totalWeeks)

                    val maxSession = widgetGridMaxSession(grid)
                    val bands = buildWeekSessionBands(grid, maxSession)
                    val availableHeightDp = resolveWidgetHeightDp(options, isLandscapeOrientation(context))
                    scrollPlan = computeWeekScrollPlan(
                        bands = bands,
                        maxSession = maxSession,
                        nowMinute = nowMinute,
                        isEnding = gridModel.isEnding,
                        availableHeightDp = availableHeightDp,
                    )

                    val items = buildWeekBandItems(
                        context = context,
                        bands = bands,
                        grid = grid,
                        todayDow = gridModel.dayOfWeek,
                        trackedSession = scrollPlan.targetSession,
                    )
                    views.setViewVisibility(R.id.week_band_list, View.VISIBLE)
                    views.setViewVisibility(R.id.week_status_container, View.GONE)
                    attachCollectionAdapter(
                        context = context,
                        views = views,
                        appWidgetId = appWidgetId,
                        listViewId = R.id.week_band_list,
                        widgetKind = TimetableRemoteViewsService.KIND_WEEK,
                        items = items,
                        viewTypeCount = 3,
                    )
                }
            }

            state is WidgetState.Vacation -> {
                views.setViewVisibility(R.id.week_header_container, View.GONE)
                views.setViewVisibility(R.id.week_ending_footer, View.GONE)
                val subtitle = if (state.nextSemesterName != null && state.daysUntilStart != null) {
                    "${state.daysUntilStart} 天后开学"
                } else {
                    null
                }
                val extra = if (state.nextSemesterName != null && state.daysUntilStart != null) {
                    state.nextSemesterName
                } else {
                    null
                }
                showStatusView(
                    context = context,
                    views = views,
                    icon = "🏖️",
                    title = "假期中",
                    subtitle = subtitle,
                    subtitleColorRes = R.color.widget_primary,
                    extra = extra,
                )
                state.nextExam?.let { exam ->
                    views.setTextViewText(R.id.week_next_label, "下一场考试")
                    views.setViewVisibility(R.id.week_next_label, View.VISIBLE)
                    views.setViewVisibility(R.id.week_exam_card, View.VISIBLE)
                    bindExamCard(
                        views = views,
                        exam = exam,
                        nameId = R.id.week_exam_name,
                        dateTimeId = R.id.week_exam_datetime,
                        locationId = R.id.week_exam_location,
                        daysId = R.id.week_exam_days,
                    )
                }
            }

            state is WidgetState.ExamWeek -> {
                views.setViewVisibility(R.id.week_header_container, View.GONE)
                views.setViewVisibility(R.id.week_ending_footer, View.GONE)
                showStatusView(context = context, views = views, icon = "📝", title = "考试周")
                views.setTextViewText(R.id.week_next_label, "下一场考试")
                views.setViewVisibility(R.id.week_next_label, View.VISIBLE)
                views.setViewVisibility(R.id.week_exam_card, View.VISIBLE)
                bindExamCard(
                    views = views,
                    exam = state.nextExam,
                    nameId = R.id.week_exam_name,
                    dateTimeId = R.id.week_exam_datetime,
                    locationId = R.id.week_exam_location,
                    daysId = R.id.week_exam_days,
                )
            }

            state is WidgetState.NoCache || state is WidgetState.NotLoggedIn -> {
                views.setViewVisibility(R.id.week_header_container, View.GONE)
                views.setViewVisibility(R.id.week_ending_footer, View.GONE)
                showStatusView(
                    context = context,
                    views = views,
                    icon = "📚",
                    title = "等待数据同步",
                    subtitle = "点击打开 App 加载课表",
                    subtitleColorRes = R.color.widget_on_surface_variant,
                )
            }

            else -> {
                views.setViewVisibility(R.id.week_header_container, View.GONE)
                views.setViewVisibility(R.id.week_ending_footer, View.GONE)
                showStatusView(
                    context = context,
                    views = views,
                    icon = "⚠️",
                    title = "加载失败",
                    subtitle = "点击重试",
                    subtitleColorRes = R.color.widget_on_surface_variant,
                )
            }
        }

        return commitWidgetUpdate(
            context = context,
            appWidgetManager = appWidgetManager,
            appWidgetId = appWidgetId,
            layoutResId = R.layout.widget_semester_week,
            listViewId = R.id.week_band_list,
            views = views,
            hasCollection = hasList,
            shouldScroll = scrollPlan.shouldScroll,
            targetPosition = scrollPlan.targetBandIndex,
        )
    }

    private fun bindEndingFooter(views: RemoteViews, isEnding: Boolean, currentWeek: Int, totalWeeks: Int) {
        if (isEnding) {
            views.setTextViewText(R.id.week_ending_footer, "第${currentWeek}/${totalWeeks}周 · 学期即将结束")
            views.setViewVisibility(R.id.week_ending_footer, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.week_ending_footer, View.GONE)
        }
    }

    private fun showStatusView(
        context: Context,
        views: RemoteViews,
        icon: String,
        title: String,
        subtitle: String? = null,
        subtitleColorRes: Int = R.color.widget_on_surface_variant,
        extra: String? = null,
    ) {
        views.setViewVisibility(R.id.week_band_list, View.GONE)
        views.setViewVisibility(R.id.week_status_container, View.VISIBLE)
        views.setTextViewText(R.id.week_status_icon, icon)
        views.setTextViewText(R.id.week_status_title, title)
        if (subtitle != null) {
            views.setTextViewText(R.id.week_status_subtitle, subtitle)
            views.setTextColorRes(context, R.id.week_status_subtitle, subtitleColorRes)
            views.setViewVisibility(R.id.week_status_subtitle, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.week_status_subtitle, View.GONE)
        }
        if (extra != null) {
            views.setTextViewText(R.id.week_status_extra, extra)
            views.setViewVisibility(R.id.week_status_extra, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.week_status_extra, View.GONE)
        }
        views.setViewVisibility(R.id.week_next_label, View.GONE)
        views.setViewVisibility(R.id.week_exam_card, View.GONE)
    }
}

private fun WidgetState.toWeekGridModel(): WeekGridModel? = when (this) {
    is WidgetState.InSession -> WeekGridModel(
        semesterName = semesterName,
        currentWeek = currentWeek,
        totalWeeks = totalWeeks,
        dayOfWeek = dayOfWeek,
        dateText = dateText,
        weekDays = weekDays,
        isEnding = isEnding,
        weekCourses = weekCourses,
        hasCourseData = hasCourseData,
    )
    is WidgetState.NoCourseToday -> WeekGridModel(
        semesterName = semesterName,
        currentWeek = currentWeek,
        totalWeeks = totalWeeks,
        dayOfWeek = dayOfWeek,
        dateText = dateText,
        weekDays = weekDays,
        isEnding = isEnding,
        weekCourses = weekCourses,
        hasCourseData = true,
    )
    else -> null
}

internal fun buildWeekItemsFromState(context: Context, state: WidgetState): List<Pair<Long, RemoteViews>> {
    val gridModel = state.toWeekGridModel() ?: return emptyList()
    val grid = buildWidgetGrid(gridModel.weekCourses)
    if (!gridModel.hasCourseData && grid.isEmpty()) return emptyList()
    val maxSession = widgetGridMaxSession(grid)
    val bands = buildWeekSessionBands(grid, maxSession)
    val trackedSession = findCurrentOrUpcomingSession(currentMinuteOfDay(), maxSession)
    return buildWeekBandItems(
        context = context,
        bands = bands,
        grid = grid,
        todayDow = gridModel.dayOfWeek,
        trackedSession = trackedSession,
    )
}

internal fun buildWeekBandItems(
    context: Context,
    bands: List<WeekSessionBand>,
    grid: Map<String, WidgetGridCell>,
    todayDow: Int,
    trackedSession: Int,
): List<Pair<Long, RemoteViews>> {
    val fillIn = buildRowFillInIntent()
    return bands.map { band ->
        val layoutId = when (band.rowCount) {
            1 -> R.layout.widget_week_band_1
            2 -> R.layout.widget_week_band_2
            else -> R.layout.widget_week_band_3
        }
        val rv = RemoteViews(context.packageName, layoutId)
        rv.setOnClickFillInIntent(R.id.wb_root, fillIn)

        for (offset in 0 until band.rowCount) {
            val session = band.startSession + offset
            val isTracked = session == trackedSession
            rv.setTextViewText(SESSION_TEXT_IDS[offset], "$session")
            rv.setTextColorRes(
                context,
                SESSION_TEXT_IDS[offset],
                if (isTracked) R.color.widget_primary else R.color.widget_on_surface_variant,
            )
            rv.setInt(
                SESSION_BG_IDS[offset],
                "setBackgroundResource",
                if (isTracked) R.drawable.widget_active_session_bg else android.R.color.transparent,
            )
        }

        for (day in 1..7) {
            val col = WEEK_DAY_COLUMNS[day - 1]
            val isToday = day == todayDow
            when (band.rowCount) {
                1 -> bindBand1Day(context, rv, col, grid, day, band, isToday)
                2 -> bindBand2Day(context, rv, col, grid, day, band, isToday)
                else -> bindBand3Day(context, rv, col, grid, day, band, isToday)
            }
        }

        band.startSession.toLong() to rv
    }
}

private fun cellStartSpan(
    grid: Map<String, WidgetGridCell>,
    day: Int,
    session: Int,
    band: WeekSessionBand,
): Pair<WidgetGridCell, Int>? {
    val cell = grid["$day-$session"] ?: return null
    val startsHere = cell.entry.sessionStart == session ||
        (session == band.startSession && cell.entry.sessionStart < band.startSession)
    if (!startsHere) return null
    val endInBand = minOf(cell.entry.sessionEnd, band.endSession)
    val span = (endInBand - session + 1).coerceIn(1, band.endSession - session + 1)
    return cell to span
}

private fun bindBand1Day(
    context: Context,
    rv: RemoteViews,
    col: WeekDayColumnIds,
    grid: Map<String, WidgetGridCell>,
    day: Int,
    band: WeekSessionBand,
    isToday: Boolean,
) {
    val hit = cellStartSpan(grid, day, band.startSession, band)
    bindSlotCell(context, rv, col.slot0, hit?.first, isToday, multiRow = false)
}

private fun bindBand2Day(
    context: Context,
    rv: RemoteViews,
    col: WeekDayColumnIds,
    grid: Map<String, WidgetGridCell>,
    day: Int,
    band: WeekSessionBand,
    isToday: Boolean,
) {
    val s0 = band.startSession
    val s1 = s0 + 1
    val hit0 = cellStartSpan(grid, day, s0, band)
    if (hit0 != null && hit0.second >= 2) {
        rv.setViewVisibility(col.top2.card, View.VISIBLE)
        rv.setViewVisibility(col.slot0.card, View.GONE)
        rv.setViewVisibility(col.slot1.card, View.GONE)
        bindSlotCell(context, rv, col.top2, hit0.first, isToday, multiRow = true)
    } else {
        rv.setViewVisibility(col.top2.card, View.GONE)
        rv.setViewVisibility(col.slot0.card, View.VISIBLE)
        rv.setViewVisibility(col.slot1.card, View.VISIBLE)
        bindSlotCell(context, rv, col.slot0, hit0?.first, isToday, multiRow = false)
        val hit1 = cellStartSpan(grid, day, s1, band)
        bindSlotCell(context, rv, col.slot1, hit1?.first, isToday, multiRow = false)
    }
}

private fun bindBand3Day(
    context: Context,
    rv: RemoteViews,
    col: WeekDayColumnIds,
    grid: Map<String, WidgetGridCell>,
    day: Int,
    band: WeekSessionBand,
    isToday: Boolean,
) {
    val s0 = band.startSession
    val s1 = s0 + 1
    val s2 = s0 + 2
    val hit0 = cellStartSpan(grid, day, s0, band)
    when {
        hit0 != null && hit0.second >= 3 -> {
            rv.setViewVisibility(col.span3.card, View.VISIBLE)
            rv.setViewVisibility(col.top2.card, View.GONE)
            rv.setViewVisibility(col.bot2.card, View.GONE)
            rv.setViewVisibility(col.slot0.card, View.GONE)
            rv.setViewVisibility(col.slot1.card, View.GONE)
            rv.setViewVisibility(col.slot2.card, View.GONE)
            bindSlotCell(context, rv, col.span3, hit0.first, isToday, multiRow = true)
        }
        hit0 != null && hit0.second == 2 -> {
            rv.setViewVisibility(col.span3.card, View.GONE)
            rv.setViewVisibility(col.top2.card, View.VISIBLE)
            rv.setViewVisibility(col.bot2.card, View.GONE)
            rv.setViewVisibility(col.slot0.card, View.GONE)
            rv.setViewVisibility(col.slot1.card, View.GONE)
            rv.setViewVisibility(col.slot2.card, View.VISIBLE)
            bindSlotCell(context, rv, col.top2, hit0.first, isToday, multiRow = true)
            val hit2 = cellStartSpan(grid, day, s2, band)
            bindSlotCell(context, rv, col.slot2, hit2?.first, isToday, multiRow = false)
        }
        else -> {
            rv.setViewVisibility(col.span3.card, View.GONE)
            rv.setViewVisibility(col.top2.card, View.GONE)
            rv.setViewVisibility(col.slot0.card, View.VISIBLE)
            bindSlotCell(context, rv, col.slot0, hit0?.first, isToday, multiRow = false)

            val hit1 = cellStartSpan(grid, day, s1, band)
            if (hit1 != null && hit1.second >= 2) {
                rv.setViewVisibility(col.bot2.card, View.VISIBLE)
                rv.setViewVisibility(col.slot1.card, View.GONE)
                rv.setViewVisibility(col.slot2.card, View.GONE)
                bindSlotCell(context, rv, col.bot2, hit1.first, isToday, multiRow = true)
            } else {
                rv.setViewVisibility(col.bot2.card, View.GONE)
                rv.setViewVisibility(col.slot1.card, View.VISIBLE)
                rv.setViewVisibility(col.slot2.card, View.VISIBLE)
                bindSlotCell(context, rv, col.slot1, hit1?.first, isToday, multiRow = false)
                val hit2 = cellStartSpan(grid, day, s2, band)
                bindSlotCell(context, rv, col.slot2, hit2?.first, isToday, multiRow = false)
            }
        }
    }
}

private fun bindSlotCell(
    context: Context,
    rv: RemoteViews,
    ids: WeekCellIds,
    cell: WidgetGridCell?,
    isToday: Boolean,
    multiRow: Boolean,
) {
    if (cell == null) {
        rv.setInt(
            ids.card,
            "setBackgroundResource",
            if (isToday) R.drawable.widget_today_col_bg else android.R.color.transparent,
        )
        rv.setViewVisibility(ids.accent, View.GONE)
        rv.setViewVisibility(ids.title, View.GONE)
        rv.setViewVisibility(ids.sub, View.GONE)
        if (ids.teacher != 0) rv.setViewVisibility(ids.teacher, View.GONE)
        return
    }

    val entry = cell.entry
    val palette = paletteResources(entry)
    rv.setInt(ids.card, "setBackgroundResource", palette.cardBg)
    rv.setInt(ids.accent, "setBackgroundResource", palette.accentBg)
    rv.setViewVisibility(ids.accent, View.VISIBLE)

    rv.setTextViewText(ids.title, entry.courseName)
    rv.setTextColorRes(context, ids.title, palette.textColor)
    rv.setViewVisibility(ids.title, View.VISIBLE)

    val subText = if (multiRow) {
        entry.location
    } else {
        entry.location.ifEmpty { entry.teacherName }
    }
    if (subText.isNotEmpty()) {
        rv.setTextViewText(ids.sub, subText)
        rv.setTextColorRes(context, ids.sub, palette.textColor)
        rv.setViewVisibility(ids.sub, View.VISIBLE)
    } else {
        rv.setViewVisibility(ids.sub, View.GONE)
    }

    if (ids.teacher != 0) {
        if (entry.teacherName.isNotEmpty()) {
            rv.setTextViewText(ids.teacher, entry.teacherName)
            rv.setTextColorRes(context, ids.teacher, palette.textColor)
            rv.setViewVisibility(ids.teacher, View.VISIBLE)
        } else {
            rv.setViewVisibility(ids.teacher, View.GONE)
        }
    }
}

class SemesterWeekWidgetReceiver : BaseTimetableWidgetProvider() {
    internal override fun buildAndCommitUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        options: Bundle,
    ): Pair<WidgetScrollCommand, Long>? =
        SemesterWeekWidget.buildAndCommit(context, appWidgetManager, appWidgetId, options)
}
