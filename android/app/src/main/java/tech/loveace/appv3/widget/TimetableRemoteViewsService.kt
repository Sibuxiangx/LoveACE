package tech.loveace.appv3.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService

/**
 * API 26–30（Android 8–11）ListView 兼容适配器服务。
 * Android 12+（API 31+）直接使用 RemoteViews.RemoteCollectionItems，无需绑定本服务。
 */
class TimetableRemoteViewsService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val kind = intent.getStringExtra(EXTRA_WIDGET_KIND) ?: KIND_DAY
        return TimetableRemoteViewsFactory(applicationContext, kind)
    }

    companion object {
        const val EXTRA_WIDGET_KIND = "widget_kind"
        const val KIND_DAY = "day"
        const val KIND_WEEK = "week"
    }
}

private class TimetableRemoteViewsFactory(
    private val context: Context,
    private val kind: String,
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<Pair<Long, RemoteViews>> = emptyList()
    private val viewTypeCount = if (kind == TimetableRemoteViewsService.KIND_WEEK) 3 else 1

    override fun onCreate() {
        loadItems()
    }

    override fun onDataSetChanged() {
        loadItems()
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val item = items.getOrNull(position)
        if (item != null) return item.second
        val fallbackLayout = if (kind == TimetableRemoteViewsService.KIND_WEEK) {
            tech.loveace.appv3.R.layout.widget_week_band_1
        } else {
            tech.loveace.appv3.R.layout.widget_day_course_item
        }
        return RemoteViews(context.packageName, fallbackLayout)
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = viewTypeCount

    override fun getItemId(position: Int): Long = items.getOrNull(position)?.first ?: position.toLong()

    override fun hasStableIds(): Boolean = true

    private fun loadItems() {
        val state = try {
            fetchWidgetState(context)
        } catch (_: Exception) {
            WidgetState.Error
        }
        items = when (kind) {
            TimetableRemoteViewsService.KIND_WEEK -> buildWeekItemsFromState(context, state)
            else -> buildDayItemsFromState(context, state)
        }
    }
}
