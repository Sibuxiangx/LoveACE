package tech.loveace.appv3.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.core.content.ContextCompat
import tech.loveace.appv3.MainActivity
import tech.loveace.appv3.R

internal data class CoursePaletteResources(
    @DrawableRes val cardBg: Int,
    @DrawableRes val accentBg: Int,
    @ColorRes val textColor: Int,
)

private val COURSE_PALETTES = arrayOf(
    CoursePaletteResources(R.drawable.widget_course_bg_0, R.drawable.widget_course_accent_0, R.color.widget_course_text_0),
    CoursePaletteResources(R.drawable.widget_course_bg_1, R.drawable.widget_course_accent_1, R.color.widget_course_text_1),
    CoursePaletteResources(R.drawable.widget_course_bg_2, R.drawable.widget_course_accent_2, R.color.widget_course_text_2),
    CoursePaletteResources(R.drawable.widget_course_bg_3, R.drawable.widget_course_accent_3, R.color.widget_course_text_3),
    CoursePaletteResources(R.drawable.widget_course_bg_4, R.drawable.widget_course_accent_4, R.color.widget_course_text_4),
    CoursePaletteResources(R.drawable.widget_course_bg_5, R.drawable.widget_course_accent_5, R.color.widget_course_text_5),
    CoursePaletteResources(R.drawable.widget_course_bg_6, R.drawable.widget_course_accent_6, R.color.widget_course_text_6),
    CoursePaletteResources(R.drawable.widget_course_bg_7, R.drawable.widget_course_accent_7, R.color.widget_course_text_7),
    CoursePaletteResources(R.drawable.widget_course_bg_8, R.drawable.widget_course_accent_8, R.color.widget_course_text_8),
    CoursePaletteResources(R.drawable.widget_course_bg_9, R.drawable.widget_course_accent_9, R.color.widget_course_text_9),
)

private val EXAM_PALETTE = CoursePaletteResources(
    R.drawable.widget_course_bg_exam,
    R.drawable.widget_course_accent_exam,
    R.color.widget_course_text_exam,
)

internal fun paletteResources(entry: WidgetCourseEntry): CoursePaletteResources {
    if (entry.isExam) return EXAM_PALETTE
    val idx = ((entry.colorIndex % COURSE_PALETTES.size) + COURSE_PALETTES.size) % COURSE_PALETTES.size
    return COURSE_PALETTES[idx]
}

internal fun RemoteViews.setTextColorRes(
    context: Context,
    @IdRes viewId: Int,
    @ColorRes colorRes: Int,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        setColor(viewId, "setTextColor", colorRes)
    } else {
        setTextColor(viewId, ContextCompat.getColor(context, colorRes))
    }
}

internal fun isLandscapeOrientation(context: Context): Boolean =
    context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

internal fun buildRootClickPendingIntent(context: Context, requestCode: Int): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        putExtra("navigate_to", "schedule")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    return PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

internal fun buildListTemplatePendingIntent(context: Context, requestCode: Int): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    return PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    )
}

internal fun buildRowFillInIntent(): Intent = Intent().putExtra("navigate_to", "schedule")

internal fun bindWeekdayIndicators(
    context: Context,
    views: RemoteViews,
    weekDays: List<WeekDayInfo>,
    todayIds: IntArray,
    normalIds: IntArray,
) {
    val count = minOf(weekDays.size, todayIds.size, normalIds.size)
    for (i in 0 until count) {
        val info = weekDays[i]
        if (info.isToday) {
            views.setViewVisibility(todayIds[i], View.VISIBLE)
            views.setViewVisibility(normalIds[i], View.GONE)
        } else {
            views.setViewVisibility(todayIds[i], View.GONE)
            views.setViewVisibility(normalIds[i], View.VISIBLE)
            views.setTextColorRes(
                context,
                normalIds[i],
                if (info.isPast) R.color.widget_on_surface_variant else R.color.widget_on_surface,
            )
        }
    }
}

internal fun bindExamCard(
    views: RemoteViews,
    exam: WidgetExamCard,
    @IdRes nameId: Int,
    @IdRes dateTimeId: Int,
    @IdRes locationId: Int,
    @IdRes daysId: Int,
) {
    views.setTextViewText(nameId, exam.courseName)
    views.setTextViewText(
        dateTimeId,
        listOf(exam.dateText(), exam.timeText).filter { it.isNotEmpty() }.joinToString(" "),
    )
    if (exam.location.isNotEmpty()) {
        views.setTextViewText(locationId, exam.location)
        views.setViewVisibility(locationId, View.VISIBLE)
    } else {
        views.setViewVisibility(locationId, View.GONE)
    }
    views.setTextViewText(daysId, exam.daysText())
}

internal fun attachCollectionAdapter(
    context: Context,
    views: RemoteViews,
    appWidgetId: Int,
    @IdRes listViewId: Int,
    widgetKind: String,
    items: List<Pair<Long, RemoteViews>>,
    viewTypeCount: Int,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val builder = RemoteViews.RemoteCollectionItems.Builder()
            .setHasStableIds(true)
            .setViewTypeCount(viewTypeCount)
        for ((itemId, itemRv) in items) {
            builder.addItem(itemId, itemRv)
        }
        views.setRemoteAdapter(listViewId, builder.build())
    } else {
        val serviceIntent = Intent(context, TimetableRemoteViewsService::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(TimetableRemoteViewsService.EXTRA_WIDGET_KIND, widgetKind)
            data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
        }
        @Suppress("DEPRECATION")
        views.setRemoteAdapter(listViewId, serviceIntent)
    }
}

internal fun commitWidgetUpdate(
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    @IdRes listViewId: Int,
    views: RemoteViews,
    hasCollection: Boolean,
    shouldScroll: Boolean,
    targetPosition: Int,
) {
    // 使用 ListView.setSelection(@RemotableViewMethod) 在首次布局阶段同步定位，
    // 避免额外调用 partiallyUpdateAppWidget 在 One UI 等桌面上触发 reapply 异常（载入窗口小部件时出现问题）。
    if (hasCollection && shouldScroll && targetPosition > 0) {
        views.setInt(listViewId, "setSelection", targetPosition)
    }
    appWidgetManager.updateAppWidget(appWidgetId, views)
    if (hasCollection && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        @Suppress("DEPRECATION")
        appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, listViewId)
    }
}

abstract class BaseTimetableWidgetProvider : AppWidgetProvider() {

    internal abstract fun buildAndCommitUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        options: Bundle,
    )

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in REFRESH_ACTIONS) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, javaClass))
            if (ids.isNotEmpty()) {
                dispatchUpdates(context, manager, ids)
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        dispatchUpdates(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        dispatchUpdates(
            context = context,
            appWidgetManager = appWidgetManager,
            appWidgetIds = intArrayOf(appWidgetId),
            overrideOptions = mapOf(appWidgetId to newOptions),
        )
    }

    private fun dispatchUpdates(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        overrideOptions: Map<Int, Bundle> = emptyMap(),
    ) {
        for (appWidgetId in appWidgetIds) {
            val options = overrideOptions[appWidgetId] ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
            buildAndCommitUpdate(context, appWidgetManager, appWidgetId, options)
        }
    }

    companion object {
        private val REFRESH_ACTIONS = setOf(
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
