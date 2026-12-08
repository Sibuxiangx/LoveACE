package tech.loveace.appv3.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.data.model.TeacherEvaluationCourse
import tech.loveace.appv3.data.model.TeacherEvaluationScoreMode
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveArrival
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressiveLinearProgress
import tech.loveace.appv3.ui.designsystem.ExpressiveLoadingIndicator
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressivePullToRefreshBox
import tech.loveace.appv3.ui.designsystem.ExpressiveSectionHeader
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedRow
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedSelector
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveStateKind
import tech.loveace.appv3.ui.designsystem.ExpressiveStateView
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.HeroAndListSkeleton
import tech.loveace.appv3.ui.designsystem.HeroCard
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.expressiveSegmentedItems
import tech.loveace.appv3.ui.designsystem.rememberExpressiveHaptics
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.RibbonNumeric
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.TeacherEvaluationTaskState
import tech.loveace.appv3.ui.viewmodel.TeacherEvaluationTaskStatus
import tech.loveace.appv3.ui.viewmodel.TeacherEvaluationUiState
import tech.loveace.appv3.ui.viewmodel.TeacherEvaluationViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherEvaluationScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: TeacherEvaluationViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    var showConfirm by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    // No first-visit gate or countdown; ViewModel-scoped batch survives leaving this screen.
    LaunchedEffect(authViewModel.teacherEvaluationService) {
        authViewModel.teacherEvaluationService?.let {
            vm.init(it)
            vm.load()
        }
    }

    if (showConfirm) {
        StartBatchConfirmDialog(
            pendingCount = state.pendingCourses.size,
            scoreMode = state.scoreMode,
            onConfirm = {
                showConfirm = false
                vm.startBatch()
            },
            onDismiss = { showConfirm = false },
        )
    }

    val topSubtitle = when {
        state.isRunning -> "批量执行中 · 请保持前台"
        state.courses.isNotEmpty() -> "待评 ${state.pendingCourses.size} 门 · 共 ${state.courses.size} 门"
        else -> null
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            ExpressiveTopAppBar(
                title = "自动教师评价",
                subtitle = topSubtitle,
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                actions = {
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                        onClick = { vm.load() },
                        enabled = !state.isRunning,
                        shape = ExpressiveShapeKind.COOKIE_7,
                        tone = ExpressiveTone.SURFACE_HIGH,
                    )
                },
            )
        },
    ) { padding ->
        ExpressivePullToRefreshBox(
            isRefreshing = state.isLoading && state.courses.isNotEmpty(),
            onRefresh = { if (!state.isRunning) vm.load() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            TeacherEvaluationContent(
                state = state,
                onStart = { showConfirm = true },
                onStop = { vm.stop() },
                onRetry = { vm.load() },
                onScoreModeChange = { vm.setScoreMode(it) },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun StartBatchConfirmDialog(
    pendingCount: Int,
    scoreMode: TeacherEvaluationScoreMode,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberExpressiveHaptics()
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        icon = {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_9,
                size = 48.dp,
                tone = ExpressiveTone.PRIMARY,
                icon = Icons.Rounded.RateReview,
            )
        },
        title = {
            Text(
                text = "确认开始自动评教？",
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "将只对 $pendingCount 门待评课程创建任务：每 6 秒启动一门，准备表单后等待 140 秒再提交。期间请保持 App 前台；已提交评价无法撤回。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                ExpressivePillTag(
                    text = "评分模式：${scoreMode.label}",
                    tone = ExpressiveTone.SECONDARY,
                    icon = when (scoreMode) {
                        TeacherEvaluationScoreMode.Random -> Icons.Rounded.Shuffle
                        TeacherEvaluationScoreMode.Max -> Icons.Rounded.Grade
                    },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.confirm()
                    onConfirm()
                },
                shape = CircleShape,
            ) {
                Text("开始", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

@Composable
fun TeacherEvaluationContent(
    state: TeacherEvaluationUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    onScoreModeChange: (TeacherEvaluationScoreMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isWide = LocalIsWideScreen.current
    val bottomPadding = expressiveListBottomPadding(hasBottomNav = false)

    when {
        state.isLoading && state.courses.isEmpty() -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (isWide) 24.dp else 16.dp, vertical = 16.dp),
            ) {
                HeroAndListSkeleton(heroHeight = 220.dp, rows = 5)
            }
        }
        state.isClosed -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center,
            ) {
                ExpressiveStateView(
                    kind = ExpressiveStateKind.EMPTY,
                    title = "评价暂未开启",
                    description = state.closedMessage.ifBlank { "当前不在教学评价开放时段，可稍后下拉刷新重试。" },
                    actionText = "重新检查",
                    onAction = onRetry,
                )
            }
        }
        state.error != null && state.courses.isEmpty() -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center,
            ) {
                ExpressiveStateView(
                    kind = ExpressiveStateKind.ERROR,
                    title = "加载失败",
                    description = state.error,
                    actionText = "重试",
                    onAction = onRetry,
                )
            }
        }
        isWide -> {
            AdaptiveTwoPane(
                modifier = modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                leftWeight = 0.44f,
                rightWeight = 0.56f,
                horizontalGap = 20.dp,
                isWide = true,
                first = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ControlPaneItems(
                            state = state,
                            onStart = onStart,
                            onStop = onStop,
                            onRetry = onRetry,
                            onScoreModeChange = onScoreModeChange,
                        )
                    }
                },
                second = {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 2.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        evaluationListItems(state = state)
                    }
                },
            )
        }
        else -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = bottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "control_pane") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        ControlPaneItems(
                            state = state,
                            onStart = onStart,
                            onStop = onStop,
                            onRetry = onRetry,
                            onScoreModeChange = onScoreModeChange,
                        )
                    }
                }
                evaluationListItems(state = state)
            }
        }
    }
}

@Composable
private fun ControlPaneItems(
    state: TeacherEvaluationUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    onScoreModeChange: (TeacherEvaluationScoreMode) -> Unit,
) {
    val latestCompensationLog = remember(state.logs) {
        state.logs.lastOrNull { it.startsWith("批后补偿") }
    }
    val retryingCount = remember(state.tasks) {
        state.tasks.count {
            it.status == TeacherEvaluationTaskStatus.Pending && it.message.contains("重试")
        }
    }

    ExpressiveArrival(order = 0) {
        BatchStatusHeroCard(
            state = state,
            onStart = onStart,
            onStop = onStop,
        )
    }

    ExpressiveArrival(order = 1) {
        ScoreModeCard(
            scoreMode = state.scoreMode,
            enabled = !state.isRunning,
            onScoreModeChange = onScoreModeChange,
        )
    }

    if (state.tasks.isNotEmpty() && (latestCompensationLog != null || retryingCount > 0)) {
        ExpressiveArrival(order = 2) {
            CompensationRoundBanner(
                message = latestCompensationLog ?: "正在对 $retryingCount 门失败课程进行批后自动重试",
                isActive = state.isRunning && retryingCount > 0,
            )
        }
    }

    if (state.error != null && state.courses.isNotEmpty()) {
        ExpressiveCard(
            modifier = Modifier.fillMaxWidth(),
            tone = ExpressiveTone.ERROR,
            contentPadding = PaddingValues(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = state.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onRetry,
                    enabled = !state.isRunning,
                ) {
                    Text("重试")
                }
            }
        }
    }
}

private fun LazyListScope.evaluationListItems(state: TeacherEvaluationUiState) {
    if (state.tasks.isNotEmpty()) {
        val finished = state.tasks.count { it.status.isTerminal() }
        val failed = state.tasks.count { it.status == TeacherEvaluationTaskStatus.Failed }
        item(key = "section_tasks") {
            ExpressiveSectionHeader(
                title = "任务进度",
                countText = "$finished / ${state.tasks.size}",
                countTone = when {
                    failed > 0 -> ExpressiveTone.WARNING
                    finished == state.tasks.size -> ExpressiveTone.SUCCESS
                    else -> ExpressiveTone.PRIMARY
                },
            )
        }
        expressiveSegmentedItems(
            items = state.tasks,
            key = { _, task -> "task_${task.course.displayId}" },
        ) { index, count, task ->
            TaskSegmentedRow(
                index = index,
                count = count,
                task = task,
            )
        }
    }

    if (state.courses.isEmpty()) {
        item(key = "courses_empty") {
            ExpressiveCard(
                modifier = Modifier.fillMaxWidth(),
                tone = ExpressiveTone.SURFACE_LOW,
                contentPadding = PaddingValues(20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ExpressiveShapeBadge(
                        shape = ExpressiveShapeKind.COOKIE_6,
                        size = 44.dp,
                        tone = ExpressiveTone.SECONDARY,
                        icon = Icons.Rounded.School,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "暂无评教课程",
                            style = MaterialTheme.typography.titleSmallEmphasized,
                        )
                        Text(
                            text = "如果评教已开启，可以稍后下拉或点击右上角刷新重试。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    } else {
        item(key = "section_courses") {
            ExpressiveSectionHeader(
                title = "课程列表",
                countText = "待评 ${state.pendingCourses.size} / ${state.courses.size}",
                countTone = if (state.pendingCourses.isEmpty()) ExpressiveTone.SUCCESS else ExpressiveTone.PRIMARY,
            )
        }
        expressiveSegmentedItems(
            items = state.courses,
            key = { _, course -> "course_${course.displayId}" },
        ) { index, count, course ->
            CourseSegmentedRow(
                index = index,
                count = count,
                course = course,
            )
        }
    }

    if (state.logs.isNotEmpty()) {
        item(key = "section_logs") {
            ExpressiveSectionHeader(
                title = "运行日志",
                count = state.logs.size,
                countTone = ExpressiveTone.NEUTRAL,
            )
        }
        item(key = "logs_card") {
            LogsCard(logs = state.logs)
        }
    }
}

@Composable
private fun BatchStatusHeroCard(
    state: TeacherEvaluationUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    val haptics = rememberExpressiveHaptics()
    val totalCourses = state.courses.size
    val pendingCount = state.pendingCourses.size
    val evaluatedCount = state.evaluatedCount
    val taskTotal = state.tasks.size
    val finished = state.tasks.count { it.status.isTerminal() }
    val succeeded = state.tasks.count { it.status == TeacherEvaluationTaskStatus.Success }
    val verifyUnknown = state.tasks.count {
        it.status == TeacherEvaluationTaskStatus.Failed && it.errorKind == "verifyUnknown"
    }
    val failed = state.tasks.count {
        it.status == TeacherEvaluationTaskStatus.Failed && it.errorKind != "verifyUnknown"
    }
    val cancelled = state.tasks.count { it.status == TeacherEvaluationTaskStatus.Cancelled }
    val allEvaluated = totalCourses > 0 && pendingCount == 0
    val canStart = !state.isRunning && pendingCount > 0 && state.indexToken.isNotBlank()

    val heroBadgeShape = when {
        state.isRunning -> ExpressiveShapeKind.FLOWER
        allEvaluated -> ExpressiveShapeKind.CLOVER_8
        else -> ExpressiveShapeKind.COOKIE_9
    }
    val heroBadgeTone = when {
        state.isRunning -> ExpressiveTone.PRIMARY
        allEvaluated -> ExpressiveTone.SUCCESS
        else -> ExpressiveTone.PRIMARY
    }
    val heroBadgeIcon = when {
        state.isRunning -> Icons.Rounded.AutoAwesome
        allEvaluated -> Icons.Rounded.Verified
        else -> Icons.Rounded.RateReview
    }

    val statusText = when {
        state.isRunning -> "运行中"
        allEvaluated -> "已完成"
        else -> "待开始"
    }
    val statusTone = when {
        state.isRunning -> ExpressiveTone.PRIMARY
        allEvaluated -> ExpressiveTone.SUCCESS
        else -> ExpressiveTone.SECONDARY
    }

    val primaryCounter = if (taskTotal > 0) "$finished / $taskTotal" else "$evaluatedCount / $totalCourses"
    val primaryCounterLabel = if (taskTotal > 0) "本轮任务完成进度" else "已评课程 / 总课程"

    HeroCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.PRIMARY,
        filled = false,
        contentPadding = PaddingValues(20.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExpressiveShapeBadge(
                    shape = heroBadgeShape,
                    size = 44.dp,
                    tone = heroBadgeTone,
                    filled = true,
                    icon = heroBadgeIcon,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "批量自动评教",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            state.isRunning -> "正在执行任务，请保持 App 前台"
                            allEvaluated -> "本学期课程已全部完成评价"
                            else -> "仅处理待评课程，已提交评价无法撤回"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    )
                }
                ExpressivePillTag(
                    text = statusText,
                    tone = statusTone,
                    filled = state.isRunning || allEvaluated,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = primaryCounter,
                        style = RibbonNumeric.Large,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = primaryCounterLabel,
                            style = RibbonNumeric.Caption,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.76f),
                        )
                        if (taskTotal > 0) {
                            val summaryParts = buildList {
                                add("成功 $succeeded")
                                if (failed > 0) add("失败 $failed")
                                if (verifyUnknown > 0) add("待核实 $verifyUnknown")
                                if (cancelled > 0) add("取消 $cancelled")
                            }
                            Text(
                                text = summaryParts.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                    }
                }

                when {
                    state.isRunning && taskTotal > 0 && finished == 0 -> {
                        ExpressiveLinearProgress(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
                        )
                    }
                    taskTotal > 0 -> {
                        ExpressiveLinearProgress(
                            progress = { finished.toFloat() / taskTotal.coerceAtLeast(1) },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
                        )
                    }
                    totalCourses > 0 -> {
                        ExpressiveLinearProgress(
                            progress = { evaluatedCount.toFloat() / totalCourses.coerceAtLeast(1) },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SummaryStatTile("总课程", totalCourses.toString(), Modifier.weight(1f))
                SummaryStatTile("待评", pendingCount.toString(), Modifier.weight(1f))
                SummaryStatTile("已评", evaluatedCount.toString(), Modifier.weight(1f))
            }

            Text(
                text = "任务每 6 秒启动一门，准备表单后等待 140 秒提交；停止只会取消未提交任务。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
            )

            if (state.isRunning) {
                Button(
                    onClick = {
                        haptics.confirm()
                        onStop()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "停止批量评教",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
            } else {
                Button(
                    onClick = {
                        haptics.tick()
                        onStart()
                    },
                    enabled = canStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = CircleShape,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (allEvaluated) "全部课程已评价" else "开始批量评教",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.08f),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = RibbonNumeric.Medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = label,
                style = RibbonNumeric.Caption,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
            )
        }
    }
}

@Composable
private fun ScoreModeCard(
    scoreMode: TeacherEvaluationScoreMode,
    enabled: Boolean,
    onScoreModeChange: (TeacherEvaluationScoreMode) -> Unit,
) {
    val options = remember { TeacherEvaluationScoreMode.entries.map { it to it.label } }
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE_LOW,
        contentPadding = PaddingValues(18.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ExpressiveShapeBadge(
                    shape = ExpressiveShapeKind.SLANTED,
                    size = 36.dp,
                    tone = ExpressiveTone.SECONDARY,
                    icon = Icons.Rounded.Tune,
                )
                Text(
                    text = "评分模式",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    modifier = Modifier.weight(1f),
                )
                ExpressivePillTag(
                    text = if (enabled) scoreMode.label else "执行中已锁定",
                    tone = if (enabled) ExpressiveTone.SECONDARY else ExpressiveTone.WARNING,
                    icon = if (enabled) null else Icons.Rounded.Lock,
                )
            }

            ExpressiveSegmentedSelector(
                options = options,
                selected = scoreMode,
                onSelect = onScoreModeChange,
                enabled = enabled,
                iconFor = { mode ->
                    when (mode) {
                        TeacherEvaluationScoreMode.Random -> Icons.Rounded.Shuffle
                        TeacherEvaluationScoreMode.Max -> Icons.Rounded.Grade
                    }
                },
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "随机评分（默认）：每道单选题有 80% 的概率选择「非常满意」，20% 的概率选择「满意」。",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (scoreMode == TeacherEvaluationScoreMode.Random) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Text(
                    text = "非常满意：每道单选题 100% 选择「非常满意」。请自行确认是否符合学校的评教要求。",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (scoreMode == TeacherEvaluationScoreMode.Max) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun CompensationRoundBanner(
    message: String,
    isActive: Boolean,
) {
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.TERTIARY,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_7,
                size = 38.dp,
                tone = ExpressiveTone.TERTIARY,
                filled = true,
                icon = Icons.Rounded.Replay,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = if (isActive) "批后补偿重试中" else "批后补偿",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (isActive) {
                ExpressiveLoadingIndicator(modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun TaskSegmentedRow(
    index: Int,
    count: Int,
    task: TeacherEvaluationTaskState,
) {
    val visual = task.visualSpec()
    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = task.course.name.ifBlank { task.course.displayId },
        overline = task.course.teacher.ifBlank { null },
        subtitle = task.message,
        badgeShape = visual.badgeShape,
        badgeTone = visual.tone,
        icon = visual.icon,
        dimmed = visual.dimmed,
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (visual.showSpinner) {
                    ExpressiveLoadingIndicator(modifier = Modifier.size(20.dp))
                }
                ExpressivePillTag(
                    text = visual.pillText,
                    tone = visual.tone,
                    filled = visual.pillFilled,
                    icon = visual.pillIcon,
                )
            }
        },
    )
}

@Composable
private fun CourseSegmentedRow(
    index: Int,
    count: Int,
    course: TeacherEvaluationCourse,
) {
    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = course.name.ifBlank { "未命名课程" },
        overline = course.teacher.ifBlank { "教师信息为空" },
        subtitle = course.displayId,
        badgeShape = if (course.isEvaluated) ExpressiveShapeKind.CLOVER_8 else ExpressiveShapeKind.COOKIE_9,
        badgeTone = if (course.isEvaluated) ExpressiveTone.SUCCESS else ExpressiveTone.PRIMARY,
        icon = if (course.isEvaluated) Icons.Rounded.CheckCircle else Icons.Rounded.School,
        trailingContent = {
            ExpressivePillTag(
                text = if (course.isEvaluated) "已评" else "待评",
                tone = if (course.isEvaluated) ExpressiveTone.SUCCESS else ExpressiveTone.PRIMARY,
            )
        },
    )
}

@Composable
private fun LogsCard(logs: List<String>) {
    val reversedLogs = remember(logs) { logs.asReversed() }
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE_LOW,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            reversedLogs.forEach { entry ->
                val textColor = when {
                    entry.contains("失败") -> MaterialTheme.colorScheme.error
                    entry.startsWith("批后补偿") -> MaterialTheme.colorScheme.tertiary
                    entry.contains("提交成功") -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = entry,
                    style = MaterialTheme.typography.bodySmall,
                    color = textColor,
                )
            }
        }
    }
}

private data class TaskVisualSpec(
    val badgeShape: ExpressiveShapeKind,
    val tone: ExpressiveTone,
    val icon: ImageVector,
    val pillText: String,
    val pillFilled: Boolean = false,
    val pillIcon: ImageVector? = null,
    val showSpinner: Boolean = false,
    val dimmed: Boolean = false,
)

private fun TeacherEvaluationTaskState.visualSpec(): TaskVisualSpec = when (status) {
    TeacherEvaluationTaskStatus.Pending -> {
        if (message.contains("重试")) {
            TaskVisualSpec(
                badgeShape = ExpressiveShapeKind.COOKIE_7,
                tone = ExpressiveTone.WARNING,
                icon = Icons.Rounded.Replay,
                pillText = "批后重试",
            )
        } else {
            TaskVisualSpec(
                badgeShape = ExpressiveShapeKind.CIRCLE,
                tone = ExpressiveTone.NEUTRAL,
                icon = Icons.Rounded.Schedule,
                pillText = "等待中",
            )
        }
    }
    TeacherEvaluationTaskStatus.Preparing -> TaskVisualSpec(
        badgeShape = ExpressiveShapeKind.COOKIE_9,
        tone = ExpressiveTone.PRIMARY,
        icon = Icons.Rounded.EditNote,
        pillText = "准备表单",
        showSpinner = true,
    )
    TeacherEvaluationTaskStatus.Waiting -> TaskVisualSpec(
        badgeShape = ExpressiveShapeKind.SUNNY,
        tone = ExpressiveTone.SECONDARY,
        icon = Icons.Rounded.Timer,
        pillText = if (countdownSeconds > 0) "${countdownSeconds}s" else "倒计时",
        pillFilled = true,
        pillIcon = Icons.Rounded.Timer,
    )
    TeacherEvaluationTaskStatus.Submitting -> TaskVisualSpec(
        badgeShape = ExpressiveShapeKind.SOFT_BURST,
        tone = ExpressiveTone.TERTIARY,
        icon = Icons.Rounded.CloudUpload,
        pillText = "提交中",
        pillFilled = true,
        showSpinner = true,
    )
    TeacherEvaluationTaskStatus.Verifying -> TaskVisualSpec(
        badgeShape = ExpressiveShapeKind.FLOWER,
        tone = ExpressiveTone.PRIMARY,
        icon = Icons.Rounded.FactCheck,
        pillText = "核实中",
        showSpinner = true,
    )
    TeacherEvaluationTaskStatus.Success -> TaskVisualSpec(
        badgeShape = ExpressiveShapeKind.CLOVER_8,
        tone = ExpressiveTone.SUCCESS,
        icon = Icons.Rounded.CheckCircle,
        pillText = "已完成",
    )
    TeacherEvaluationTaskStatus.Failed -> when (errorKind) {
        "verifyUnknown" -> TaskVisualSpec(
            badgeShape = ExpressiveShapeKind.COOKIE_6,
            tone = ExpressiveTone.WARNING,
            icon = Icons.Rounded.WarningAmber,
            pillText = "待核实",
        )
        "prepareFailed" -> TaskVisualSpec(
            badgeShape = ExpressiveShapeKind.COOKIE_4,
            tone = ExpressiveTone.ERROR,
            icon = Icons.Rounded.ErrorOutline,
            pillText = "准备失败",
        )
        "submitFailed" -> TaskVisualSpec(
            badgeShape = ExpressiveShapeKind.COOKIE_4,
            tone = ExpressiveTone.ERROR,
            icon = Icons.Rounded.CloudOff,
            pillText = "提交失败",
        )
        "verifyMismatch" -> TaskVisualSpec(
            badgeShape = ExpressiveShapeKind.COOKIE_4,
            tone = ExpressiveTone.ERROR,
            icon = Icons.Rounded.GppBad,
            pillText = "未生效",
        )
        else -> TaskVisualSpec(
            badgeShape = ExpressiveShapeKind.COOKIE_4,
            tone = ExpressiveTone.ERROR,
            icon = Icons.Rounded.ErrorOutline,
            pillText = "失败",
        )
    }
    TeacherEvaluationTaskStatus.Cancelled -> TaskVisualSpec(
        badgeShape = ExpressiveShapeKind.SQUARE,
        tone = ExpressiveTone.NEUTRAL,
        icon = Icons.Rounded.Cancel,
        pillText = "已取消",
        dimmed = true,
    )
}

private fun TeacherEvaluationTaskStatus.isTerminal(): Boolean = when (this) {
    TeacherEvaluationTaskStatus.Success,
    TeacherEvaluationTaskStatus.Failed,
    TeacherEvaluationTaskStatus.Cancelled -> true
    TeacherEvaluationTaskStatus.Pending,
    TeacherEvaluationTaskStatus.Preparing,
    TeacherEvaluationTaskStatus.Waiting,
    TeacherEvaluationTaskStatus.Submitting,
    TeacherEvaluationTaskStatus.Verifying -> false
}
