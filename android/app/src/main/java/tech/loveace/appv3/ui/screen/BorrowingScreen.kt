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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.data.model.BorrowRecord
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressivePullToRefreshBox
import tech.loveace.appv3.ui.designsystem.ExpressiveSectionHeader
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedColumn
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedRow
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveStateKind
import tech.loveace.appv3.ui.designsystem.ExpressiveStateView
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.designsystem.SegmentedListSkeleton
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.BorrowingViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BorrowingScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: BorrowingViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val isWide = LocalIsWideScreen.current

    LaunchedEffect(authViewModel.portalService) {
        vm.bind(authViewModel.portalService)
        vm.load()
    }

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "我的借阅",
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
            isRefreshing = state.loaded && state.isLoading,
            onRefresh = { vm.load() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.needsLogin -> {
                    ReadableContentBox(maxWidth = 760.dp, modifier = Modifier.fillMaxSize()) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.LOGIN,
                            title = "请先登录",
                        )
                    }
                }

                !state.loaded && state.error != null -> {
                    ReadableContentBox(maxWidth = 760.dp, modifier = Modifier.fillMaxSize()) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.ERROR,
                            title = "无法加载借阅记录",
                            description = state.error,
                            actionText = "重试",
                            onAction = vm::retry,
                        )
                    }
                }

                !state.loaded -> {
                    ReadableContentBox(maxWidth = 760.dp, modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            SegmentedListSkeleton(rows = 3)
                            SegmentedListSkeleton(rows = 4)
                        }
                    }
                }

                isWide -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        state.refreshError?.let { message ->
                            RefreshErrorBanner(
                                message = message,
                                onRetry = vm::retry,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                        AdaptiveTwoPane(
                            modifier = Modifier.weight(1f),
                            leftWeight = 0.5f,
                            rightWeight = 0.5f,
                            horizontalGap = 20.dp,
                            isWide = true,
                            first = {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        top = 12.dp,
                                        bottom = expressiveListBottomPadding(),
                                    ),
                                ) {
                                    item(key = "current_section") {
                                        BorrowSection(
                                            title = "正在借阅",
                                            footer = "共 ${state.current.size} 本",
                                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                                            badgeShape = ExpressiveShapeKind.COOKIE_9,
                                            tone = ExpressiveTone.SUCCESS,
                                            accessibilityLabel = "借阅中",
                                            emptyText = "暂无在借图书",
                                            records = state.current,
                                        )
                                    }
                                }
                            },
                            second = {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        top = 12.dp,
                                        bottom = expressiveListBottomPadding(),
                                    ),
                                ) {
                                    item(key = "history_section") {
                                        BorrowSection(
                                            title = "借阅历史",
                                            footer = "共 ${state.history.size} 条",
                                            icon = Icons.Rounded.Book,
                                            badgeShape = ExpressiveShapeKind.SQUARE,
                                            tone = ExpressiveTone.WARNING,
                                            accessibilityLabel = "已还",
                                            emptyText = "暂无借阅历史",
                                            records = state.history,
                                        )
                                    }
                                }
                            },
                        )
                    }
                }

                else -> {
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
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            state.refreshError?.let { message ->
                                item(key = "refresh_error") {
                                    RefreshErrorBanner(message = message, onRetry = vm::retry)
                                }
                            }
                            item(key = "current_section") {
                                BorrowSection(
                                    title = "正在借阅",
                                    footer = "共 ${state.current.size} 本",
                                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                                    badgeShape = ExpressiveShapeKind.COOKIE_9,
                                    tone = ExpressiveTone.SUCCESS,
                                    accessibilityLabel = "借阅中",
                                    emptyText = "暂无在借图书",
                                    records = state.current,
                                )
                            }
                            item(key = "history_section") {
                                BorrowSection(
                                    title = "借阅历史",
                                    footer = "共 ${state.history.size} 条",
                                    icon = Icons.Rounded.Book,
                                    badgeShape = ExpressiveShapeKind.SQUARE,
                                    tone = ExpressiveTone.WARNING,
                                    accessibilityLabel = "已还",
                                    emptyText = "暂无借阅历史",
                                    records = state.history,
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
private fun RefreshErrorBanner(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ExpressiveCard(
        tone = ExpressiveTone.ERROR,
        radius = 24.dp,
        contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        modifier = modifier.fillMaxWidth(),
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
private fun BorrowSection(
    title: String,
    footer: String,
    icon: ImageVector,
    badgeShape: ExpressiveShapeKind,
    tone: ExpressiveTone,
    accessibilityLabel: String,
    emptyText: String,
    records: List<BorrowRecord>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ExpressiveSegmentedColumn(
            header = {
                ExpressiveSectionHeader(
                    title = title,
                    count = records.size,
                    countTone = tone,
                    trailing = {
                        ExpressiveShapeBadge(
                            shape = badgeShape,
                            size = 30.dp,
                            tone = tone,
                            filled = true,
                            icon = icon,
                            iconFraction = 0.56f,
                            modifier = Modifier.semantics { contentDescription = accessibilityLabel },
                        )
                    },
                )
            },
        ) {
            if (records.isEmpty()) {
                ExpressiveCard(
                    tone = ExpressiveTone.SURFACE_LOW,
                    radius = 24.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = emptyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                records.forEachIndexed { index, record ->
                    BorrowRecordRow(
                        index = index,
                        count = records.size,
                        record = record,
                        icon = icon,
                        badgeShape = badgeShape,
                        tone = tone,
                        accessibilityLabel = accessibilityLabel,
                    )
                }
            }
        }
        Text(
            text = footer,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

@Composable
private fun BorrowRecordRow(
    index: Int,
    count: Int,
    record: BorrowRecord,
    icon: ImageVector,
    badgeShape: ExpressiveShapeKind,
    tone: ExpressiveTone,
    accessibilityLabel: String,
) {
    val title = record.title.takeIf { it.isNotBlank() } ?: "未知书名"
    val returned = record.returnedAt?.takeIf { it.isNotBlank() }
    val detail = buildString {
        append("借 ")
        append(record.borrowedAt)
        if (returned != null) {
            append(" · 还 ")
            append(returned)
        }
    }
    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = title,
        subtitle = detail,
        leadingContent = {
            ExpressiveShapeBadge(
                shape = badgeShape,
                size = 40.dp,
                tone = tone,
                filled = true,
                icon = icon,
                iconFraction = 0.52f,
                modifier = Modifier.semantics { contentDescription = accessibilityLabel },
            )
        },
    )
}
