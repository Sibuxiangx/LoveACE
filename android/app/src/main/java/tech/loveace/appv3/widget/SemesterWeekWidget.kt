package tech.loveace.appv3.widget

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import tech.loveace.appv3.MainActivity
import java.time.LocalDate

private val NavTargetKey = ActionParameters.Key<String>("navigate_to")
private val WeekPeriodParamKey = ActionParameters.Key<String>("week_period_mode")
private val WeekPeriodModePrefKey = stringPreferencesKey("week_period_mode")
private val WeekPeriodDatePrefKey = stringPreferencesKey("week_period_date")

private val WEEKDAY_LABELS = arrayOf("一", "二", "三", "四", "五", "六", "日")

private val ROW_HEIGHT = 34.dp
private val TIME_COL_WIDTH = 20.dp
private val HEADER_HEIGHT = 18.dp

private val OnSurface = ColorProvider(Color(0xFF1C1B1F), Color(0xFFE6E1E5))
private val OnSurfaceVariant = ColorProvider(Color(0xFF49454F), Color(0xFFCAC4D0))
private val Surface = ColorProvider(Color(0xFFFFFBFE), Color(0xFF1C1B1F))
private val Primary = ColorProvider(Color(0xFF6750A4), Color(0xFFD0BCFF))
private val PrimaryContainer = ColorProvider(Color(0xFFEADDFF), Color(0xFF4F378B))
private val OnPrimaryContainer = ColorProvider(Color(0xFF21005D), Color(0xFFEADDFF))
private val Outline = ColorProvider(Color(0x1F000000), Color(0x1FFFFFFF))
private val TodayColumnBg = ColorProvider(Color(0x0C6750A4), Color(0x0CD0BCFF))
private val ActiveSessionBg = ColorProvider(Color(0x1F6750A4), Color(0x2ED0BCFF))
private val PillBg = ColorProvider(Color(0x12000000), Color(0x1FFFFFFF))

class SemesterWeekWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = try { fetchWidgetState(context) } catch (_: Exception) { WidgetState.Error }
        val isDark = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.resources.configuration.isNightModeActive
        } else {
            false
        }
        val nowMinute = currentMinuteOfDay()
        val todayKey = LocalDate.now().toString()
        provideContent {
            val prefs = currentState<Preferences>()
            val mode = if (prefs[WeekPeriodDatePrefKey] == todayKey) {
                WeekPeriodMode.fromKey(prefs[WeekPeriodModePrefKey])
            } else {
                WeekPeriodMode.AUTO
            }
            Content(
                state = state,
                isDark = isDark,
                nowMinute = nowMinute,
                periodMode = mode,
            )
        }
    }
}

class SelectWeekPeriodAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val requested = WeekPeriodMode.fromKey(parameters[WeekPeriodParamKey])
        val todayKey = LocalDate.now().toString()
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                this[WeekPeriodDatePrefKey] = todayKey
                this[WeekPeriodModePrefKey] = requested.key
            }
        }
        SemesterWeekWidget().update(context, glanceId)
    }
}

@Composable
private fun Content(
    state: WidgetState,
    isDark: Boolean,
    nowMinute: Int,
    periodMode: WeekPeriodMode,
) {
    val clickAction = actionStartActivity<MainActivity>(
        actionParametersOf(NavTargetKey to "schedule")
    )
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(20.dp)
            .background(Surface)
            .clickable(clickAction),
    ) {
        when (state) {
            is WidgetState.ExamWeek -> ExamWeekContent(state)
            is WidgetState.Vacation -> VacationContent(state)
            is WidgetState.InSession -> WeekGridContent(
                semesterName = state.semesterName,
                currentWeek = state.currentWeek,
                totalWeeks = state.totalWeeks,
                dayOfWeek = state.dayOfWeek,
                dateText = state.dateText,
                weekDays = state.weekDays,
                isEnding = state.isEnding,
                weekCourses = state.weekCourses,
                hasCourseData = state.hasCourseData,
                isDark = isDark,
                nowMinute = nowMinute,
                periodMode = periodMode,
            )
            is WidgetState.NoCourseToday -> WeekGridContent(
                semesterName = state.semesterName,
                currentWeek = state.currentWeek,
                totalWeeks = state.totalWeeks,
                dayOfWeek = state.dayOfWeek,
                dateText = state.dateText,
                weekDays = state.weekDays,
                isEnding = state.isEnding,
                weekCourses = state.weekCourses,
                hasCourseData = true,
                isDark = isDark,
                nowMinute = nowMinute,
                periodMode = periodMode,
            )
            is WidgetState.NoCache, is WidgetState.NotLoggedIn -> PlaceholderContent(
                icon = "📚",
                title = "等待数据同步",
                subtitle = "点击打开 App 加载课表",
            )
            is WidgetState.Error -> PlaceholderContent(
                icon = "⚠️",
                title = "加载失败",
                subtitle = "点击重试",
            )
        }
    }
}

@Composable
private fun VacationContent(state: WidgetState.Vacation) {
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🏖️", style = TextStyle(fontSize = 36.sp))
        Spacer(GlanceModifier.height(8.dp))
        Text("假期中", style = TextStyle(color = OnSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold))
        if (state.nextSemesterName != null && state.daysUntilStart != null) {
            Spacer(GlanceModifier.height(4.dp))
            Text(
                "${state.daysUntilStart} 天后开学",
                style = TextStyle(color = Primary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
            )
            Spacer(GlanceModifier.height(2.dp))
            Text(state.nextSemesterName, style = TextStyle(color = OnSurfaceVariant, fontSize = 11.sp))
        }
        state.nextExam?.let { exam ->
            Spacer(GlanceModifier.height(10.dp))
            Text("下一场考试", style = TextStyle(color = OnSurfaceVariant, fontSize = 10.sp))
            Spacer(GlanceModifier.height(4.dp))
            ExamCardBlock(exam)
        }
    }
}

@Composable
private fun PlaceholderContent(icon: String, title: String, subtitle: String) {
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, style = TextStyle(fontSize = 28.sp))
        Spacer(GlanceModifier.height(8.dp))
        Text(title, style = TextStyle(color = OnSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold))
        Spacer(GlanceModifier.height(4.dp))
        Text(subtitle, style = TextStyle(color = OnSurfaceVariant, fontSize = 11.sp))
    }
}

// ── 周课表网格（Glance LazyColumn + 1..10 节自然时段块） ──

@Composable
private fun WeekGridContent(
    semesterName: String,
    currentWeek: Int,
    totalWeeks: Int,
    dayOfWeek: Int,
    dateText: String,
    weekDays: List<WeekDayInfo>,
    isEnding: Boolean,
    weekCourses: Map<Int, List<WidgetCourseEntry>>,
    hasCourseData: Boolean,
    isDark: Boolean,
    nowMinute: Int,
    periodMode: WeekPeriodMode,
) {
    val grid = buildWidgetGrid(weekCourses)
    if (!hasCourseData && grid.isEmpty()) {
        PlaceholderContent("📚", "点击进入课程表", "尚未加载课程数据")
        return
    }

    val maxSession = widgetGridMaxSession(grid)
    val widgetHeightDp = LocalSize.current.height.value.toInt().takeIf { it > 0 }
    val plan = buildWeekDisplayPlan(
        maxSession = maxSession,
        nowMinute = nowMinute,
        isEnding = isEnding,
        availableHeightDp = widgetHeightDp,
        mode = periodMode,
    )

    Column(modifier = GlanceModifier.fillMaxSize()) {
        // Header bar
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "第${currentWeek}周",
                style = TextStyle(color = OnSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(GlanceModifier.width(6.dp))
            Text(dateText, style = TextStyle(color = OnSurfaceVariant, fontSize = 10.sp))
            Spacer(GlanceModifier.defaultWeight())
            if (plan.isConstrained) {
                PeriodSwitcherRow(
                    hasEvening = maxSession >= 9,
                    activeMode = plan.activeMode,
                    currentPeriod = plan.currentPeriod,
                )
            } else {
                Text(
                    semesterName,
                    style = TextStyle(color = OnSurfaceVariant, fontSize = 9.sp),
                    maxLines = 1,
                )
            }
        }

        // Weekday header row
        Row(modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 1.dp)) {
            Box(GlanceModifier.width(TIME_COL_WIDTH).height(HEADER_HEIGHT), contentAlignment = Alignment.Center) {}
            for (d in 0..6) {
                val info = weekDays[d]
                Box(
                    modifier = GlanceModifier.defaultWeight().height(HEADER_HEIGHT),
                    contentAlignment = Alignment.Center,
                ) {
                    if (info.isToday) {
                        Box(
                            modifier = GlanceModifier
                                .size(width = 16.dp, height = 15.dp)
                                .cornerRadius(8.dp)
                                .background(PrimaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                WEEKDAY_LABELS[d],
                                style = TextStyle(color = OnPrimaryContainer, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            )
                        }
                    } else {
                        Text(
                            WEEKDAY_LABELS[d],
                            style = TextStyle(
                                color = if (info.isPast) OnSurfaceVariant else OnSurface,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
        }

        Box(GlanceModifier.fillMaxWidth().height(1.dp).background(Outline)) {}

        val clickAction = actionStartActivity<MainActivity>(
            actionParametersOf(NavTargetKey to "schedule")
        )
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight(),
        ) {
            LazyColumn(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(horizontal = 1.dp),
            ) {
                items(
                    items = plan.blocks,
                    itemId = { it.period.ordinal.toLong() },
                ) { block ->
                    WeekPeriodBlockItem(
                        block = block,
                        grid = grid,
                        todayDow = dayOfWeek,
                        trackedSession = plan.trackedSession,
                        showSectionHeader = plan.isConstrained,
                        isDark = isDark,
                        onClick = clickAction,
                    )
                }
            }
        }

        if (isEnding) {
            Box(
                GlanceModifier.fillMaxWidth().padding(vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "第${currentWeek}/${totalWeeks}周 · 学期即将结束",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFD32F2F), Color(0xFFEF5350)),
                        fontSize = 9.sp,
                    ),
                )
            }
        }
    }
}

@Composable
private fun PeriodSwitcherRow(
    hasEvening: Boolean,
    activeMode: WeekPeriodMode,
    currentPeriod: WeekPeriod,
) {
    val leadPeriod = when (activeMode) {
        WeekPeriodMode.MORNING -> WeekPeriod.MORNING
        WeekPeriodMode.AFTERNOON -> WeekPeriod.AFTERNOON
        WeekPeriodMode.EVENING -> WeekPeriod.EVENING
        WeekPeriodMode.AUTO -> currentPeriod
        WeekPeriodMode.ALL -> null
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        PeriodPill(
            label = "上",
            selected = leadPeriod == WeekPeriod.MORNING,
            mode = WeekPeriodMode.MORNING,
        )
        Spacer(GlanceModifier.width(3.dp))
        PeriodPill(
            label = "下",
            selected = leadPeriod == WeekPeriod.AFTERNOON,
            mode = WeekPeriodMode.AFTERNOON,
        )
        if (hasEvening) {
            Spacer(GlanceModifier.width(3.dp))
            PeriodPill(
                label = "晚",
                selected = leadPeriod == WeekPeriod.EVENING,
                mode = WeekPeriodMode.EVENING,
            )
        }
        Spacer(GlanceModifier.width(3.dp))
        PeriodPill(
            label = "全",
            selected = activeMode == WeekPeriodMode.ALL,
            mode = WeekPeriodMode.ALL,
        )
    }
}

@Composable
private fun PeriodPill(
    label: String,
    selected: Boolean,
    mode: WeekPeriodMode,
) {
    Box(
        modifier = GlanceModifier
            .cornerRadius(5.dp)
            .background(if (selected) PrimaryContainer else PillBg)
            .padding(horizontal = 5.dp, vertical = 2.dp)
            .clickable(
                actionRunCallback<SelectWeekPeriodAction>(
                    actionParametersOf(WeekPeriodParamKey to mode.key)
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = TextStyle(
                color = if (selected) OnPrimaryContainer else OnSurfaceVariant,
                fontSize = 9.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun WeekPeriodBlockItem(
    block: WeekPeriodBlock,
    grid: Map<String, WidgetGridCell>,
    todayDow: Int,
    trackedSession: Int,
    showSectionHeader: Boolean,
    isDark: Boolean,
    onClick: androidx.glance.action.Action,
) {
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .clickable(onClick),
    ) {
        if (showSectionHeader) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, top = 3.dp, bottom = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${block.period.label} · ${block.startSession}-${block.endSession}节",
                    style = TextStyle(
                        color = if (block.isCurrent) Primary else OnSurfaceVariant,
                        fontSize = 9.sp,
                        fontWeight = if (block.isCurrent) FontWeight.Bold else FontWeight.Medium,
                    ),
                )
                if (block.isCurrent) {
                    Spacer(GlanceModifier.width(4.dp))
                    Text(
                        "当前时段",
                        style = TextStyle(color = Primary, fontSize = 8.sp, fontWeight = FontWeight.Bold),
                    )
                }
            }
        }

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            // Session number column
            Column(modifier = GlanceModifier.width(TIME_COL_WIDTH)) {
                for (s in block.startSession..block.endSession) {
                    val isTracked = s == trackedSession
                    Box(
                        modifier = GlanceModifier
                            .height(ROW_HEIGHT)
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                            .cornerRadius(4.dp)
                            .background(if (isTracked) ActiveSessionBg else ColorProvider(Color.Transparent, Color.Transparent)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "$s",
                            style = TextStyle(
                                color = if (isTracked) Primary else OnSurfaceVariant,
                                fontSize = 9.sp,
                                fontWeight = if (isTracked) FontWeight.Bold else FontWeight.Medium,
                            ),
                        )
                    }
                }
            }

            // 7 day columns
            for (day in 1..7) {
                val isToday = day == todayDow
                Column(modifier = GlanceModifier.defaultWeight()) {
                    var session = block.startSession
                    while (session <= block.endSession) {
                        val cell = grid["$day-$session"]
                        val startsHere = cell != null && (
                            cell.entry.sessionStart == session ||
                                (session == block.startSession && cell.entry.sessionStart < block.startSession)
                            )
                        if (cell != null && startsHere) {
                            val spanEnd = minOf(cell.entry.sessionEnd, block.endSession)
                            val spanInBlock = (spanEnd - session + 1).coerceAtLeast(1)
                            val cellHeight = ROW_HEIGHT * spanInBlock
                            CourseCell(
                                cell = cell,
                                rowSpan = spanInBlock,
                                isDark = isDark,
                                modifier = GlanceModifier.fillMaxWidth().height(cellHeight).padding(1.dp),
                            )
                            session += spanInBlock
                        } else {
                            if (isToday) {
                                Box(
                                    modifier = GlanceModifier
                                        .fillMaxWidth()
                                        .height(ROW_HEIGHT)
                                        .padding(1.dp)
                                        .cornerRadius(3.dp)
                                        .background(TodayColumnBg),
                                ) {}
                            } else {
                                Spacer(GlanceModifier.fillMaxWidth().height(ROW_HEIGHT))
                            }
                            session++
                        }
                    }
                }
            }
        }
    }
}

private fun truncateName(name: String, maxLen: Int = 6): String {
    return if (name.length > maxLen) name.take(maxLen) + "…" else name
}

@Composable
private fun CourseCell(
    cell: WidgetGridCell,
    rowSpan: Int,
    isDark: Boolean,
    modifier: GlanceModifier,
) {
    val c = cell.entry.paletteColor(isDark)
    val bgColor = ColorProvider(c.bg, c.bg)
    val borderColor = ColorProvider(c.border, c.border)
    val textColor = ColorProvider(c.text, c.text)
    val rawAccentHeight = ROW_HEIGHT * rowSpan - 8.dp
    val accentHeight = if (rawAccentHeight < 18.dp) 18.dp else rawAccentHeight

    Row(
        modifier = modifier
            .cornerRadius(5.dp)
            .background(bgColor)
            .padding(start = 3.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = GlanceModifier
                .width(3.dp)
                .height(accentHeight)
                .cornerRadius(2.dp)
                .background(borderColor),
        ) {}
        Spacer(GlanceModifier.width(3.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                truncateName(cell.entry.courseName),
                style = TextStyle(color = textColor, fontSize = 8.sp, fontWeight = FontWeight.Bold),
                maxLines = if (rowSpan >= 2) 2 else 1,
            )
            if (cell.entry.location.isNotEmpty()) {
                Text(
                    cell.entry.location,
                    style = TextStyle(color = textColor, fontSize = 7.sp),
                    maxLines = 2,
                )
            }
            if (cell.entry.teacherName.isNotEmpty()) {
                Text(
                    cell.entry.teacherName,
                    style = TextStyle(color = textColor, fontSize = 7.sp),
                    maxLines = 1,
                )
            }
        }
    }
}

class SemesterWeekWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SemesterWeekWidget()

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action in REFRESH_ACTIONS) {
            val pending = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    glanceAppWidget.updateAll(context)
                } catch (_: Exception) {
                } finally {
                    pending?.finish()
                }
            }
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
