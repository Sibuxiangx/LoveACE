package tech.loveace.appv3.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tech.loveace.appv3.data.model.ScheduleCourse
import tech.loveace.appv3.data.model.ScheduleTimePlace
import tech.loveace.appv3.data.model.TermItem
import tech.loveace.appv3.ui.designsystem.ExpressiveBottomSheet
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveFilterStrip
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressiveLoadingIndicator
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressivePullToRefreshBox
import tech.loveace.appv3.ui.designsystem.ExpressiveSectionHeader
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedColumn
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedRow
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedSelector
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveStateKind
import tech.loveace.appv3.ui.designsystem.ExpressiveStateView
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.LocalExpressiveSnack
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.expressiveSegmentedItems
import tech.loveace.appv3.ui.designsystem.rememberExpressiveHaptics
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.LocalIsDarkTheme
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.ScheduleViewModel
import tech.loveace.appv3.util.ScheduleImageExporter
import tech.loveace.appv3.widget.sessionTimeRange

// DataStore for schedule tips preference
private val android.content.Context.scheduleTipsStore by preferencesDataStore("schedule_tips")
private val KEY_HIDE_TIPS = booleanPreferencesKey("hide_schedule_tips")

internal val WEEKDAYS = listOf("一", "二", "三", "四", "五", "六", "日")
internal val WEEKDAYS_FULL = listOf("", "周一", "周二", "周三", "周四", "周五", "周六", "周日")
internal const val MAX_SESSION = 12
internal const val TOTAL_DAYS = 7
internal val TIME_COL_WIDTH = 42.dp
internal val ROW_HEIGHT = 66.dp
internal val HEADER_HEIGHT = 44.dp
internal val DAY_COL_WIDTH = 74.dp

internal val SESSION_START_TIMES = mapOf(
    1 to "08:00", 2 to "08:55", 3 to "10:10", 4 to "11:05",
    5 to "14:00", 6 to "14:55", 7 to "16:10", 8 to "17:05",
    9 to "19:00", 10 to "19:55", 11 to "20:50", 12 to "21:45",
)

internal data class CourseColor(val bg: Color, val border: Color, val text: Color)

internal val COURSE_COLORS = listOf(
    CourseColor(Color(0x280078D4), Color(0x990078D4), Color(0xFF005AA3)),
    CourseColor(Color(0x28107C10), Color(0x99107C10), Color(0xFF0D660D)),
    CourseColor(Color(0x28881798), Color(0x99881798), Color(0xFF681073)),
    CourseColor(Color(0x28CA5010), Color(0x99CA5010), Color(0xFF9C4608)),
    CourseColor(Color(0x280063B1), Color(0x990063B1), Color(0xFF004882)),
    CourseColor(Color(0x28E3008C), Color(0x99E3008C), Color(0xFFA80067)),
    CourseColor(Color(0x28008575), Color(0x99008575), Color(0xFF006458)),
    CourseColor(Color(0x288E562E), Color(0x998E562E), Color(0xFF693E21)),
    CourseColor(Color(0x280099BC), Color(0x990099BC), Color(0xFF00728C)),
    CourseColor(Color(0x287A7574), Color(0x997A7574), Color(0xFF3A3938)),
)

internal val COURSE_COLORS_DARK = listOf(
    CourseColor(Color(0x334CA6E8), Color(0xAA4CA6E8), Color(0xFF9CD4FF)),
    CourseColor(Color(0x334CAF50), Color(0xAA4CAF50), Color(0xFF95D898)),
    CourseColor(Color(0x33BA68C8), Color(0xAABA68C8), Color(0xFFDAA4E4)),
    CourseColor(Color(0x33FF9800), Color(0xAAFF9800), Color(0xFFFFD394)),
    CourseColor(Color(0x3342A5F5), Color(0xAA42A5F5), Color(0xFFA2D3FF)),
    CourseColor(Color(0x33EC407A), Color(0xAAEC407A), Color(0xFFF89EC0)),
    CourseColor(Color(0x3326A69A), Color(0xAA26A69A), Color(0xFF91D8D1)),
    CourseColor(Color(0x33A1887F), Color(0xAAA1887F), Color(0xFFCEBEB8)),
    CourseColor(Color(0x3329B6F6), Color(0xAA29B6F6), Color(0xFF95DCFF)),
    CourseColor(Color(0x339E9E9E), Color(0xAA9E9E9E), Color(0xFFD0D0D0)),
)

@Composable
internal fun rememberCourseColor(colorIndex: Int): CourseColor {
    val palette = if (LocalIsDarkTheme.current) COURSE_COLORS_DARK else COURSE_COLORS
    return palette[colorIndex.floorMod(palette.size)]
}

private fun Int.floorMod(mod: Int): Int = ((this % mod) + mod) % mod

internal fun formatUnits(units: Double): String =
    if (units % 1.0 == 0.0) units.toInt().toString() else "%.1f".format(units)

internal data class GridCell(
    val course: ScheduleCourse,
    val timePlace: ScheduleTimePlace,
    val rowSpan: Int,
    val colorIndex: Int,
    val mergedWeeks: String,
)

internal fun buildCourseColorMap(courses: List<ScheduleCourse>): Map<String, Int> {
    val map = mutableMapOf<String, Int>()
    var colorIdx = 0
    for (course in courses) {
        if (!map.containsKey(course.courseCode)) {
            map[course.courseCode] = colorIdx % COURSE_COLORS.size
            colorIdx++
        }
    }
    return map
}

internal fun buildGrid(
    courses: List<ScheduleCourse>,
    colorSeedCourses: List<ScheduleCourse> = courses,
): Map<String, List<GridCell>> {
    val courseColorMap = buildCourseColorMap(colorSeedCourses).toMutableMap()
    var colorIdx = courseColorMap.size
    data class TempEntry(val course: ScheduleCourse, val tp: ScheduleTimePlace)
    val tempGrid = mutableMapOf<String, MutableList<TempEntry>>()
    for (course in courses) {
        if (!courseColorMap.containsKey(course.courseCode)) {
            courseColorMap[course.courseCode] = colorIdx % COURSE_COLORS.size
            colorIdx++
        }
        for (tp in course.timeAndPlaceList) {
            val key = "${tp.classDay}-${tp.classSessions}"
            tempGrid.getOrPut(key) { mutableListOf() }.add(TempEntry(course, tp))
        }
    }
    val grid = mutableMapOf<String, List<GridCell>>()
    for ((key, entries) in tempGrid) {
        data class GroupKey(val courseCode: String, val classroom: String, val span: Int)
        val grouped = mutableMapOf<GroupKey, MutableList<String>>()
        val groupData = mutableMapOf<GroupKey, TempEntry>()
        for (entry in entries) {
            val gk = GroupKey(entry.course.courseCode, entry.tp.classroomName, entry.tp.continuingSession)
            grouped.getOrPut(gk) { mutableListOf() }.add(entry.tp.weekDescription)
            if (!groupData.containsKey(gk)) groupData[gk] = entry
        }
        grid[key] = grouped.map { (gk, weeks) ->
            val entry = groupData[gk]!!
            GridCell(
                course = entry.course,
                timePlace = entry.tp,
                rowSpan = gk.span.coerceAtLeast(1),
                colorIndex = courseColorMap[entry.course.courseCode] ?: 0,
                mergedWeeks = mergeWeeks(weeks),
            )
        }
    }
    return grid
}

internal fun mergeWeeks(weeks: List<String>): String {
    val unique = weeks.filter { it.isNotBlank() }.distinct()
    if (unique.isEmpty()) return ""
    if (unique.size == 1) return unique[0]
    val joined = unique.joinToString(",")
    return if (joined.length > 15) "${unique[0]}等" else joined
}

internal fun isCoveredByAbove(grid: Map<String, List<GridCell>>, day: Int, session: Int): Boolean {
    for (s in (session - 1) downTo 1) {
        val cells = grid["$day-$s"] ?: continue
        if (cells.any { s + it.rowSpan > session }) return true
    }
    return false
}

internal fun getMaxUsedSession(grid: Map<String, List<GridCell>>): Int {
    var max = 0
    for ((key, cells) in grid) {
        val session = key.split("-").getOrNull(1)?.toIntOrNull() ?: continue
        for (cell in cells) {
            val end = session + cell.rowSpan - 1
            if (end > max) max = end
        }
    }
    return max.coerceIn(8, MAX_SESSION)
}

/** 今天是周几（1=周一 … 7=周日） */
internal fun todayDayIndex(): Int {
    val dow = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)
    return if (dow == 1) 7 else dow - 1
}

private enum class ScheduleViewMode { GRID, LIST }

// ==================== 主界面 ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: ScheduleViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val isWide = LocalIsWideScreen.current
    var selectedCell by remember { mutableStateOf<GridCell?>(null) }
    var selectedOverviewCourse by remember { mutableStateOf<Pair<ScheduleCourse, Int>?>(null) }
    var showSemesterSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showTipsSheet by remember { mutableStateOf(false) }
    var viewMode by remember { mutableStateOf(ScheduleViewMode.GRID) }
    var gridNeedsHorizontalScroll by remember { mutableStateOf(!isWide) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hideTips by context.scheduleTipsStore.data
        .map { it[KEY_HIDE_TIPS] ?: false }
        .collectAsState(initial = true)

    var tipsChecked by remember { mutableStateOf(false) }
    LaunchedEffect(hideTips) {
        if (!tipsChecked && !hideTips) {
            showTipsSheet = true
            tipsChecked = true
        } else if (!tipsChecked) {
            tipsChecked = true
        }
    }

    LaunchedEffect(authViewModel.jwcService, authViewModel.studentScheduleService) {
        val jwc = authViewModel.jwcService
        val sch = authViewModel.studentScheduleService
        if (jwc != null && sch != null) {
            vm.setActiveUserId(authViewModel.uiState.value.userId)
            vm.init(jwc, sch)
            vm.loadTerms()
        }
    }

    val refreshAction: () -> Unit = {
        state.selectedTerm?.let { vm.loadSchedule(it.termCode) } ?: vm.loadTerms()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            ExpressiveTopAppBar(
                title = "课程表",
                subtitle = state.selectedTerm?.termName,
                onBack = onBack,
                actions = {
                    if (state.terms.isNotEmpty()) {
                        ExpressiveIconAction(
                            icon = Icons.Rounded.CalendarMonth,
                            contentDescription = "切换学期",
                            onClick = { showSemesterSheet = true },
                            shape = ExpressiveShapeKind.COOKIE_7,
                            tone = ExpressiveTone.PRIMARY,
                        )
                    }
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新课表",
                        onClick = refreshAction,
                        enabled = !state.isLoading,
                        shape = ExpressiveShapeKind.COOKIE_9,
                        tone = ExpressiveTone.SURFACE_HIGH,
                    )
                    if (state.courses.isNotEmpty() && state.selectedTerm != null) {
                        ExpressiveIconAction(
                            icon = Icons.Rounded.Download,
                            contentDescription = "导出课表",
                            onClick = { showExportSheet = true },
                            shape = ExpressiveShapeKind.CLOVER_4,
                            tone = ExpressiveTone.SECONDARY,
                        )
                    }
                    ExpressiveIconAction(
                        icon = Icons.AutoMirrored.Rounded.HelpOutline,
                        contentDescription = "使用帮助",
                        onClick = { showTipsSheet = true },
                        shape = ExpressiveShapeKind.CIRCLE,
                        tone = ExpressiveTone.SURFACE_HIGH,
                    )
                },
            )
        },
    ) { padding ->
        ExpressivePullToRefreshBox(
            isRefreshing = state.isLoading && state.courses.isNotEmpty(),
            onRefresh = refreshAction,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(Modifier.fillMaxSize()) {
                if (state.terms.size > 1 && state.selectedTerm != null) {
                    val termOptions = remember(state.terms) {
                        state.terms.map { it to it.termName }
                    }
                    ExpressiveFilterStrip(
                        options = termOptions,
                        selected = state.selectedTerm!!,
                        onSelect = { vm.selectTerm(it) },
                        modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                    )
                }

                when {
                    state.isLoading && state.courses.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.LOADING,
                                title = "正在加载课程表",
                                description = state.selectedTerm?.termName,
                            )
                        }
                    }

                    state.error != null && state.courses.isEmpty() -> {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            contentAlignment = Alignment.Center,
                        ) {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.ERROR,
                                title = "加载失败",
                                description = state.error,
                                actionText = "重试",
                                onAction = refreshAction,
                            )
                        }
                    }

                    state.courses.isEmpty() -> {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            contentAlignment = Alignment.Center,
                        ) {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.EMPTY,
                                title = "该学期暂无课表",
                                description = "可尝试切换其他学期或刷新查看",
                                actionText = "刷新",
                                onAction = refreshAction,
                            )
                        }
                    }

                    else -> {
                        val colorMap = remember(state.courses) { buildCourseColorMap(state.courses) }
                        val grid = remember(state.courses) { buildGrid(state.courses) }
                        val maxSession = remember(grid) { getMaxUsedSession(grid) }

                        ScheduleSummaryBar(
                            courseCount = state.courses.size,
                            totalUnits = state.totalUnits,
                            isCurrentTerm = state.selectedTerm?.isCurrent == true,
                            viewMode = viewMode,
                            onViewModeChange = { viewMode = it },
                            showSwipeHint = viewMode == ScheduleViewMode.GRID && gridNeedsHorizontalScroll,
                        )

                        AnimatedContent(
                            targetState = viewMode,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            label = "schedule_view_mode",
                        ) { mode ->
                            when (mode) {
                                ScheduleViewMode.GRID -> {
                                    ScheduleGrid(
                                        grid = grid,
                                        maxSession = maxSession,
                                        onCellClick = { selectedCell = it },
                                        onHorizontalScrollableChanged = { gridNeedsHorizontalScroll = it },
                                        bottomPadding = expressiveListBottomPadding(hasBottomNav = false),
                                    )
                                }

                                ScheduleViewMode.LIST -> {
                                    ScheduleCourseListView(
                                        courses = state.courses,
                                        colorMap = colorMap,
                                        onCourseClick = { course, idx ->
                                            selectedOverviewCourse = course to idx
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedCell?.let { cell ->
        CourseDetailSheet(cell = cell, onDismiss = { selectedCell = null })
    }

    selectedOverviewCourse?.let { (course, colorIdx) ->
        CourseOverviewDetailSheet(
            course = course,
            colorIndex = colorIdx,
            onDismiss = { selectedOverviewCourse = null },
        )
    }

    if (showSemesterSheet && state.terms.isNotEmpty()) {
        SemesterPickerSheet(
            terms = state.terms,
            selectedTerm = state.selectedTerm,
            onSelect = { term ->
                vm.selectTerm(term)
                showSemesterSheet = false
            },
            onDismiss = { showSemesterSheet = false },
        )
    }

    if (showExportSheet && state.courses.isNotEmpty() && state.selectedTerm != null) {
        val termName = state.selectedTerm!!.termName
        ScheduleExportSheet(
            title = "导出课程表图片",
            subtitle = "$termName · 共 ${state.courses.size} 门课 · ${formatUnits(state.totalUnits)} 学分",
            courses = state.courses,
            termName = termName,
            totalUnits = state.totalUnits,
            onDismiss = { showExportSheet = false },
        )
    }

    if (showTipsSheet) {
        ScheduleTipsSheet(
            onDismiss = { showTipsSheet = false },
            onDismissForever = {
                showTipsSheet = false
                scope.launch { context.scheduleTipsStore.edit { it[KEY_HIDE_TIPS] = true } }
            },
        )
    }
}

@Composable
private fun ScheduleSummaryBar(
    courseCount: Int,
    totalUnits: Double,
    isCurrentTerm: Boolean,
    viewMode: ScheduleViewMode,
    onViewModeChange: (ScheduleViewMode) -> Unit,
    showSwipeHint: Boolean,
) {
    val isWide = LocalIsWideScreen.current
    var hintVisible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(3500)
        hintVisible = false
    }

    val modeOptions = remember {
        listOf(
            ScheduleViewMode.GRID to "网格",
            ScheduleViewMode.LIST to "清单",
        )
    }

    if (isWide) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                ExpressivePillTag(
                    text = "$courseCount 门课",
                    tone = ExpressiveTone.PRIMARY,
                )
                ExpressivePillTag(
                    text = "${formatUnits(totalUnits)} 学分",
                    tone = ExpressiveTone.TERTIARY,
                )
                if (isCurrentTerm) {
                    ExpressivePillTag(
                        text = "当前学期",
                        tone = ExpressiveTone.SUCCESS,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            ExpressiveSegmentedSelector(
                options = modeOptions,
                selected = viewMode,
                onSelect = onViewModeChange,
                modifier = Modifier.widthIn(max = 200.dp),
                iconFor = { mode ->
                    if (mode == ScheduleViewMode.GRID) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda
                },
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExpressivePillTag(
                        text = "$courseCount 门课",
                        tone = ExpressiveTone.PRIMARY,
                    )
                    ExpressivePillTag(
                        text = "${formatUnits(totalUnits)} 学分",
                        tone = ExpressiveTone.TERTIARY,
                    )
                    if (isCurrentTerm) {
                        ExpressivePillTag(
                            text = "本学期",
                            tone = ExpressiveTone.SUCCESS,
                        )
                    }
                }
                AnimatedVisibility(
                    visible = showSwipeHint && hintVisible,
                    exit = fadeOut() + shrinkHorizontally(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.SwipeLeft,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "滑动看周末",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            ExpressiveSegmentedSelector(
                options = modeOptions,
                selected = viewMode,
                onSelect = onViewModeChange,
                iconFor = { mode ->
                    if (mode == ScheduleViewMode.GRID) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda
                },
            )
        }
    }
}

@Composable
private fun ScheduleCourseListView(
    courses: List<ScheduleCourse>,
    colorMap: Map<String, Int>,
    onCourseClick: (ScheduleCourse, Int) -> Unit,
) {
    val bottomPad = expressiveListBottomPadding(hasBottomNav = false)
    ReadableContentBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
        ) {
            expressiveSegmentedItems(
                items = courses,
                key = { idx, item -> "${item.uniqueKey}_$idx" },
            ) { index, count, course ->
                val colorIdx = colorMap[course.courseCode] ?: (index % COURSE_COLORS.size)
                val color = rememberCourseColor(colorIdx)
                val firstSlot = course.timeAndPlaceList.firstOrNull()
                val slotSummary = when {
                    firstSlot == null -> "无固定排课时间"
                    course.timeAndPlaceList.size == 1 -> {
                        val day = WEEKDAYS_FULL.getOrElse(firstSlot.classDay) { "" }
                        val loc = listOf(firstSlot.teachingBuildingName, firstSlot.classroomName)
                            .filter { it.isNotBlank() }
                            .joinToString(" ")
                        listOf("$day 第${firstSlot.classSessions}-${firstSlot.endSession}节", loc)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                    }

                    else -> {
                        val day = WEEKDAYS_FULL.getOrElse(firstSlot.classDay) { "" }
                        "$day 第${firstSlot.classSessions}-${firstSlot.endSession}节 等 ${course.timeAndPlaceList.size} 个时段"
                    }
                }
                val subtitle = listOf(course.attendClassTeacher, slotSummary)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")

                ExpressiveSegmentedRow(
                    index = index,
                    count = count,
                    title = course.courseName,
                    subtitle = subtitle,
                    overline = course.coursePropertiesName.takeIf { it.isNotBlank() },
                    leadingContent = {
                        ExpressiveShapeBadge(
                            shape = ExpressiveShapeKind.COOKIE_9,
                            size = 42.dp,
                            containerColor = color.bg,
                            contentColor = color.text,
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                        )
                    },
                    trailingContent = {
                        ExpressivePillTag(
                            text = "${formatUnits(course.unit)} 学分",
                            tone = ExpressiveTone.SURFACE_HIGH,
                        )
                    },
                    chevron = true,
                    onClick = { onCourseClick(course, colorIdx) },
                )
            }
        }
    }
}

// ==================== 网格组件 ====================

@Composable
internal fun ScheduleGrid(
    grid: Map<String, List<GridCell>>,
    maxSession: Int,
    onCellClick: (GridCell) -> Unit,
    modifier: Modifier = Modifier,
    highlightToday: Boolean = false,
    bottomPadding: Dp = 20.dp,
    onHorizontalScrollableChanged: ((Boolean) -> Unit)? = null,
) {
    val isWide = LocalIsWideScreen.current
    val horizontalScroll = rememberScrollState()
    val verticalScroll = rememberScrollState()
    val today = if (highlightToday) todayDayIndex() else 0
    val rowHeight = if (isWide) 60.dp else ROW_HEIGHT
    val timeColWidth = if (isWide) 46.dp else TIME_COL_WIDTH
    val hairlineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
    val breakHairlineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val headerBg = MaterialTheme.colorScheme.surfaceContainerLow
    val todayColumnTint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.14f)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val availableDaysWidth = (maxWidth - timeColWidth).coerceAtLeast(280.dp)
        val fitAllDays = isWide || availableDaysWidth >= 72.dp * TOTAL_DAYS
        val dayColWidth = if (fitAllDays) {
            availableDaysWidth / TOTAL_DAYS
        } else {
            (availableDaysWidth / 5f).coerceAtLeast(DAY_COL_WIDTH)
        }

        LaunchedEffect(fitAllDays) {
            onHorizontalScrollableChanged?.invoke(!fitAllDays)
        }

        Column(Modifier.fillMaxSize()) {
            // Tonal 星期顶栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HEADER_HEIGHT)
                    .background(headerBg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(timeColWidth)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "节次",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    )
                }
                Row(
                    modifier = if (fitAllDays) {
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    } else {
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(horizontalScroll)
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (d in 1..TOTAL_DAYS) {
                        val isToday = d == today
                        val cellModifier = if (fitAllDays) {
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        } else {
                            Modifier
                                .width(dayColWidth)
                                .fillMaxHeight()
                        }
                        Box(
                            modifier = cellModifier,
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isToday) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "周${WEEKDAYS[d - 1]}",
                                        style = MaterialTheme.typography.labelMediumEmphasized,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                            } else {
                                Text(
                                    text = "周${WEEKDAYS[d - 1]}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = hairlineColor)

            // 课表主体（纵向滚动 + 窄屏横向联动滚动）
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(verticalScroll)
                    .padding(bottom = bottomPadding),
            ) {
                // 左侧节次时间列
                Column(
                    modifier = Modifier
                        .width(timeColWidth)
                        .background(headerBg.copy(alpha = 0.5f))
                        .drawBehind {
                            val strokePx = 0.5.dp.toPx()
                            val rowPx = rowHeight.toPx()
                            drawLine(
                                color = hairlineColor,
                                start = Offset(size.width - strokePx / 2f, 0f),
                                end = Offset(size.width - strokePx / 2f, size.height),
                                strokeWidth = strokePx,
                            )
                            for (s in 1 until maxSession) {
                                val y = s * rowPx
                                val isBreak = s == 4 || s == 8
                                drawLine(
                                    color = if (isBreak) breakHairlineColor else hairlineColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = if (isBreak) 1.dp.toPx() else strokePx,
                                )
                            }
                        },
                ) {
                    for (s in 1..maxSession) {
                        Column(
                            modifier = Modifier
                                .height(rowHeight)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = "$s",
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            SESSION_START_TIMES[s]?.let { time ->
                                Text(
                                    text = time,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.5.sp,
                                        lineHeight = 10.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                                )
                            }
                        }
                    }
                }

                // 右侧 7 天课程网格
                val scrollContainerMod = if (fitAllDays) {
                    Modifier.weight(1f)
                } else {
                    Modifier
                        .weight(1f)
                        .horizontalScroll(horizontalScroll)
                }
                Box(modifier = scrollContainerMod) {
                    val innerGridMod = if (fitAllDays) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier.width(dayColWidth * TOTAL_DAYS)
                    }
                    Row(
                        modifier = innerGridMod.drawBehind {
                            val strokePx = 0.5.dp.toPx()
                            val rowPx = rowHeight.toPx()
                            val colPx = size.width / TOTAL_DAYS
                            if (today in 1..TOTAL_DAYS) {
                                drawRect(
                                    color = todayColumnTint,
                                    topLeft = Offset((today - 1) * colPx, 0f),
                                    size = Size(colPx, size.height),
                                )
                            }
                            for (d in 1 until TOTAL_DAYS) {
                                val x = d * colPx
                                drawLine(
                                    color = hairlineColor,
                                    start = Offset(x, 0f),
                                    end = Offset(x, size.height),
                                    strokeWidth = strokePx,
                                )
                            }
                            for (s in 1 until maxSession) {
                                val y = s * rowPx
                                val isBreak = s == 4 || s == 8
                                drawLine(
                                    color = if (isBreak) breakHairlineColor else hairlineColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = if (isBreak) 1.dp.toPx() else strokePx,
                                )
                            }
                        },
                    ) {
                        for (day in 1..TOTAL_DAYS) {
                            val colMod = if (fitAllDays) {
                                Modifier.weight(1f)
                            } else {
                                Modifier.width(dayColWidth)
                            }
                            ScheduleDayColumn(
                                grid = grid,
                                day = day,
                                maxSession = maxSession,
                                rowHeight = rowHeight,
                                isWide = isWide,
                                onCellClick = onCellClick,
                                modifier = colMod,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ScheduleDayColumn(
    grid: Map<String, List<GridCell>>,
    day: Int,
    maxSession: Int,
    rowHeight: Dp,
    isWide: Boolean,
    onCellClick: (GridCell) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        var session = 1
        while (session <= maxSession) {
            val cells = grid["$day-$session"]
            if (cells != null && cells.isNotEmpty()) {
                val rawSpan = cells.maxOf { it.rowSpan }.coerceAtLeast(1)
                val span = rawSpan.coerceAtMost(maxSession - session + 1)
                val cellHeight = rowHeight * span
                val blockModifier = Modifier
                    .fillMaxWidth()
                    .height(cellHeight)
                    .padding(2.dp)
                if (cells.size == 1) {
                    CourseBlock(
                        cell = cells[0],
                        isWide = isWide,
                        modifier = blockModifier,
                        onClick = { onCellClick(cells[0]) },
                    )
                } else {
                    MultiCourseBlock(
                        cells = cells,
                        isWide = isWide,
                        modifier = blockModifier,
                        onLongClick = onCellClick,
                    )
                }
                session += span
            } else if (isCoveredByAbove(grid, day, session)) {
                session++
            } else {
                Spacer(
                    Modifier
                        .fillMaxWidth()
                        .height(rowHeight),
                )
                session++
            }
        }
    }
}

/** 多课程重叠块：底部指示条+页码标识重叠，点击切换，长按详情 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MultiCourseBlock(
    cells: List<GridCell>,
    isWide: Boolean,
    modifier: Modifier,
    onLongClick: (GridCell) -> Unit,
) {
    var currentIndex by remember(cells) { mutableIntStateOf(0) }
    val idx = currentIndex % cells.size
    val cell = cells[idx]
    val color = rememberCourseColor(cell.colorIndex)
    val haptics = rememberExpressiveHaptics()
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .clip(shape)
            .background(color.bg)
            .border(BorderStroke(0.75.dp, color.border.copy(alpha = 0.3f)), shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(color = color.border),
                onClick = {
                    haptics.tick()
                    currentIndex = (currentIndex + 1) % cells.size
                },
                onLongClick = {
                    haptics.confirm()
                    onLongClick(cell)
                },
            ),
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 4.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .fillMaxHeight()
                    .padding(vertical = 3.dp)
                    .clip(CircleShape)
                    .background(color.border),
            )
            Column(Modifier.padding(start = 7.dp, end = 2.dp)) {
                CourseBlockContent(cell = cell, color = color, isWide = isWide)
            }
        }
        // 底部多课程彩色指示条 + 页码
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            cells.forEachIndexed { dotIdx, item ->
                val dotColor = rememberCourseColor(item.colorIndex).border
                Box(
                    modifier = Modifier
                        .padding(horizontal = 1.dp)
                        .height(3.dp)
                        .width(if (dotIdx == idx) 10.dp else 4.dp)
                        .clip(CircleShape)
                        .background(if (dotIdx == idx) dotColor else dotColor.copy(alpha = 0.4f)),
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "${idx + 1}/${cells.size}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = color.text.copy(alpha = 0.72f),
            )
        }
    }
}

@Composable
internal fun CourseBlock(
    cell: GridCell,
    isWide: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val color = rememberCourseColor(cell.colorIndex)
    val haptics = rememberExpressiveHaptics()
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .clip(shape)
            .background(color.bg)
            .border(BorderStroke(0.75.dp, color.border.copy(alpha = 0.26f)), shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = color.border),
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .width(3.dp)
                .fillMaxHeight()
                .padding(vertical = 4.dp)
                .clip(CircleShape)
                .background(color.border),
        )
        Column(Modifier.padding(start = 7.dp, end = 2.dp)) {
            CourseBlockContent(cell = cell, color = color, isWide = isWide)
        }
    }
}

@Composable
internal fun CourseBlockContent(
    cell: GridCell,
    color: CourseColor,
    isWide: Boolean = false,
) {
    val titleSize = if (isWide) 11.5.sp else 10.5.sp
    val titleLineHeight = if (isWide) 14.sp else 13.sp
    val locationStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = if (isWide) 9.5.sp else 9.sp,
        lineHeight = 11.5.sp,
        fontWeight = FontWeight.Medium,
    )
    val metaStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = 8.5.sp,
        lineHeight = 10.5.sp,
        fontWeight = FontWeight.Normal,
    )

    Text(
        text = cell.course.courseName,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = titleSize,
            fontWeight = FontWeight.Bold,
            lineHeight = titleLineHeight,
        ),
        color = color.text,
        maxLines = if (cell.rowSpan >= 2) 3 else 1,
        overflow = TextOverflow.Ellipsis,
    )
    val location = listOf(cell.timePlace.teachingBuildingName, cell.timePlace.classroomName)
        .filter { it.isNotBlank() }
        .joinToString(" ")
    if (location.isNotBlank()) {
        Spacer(Modifier.height(2.dp))
        Text(
            text = location,
            style = locationStyle,
            color = color.text.copy(alpha = 0.82f),
            maxLines = if (cell.rowSpan >= 2) 2 else 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (cell.rowSpan >= 2 && cell.course.attendClassTeacher.isNotBlank()) {
        Spacer(Modifier.height(1.dp))
        Text(
            text = cell.course.attendClassTeacher,
            style = metaStyle,
            color = color.text.copy(alpha = 0.68f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (cell.rowSpan >= 2 && cell.mergedWeeks.isNotBlank()) {
        Text(
            text = cell.mergedWeeks,
            style = metaStyle,
            color = color.text.copy(alpha = 0.58f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ==================== 课程详情 ExpressiveBottomSheet ====================

private data class CourseDetailField(
    val label: String,
    val value: String,
    val icon: ImageVector,
    val shape: ExpressiveShapeKind,
    val tone: ExpressiveTone,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CourseDetailSheet(
    cell: GridCell,
    onDismiss: () -> Unit,
) {
    val color = rememberCourseColor(cell.colorIndex)
    val dayStr = WEEKDAYS_FULL.getOrElse(cell.timePlace.classDay) { "" }
    val sessionRangeText = "第${cell.timePlace.classSessions}-${cell.timePlace.endSession}节"
    val clockRange = sessionTimeRange(cell.timePlace.classSessions, cell.timePlace.endSession)
    val timeDetail = listOf(dayStr, sessionRangeText, clockRange)
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    val details = buildList {
        if (cell.course.attendClassTeacher.isNotBlank()) {
            add(CourseDetailField("授课教师", cell.course.attendClassTeacher, Icons.Rounded.Person, ExpressiveShapeKind.CIRCLE, ExpressiveTone.PRIMARY))
        }
        if (timeDetail.isNotBlank()) {
            add(CourseDetailField("上课时间", timeDetail, Icons.Rounded.Schedule, ExpressiveShapeKind.COOKIE_7, ExpressiveTone.SECONDARY))
        }
        if (cell.timePlace.locationDescription.isNotBlank()) {
            add(CourseDetailField("上课地点", cell.timePlace.locationDescription, Icons.Rounded.LocationOn, ExpressiveShapeKind.SQUARE, ExpressiveTone.TERTIARY))
        }
        if (cell.mergedWeeks.isNotBlank()) {
            add(CourseDetailField("上课周次", cell.mergedWeeks, Icons.Rounded.DateRange, ExpressiveShapeKind.COOKIE_6, ExpressiveTone.PRIMARY))
        }
        add(CourseDetailField("课程学分", "${formatUnits(cell.course.unit)} 学分", Icons.Rounded.School, ExpressiveShapeKind.SUNNY, ExpressiveTone.SUCCESS))
        if (cell.course.coursePropertiesName.isNotBlank()) {
            add(CourseDetailField("课程性质", cell.course.coursePropertiesName, Icons.Rounded.Category, ExpressiveShapeKind.CLOVER_4, ExpressiveTone.NEUTRAL))
        }
        cell.course.courseCategoryName?.takeIf { it.isNotBlank() }?.let { category ->
            add(CourseDetailField("课程类别", category, Icons.Rounded.Bookmark, ExpressiveShapeKind.SLANTED, ExpressiveTone.NEUTRAL))
        }
        if (cell.course.examTypeName.isNotBlank()) {
            add(CourseDetailField("考试方式", cell.course.examTypeName, Icons.Rounded.Quiz, ExpressiveShapeKind.SOFT_BURST, ExpressiveTone.WARNING))
        }
    }

    ExpressiveBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ExpressiveShapeBadge(
                    shape = ExpressiveShapeKind.COOKIE_9,
                    size = 52.dp,
                    containerColor = color.bg,
                    contentColor = color.text,
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = cell.course.courseName,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (cell.course.courseCode.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = buildString {
                                append("课程号 ${cell.course.courseCode}")
                                if (cell.course.courseSequence.isNotBlank()) {
                                    append(" · 课序号 ${cell.course.courseSequence}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressivePillTag(
                    text = "${formatUnits(cell.course.unit)} 学分",
                    tone = ExpressiveTone.PRIMARY,
                )
                if (cell.course.coursePropertiesName.isNotBlank()) {
                    ExpressivePillTag(
                        text = cell.course.coursePropertiesName,
                        tone = ExpressiveTone.SECONDARY,
                    )
                }
                cell.course.courseCategoryName?.takeIf { it.isNotBlank() }?.let {
                    ExpressivePillTag(text = it, tone = ExpressiveTone.TERTIARY)
                }
                if (cell.course.examTypeName.isNotBlank()) {
                    ExpressivePillTag(
                        text = cell.course.examTypeName,
                        tone = ExpressiveTone.WARNING,
                    )
                }
            }

            ExpressiveSegmentedColumn {
                details.forEachIndexed { index, item ->
                    ExpressiveSegmentedRow(
                        index = index,
                        count = details.size,
                        title = item.value,
                        overline = item.label,
                        icon = item.icon,
                        badgeShape = item.shape,
                        badgeTone = item.tone,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseOverviewDetailSheet(
    course: ScheduleCourse,
    colorIndex: Int,
    onDismiss: () -> Unit,
) {
    val firstSlot = course.timeAndPlaceList.firstOrNull()
    if (firstSlot != null && course.timeAndPlaceList.size == 1) {
        CourseDetailSheet(
            cell = GridCell(
                course = course,
                timePlace = firstSlot,
                rowSpan = firstSlot.continuingSession.coerceAtLeast(1),
                colorIndex = colorIndex,
                mergedWeeks = firstSlot.weekDescription,
            ),
            onDismiss = onDismiss,
        )
        return
    }

    val color = rememberCourseColor(colorIndex)
    val metaItems = buildList {
        if (course.attendClassTeacher.isNotBlank()) {
            add(CourseDetailField("授课教师", course.attendClassTeacher, Icons.Rounded.Person, ExpressiveShapeKind.CIRCLE, ExpressiveTone.PRIMARY))
        }
        add(CourseDetailField("课程学分", "${formatUnits(course.unit)} 学分", Icons.Rounded.School, ExpressiveShapeKind.SUNNY, ExpressiveTone.SUCCESS))
        if (course.coursePropertiesName.isNotBlank()) {
            add(CourseDetailField("课程性质", course.coursePropertiesName, Icons.Rounded.Category, ExpressiveShapeKind.CLOVER_4, ExpressiveTone.NEUTRAL))
        }
        course.courseCategoryName?.takeIf { it.isNotBlank() }?.let {
            add(CourseDetailField("课程类别", it, Icons.Rounded.Bookmark, ExpressiveShapeKind.SLANTED, ExpressiveTone.NEUTRAL))
        }
        if (course.examTypeName.isNotBlank()) {
            add(CourseDetailField("考试方式", course.examTypeName, Icons.Rounded.Quiz, ExpressiveShapeKind.SOFT_BURST, ExpressiveTone.WARNING))
        }
    }

    ExpressiveBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ExpressiveShapeBadge(
                    shape = ExpressiveShapeKind.COOKIE_9,
                    size = 52.dp,
                    containerColor = color.bg,
                    contentColor = color.text,
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = course.courseName,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (course.courseCode.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "课程号 ${course.courseCode}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            ExpressiveSegmentedColumn {
                metaItems.forEachIndexed { index, item ->
                    ExpressiveSegmentedRow(
                        index = index,
                        count = metaItems.size,
                        title = item.value,
                        overline = item.label,
                        icon = item.icon,
                        badgeShape = item.shape,
                        badgeTone = item.tone,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    )
                }
            }

            if (course.timeAndPlaceList.isNotEmpty()) {
                ExpressiveSegmentedColumn(
                    header = {
                        ExpressiveSectionHeader(
                            title = "上课安排",
                            count = course.timeAndPlaceList.size,
                        )
                    },
                ) {
                    course.timeAndPlaceList.forEachIndexed { index, tp ->
                        val day = WEEKDAYS_FULL.getOrElse(tp.classDay) { "" }
                        val timeTitle = "$day 第${tp.classSessions}-${tp.endSession}节 · ${sessionTimeRange(tp.classSessions, tp.endSession)}"
                        val sub = listOf(tp.locationDescription, tp.weekDescription)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                        ExpressiveSegmentedRow(
                            index = index,
                            count = course.timeAndPlaceList.size,
                            title = timeTitle,
                            subtitle = sub.takeIf { it.isNotBlank() },
                            icon = Icons.Rounded.Schedule,
                            badgeShape = ExpressiveShapeKind.COOKIE_7,
                            badgeTone = ExpressiveTone.SECONDARY,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        )
                    }
                }
            }
        }
    }
}

// ==================== 学期选择 ExpressiveBottomSheet ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SemesterPickerSheet(
    terms: List<TermItem>,
    selectedTerm: TermItem?,
    onSelect: (TermItem) -> Unit,
    onDismiss: () -> Unit,
) {
    ExpressiveBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveSectionHeader(
                title = "选择学期",
                count = terms.size,
                prominent = true,
            )
            ExpressiveSegmentedColumn {
                terms.forEachIndexed { index, term ->
                    val isSelected = term == selectedTerm
                    ExpressiveSegmentedRow(
                        index = index,
                        count = terms.size,
                        title = term.termName,
                        subtitle = term.termCode,
                        icon = if (term.isCurrent) Icons.Rounded.Today else Icons.Rounded.CalendarMonth,
                        badgeShape = if (term.isCurrent) ExpressiveShapeKind.COOKIE_9 else ExpressiveShapeKind.CIRCLE,
                        badgeTone = when {
                            isSelected -> ExpressiveTone.PRIMARY
                            term.isCurrent -> ExpressiveTone.TERTIARY
                            else -> ExpressiveTone.NEUTRAL
                        },
                        selected = isSelected,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        trailingContent = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (term.isCurrent) {
                                    ExpressivePillTag(
                                        text = "当前",
                                        tone = ExpressiveTone.SUCCESS,
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "已选中",
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        },
                        onClick = { onSelect(term) },
                    )
                }
            }
        }
    }
}

// ==================== 课表导出 ExpressiveBottomSheet ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleExportSheet(
    title: String,
    subtitle: String,
    courses: List<ScheduleCourse>,
    termName: String,
    totalUnits: Double,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val snack = LocalExpressiveSnack.current
    val scope = rememberCoroutineScope()
    var isExporting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var inlineSuccessMessage by remember { mutableStateOf<String?>(null) }

    fun triggerExport() {
        if (isExporting) return
        isExporting = true
        errorMessage = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                ScheduleImageExporter.exportScheduleImage(
                    context = context,
                    courses = courses,
                    termName = termName,
                    courseCount = courses.size,
                    totalUnits = totalUnits,
                )
            }
            isExporting = false
            result.fold(
                onSuccess = { msg ->
                    if (snack != null) {
                        snack.show(
                            message = msg,
                            icon = Icons.Rounded.CheckCircle,
                            tone = ExpressiveTone.SUCCESS,
                        )
                        onDismiss()
                    } else {
                        inlineSuccessMessage = msg
                    }
                },
                onFailure = { err ->
                    val errText = err.message ?: "未知错误"
                    errorMessage = errText
                    snack?.show(
                        message = "导出失败：$errText",
                        icon = Icons.Rounded.ErrorOutline,
                        tone = ExpressiveTone.ERROR,
                    )
                },
            )
        }
    }

    ExpressiveBottomSheet(
        onDismissRequest = { if (!isExporting) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ExpressiveShapeBadge(
                    shape = ExpressiveShapeKind.CLOVER_4,
                    size = 52.dp,
                    tone = ExpressiveTone.PRIMARY,
                    icon = Icons.Rounded.Download,
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            when {
                isExporting -> {
                    ExpressiveCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = ExpressiveTone.SURFACE,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            ExpressiveLoadingIndicator(
                                modifier = Modifier.size(44.dp),
                                contained = true,
                            )
                            Column {
                                Text(
                                    text = "正在生成课程表图片…",
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "渲染高清排版并写入系统相册",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                inlineSuccessMessage != null -> {
                    ExpressiveCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = ExpressiveTone.SUCCESS,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Text(
                                text = inlineSuccessMessage!!,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    Button(
                        onClick = onDismiss,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("完成", fontWeight = FontWeight.SemiBold)
                    }
                }

                else -> {
                    errorMessage?.let { err ->
                        ExpressiveCard(
                            modifier = Modifier.fillMaxWidth(),
                            tone = ExpressiveTone.ERROR,
                            contentPadding = PaddingValues(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null)
                                Text(
                                    text = "导出失败：$err",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }

                    ExpressiveSegmentedColumn {
                        ExpressiveSegmentedRow(
                            index = 0,
                            count = 1,
                            title = "保存为高清图片 (PNG)",
                            subtitle = "自动排版整张课表并保存至系统相册",
                            icon = Icons.Rounded.Image,
                            badgeShape = ExpressiveShapeKind.COOKIE_7,
                            badgeTone = ExpressiveTone.SECONDARY,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            trailingContent = {
                                ExpressivePillTag(
                                    text = "相册",
                                    tone = ExpressiveTone.PRIMARY,
                                )
                            },
                            chevron = true,
                            onClick = { triggerExport() },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("取消")
                        }
                        Button(
                            onClick = { triggerExport() },
                            shape = CircleShape,
                        ) {
                            Text(
                                text = if (errorMessage != null) "重试导出" else "立即导出",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==================== 使用提示 ExpressiveBottomSheet ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleTipsSheet(
    onDismiss: () -> Unit,
    onDismissForever: () -> Unit,
) {
    val tips = listOf(
        Triple("点击课程格子", "查看教师、教室、学分、周次与考试方式等详情", Icons.Rounded.TouchApp),
        Triple("重叠课程切换", "底部彩色指示条与页码代表时段重叠，轻点即可切换课程", Icons.Rounded.Layers),
        Triple("长按重叠课程", "长按重叠课程卡片直接打开当前显示课程的详情", Icons.Rounded.Schedule),
        Triple("自适应全周视图", "窄屏左右滑动可查看周六、周日；宽屏自动平铺全部七天", Icons.Rounded.SwipeLeft),
    )
    val shapes = listOf(
        ExpressiveShapeKind.COOKIE_7,
        ExpressiveShapeKind.CLOVER_4,
        ExpressiveShapeKind.SQUARE,
        ExpressiveShapeKind.COOKIE_9,
    )
    val tones = listOf(
        ExpressiveTone.PRIMARY,
        ExpressiveTone.SECONDARY,
        ExpressiveTone.TERTIARY,
        ExpressiveTone.SUCCESS,
    )

    ExpressiveBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ExpressiveShapeBadge(
                    shape = ExpressiveShapeKind.SUNNY,
                    size = 48.dp,
                    tone = ExpressiveTone.TERTIARY,
                    icon = Icons.Rounded.Lightbulb,
                )
                Column {
                    Text(
                        text = "课程表使用提示",
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "快速上手课表交互手势",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ExpressiveSegmentedColumn {
                tips.forEachIndexed { index, (title, desc, icon) ->
                    ExpressiveSegmentedRow(
                        index = index,
                        count = tips.size,
                        title = title,
                        subtitle = desc,
                        icon = icon,
                        badgeShape = shapes[index % shapes.size],
                        badgeTone = tones[index % tones.size],
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                TextButton(onClick = onDismissForever) {
                    Text("不再提示")
                }
                Button(
                    onClick = onDismiss,
                    shape = CircleShape,
                ) {
                    Text("知道了", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
