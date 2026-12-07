package tech.loveace.appv3.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.data.model.AccessDirection
import tech.loveace.appv3.data.model.AccessKind
import tech.loveace.appv3.data.model.AccessRecord
import tech.loveace.appv3.data.model.AccessRange
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveFilterStrip
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressiveLoadingIndicator
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressivePullToRefreshBox
import tech.loveace.appv3.ui.designsystem.ExpressiveSectionHeader
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedRow
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedSelector
import tech.loveace.appv3.ui.designsystem.ExpressiveStateKind
import tech.loveace.appv3.ui.designsystem.ExpressiveStateView
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.designsystem.SegmentedListSkeleton
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.expressiveSegmentedItems
import tech.loveace.appv3.ui.viewmodel.AccessRecordsViewModel
import tech.loveace.appv3.ui.viewmodel.AuthViewModel

private data class AccessRecordsSnapshot(
    val records: List<AccessRecord>,
    val total: Int,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccessRecordsScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: AccessRecordsViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(authViewModel.portalService) {
        vm.bind(authViewModel.portalService)
        vm.load()
    }

    // 仅针对当前 (kind, range) 缓存上次成功加载的列表，刷新失败时保留列表并展示行内错误横幅；
    // 切换门禁类型或时间范围时自动清空，不串用旧查询结果。
    var cachedSnapshot by remember(state.kind, state.range) {
        mutableStateOf<AccessRecordsSnapshot?>(null)
    }
    LaunchedEffect(state.kind, state.range, state.loaded, state.records, state.total) {
        if (state.loaded) {
            cachedSnapshot = if (state.records.isNotEmpty()) {
                AccessRecordsSnapshot(records = state.records, total = state.total)
            } else {
                null
            }
        }
    }

    val hasCachedForRefresh = !state.loaded && cachedSnapshot != null
    val displayRecords = if (state.loaded) state.records else cachedSnapshot?.records.orEmpty()
    val displayTotal = if (state.loaded) state.total else cachedSnapshot?.total ?: 0
    val isRefreshing = state.isLoading && hasCachedForRefresh

    val kindOptions = remember {
        listOf(
            AccessKind.DORMITORY to "宿舍门禁",
            AccessKind.LIBRARY to "图书馆门禁",
        )
    }
    val rangeOptions = remember {
        AccessRange.entries.map { it to it.title }
    }

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "门禁查询",
                onBack = onBack,
                actions = {
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                        onClick = { vm.load() },
                        enabled = !state.isLoading && !state.needsLogin,
                    )
                },
            )
        },
    ) { padding ->
        ExpressivePullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { vm.load() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            ReadableContentBox(
                maxWidth = 760.dp,
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = expressiveListBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "kind_selector") {
                        ExpressiveSegmentedSelector(
                            options = kindOptions,
                            selected = state.kind,
                            onSelect = vm::selectKind,
                            iconFor = { kind ->
                                when (kind) {
                                    AccessKind.DORMITORY -> Icons.Rounded.MeetingRoom
                                    AccessKind.LIBRARY -> Icons.AutoMirrored.Rounded.MenuBook
                                }
                            },
                        )
                    }

                    item(key = "range_filter") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ExpressiveFilterStrip(
                                options = rangeOptions,
                                selected = state.range,
                                onSelect = vm::selectRange,
                                contentPadding = PaddingValues(horizontal = 0.dp),
                            )
                            Text(
                                text = "默认只查本周。需要更早的记录，可以在这里调整查询时间。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }

                    if (state.kind == AccessKind.DORMITORY) {
                        item(key = "dorm_delay_notice") {
                            DormDelayBanner()
                        }
                    }

                    when {
                        state.needsLogin -> item(key = "needs_login") {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.LOGIN,
                                title = "请先登录",
                            )
                        }

                        !state.loaded && state.isLoading && !hasCachedForRefresh -> item(key = "loading_skeleton") {
                            SegmentedListSkeleton(rows = 6, showLeading = false)
                        }

                        !state.loaded && state.error != null && !hasCachedForRefresh -> item(key = "initial_error") {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.ERROR,
                                title = "无法加载门禁记录",
                                description = state.error,
                                actionText = "重试",
                                onAction = vm::retry,
                            )
                        }

                        state.loaded && state.records.isEmpty() -> item(key = "empty_state") {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.EMPTY,
                                title = "暂无门禁记录",
                                description = "${state.range.title}没有刷卡记录。",
                            )
                        }

                        displayRecords.isNotEmpty() -> {
                            if (!state.loaded && state.error != null) {
                                item(key = "refresh_error_banner") {
                                    AccessInlineErrorBanner(
                                        message = state.error!!,
                                        onRetry = vm::retry,
                                    )
                                }
                            }

                            item(key = "section_header") {
                                ExpressiveSectionHeader(
                                    title = "${state.kind.title}门禁",
                                    count = displayTotal,
                                    countTone = if (state.kind == AccessKind.DORMITORY) {
                                        ExpressiveTone.PRIMARY
                                    } else {
                                        ExpressiveTone.SECONDARY
                                    },
                                )
                            }

                            expressiveSegmentedItems(
                                items = displayRecords,
                                key = { index, record -> "${record.id}_$index" },
                            ) { index, count, record ->
                                AccessRecordRow(
                                    index = index,
                                    count = count,
                                    record = record,
                                )
                            }

                            item(key = "load_more_footer") {
                                LoadMoreFooter(
                                    shownCount = displayRecords.size,
                                    total = displayTotal,
                                    canLoadMore = state.loaded && displayRecords.size < displayTotal,
                                    isLoadingMore = state.isLoadingMore,
                                    isRefreshing = isRefreshing,
                                    loadMoreError = state.loadMoreError,
                                    onLoadMore = vm::loadMore,
                                    onRetry = vm::retry,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DormDelayBanner() {
    ExpressiveCard(
        tone = ExpressiveTone.WARNING,
        radius = 24.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Rounded.AccessTime,
                contentDescription = null,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(20.dp),
                tint = LocalContentColor.current,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "宿舍门禁数据有延迟同步，刚刷的记录可能过一段时间才会出现，结果以学校系统为准。",
                style = MaterialTheme.typography.bodyMedium,
                color = LocalContentColor.current,
            )
        }
    }
}

@Composable
private fun AccessInlineErrorBanner(
    message: String,
    onRetry: () -> Unit,
) {
    ExpressiveCard(
        tone = ExpressiveTone.ERROR,
        radius = 24.dp,
        contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = LocalContentColor.current,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = LocalContentColor.current,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) {
                Text("重试", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun AccessRecordRow(
    index: Int,
    count: Int,
    record: AccessRecord,
) {
    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = record.time,
        subtitle = record.detail.takeIf { it.isNotBlank() },
        trailingContent = record.direction?.let { direction ->
            { DirectionBadge(direction) }
        },
    )
}

@Composable
private fun DirectionBadge(direction: AccessDirection) {
    val (label, icon, tone) = when (direction) {
        AccessDirection.ENTRY -> Triple("进", Icons.AutoMirrored.Rounded.Login, ExpressiveTone.SUCCESS)
        AccessDirection.EXIT -> Triple("出", Icons.AutoMirrored.Rounded.Logout, ExpressiveTone.WARNING)
    }
    ExpressivePillTag(
        text = label,
        tone = tone,
        filled = true,
        icon = icon,
        shape = CircleShape,
        modifier = Modifier.semantics { contentDescription = label },
    )
}

@Composable
private fun LoadMoreFooter(
    shownCount: Int,
    total: Int,
    canLoadMore: Boolean,
    isLoadingMore: Boolean,
    isRefreshing: Boolean,
    loadMoreError: String?,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (loadMoreError != null) {
            AccessInlineErrorBanner(
                message = loadMoreError,
                onRetry = onRetry,
            )
        }
        if (canLoadMore) {
            Button(
                onClick = onLoadMore,
                enabled = !isLoadingMore && !isRefreshing,
                shape = CircleShape,
            ) {
                if (isLoadingMore) {
                    ExpressiveLoadingIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text("加载更多", fontWeight = FontWeight.SemiBold)
            }
        }
        Text(
            text = "已显示 $shownCount 条，共 $total 条",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
