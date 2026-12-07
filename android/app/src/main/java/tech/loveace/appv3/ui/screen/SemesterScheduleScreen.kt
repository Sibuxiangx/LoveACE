package tech.loveace.appv3.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.ViewDay
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.data.model.ScheduleCourse
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveFilterStrip
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressivePullToRefreshBox
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedRow
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedSelector
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveStateKind
import tech.loveace.appv3.ui.designsystem.ExpressiveStateView
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.ExpressiveWeekStrip
import tech.loveace.appv3.ui.designsystem.LocalExpressiveSnack
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.expressiveSegmentedItems
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.ScheduleViewModel
import tech.loveace.appv3.ui.viewmodel.SemesterStatus
import tech.loveace.appv3.ui.viewmodel.SemesterViewModel
import tech.loveace.appv3.widget.WidgetExamCard
import tech.loveace.appv3.widget.sessionTimeRange

private enum class SemesterViewMode { WEEK, DAY }

/**
 * 学期课表（分周视图）：只看教务当前学期（TermItem.isCurrent），按教学周切换。
 * 与「课表总览」（ScheduleScreen，整学期）是两个入口。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SemesterScheduleScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: ScheduleViewModel = viewModel(),
    semesterVm: SemesterViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val semesterState by semesterVm.uiState.collectAsStateWithLifecycle()
    val isWide = LocalIsWideScreen.current
    val snack = LocalExpressiveSnack.current

    var selectedWeek by remember { mutableIntStateOf(0) }
    var selectedDay by remember { mutableIntStateOf(todayDayIndex()) }
    var viewMode by remember { mutableStateOf(SemesterViewMode.WEEK) }
    var selectedCell by remember { mutableStateOf<GridCell?>(null) }
    var showExportSheet by remember { mutableStateOf(false) }

    val semStatus = semesterState.status
    val currentWeek = (semStatus as? SemesterStatus.InSession)?.currentWeek ?: 0
    val totalWeeks = (semStatus as? SemesterStatus.InSession)?.totalWeeks ?: 0

    // 教学周数据到位后定位到本周（仅首次/学期周变化时）
    LaunchedEffect(currentWeek) {
        if (currentWeek > 0) selectedWeek = currentWeek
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

    val effectiveWeek = selectedWeek.coerceAtLeast(1)
    val inferredMaxWeek = remember(state.courses) {
        state.courses
            .flatMap { it.timeAndPlaceList }
            .maxOfOrNull { it.classWeek.lastIndexOf('1') + 1 }
            ?.coerceIn(1, 24)
            ?: 20
    }
    val displayTotalWeeks = remember(totalWeeks, inferredMaxWeek, effectiveWeek) {
        (if (totalWeeks > 0) totalWeeks else inferredMaxWeek).coerceAtLeast(effectiveWeek)
    }
    val weeksList = remember(displayTotalWeeks) { (1..displayTotalWeeks).toList() }

    val weekCourses = remember(state.courses, effectiveWeek) {
        filterCoursesByWeek(state.courses, effectiveWeek)
    }
    val subtitleText = state.selectedTerm?.termName
        ?: (semStatus as? SemesterStatus.InSession)?.semesterName
        ?: "本学期"

    val refreshAction: () -> Unit = {
        state.selectedTerm?.let { vm.loadSchedule(it.termCode) } ?: vm.loadTerms()
        semesterVm.loadSemesterInfo()
    }

    val jumpToCurrentWeek: () -> Unit = {
        if (currentWeek > 0) {
            val changed = selectedWeek != currentWeek || selectedDay != todayDayIndex()
            selectedWeek = currentWeek
            selectedDay = todayDayIndex()
            if (changed) {
                snack?.show(
                    message = "已跳转到第 $currentWeek 周（本周）",
                    icon = Icons.Rounded.Today,
                    tone = ExpressiveTone.PRIMARY,
                )
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            ExpressiveTopAppBar(
                title = "学期课表",
                subtitle = subtitleText,
                onBack = onBack,
                actions = {
                    if (currentWeek > 0) {
                        ExpressiveIconAction(
                            icon = Icons.Rounded.Today,
                            contentDescription = "回到本周",
                            onClick = jumpToCurrentWeek,
                            shape = ExpressiveShapeKind.COOKIE_7,
                            tone = ExpressiveTone.PRIMARY,
                            filled = selectedWeek != currentWeek,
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
                    if (weekCourses.isNotEmpty()) {
                        ExpressiveIconAction(
                            icon = Icons.Rounded.Download,
                            contentDescription = "导出本周课表",
                            onClick = { showExportSheet = true },
                            shape = ExpressiveShapeKind.CLOVER_4,
                            tone = ExpressiveTone.SECONDARY,
                        )
                    }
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
                when (semStatus) {
                    is SemesterStatus.ExamWeek -> {
                        ExamWeekNoticeBanner(
                            exam = semStatus.nextExam,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }

                    is SemesterStatus.Vacation -> {
                        VacationNoticeBanner(
                            status = semStatus,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }

                    else -> Unit
                }

                when {
                    state.isLoading && state.courses.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.LOADING,
                                title = "正在加载学期课表",
                                description = subtitleText,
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
                                title = "本学期暂无课表",
                                description = "教务系统暂未同步到本学期课程",
                                actionText = "刷新",
                                onAction = refreshAction,
                            )
                        }
                    }

                    else -> {
                        val grid = remember(weekCourses, state.courses) {
                            buildGrid(courses = weekCourses, colorSeedCourses = state.courses)
                        }
                        val maxSession = remember(grid) { getMaxUsedSession(grid) }
                        val totalSlots = remember(weekCourses) {
                            weekCourses.sumOf { it.timeAndPlaceList.size }
                        }
                        val isCurrentWeekSelected = currentWeek > 0 && currentWeek == effectiveWeek

                        // 教学周横向选择器
                        ExpressiveWeekStrip(
                            selected = effectiveWeek,
                            currentWeek = currentWeek.takeIf { it > 0 },
                            weeks = weeksList,
                            onSelect = { selectedWeek = it },
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                        )

                        // 周次摘要 + 周/日视图切换
                        SemesterSummaryAndModeBar(
                            effectiveWeek = effectiveWeek,
                            currentWeek = currentWeek,
                            courseCount = weekCourses.size,
                            slotCount = totalSlots,
                            isCurrentWeek = isCurrentWeekSelected,
                            viewMode = viewMode,
                            isWide = isWide,
                            onViewModeChange = { viewMode = it },
                            onJumpToCurrentWeek = jumpToCurrentWeek,
                        )

                        AnimatedContent(
                            targetState = viewMode,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            label = "semester_schedule_mode",
                        ) { mode ->
                            when (mode) {
                                SemesterViewMode.WEEK -> {
                                    if (weekCourses.isEmpty()) {
                                        Box(
                                            Modifier
                                                .fillMaxSize()
                                                .verticalScroll(rememberScrollState()),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            ExpressiveStateView(
                                                kind = ExpressiveStateKind.EMPTY,
                                                title = "第 $effectiveWeek 周暂无课程",
                                                description = "可滑动上方周次栏查看其他教学周安排",
                                                actionText = if (currentWeek > 0 && currentWeek != effectiveWeek) "回到本周" else null,
                                                onAction = if (currentWeek > 0 && currentWeek != effectiveWeek) jumpToCurrentWeek else null,
                                            )
                                        }
                                    } else {
                                        ScheduleGrid(
                                            grid = grid,
                                            maxSession = maxSession,
                                            highlightToday = isCurrentWeekSelected,
                                            onCellClick = { selectedCell = it },
                                            bottomPadding = expressiveListBottomPadding(hasBottomNav = false),
                                        )
                                    }
                                }

                                SemesterViewMode.DAY -> {
                                    SemesterDayScheduleView(
                                        grid = grid,
                                        effectiveWeek = effectiveWeek,
                                        selectedDay = selectedDay,
                                        todayIndex = if (isCurrentWeekSelected) todayDayIndex() else 0,
                                        onSelectDay = { selectedDay = it },
                                        onCellClick = { selectedCell = it },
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

    if (showExportSheet && weekCourses.isNotEmpty()) {
        val exportTermTitle = "$subtitleText · 第${effectiveWeek}周"
        val weekUnits = remember(weekCourses) { weekCourses.sumOf { it.unit } }
        ScheduleExportSheet(
            title = "导出本周课程表",
            subtitle = "$exportTermTitle · ${weekCourses.size} 门课",
            courses = weekCourses,
            termName = exportTermTitle,
            totalUnits = weekUnits,
            onDismiss = { showExportSheet = false },
        )
    }
}

@Composable
private fun SemesterSummaryAndModeBar(
    effectiveWeek: Int,
    currentWeek: Int,
    courseCount: Int,
    slotCount: Int,
    isCurrentWeek: Boolean,
    viewMode: SemesterViewMode,
    isWide: Boolean,
    onViewModeChange: (SemesterViewMode) -> Unit,
    onJumpToCurrentWeek: () -> Unit,
) {
    val modeOptions = remember {
        listOf(
            SemesterViewMode.WEEK to "周视图",
            SemesterViewMode.DAY to "日视图",
        )
    }

    val summaryTags: @Composable () -> Unit = {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressivePillTag(
                text = "第 $effectiveWeek 周",
                tone = if (isCurrentWeek) ExpressiveTone.PRIMARY else ExpressiveTone.NEUTRAL,
                filled = isCurrentWeek,
            )
            ExpressivePillTag(
                text = "$courseCount 门课 · $slotCount 节",
                tone = ExpressiveTone.SURFACE_HIGH,
            )
            if (isCurrentWeek) {
                ExpressivePillTag(
                    text = "本周",
                    tone = ExpressiveTone.SUCCESS,
                )
            } else if (currentWeek > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onJumpToCurrentWeek),
                ) {
                    ExpressivePillTag(
                        text = "回第${currentWeek}周",
                        tone = ExpressiveTone.SECONDARY,
                        icon = Icons.Rounded.Today,
                    )
                }
            }
        }
    }

    if (isWide) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(Modifier.weight(1f)) {
                summaryTags()
            }
            Spacer(Modifier.width(12.dp))
            ExpressiveSegmentedSelector(
                options = modeOptions,
                selected = viewMode,
                onSelect = onViewModeChange,
                modifier = Modifier.widthIn(max = 220.dp),
                iconFor = { mode ->
                    if (mode == SemesterViewMode.WEEK) Icons.Rounded.ViewWeek else Icons.Rounded.ViewDay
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
            summaryTags()
            ExpressiveSegmentedSelector(
                options = modeOptions,
                selected = viewMode,
                onSelect = onViewModeChange,
                iconFor = { mode ->
                    if (mode == SemesterViewMode.WEEK) Icons.Rounded.ViewWeek else Icons.Rounded.ViewDay
                },
            )
        }
    }
}

@Composable
private fun SemesterDayScheduleView(
    grid: Map<String, List<GridCell>>,
    effectiveWeek: Int,
    selectedDay: Int,
    todayIndex: Int,
    onSelectDay: (Int) -> Unit,
    onCellClick: (GridCell) -> Unit,
) {
    val dayOptions = remember(todayIndex) {
        (1..TOTAL_DAYS).map { day ->
            val label = buildString {
                append("周${WEEKDAYS[day - 1]}")
                if (day == todayIndex) append(" · 今")
            }
            day to label
        }
    }

    val dayCells = remember(grid, selectedDay) {
        grid.entries
            .filter { (key, _) -> key.startsWith("$selectedDay-") }
            .flatMap { (_, cells) -> cells }
            .sortedWith(compareBy({ it.timePlace.classSessions }, { it.course.courseName }))
    }

    Column(Modifier.fillMaxSize()) {
        ExpressiveFilterStrip(
            options = dayOptions,
            selected = selectedDay,
            onSelect = onSelectDay,
            modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
        )

        if (dayCells.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center,
            ) {
                ExpressiveStateView(
                    kind = ExpressiveStateKind.EMPTY,
                    title = "周${WEEKDAYS[selectedDay - 1]}暂无课程",
                    description = "第 $effectiveWeek 周当天没有安排课程",
                )
            }
        } else {
            val bottomPad = expressiveListBottomPadding(hasBottomNav = false)
            ReadableContentBox(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomPad),
                ) {
                    expressiveSegmentedItems(
                        items = dayCells,
                        key = { idx, cell ->
                            "${cell.course.uniqueKey}_${cell.timePlace.classSessions}_$idx"
                        },
                    ) { index, count, cell ->
                        val color = rememberCourseColor(cell.colorIndex)
                        val sessionBadgeText = if (cell.timePlace.classSessions == cell.timePlace.endSession) {
                            "${cell.timePlace.classSessions}"
                        } else {
                            "${cell.timePlace.classSessions}-${cell.timePlace.endSession}"
                        }
                        val timeRange = sessionTimeRange(cell.timePlace.classSessions, cell.timePlace.endSession)
                        val location = listOf(cell.timePlace.teachingBuildingName, cell.timePlace.classroomName)
                            .filter { it.isNotBlank() }
                            .joinToString(" ")
                        val subtitle = listOf(location, cell.course.attendClassTeacher)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")

                        ExpressiveSegmentedRow(
                            index = index,
                            count = count,
                            title = cell.course.courseName,
                            subtitle = subtitle.takeIf { it.isNotBlank() },
                            overline = "第${cell.timePlace.classSessions}-${cell.timePlace.endSession}节 · $timeRange",
                            leadingContent = {
                                ExpressiveShapeBadge(
                                    shape = ExpressiveShapeKind.COOKIE_7,
                                    size = 44.dp,
                                    containerColor = color.bg,
                                    contentColor = color.text,
                                ) {
                                    Text(
                                        text = sessionBadgeText,
                                        style = MaterialTheme.typography.labelMediumEmphasized.copy(
                                            fontSize = 11.sp,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = color.text,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            },
                            trailingContent = {
                                if (cell.mergedWeeks.isNotBlank()) {
                                    ExpressivePillTag(
                                        text = cell.mergedWeeks,
                                        tone = ExpressiveTone.SURFACE_HIGH,
                                    )
                                }
                            },
                            chevron = true,
                            onClick = { onCellClick(cell) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamWeekNoticeBanner(
    exam: WidgetExamCard,
    modifier: Modifier = Modifier,
) {
    ExpressiveCard(
        modifier = modifier.fillMaxWidth(),
        tone = ExpressiveTone.WARNING,
        radius = 20.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.SOFT_BURST,
                size = 36.dp,
                tone = ExpressiveTone.WARNING,
                filled = true,
                icon = Icons.Rounded.EventNote,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = "考试周 · ${exam.courseName}",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val info = listOf(exam.date.toString(), exam.timeText, exam.location)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                Text(
                    text = info,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val badgeText = when {
                exam.daysUntil <= 0L -> "今天"
                exam.daysUntil == 1L -> "明天"
                else -> "${exam.daysUntil}天后"
            }
            ExpressivePillTag(
                text = badgeText,
                tone = if (exam.daysUntil <= 3L) ExpressiveTone.ERROR else ExpressiveTone.WARNING,
                filled = true,
            )
        }
    }
}

@Composable
private fun VacationNoticeBanner(
    status: SemesterStatus.Vacation,
    modifier: Modifier = Modifier,
) {
    val detail = buildString {
        append(status.message)
        status.nextSemesterName?.let { append(" · 下一学期 $it") }
        status.daysUntilStart?.takeIf { it > 0 }?.let { append("（距开学 ${it} 天）") }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExpressivePillTag(
            text = detail,
            tone = ExpressiveTone.TERTIARY,
            icon = Icons.Rounded.Today,
        )
    }
}

/** 按教学周过滤课程：classWeek 是 01 串（第 i 位 = 第 i+1 周），空/越界视为不限周 */
private fun filterCoursesByWeek(
    courses: List<ScheduleCourse>,
    week: Int,
): List<ScheduleCourse> =
    courses.mapNotNull { course ->
        val filtered = course.timeAndPlaceList.filter { tp ->
            tp.classWeek.isEmpty() || week <= 0 || week > tp.classWeek.length || tp.classWeek[week - 1] == '1'
        }
        if (filtered.isEmpty()) null else course.copy(timeAndPlaceList = filtered)
    }
