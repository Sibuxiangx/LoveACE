@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package tech.loveace.appv3.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pending
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.data.model.LaborClubActivity
import tech.loveace.appv3.data.model.LaborClubInfo
import tech.loveace.appv3.data.model.LaborClubProgressInfo
import tech.loveace.appv3.data.model.SignItem
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveArrival
import tech.loveace.appv3.ui.designsystem.ExpressiveBottomSheet
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressiveLinearProgress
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
import tech.loveace.appv3.ui.designsystem.HeroAndListSkeleton
import tech.loveace.appv3.ui.designsystem.HeroCard
import tech.loveace.appv3.ui.designsystem.LocalExpressiveSnack
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.expressiveSegmentedItems
import tech.loveace.appv3.ui.designsystem.expressiveToneColors
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.RibbonNumeric
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.LaborClubUiState
import tech.loveace.appv3.ui.viewmodel.LaborClubViewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LaborClubScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    onNavigateToScan: () -> Unit = {},
    vm: LaborClubViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snack = LocalExpressiveSnack.current
    val fallbackSnackState = remember { SnackbarHostState() }
    val isWide = LocalIsWideScreen.current
    val bottomPadding = expressiveListBottomPadding()

    var selectedTab by remember { mutableIntStateOf(0) }
    var detailSheetActivity by remember { mutableStateOf<LaborClubActivity?>(null) }
    var quickEnrollActivity by remember { mutableStateOf<LaborClubActivity?>(null) }
    var submittingActivityId by remember { mutableStateOf<String?>(null) }

    var ongoingExpanded by remember { mutableStateOf(true) }
    var finishedExpanded by remember { mutableStateOf(true) }
    var availableExpanded by remember { mutableStateOf(true) }
    var fullExpanded by remember { mutableStateOf(false) }
    var notStartedExpanded by remember { mutableStateOf(false) }
    var expiredExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(authViewModel.laborClubService) {
        authViewModel.laborClubService?.let {
            vm.init(it)
            vm.loadAll()
        }
    }

    LaunchedEffect(state.signInResult) {
        state.signInResult?.let { result ->
            val msg = result.msg.ifBlank { if (result.isSuccess) "签到成功" else "签到失败" }
            if (snack != null) {
                snack.show(
                    message = msg,
                    icon = if (result.isSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    tone = if (result.isSuccess) ExpressiveTone.SUCCESS else ExpressiveTone.ERROR,
                )
            } else {
                fallbackSnackState.showSnackbar(if (result.isSuccess) "✅ $msg" else "❌ $msg")
            }
            vm.clearSignInResult()
        }
    }

    LaunchedEffect(state.applyResult) {
        state.applyResult?.let { msg ->
            submittingActivityId = null
            val ok = msg.contains("成功")
            if (snack != null) {
                snack.show(
                    message = msg,
                    icon = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                    tone = if (ok) ExpressiveTone.SUCCESS else ExpressiveTone.WARNING,
                )
            } else {
                fallbackSnackState.showSnackbar(msg)
            }
            vm.clearApplyResult()
        }
    }

    fun triggerSingleFireApply(activityId: String) {
        if (submittingActivityId != null || authViewModel.laborClubService == null) return
        submittingActivityId = activityId
        vm.applyActivity(activityId)
    }

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "劳动俱乐部",
                onBack = onBack,
                actions = {
                    ExpressiveIconAction(
                        icon = Icons.Rounded.QrCodeScanner,
                        contentDescription = "扫码签到",
                        onClick = onNavigateToScan,
                        shape = ExpressiveShapeKind.SQUARE,
                        tone = ExpressiveTone.PRIMARY,
                    )
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                        onClick = { vm.loadAll() },
                        shape = ExpressiveShapeKind.COOKIE_7,
                        enabled = !state.isLoading,
                    )
                },
            )
        },
        snackbarHost = { if (snack == null) SnackbarHost(fallbackSnackState) },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        ExpressivePullToRefreshBox(
            isRefreshing = state.isLoading && state.progress != null,
            onRefresh = { vm.loadAll() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.isLoading && state.progress == null -> {
                    ReadableContentBox(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                    ) {
                        HeroAndListSkeleton(heroHeight = 196.dp, rows = 5)
                    }
                }
                state.error != null && state.progress == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.ERROR,
                            title = "加载劳动俱乐部失败",
                            description = state.error,
                            actionText = "重试",
                            onAction = { vm.loadAll() },
                        )
                    }
                }
                isWide -> {
                    AdaptiveTwoPane(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        leftWeight = 0.40f,
                        rightWeight = 0.60f,
                        horizontalGap = 20.dp,
                        isWide = true,
                        first = {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                state.progress?.let { progress ->
                                    item(key = "progress_hero") {
                                        ExpressiveArrival(order = 0) {
                                            LaborProgressHeroCard(progress = progress)
                                        }
                                    }
                                }
                                if (state.clubs.isNotEmpty()) {
                                    item(key = "clubs_section") {
                                        ExpressiveArrival(order = 1) {
                                            ClubsCollapsibleSection(
                                                clubs = state.clubs,
                                                initiallyExpanded = true,
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        second = {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = 12.dp),
                            ) {
                                LaborTabSelector(
                                    selectedTab = selectedTab,
                                    state = state,
                                    onSelect = { selectedTab = it },
                                    modifier = Modifier.padding(bottom = 12.dp),
                                )
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = bottomPadding),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    laborTabActivities(
                                        selectedTab = selectedTab,
                                        state = state,
                                        ongoingExpanded = ongoingExpanded,
                                        onToggleOngoing = { ongoingExpanded = !ongoingExpanded },
                                        finishedExpanded = finishedExpanded,
                                        onToggleFinished = { finishedExpanded = !finishedExpanded },
                                        availableExpanded = availableExpanded,
                                        onToggleAvailable = { availableExpanded = !availableExpanded },
                                        fullExpanded = fullExpanded,
                                        onToggleFull = { fullExpanded = !fullExpanded },
                                        notStartedExpanded = notStartedExpanded,
                                        onToggleNotStarted = { notStartedExpanded = !notStartedExpanded },
                                        expiredExpanded = expiredExpanded,
                                        onToggleExpired = { expiredExpanded = !expiredExpanded },
                                        submittingActivityId = submittingActivityId,
                                        onActivityClick = { detailSheetActivity = it },
                                        onQuickEnroll = { quickEnrollActivity = it },
                                    )
                                }
                            }
                        },
                    )
                }
                else -> {
                    ReadableContentBox(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = bottomPadding,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            state.progress?.let { progress ->
                                item(key = "progress_hero") {
                                    ExpressiveArrival(order = 0) {
                                        LaborProgressHeroCard(progress = progress)
                                    }
                                }
                            }
                            if (state.clubs.isNotEmpty()) {
                                item(key = "clubs_section") {
                                    ExpressiveArrival(order = 1) {
                                        ClubsCollapsibleSection(
                                            clubs = state.clubs,
                                            initiallyExpanded = false,
                                        )
                                    }
                                }
                            }
                            item(key = "tab_selector") {
                                LaborTabSelector(
                                    selectedTab = selectedTab,
                                    state = state,
                                    onSelect = { selectedTab = it },
                                )
                            }
                            laborTabActivities(
                                selectedTab = selectedTab,
                                state = state,
                                ongoingExpanded = ongoingExpanded,
                                onToggleOngoing = { ongoingExpanded = !ongoingExpanded },
                                finishedExpanded = finishedExpanded,
                                onToggleFinished = { finishedExpanded = !finishedExpanded },
                                availableExpanded = availableExpanded,
                                onToggleAvailable = { availableExpanded = !availableExpanded },
                                fullExpanded = fullExpanded,
                                onToggleFull = { fullExpanded = !fullExpanded },
                                notStartedExpanded = notStartedExpanded,
                                onToggleNotStarted = { notStartedExpanded = !notStartedExpanded },
                                expiredExpanded = expiredExpanded,
                                onToggleExpired = { expiredExpanded = !expiredExpanded },
                                submittingActivityId = submittingActivityId,
                                onActivityClick = { detailSheetActivity = it },
                                onQuickEnroll = { quickEnrollActivity = it },
                            )
                        }
                    }
                }
            }
        }
    }

    // 活动详情 + 内置单次报名确认 BottomSheet
    detailSheetActivity?.let { activity ->
        ActivityDetailBottomSheet(
            activity = activity,
            state = state,
            vm = vm,
            isSubmitting = submittingActivityId == activity.id,
            anySubmitting = submittingActivityId != null,
            onConfirmEnroll = {
                triggerSingleFireApply(activity.id)
                detailSheetActivity = null
            },
            onDismiss = { detailSheetActivity = null },
        )
    }

    // 列表快捷报名确认 BottomSheet（单次触发防连点）
    quickEnrollActivity?.let { activity ->
        EnrollConfirmBottomSheet(
            activity = activity,
            isSubmitting = submittingActivityId != null,
            onConfirm = {
                triggerSingleFireApply(activity.id)
                quickEnrollActivity = null
            },
            onDismiss = { quickEnrollActivity = null },
        )
    }
}

// ── 分段选择器 ──

@Composable
private fun LaborTabSelector(
    selectedTab: Int,
    state: LaborClubUiState,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    ExpressiveSegmentedSelector(
        options = listOf(
            0 to "已报名 (${state.joinedActivities.size})",
            1 to "可报名 (${state.addActivitiesTotalCount})",
        ),
        selected = selectedTab,
        onSelect = onSelect,
        modifier = modifier,
        iconFor = { tab ->
            if (tab == 0) Icons.Rounded.EventAvailable else Icons.Rounded.AddCircleOutline
        },
    )
}

// ── 劳动修课进度 Hero 卡片 ──

@Composable
private fun LaborProgressHeroCard(progress: LaborClubProgressInfo) {
    val isCompleted = progress.isCompleted
    val tone = if (isCompleted) ExpressiveTone.SUCCESS else ExpressiveTone.WARNING
    val (_, onContainer) = expressiveToneColors(tone, filled = false)
    val (accentColor, _) = expressiveToneColors(tone, filled = true)
    val fraction = (progress.progress / 100.0).coerceIn(0.0, 1.0).toFloat()

    HeroCard(
        modifier = Modifier.fillMaxWidth(),
        tone = tone,
        filled = false,
        contentPadding = PaddingValues(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ExpressiveShapeBadge(
                shape = if (isCompleted) ExpressiveShapeKind.SUNNY else ExpressiveShapeKind.COOKIE_9,
                size = 44.dp,
                tone = tone,
                filled = true,
                icon = if (isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "劳动修课进度",
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = onContainer,
                modifier = Modifier.weight(1f),
            )
            ExpressivePillTag(
                text = if (isCompleted) "已达标" else "未达标",
                tone = tone,
                filled = true,
                icon = if (isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
            )
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = "${progress.finishCount}",
                style = RibbonNumeric.Large,
                color = onContainer,
            )
            Text(
                text = " / 10",
                style = MaterialTheme.typography.titleLarge,
                color = onContainer.copy(alpha = 0.76f),
                modifier = Modifier.padding(bottom = 2.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "次",
                style = MaterialTheme.typography.bodyMedium,
                color = onContainer.copy(alpha = 0.76f),
                modifier = Modifier.padding(bottom = 4.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "${"%.0f".format(progress.progress)}%",
                style = RibbonNumeric.Medium,
                color = onContainer,
            )
        }

        Spacer(Modifier.height(12.dp))

        ExpressiveLinearProgress(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp),
            color = accentColor,
            trackColor = onContainer.copy(alpha = 0.18f),
        )

        if (!isCompleted) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = accentColor,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "还需完成 ${(10 - progress.finishCount).coerceAtLeast(0)} 次活动",
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = "点击活动可查看报名时间、上课地点与签到记录",
            style = MaterialTheme.typography.labelSmall,
            color = onContainer.copy(alpha = 0.74f),
        )
    }
}

// ── 已加入俱乐部折叠区块 ──

@Composable
private fun ClubsCollapsibleSection(
    clubs: List<LaborClubInfo>,
    initiallyExpanded: Boolean,
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE_LOW,
        radius = 28.dp,
        contentPadding = PaddingValues(0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.CLOVER_8,
                size = 40.dp,
                tone = ExpressiveTone.TERTIARY,
                icon = Icons.Rounded.Groups,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "已加入俱乐部",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
                Text(
                    text = "${clubs.size} 个俱乐部",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "收起" else "展开",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        AnimatedVisibility(visible = expanded) {
            ExpressiveSegmentedColumn(
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            ) {
                clubs.forEachIndexed { idx, club ->
                    ExpressiveSegmentedRow(
                        index = idx,
                        count = clubs.size,
                        title = club.name,
                        subtitle = club.typeName?.takeIf { it.isNotBlank() },
                        icon = Icons.Rounded.Groups,
                        badgeShape = ExpressiveShapeKind.COOKIE_6,
                        badgeTone = ExpressiveTone.SECONDARY,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        trailingContent = {
                            ExpressivePillTag(
                                text = "${club.memberNum} 人",
                                tone = ExpressiveTone.NEUTRAL,
                            )
                        },
                    )
                }
            }
        }
    }
}

// ── 活动列表分组内容 ──

private fun LazyListScope.laborTabActivities(
    selectedTab: Int,
    state: LaborClubUiState,
    ongoingExpanded: Boolean,
    onToggleOngoing: () -> Unit,
    finishedExpanded: Boolean,
    onToggleFinished: () -> Unit,
    availableExpanded: Boolean,
    onToggleAvailable: () -> Unit,
    fullExpanded: Boolean,
    onToggleFull: () -> Unit,
    notStartedExpanded: Boolean,
    onToggleNotStarted: () -> Unit,
    expiredExpanded: Boolean,
    onToggleExpired: () -> Unit,
    submittingActivityId: String?,
    onActivityClick: (LaborClubActivity) -> Unit,
    onQuickEnroll: (LaborClubActivity) -> Unit,
) {
    when (selectedTab) {
        0 -> {
            val ongoing = state.ongoingActivities
            val finished = state.finishedActivities
            if (ongoing.isEmpty() && finished.isEmpty()) {
                item(key = "enrolled_empty") {
                    ExpressiveStateView(
                        kind = ExpressiveStateKind.EMPTY,
                        title = "暂无已报名活动",
                        description = "切换到「可报名」挑选并报名劳动实践活动吧",
                    )
                }
                return
            }
            if (ongoing.isNotEmpty()) {
                activityGroupItems(
                    groupKey = "ongoing",
                    title = "待开始",
                    activities = ongoing,
                    expanded = ongoingExpanded,
                    onToggle = onToggleOngoing,
                    countTone = ExpressiveTone.TERTIARY,
                    badgeIcon = Icons.Rounded.EventAvailable,
                    badgeShape = ExpressiveShapeKind.COOKIE_7,
                    badgeTone = ExpressiveTone.TERTIARY,
                    showSignStatus = true,
                    showApplyAction = false,
                    state = state,
                    submittingActivityId = submittingActivityId,
                    onActivityClick = onActivityClick,
                    onQuickEnroll = onQuickEnroll,
                )
            }
            if (finished.isNotEmpty()) {
                activityGroupItems(
                    groupKey = "finished",
                    title = "已开始",
                    activities = finished,
                    expanded = finishedExpanded,
                    onToggle = onToggleFinished,
                    countTone = ExpressiveTone.NEUTRAL,
                    badgeIcon = Icons.Rounded.History,
                    badgeShape = ExpressiveShapeKind.SQUARE,
                    badgeTone = ExpressiveTone.NEUTRAL,
                    showSignStatus = true,
                    showApplyAction = false,
                    state = state,
                    submittingActivityId = submittingActivityId,
                    onActivityClick = onActivityClick,
                    onQuickEnroll = onQuickEnroll,
                )
            }
        }
        else -> {
            val available = state.availableActivities
            val full = state.fullActivities
            val notStarted = state.notStartedActivities
            val expired = state.expiredActivities
            if (available.isEmpty() && full.isEmpty() && notStarted.isEmpty() && expired.isEmpty()) {
                item(key = "available_empty") {
                    ExpressiveStateView(
                        kind = ExpressiveStateKind.EMPTY,
                        title = "当前没有可报名的活动",
                        description = "下拉刷新以获取最新俱乐部活动通知",
                    )
                }
                return
            }
            if (available.isNotEmpty()) {
                activityGroupItems(
                    groupKey = "available",
                    title = "可报名",
                    activities = available,
                    expanded = availableExpanded,
                    onToggle = onToggleAvailable,
                    countTone = ExpressiveTone.PRIMARY,
                    badgeIcon = Icons.Rounded.AddCircleOutline,
                    badgeShape = ExpressiveShapeKind.COOKIE_9,
                    badgeTone = ExpressiveTone.PRIMARY,
                    showSignStatus = false,
                    showApplyAction = true,
                    state = state,
                    submittingActivityId = submittingActivityId,
                    onActivityClick = onActivityClick,
                    onQuickEnroll = onQuickEnroll,
                )
            }
            if (full.isNotEmpty()) {
                activityGroupItems(
                    groupKey = "full",
                    title = "已满员",
                    activities = full,
                    expanded = fullExpanded,
                    onToggle = onToggleFull,
                    countTone = ExpressiveTone.WARNING,
                    badgeIcon = Icons.Rounded.Block,
                    badgeShape = ExpressiveShapeKind.COOKIE_6,
                    badgeTone = ExpressiveTone.WARNING,
                    showSignStatus = false,
                    showApplyAction = false,
                    state = state,
                    submittingActivityId = submittingActivityId,
                    onActivityClick = onActivityClick,
                    onQuickEnroll = onQuickEnroll,
                )
            }
            if (notStarted.isNotEmpty()) {
                activityGroupItems(
                    groupKey = "not_started",
                    title = "未开始报名",
                    activities = notStarted,
                    expanded = notStartedExpanded,
                    onToggle = onToggleNotStarted,
                    countTone = ExpressiveTone.SECONDARY,
                    badgeIcon = Icons.Rounded.Schedule,
                    badgeShape = ExpressiveShapeKind.CLOVER_4,
                    badgeTone = ExpressiveTone.SECONDARY,
                    showSignStatus = false,
                    showApplyAction = false,
                    state = state,
                    submittingActivityId = submittingActivityId,
                    onActivityClick = onActivityClick,
                    onQuickEnroll = onQuickEnroll,
                )
            }
            if (expired.isNotEmpty()) {
                activityGroupItems(
                    groupKey = "expired",
                    title = "已过期",
                    activities = expired,
                    expanded = expiredExpanded,
                    onToggle = onToggleExpired,
                    countTone = ExpressiveTone.NEUTRAL,
                    badgeIcon = Icons.Rounded.EventBusy,
                    badgeShape = ExpressiveShapeKind.SQUARE,
                    badgeTone = ExpressiveTone.NEUTRAL,
                    showSignStatus = false,
                    showApplyAction = false,
                    state = state,
                    submittingActivityId = submittingActivityId,
                    onActivityClick = onActivityClick,
                    onQuickEnroll = onQuickEnroll,
                )
            }
        }
    }
}

private fun LazyListScope.activityGroupItems(
    groupKey: String,
    title: String,
    activities: List<LaborClubActivity>,
    expanded: Boolean,
    onToggle: () -> Unit,
    countTone: ExpressiveTone,
    badgeIcon: ImageVector,
    badgeShape: ExpressiveShapeKind,
    badgeTone: ExpressiveTone,
    showSignStatus: Boolean,
    showApplyAction: Boolean,
    state: LaborClubUiState,
    submittingActivityId: String?,
    onActivityClick: (LaborClubActivity) -> Unit,
    onQuickEnroll: (LaborClubActivity) -> Unit,
) {
    item(key = "header_$groupKey") {
        ExpressiveSectionHeader(
            title = title,
            count = activities.size,
            countTone = countTone,
            prominent = true,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onToggle),
            trailing = {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
        )
    }
    if (expanded) {
        expressiveSegmentedItems(
            items = activities,
            key = { idx, item -> "${groupKey}_${item.id}_$idx" },
        ) { index, count, activity ->
            val isJoined = state.isActivityJoined(activity.id)
            val isThisSubmitting = submittingActivityId == activity.id
            val timeRange = remember(activity.startTime, activity.endTime) {
                formatTimeRange(activity.startTime, activity.endTime)
            }
            val subtitle = buildString {
                append(activity.clubName)
                append(" · ")
                append("${activity.memberNum}/${activity.peopleNum} 人")
                if (showSignStatus) {
                    append("\n")
                    append(activity.signInStatus)
                }
            }

            ExpressiveSegmentedRow(
                index = index,
                count = count,
                title = activity.title,
                overline = timeRange,
                subtitle = subtitle,
                icon = badgeIcon,
                badgeShape = badgeShape,
                badgeTone = badgeTone,
                dimmed = groupKey == "expired",
                trailingContent = {
                    when {
                        showApplyAction && !isJoined -> {
                            FilledTonalButton(
                                onClick = { onQuickEnroll(activity) },
                                enabled = submittingActivityId == null,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                if (isThisSubmitting) {
                                    ExpressiveLoadingIndicator(modifier = Modifier.size(16.dp))
                                } else {
                                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("报名", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        showApplyAction && isJoined -> {
                            ExpressivePillTag(
                                text = "已报名",
                                tone = ExpressiveTone.SUCCESS,
                                filled = true,
                                icon = Icons.Rounded.CheckCircle,
                            )
                        }
                        showSignStatus -> {
                            val signList = activity.signList
                            val signTone = when {
                                activity.isAllSigned -> ExpressiveTone.SUCCESS
                                signList != null && signList.isNotEmpty() -> ExpressiveTone.WARNING
                                else -> activityStatusTone(activity)
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                ExpressivePillTag(
                                    text = activityStatusLabel(activity),
                                    tone = activityStatusTone(activity),
                                )
                                if (signList != null && signList.isNotEmpty()) {
                                    val signedCount = signList.count { it.isSign }
                                    ExpressivePillTag(
                                        text = if (activity.isAllSigned) "已签到" else "签到 $signedCount/${signList.size}",
                                        tone = signTone,
                                        icon = if (activity.isAllSigned) Icons.Rounded.CheckCircle else Icons.Rounded.Pending,
                                    )
                                }
                            }
                        }
                        else -> {
                            ExpressivePillTag(
                                text = activityStatusLabel(activity),
                                tone = activityStatusTone(activity),
                            )
                        }
                    }
                },
                chevron = !showApplyAction,
                onClick = { onActivityClick(activity) },
            )
        }
    }
}

// ── 活动详情 + 报名确认 BottomSheet ──

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActivityDetailBottomSheet(
    activity: LaborClubActivity,
    state: LaborClubUiState,
    vm: LaborClubViewModel,
    isSubmitting: Boolean,
    anySubmitting: Boolean,
    onConfirmEnroll: () -> Unit,
    onDismiss: () -> Unit,
) {
    var confirmStep by remember(activity.id) { mutableStateOf(false) }

    LaunchedEffect(activity.id) { vm.loadActivityDetail(activity.id) }
    DisposableEffect(activity.id) { onDispose { vm.clearActivityDetail() } }

    val detail = state.activityDetail
    val isJoined = state.isActivityJoined(activity.id)
    val canEnroll = !isJoined && activity.memberNum < activity.peopleNum

    ExpressiveBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 头部
            Row(verticalAlignment = Alignment.Top) {
                ExpressiveShapeBadge(
                    shape = ExpressiveShapeKind.COOKIE_9,
                    size = 48.dp,
                    tone = activityStatusTone(activity),
                    filled = true,
                    icon = Icons.Rounded.Groups,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = activity.title,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = activity.clubName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        ExpressivePillTag(
                            text = activityStatusLabel(activity),
                            tone = activityStatusTone(activity),
                        )
                    }
                }
            }

            // 活动基础信息分段卡片
            val infoRows = buildList {
                add(Triple("活动时间", formatTimeRange(activity.startTime, activity.endTime), Icons.Rounded.Schedule))
                add(Triple("报名人数", "${activity.memberNum} / ${activity.peopleNum} 人", Icons.Rounded.People))
                if (detail != null) {
                    if (detail.teacherNames.isNotEmpty()) {
                        add(Triple("指导教师", detail.teacherNames, Icons.Rounded.Person))
                    }
                    if (detail.location.isNotEmpty()) {
                        add(Triple("上课地点", detail.location, Icons.Rounded.LocationOn))
                    }
                } else if (activity.chargeUserName.isNotEmpty()) {
                    add(Triple("负责人", activity.chargeUserName, Icons.Rounded.Person))
                }
                if (activity.signUpStartTime.isNotEmpty()) {
                    add(Triple("报名时间", formatTimeRange(activity.signUpStartTime, activity.signUpEndTime), Icons.Rounded.DateRange))
                }
            }

            ExpressiveSegmentedColumn {
                infoRows.forEachIndexed { idx, (label, value, icon) ->
                    ExpressiveSegmentedRow(
                        index = idx,
                        count = infoRows.size,
                        title = value,
                        overline = label,
                        icon = icon,
                        badgeShape = ExpressiveShapeKind.SQUARE,
                        badgeTone = ExpressiveTone.SURFACE_HIGH,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    )
                }
            }

            if (state.detailLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 4.dp),
                ) {
                    ExpressiveLoadingIndicator(modifier = Modifier.size(20.dp))
                    Text(
                        text = "正在加载教室与教师详情...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 签到记录 — 优先使用 detail API 的 signList，回退到运行时附加 signList
            val signList = detail?.signList?.takeIf { it.isNotEmpty() } ?: activity.signList
            if (!signList.isNullOrEmpty()) {
                val allSigned = signList.all { it.isSign }
                ExpressiveSegmentedColumn(
                    header = {
                        ExpressiveSectionHeader(
                            title = "签到记录",
                            countText = if (allSigned) "完成" else "${signList.count { it.isSign }}/${signList.size}",
                            countTone = if (allSigned) ExpressiveTone.SUCCESS else ExpressiveTone.WARNING,
                        )
                    },
                ) {
                    signList.forEachIndexed { idx, sign ->
                        SignItemSegmentedRow(
                            index = idx,
                            count = signList.size,
                            sign = sign,
                        )
                    }
                }
            }

            // 报名操作区（两步确认，防止误触与重复提交）
            if (canEnroll) {
                if (confirmStep) {
                    ExpressiveCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = ExpressiveTone.PRIMARY,
                        radius = 24.dp,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Text(
                            text = "确认报名此活动？",
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "将立即向劳动俱乐部提交「${activity.title}」的报名申请。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TextButton(
                                onClick = { confirmStep = false },
                                enabled = !anySubmitting,
                                shape = CircleShape,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("再想想")
                            }
                            Button(
                                onClick = onConfirmEnroll,
                                enabled = !anySubmitting,
                                shape = CircleShape,
                                modifier = Modifier.weight(1.4f),
                            ) {
                                if (isSubmitting) {
                                    ExpressiveLoadingIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    Text("确认报名", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = { confirmStep = true },
                        enabled = !anySubmitting,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("立即报名", fontWeight = FontWeight.SemiBold)
                    }
                }
            } else if (isJoined) {
                ExpressivePillTag(
                    text = "你已报名该活动",
                    tone = ExpressiveTone.SUCCESS,
                    filled = false,
                    icon = Icons.Rounded.CheckCircle,
                )
            }
        }
    }
}

// ── 快捷报名确认 BottomSheet ──

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EnrollConfirmBottomSheet(
    activity: LaborClubActivity,
    isSubmitting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ExpressiveBottomSheet(onDismissRequest = { if (!isSubmitting) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExpressiveShapeBadge(
                    shape = ExpressiveShapeKind.COOKIE_9,
                    size = 48.dp,
                    tone = ExpressiveTone.PRIMARY,
                    filled = true,
                    icon = Icons.Rounded.AddCircleOutline,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "确认报名活动",
                        style = MaterialTheme.typography.titleLargeEmphasized,
                    )
                    Text(
                        text = activity.clubName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ExpressiveSegmentedColumn {
                ExpressiveSegmentedRow(
                    index = 0,
                    count = 2,
                    title = activity.title,
                    overline = "活动名称",
                    icon = Icons.Rounded.EventAvailable,
                    badgeShape = ExpressiveShapeKind.SQUARE,
                    badgeTone = ExpressiveTone.SECONDARY,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                )
                ExpressiveSegmentedRow(
                    index = 1,
                    count = 2,
                    title = formatTimeRange(activity.startTime, activity.endTime),
                    overline = "活动时间 · 当前 ${activity.memberNum}/${activity.peopleNum} 人",
                    icon = Icons.Rounded.Schedule,
                    badgeShape = ExpressiveShapeKind.COOKIE_6,
                    badgeTone = ExpressiveTone.TERTIARY,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("取消")
                }
                Button(
                    onClick = onConfirm,
                    enabled = !isSubmitting,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1.5f)
                        .height(48.dp),
                ) {
                    if (isSubmitting) {
                        ExpressiveLoadingIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text("确认报名", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SignItemSegmentedRow(
    index: Int,
    count: Int,
    sign: SignItem,
) {
    val tone = if (sign.isSign) ExpressiveTone.SUCCESS else ExpressiveTone.WARNING
    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = sign.typeName.ifEmpty { "活动签到" },
        subtitle = "${sign.startTime} - ${sign.endTime}",
        icon = if (sign.isSign) Icons.Rounded.CheckCircle else Icons.Rounded.Pending,
        badgeShape = ExpressiveShapeKind.CIRCLE,
        badgeTone = tone,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        trailingContent = {
            ExpressivePillTag(
                text = sign.statusText,
                tone = tone,
                filled = sign.isSign,
            )
        },
    )
}

private fun activityStatusTone(activity: LaborClubActivity): ExpressiveTone {
    val now = LocalDateTime.now()
    return try {
        val start = LocalDateTime.parse(activity.startTime.replace(" ", "T"))
        val end = LocalDateTime.parse(activity.endTime.replace(" ", "T"))
        when {
            now.isBefore(start) -> ExpressiveTone.TERTIARY
            now.isAfter(end) -> ExpressiveTone.NEUTRAL
            else -> ExpressiveTone.SUCCESS
        }
    } catch (_: Exception) {
        ExpressiveTone.NEUTRAL
    }
}

private fun activityStatusLabel(activity: LaborClubActivity): String {
    val now = LocalDateTime.now()
    return try {
        val start = LocalDateTime.parse(activity.startTime.replace(" ", "T"))
        val end = LocalDateTime.parse(activity.endTime.replace(" ", "T"))
        when {
            now.isBefore(start) -> "待开始"
            now.isAfter(end) -> "已结束"
            else -> "进行中"
        }
    } catch (_: Exception) {
        activity.stateName.ifEmpty { "未知" }
    }
}

private fun formatTimeRange(start: String, end: String): String {
    val formatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")
    fun fmt(s: String): String = try {
        formatter.format(LocalDateTime.parse(s.replace(" ", "T")))
    } catch (_: Exception) {
        s
    }
    return "${fmt(start)} ~ ${fmt(end)}"
}
