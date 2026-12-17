package tech.loveace.appv3.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import tech.loveace.appv3.R

private const val REQUEST_CODE_DAY_ROOT = 1001
private const val REQUEST_CODE_DAY_LIST = 1002

private val DAY_WD_TODAY_IDS = intArrayOf(
    R.id.day_wd_today_0, R.id.day_wd_today_1, R.id.day_wd_today_2,
    R.id.day_wd_today_3, R.id.day_wd_today_4, R.id.day_wd_today_5, R.id.day_wd_today_6,
)

private val DAY_WD_NORMAL_IDS = intArrayOf(
    R.id.day_wd_normal_0, R.id.day_wd_normal_1, R.id.day_wd_normal_2,
    R.id.day_wd_normal_3, R.id.day_wd_normal_4, R.id.day_wd_normal_5, R.id.day_wd_normal_6,
)

object SemesterDayWidget {

    fun hasWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return manager.getAppWidgetIds(ComponentName(context, SemesterDayWidgetReceiver::class.java)).isNotEmpty()
    }

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, SemesterDayWidgetReceiver::class.java))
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
        val views = RemoteViews(context.packageName, R.layout.widget_semester_day)
        views.setOnClickPendingIntent(android.R.id.background, buildRootClickPendingIntent(context, REQUEST_CODE_DAY_ROOT))
        views.setPendingIntentTemplate(R.id.day_course_list, buildListTemplatePendingIntent(context, REQUEST_CODE_DAY_LIST))

        var hasList = false
        var scrollPlan = DayScrollPlan(targetIndex = 0, shouldScroll = false, activeIndex = null, nextIndex = null)

        when (state) {
            is WidgetState.InSession -> {
                bindHeader(context, views, state.currentWeek, state.dayOfWeekText, state.dateText, state.todayCourses.size, state.weekDays)
                bindEndingFooter(views, state.isEnding, state.currentWeek, state.totalWeeks)

                if (state.todayCourses.isEmpty()) {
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
                    val availableHeightDp = resolveWidgetHeightDp(options, isLandscapeOrientation(context))
                    scrollPlan = computeDayScrollPlan(
                        courses = state.todayCourses,
                        nowMinute = nowMinute,
                        isEnding = state.isEnding,
                        availableHeightDp = availableHeightDp,
                    )
                    val items = buildDayCourseItems(context, state.todayCourses, scrollPlan.activeIndex, scrollPlan.nextIndex)
                    views.setViewVisibility(R.id.day_course_list, View.VISIBLE)
                    views.setViewVisibility(R.id.day_status_container, View.GONE)
                    attachCollectionAdapter(
                        context = context,
                        views = views,
                        appWidgetId = appWidgetId,
                        listViewId = R.id.day_course_list,
                        widgetKind = TimetableRemoteViewsService.KIND_DAY,
                        items = items,
                        viewTypeCount = 1,
                    )
                }
            }

            is WidgetState.NoCourseToday -> {
                bindHeader(context, views, state.currentWeek, state.dayOfWeekText, state.dateText, 0, state.weekDays)
                bindEndingFooter(views, state.isEnding, state.currentWeek, state.totalWeeks)
                showStatusView(
                    context = context,
                    views = views,
                    icon = if (state.todayFinished) "✅" else "😴",
                    title = if (state.todayFinished) "今日课程已结束" else "今日无课",
                )
                if (state.nextCourse != null && state.nextCourseDay != null) {
                    bindNextCourseCard(context, views, state.nextCourseDay, state.nextCourse)
                }
            }

            is WidgetState.Vacation -> {
                views.setViewVisibility(R.id.day_header_container, View.GONE)
                views.setViewVisibility(R.id.day_ending_footer, View.GONE)
                val subtitle = if (state.nextSemesterName != null && state.daysUntilStart != null) {
                    "${state.daysUntilStart} 天后开学"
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
                )
                state.nextExam?.let { exam ->
                    views.setTextViewText(R.id.day_next_label, "下一场考试")
                    views.setViewVisibility(R.id.day_next_label, View.VISIBLE)
                    views.setViewVisibility(R.id.day_exam_card, View.VISIBLE)
                    bindExamCard(
                        views = views,
                        exam = exam,
                        nameId = R.id.day_exam_name,
                        dateTimeId = R.id.day_exam_datetime,
                        locationId = R.id.day_exam_location,
                        daysId = R.id.day_exam_days,
                    )
                }
            }

            is WidgetState.ExamWeek -> {
                views.setViewVisibility(R.id.day_header_container, View.GONE)
                views.setViewVisibility(R.id.day_ending_footer, View.GONE)
                showStatusView(context = context, views = views, icon = "📝", title = "考试周")
                views.setTextViewText(R.id.day_next_label, "下一场考试")
                views.setViewVisibility(R.id.day_next_label, View.VISIBLE)
                views.setViewVisibility(R.id.day_exam_card, View.VISIBLE)
                bindExamCard(
                    views = views,
                    exam = state.nextExam,
                    nameId = R.id.day_exam_name,
                    dateTimeId = R.id.day_exam_datetime,
                    locationId = R.id.day_exam_location,
                    daysId = R.id.day_exam_days,
                )
            }

            is WidgetState.NoCache, is WidgetState.NotLoggedIn -> {
                views.setViewVisibility(R.id.day_header_container, View.GONE)
                views.setViewVisibility(R.id.day_ending_footer, View.GONE)
                showStatusView(
                    context = context,
                    views = views,
                    icon = "📚",
                    title = "等待数据同步",
                    subtitle = "点击打开 App 加载课表",
                    subtitleColorRes = R.color.widget_on_surface_variant,
                )
            }

            is WidgetState.Error -> {
                views.setViewVisibility(R.id.day_header_container, View.GONE)
                views.setViewVisibility(R.id.day_ending_footer, View.GONE)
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
            layoutResId = R.layout.widget_semester_day,
            listViewId = R.id.day_course_list,
            views = views,
            hasCollection = hasList,
            shouldScroll = scrollPlan.shouldScroll,
            targetPosition = scrollPlan.targetIndex,
        )
    }

    private fun bindHeader(
        context: Context,
        views: RemoteViews,
        currentWeek: Int,
        dayOfWeekText: String,
        dateText: String,
        courseCount: Int,
        weekDays: List<WeekDayInfo>,
    ) {
        views.setViewVisibility(R.id.day_header_container, View.VISIBLE)
        views.setTextViewText(R.id.day_week_text, "第${currentWeek}周")
        views.setTextViewText(R.id.day_weekday_text, dayOfWeekText)
        views.setTextViewText(R.id.day_date_text, dateText)
        if (courseCount > 0) {
            views.setTextViewText(R.id.day_count_text, "${courseCount}节课")
            views.setViewVisibility(R.id.day_count_text, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.day_count_text, View.GONE)
        }
        bindWeekdayIndicators(context, views, weekDays, DAY_WD_TODAY_IDS, DAY_WD_NORMAL_IDS)
    }

    private fun bindEndingFooter(views: RemoteViews, isEnding: Boolean, currentWeek: Int, totalWeeks: Int) {
        if (isEnding) {
            views.setTextViewText(R.id.day_ending_footer, "第${currentWeek}/${totalWeeks}周 · 学期即将结束")
            views.setViewVisibility(R.id.day_ending_footer, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.day_ending_footer, View.GONE)
        }
    }

    private fun showStatusView(
        context: Context,
        views: RemoteViews,
        icon: String,
        title: String,
        subtitle: String? = null,
        subtitleColorRes: Int = R.color.widget_on_surface_variant,
    ) {
        views.setViewVisibility(R.id.day_course_list, View.GONE)
        views.setViewVisibility(R.id.day_status_container, View.VISIBLE)
        views.setTextViewText(R.id.day_status_icon, icon)
        views.setTextViewText(R.id.day_status_title, title)
        if (subtitle != null) {
            views.setTextViewText(R.id.day_status_subtitle, subtitle)
            views.setTextColorRes(context, R.id.day_status_subtitle, subtitleColorRes)
            views.setViewVisibility(R.id.day_status_subtitle, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.day_status_subtitle, View.GONE)
        }
        views.setViewVisibility(R.id.day_next_label, View.GONE)
        views.setViewVisibility(R.id.day_next_course_card, View.GONE)
        views.setViewVisibility(R.id.day_exam_card, View.GONE)
    }

    private fun bindNextCourseCard(
        context: Context,
        views: RemoteViews,
        dayLabel: String,
        course: WidgetCourseEntry,
    ) {
        val palette = paletteResources(course)
        views.setTextViewText(R.id.day_next_label, "下一节课")
        views.setViewVisibility(R.id.day_next_label, View.VISIBLE)
        views.setViewVisibility(R.id.day_next_course_card, View.VISIBLE)
        views.setInt(R.id.day_next_course_card, "setBackgroundResource", palette.cardBg)
        views.setInt(R.id.day_next_accent, "setBackgroundResource", palette.accentBg)
        views.setTextViewText(R.id.day_next_day, dayLabel)
        views.setTextColorRes(context, R.id.day_next_day, palette.textColor)
        views.setTextViewText(R.id.day_next_name, course.courseName)
        val detail = (if (course.isExam) listOf("考试", course.timeText, course.location)
        else listOf(course.sessionText, course.location))
            .filter { it.isNotEmpty() }
            .joinToString(" · ")
        views.setTextViewText(R.id.day_next_detail, detail)
        if (course.teacherName.isNotEmpty()) {
            views.setTextViewText(R.id.day_next_teacher, course.teacherName)
            views.setViewVisibility(R.id.day_next_teacher, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.day_next_teacher, View.GONE)
        }
    }
}

internal fun safeFetchWidgetState(context: Context): WidgetState =
    try {
        fetchWidgetState(context)
    } catch (_: Exception) {
        WidgetState.Error
    }

internal fun buildDayItemsFromState(context: Context, state: WidgetState): List<Pair<Long, RemoteViews>> {
    if (state !is WidgetState.InSession || state.todayCourses.isEmpty()) return emptyList()
    val track = findDayTrackState(state.todayCourses, currentMinuteOfDay())
    return buildDayCourseItems(context, state.todayCourses, track.activeIndex, track.nextIndex)
}

internal fun buildDayCourseItems(
    context: Context,
    courses: List<WidgetCourseEntry>,
    activeIndex: Int?,
    nextIndex: Int?,
): List<Pair<Long, RemoteViews>> {
    val fillIn = buildRowFillInIntent()
    return courses.mapIndexed { index, course ->
        val badgeText = when (index) {
            activeIndex -> if (course.isExam) "考试中" else "上课中"
            nextIndex -> if (course.isExam) "待考" else "下一节"
            else -> null
        }
        val rv = RemoteViews(context.packageName, R.layout.widget_day_course_item).apply {
            val palette = paletteResources(course)
            setInt(R.id.day_course_card, "setBackgroundResource", palette.cardBg)
            setInt(R.id.day_course_accent, "setBackgroundResource", palette.accentBg)
            setTextViewText(R.id.day_course_session, course.sessionText)
            setTextColorRes(context, R.id.day_course_session, palette.textColor)
            setTextViewText(R.id.day_course_time, course.timeText)
            setTextViewText(R.id.day_course_name, course.courseName)

            if (badgeText != null) {
                setTextViewText(R.id.day_course_badge, badgeText)
                setViewVisibility(R.id.day_course_badge, View.VISIBLE)
            } else {
                setViewVisibility(R.id.day_course_badge, View.GONE)
            }

            if (course.location.isNotEmpty()) {
                setTextViewText(R.id.day_course_location, course.location)
                setViewVisibility(R.id.day_course_location, View.VISIBLE)
            } else {
                setViewVisibility(R.id.day_course_location, View.GONE)
            }

            if (course.teacherName.isNotEmpty()) {
                setTextViewText(R.id.day_course_teacher, course.teacherName)
                setViewVisibility(R.id.day_course_teacher, View.VISIBLE)
            } else {
                setViewVisibility(R.id.day_course_teacher, View.GONE)
            }

            setOnClickFillInIntent(R.id.day_item_root, fillIn)
        }
        index.toLong() to rv
    }
}

class SemesterDayWidgetReceiver : BaseTimetableWidgetProvider() {
    internal override fun buildAndCommitUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        options: Bundle,
    ): Pair<WidgetScrollCommand, Long>? =
        SemesterDayWidget.buildAndCommit(context, appWidgetManager, appWidgetId, options)
}
