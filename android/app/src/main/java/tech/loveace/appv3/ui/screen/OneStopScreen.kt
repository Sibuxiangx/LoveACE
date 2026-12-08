package tech.loveace.appv3.ui.screen

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.data.model.OneStopLocalRecord
import tech.loveace.appv3.data.model.OneStopLocalRecordStatus
import tech.loveace.appv3.data.model.OneStopQuestionStatus
import tech.loveace.appv3.data.model.OneStopTimeFilter
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveBottomSheet
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveFilterStrip
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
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
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.expressiveSegmentedItems
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.OneStopTab
import tech.loveace.appv3.ui.viewmodel.OneStopUiState
import tech.loveace.appv3.ui.viewmodel.OneStopViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OneStopScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: OneStopViewModel = viewModel(),
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val state by vm.uiState.collectAsStateWithLifecycle()
    val isWide = LocalIsWideScreen.current
    val context = LocalContext.current

    var showSubmitConfirm by remember { mutableStateOf(false) }
    var showDeleteDraftConfirm by remember { mutableStateOf(false) }
    var pendingRemoveAttachmentId by remember { mutableStateOf<String?>(null) }
    var showClearRecordsConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(authViewModel.portalService, authState.userId) {
        vm.bind(authViewModel.portalService, context, authState.userId)
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents(),
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            vm.uploadSelectedImages(context, uris)
        }
    }

    // 窄屏工单详情 Sheet
    if (!isWide && state.selectedRow != null) {
        ExpressiveBottomSheet(onDismissRequest = vm::dismissDetail) {
            OneStopDetailContent(
                row = state.selectedRow!!,
                detail = state.detail,
                isLoading = state.detailLoading,
                error = state.detailError,
                onRetry = { vm.openDetail(state.selectedRow!!) },
            )
        }
    }

    if (showSubmitConfirm) {
        SubmitConfirmDialog(
            title = state.title.trim(),
            contact = state.contact.trim(),
            attachmentCount = state.uploadedAttachmentIds.size,
            onConfirm = {
                showSubmitConfirm = false
                vm.submitReport()
            },
            onDismiss = { showSubmitConfirm = false },
        )
    }

    if (showDeleteDraftConfirm) {
        DeleteDraftConfirmDialog(
            onConfirm = {
                showDeleteDraftConfirm = false
                vm.deleteCurrentDraft()
            },
            onDismiss = { showDeleteDraftConfirm = false },
        )
    }

    if (pendingRemoveAttachmentId != null) {
        AlertDialog(
            onDismissRequest = { pendingRemoveAttachmentId = null },
            title = { Text("移除附件引用？") },
            text = {
                Text("将从当前表单移除此图片（与学校网页一致，不会请求服务器删除已上传文件）。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.removeAttachment(pendingRemoveAttachmentId!!)
                        pendingRemoveAttachmentId = null
                    },
                ) { Text("移除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveAttachmentId = null }) { Text("取消") }
            },
        )
    }

    if (showClearRecordsConfirm) {
        AlertDialog(
            onDismissRequest = { showClearRecordsConfirm = false },
            title = { Text("清空本机记录索引？") },
            text = {
                Text("仅清除保存在本机列表中的工单编号索引，不会删除或影响学校一站式平台上的工单与草稿。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearRecordsConfirm = false
                        vm.clearAllLocalRecords()
                    },
                ) { Text("确认清空") }
            },
            dismissButton = {
                TextButton(onClick = { showClearRecordsConfirm = false }) { Text("取消") }
            },
        )
    }

    state.withdrawFlow?.let { flow ->
        WithdrawFlowDialog(
            flowState = flow,
            onConfirmWithdraw = vm::confirmWithdraw,
            onDismiss = vm::dismissWithdrawFlow,
        )
    }

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "一站式服务",
                subtitle = "安徽财经大学官方服务大厅",
                onBack = onBack,
                actions = {
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                        onClick = {
                            when (state.activeTab) {
                                OneStopTab.SUMMARY -> vm.loadSummary(isRefresh = true)
                                OneStopTab.REPORT -> {
                                    val curSession = state.formSession
                                    if (curSession != null && curSession.isEditMode) {
                                        vm.loadExistingRecord(curSession.requestId, curSession.sessionKey)
                                    } else {
                                        vm.loadNewForm()
                                    }
                                }
                                OneStopTab.MY_RECORDS -> vm.refreshLocalRecords()
                            }
                        },
                        enabled = !state.summaryLoading && !state.formLoading,
                        shape = ExpressiveShapeKind.COOKIE_7,
                        tone = ExpressiveTone.SURFACE_HIGH,
                    )
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (state.needsLogin) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ExpressiveStateView(
                        kind = ExpressiveStateKind.LOGIN,
                        title = "请先登录校园账号",
                        description = "登录后即可直连学校一站式服务大厅查看汇总或提交校园问题",
                    )
                }
                return@Column
            }

            ExpressiveSegmentedSelector(
                options = OneStopTab.entries.map { it to it.label },
                selected = state.activeTab,
                onSelect = vm::selectTab,
                modifier = Modifier.padding(horizontal = if (isWide) 20.dp else 16.dp, vertical = 8.dp),
            )

            when (state.activeTab) {
                OneStopTab.SUMMARY -> OneStopSummaryTab(
                    state = state,
                    isWide = isWide,
                    onSearchInputChange = vm::updateSearchInput,
                    onSearchSubmit = vm::applyTitleSearch,
                    onSearchClear = vm::clearTitleSearch,
                    onSelectStatus = vm::selectStatusFilter,
                    onSelectTime = vm::selectTimeFilter,
                    onRefresh = { vm.loadSummary(isRefresh = true) },
                    onLoadMore = vm::loadMoreSummary,
                    onOpenDetail = vm::openDetail,
                    onDismissDetail = vm::dismissDetail,
                    onGoReport = { vm.selectTab(OneStopTab.REPORT) },
                )

                OneStopTab.REPORT -> OneStopReportTab(
                    state = state,
                    isWide = isWide,
                    onContactChange = vm::updateContact,
                    onTitleChange = vm::updateTitle,
                    onDescriptionChange = vm::updateDescription,
                    onPickImages = { imagePicker.launch("image/*") },
                    onRetryAttachment = { localId -> vm.retryAttachment(context, localId) },
                    onRequestRemoveAttachment = { localId -> pendingRemoveAttachmentId = localId },
                    onSaveDraft = vm::saveDraft,
                    onRequestDeleteDraft = { showDeleteDraftConfirm = true },
                    onRequestSubmit = { showSubmitConfirm = true },
                    onStartNewForm = vm::loadNewForm,
                    onGoMyRecords = { vm.selectTab(OneStopTab.MY_RECORDS) },
                    onDismissBanner = vm::clearFormMessage,
                )

                OneStopTab.MY_RECORDS -> OneStopMyRecordsTab(
                    records = state.localRecords,
                    isWide = isWide,
                    onOpenEdit = { rec -> vm.loadExistingRecord(rec.requestId, rec.sessionKey) },
                    onRequestWithdraw = vm::startWithdrawCheck,
                    onRemoveLocalIndex = vm::removeLocalRecordIndex,
                    onRequestClearAll = { showClearRecordsConfirm = true },
                    onGoReport = {
                        vm.selectTab(OneStopTab.REPORT)
                        vm.loadNewForm()
                    },
                )
            }
        }
    }
}

// ==================== Tab 1: 问题汇总 ====================

@Composable
private fun OneStopSummaryTab(
    state: OneStopUiState,
    isWide: Boolean,
    onSearchInputChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSearchClear: () -> Unit,
    onSelectStatus: (OneStopQuestionStatus?) -> Unit,
    onSelectTime: (OneStopTimeFilter) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenDetail: (tech.loveace.appv3.data.model.OneStopSummaryRow) -> Unit,
    onDismissDetail: () -> Unit,
    onGoReport: () -> Unit,
) {
    val bottomPadding = expressiveListBottomPadding()
    val listState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current

    val shouldLoadMore by remember(state.rows.size, state.total, state.summaryLoading, state.summaryLoadingMore) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItems = listState.layoutInfo.totalItemsCount
            state.summaryLoaded &&
                !state.summaryLoading &&
                !state.summaryLoadingMore &&
                state.rows.size < state.total &&
                totalItems > 0 &&
                lastVisible >= totalItems - 3
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    val listPane: @Composable (PaddingValues) -> Unit = { contentPadding ->
        ExpressivePullToRefreshBox(
            isRefreshing = state.summaryLoading && state.rows.isNotEmpty(),
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
            ) {
                item(key = "notice_compact") {
                    OfficialSchoolNoticeCard(
                        compact = true,
                        modifier = Modifier.padding(bottom = 14.dp),
                    )
                }

                state.counts?.let { counts ->
                    item(key = "stats_hero") {
                        SummaryStatsHeroCard(
                            counts = counts,
                            totalCount = state.total,
                            modifier = Modifier.padding(bottom = 14.dp),
                        )
                    }
                }

                item(key = "search_bar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = state.searchInput,
                            onValueChange = onSearchInputChange,
                            placeholder = { Text("按问题标题关键字检索（服务端匹配）") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (state.searchInput.isNotEmpty() || state.filter.title.isNotEmpty()) {
                                    IconButton(onClick = {
                                        keyboard?.hide()
                                        onSearchClear()
                                    }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "清除搜索")
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    keyboard?.hide()
                                    onSearchSubmit()
                                },
                            ),
                            shape = OutlinedTextFieldDefaults.roundedShape,
                            colors = OutlinedTextFieldDefaults.tonalColors(),
                            modifier = Modifier.weight(1f),
                        )
                        FilledTonalButton(
                            onClick = {
                                keyboard?.hide()
                                onSearchSubmit()
                            },
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Text("搜索")
                        }
                    }
                }

                item(key = "status_filter") {
                    ExpressiveFilterStrip<OneStopQuestionStatus?>(
                        options = listOf(
                            null to "全部状态",
                            OneStopQuestionStatus.PENDING to "待处理",
                            OneStopQuestionStatus.PROCESSING to "处理中",
                            OneStopQuestionStatus.RESOLVED to "已解决",
                        ),
                        selected = state.filter.status,
                        onSelect = onSelectStatus,
                        contentPadding = PaddingValues(horizontal = 0.dp),
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }

                item(key = "time_filter") {
                    ExpressiveFilterStrip(
                        options = OneStopTimeFilter.entries.map { it to it.label },
                        selected = state.filter.time,
                        onSelect = onSelectTime,
                        contentPadding = PaddingValues(horizontal = 0.dp),
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }

                if (!state.summaryRefreshError.isNullOrBlank()) {
                    item(key = "refresh_error") {
                        InlineErrorCard(
                            message = state.summaryRefreshError,
                            onRetry = onRefresh,
                            modifier = Modifier.padding(bottom = 12.dp),
                        )
                    }
                }

                when {
                    state.summaryLoading && state.rows.isEmpty() -> {
                        item(key = "skeleton") {
                            HeroAndListSkeleton(heroHeight = 120.dp, rows = 5)
                        }
                    }

                    state.summaryError != null && state.rows.isEmpty() -> {
                        item(key = "summary_error") {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.ERROR,
                                title = "问题汇总加载失败",
                                description = state.summaryError,
                                actionText = "重试",
                                onAction = onRefresh,
                            )
                        }
                    }

                    state.rows.isEmpty() -> {
                        item(key = "summary_empty") {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.EMPTY,
                                title = "暂无匹配的问题记录",
                                description = if (state.filter.title.isNotBlank() || state.filter.status != null || state.filter.time != OneStopTimeFilter.ALL) {
                                    "试试清空标题或放宽状态/时间筛选条件"
                                } else {
                                    "当前汇总列表为空，点击下方可向学校发起新问题"
                                },
                                actionText = if (state.filter.title.isNotBlank()) "清空搜索" else "发起上报",
                                onAction = if (state.filter.title.isNotBlank()) onSearchClear else onGoReport,
                            )
                        }
                    }

                    else -> {
                        item(key = "summary_list_header") {
                            ExpressiveSectionHeader(
                                title = "工单列表",
                                trailing = {
                                    Text(
                                        text = "已加载 ${state.rows.size} / ${state.total} 条",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }

                        expressiveSegmentedItems(
                            items = state.rows,
                            key = { idx, row -> "${row.id}_$idx" },
                        ) { index, count, row ->
                            val overline = buildList {
                                if (row.ticketNumber.isNotBlank()) add(row.ticketNumber)
                                if (row.submittedDate.isNotBlank()) add(row.submittedDate)
                                if (row.department.isNotBlank()) add(row.department)
                            }.joinToString(" · ").takeIf { it.isNotBlank() }

                            val subtitle = row.handlingSummary.takeIf { it.isNotBlank() }
                                ?: buildList {
                                    if (row.handler.isNotBlank()) add("处理人：${row.handler}")
                                    if (row.handledDate.isNotBlank()) add(row.handledDate)
                                }.joinToString(" · ").takeIf { it.isNotBlank() }

                            ExpressiveSegmentedRow(
                                index = index,
                                count = count,
                                title = row.title,
                                overline = overline,
                                subtitle = subtitle,
                                selected = if (isWide) state.selectedRow?.id == row.id else null,
                                chevron = !isWide,
                                onClick = { onOpenDetail(row) },
                                trailingContent = {
                                    ExpressivePillTag(
                                        text = row.statusText,
                                        tone = statusTone(row.status),
                                    )
                                },
                            )
                        }

                        item(key = "load_more_footer") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    state.summaryLoadingMore -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                            Text(
                                                text = "正在加载下一页…",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    !state.summaryLoadMoreError.isNullOrBlank() -> {
                                        TextButton(onClick = onLoadMore) {
                                            Text("${state.summaryLoadMoreError} · 点击重试")
                                        }
                                    }
                                    state.rows.size < state.total -> {
                                        FilledTonalButton(onClick = onLoadMore) {
                                            Text("加载更多")
                                        }
                                    }
                                    else -> {
                                        Text(
                                            text = "已显示全部 ${state.rows.size} 条记录",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isWide) {
        AdaptiveTwoPane(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            leftWeight = 0.56f,
            rightWeight = 0.44f,
            horizontalGap = 20.dp,
            isWide = true,
            first = {
                listPane(PaddingValues(top = 6.dp, bottom = bottomPadding))
            },
            second = {
                val selected = state.selectedRow
                if (selected != null) {
                    ExpressiveCard(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 6.dp, bottom = bottomPadding),
                        tone = ExpressiveTone.SURFACE_LOW,
                        radius = 28.dp,
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        OneStopDetailContent(
                            row = selected,
                            detail = state.detail,
                            isLoading = state.detailLoading,
                            error = state.detailError,
                            onRetry = { onOpenDetail(selected) },
                            onClose = onDismissDetail,
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = bottomPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.EMPTY,
                            title = "选择左侧工单查看详情",
                            description = "点击任意一条问题记录即可按需加载详情描述与学校处理回复",
                        )
                    }
                }
            },
        )
    } else {
        listPane(PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomPadding))
    }
}

// ==================== Tab 2: 发起上报 / 草稿编辑 ====================

@Composable
private fun OneStopReportTab(
    state: OneStopUiState,
    isWide: Boolean,
    onContactChange: (String) -> Unit,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onPickImages: () -> Unit,
    onRetryAttachment: (String) -> Unit,
    onRequestRemoveAttachment: (String) -> Unit,
    onSaveDraft: () -> Unit,
    onRequestDeleteDraft: () -> Unit,
    onRequestSubmit: () -> Unit,
    onStartNewForm: () -> Unit,
    onGoMyRecords: () -> Unit,
    onDismissBanner: () -> Unit,
) {
    val bottomPadding = expressiveListBottomPadding()

    val formBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!isWide) {
                OfficialSchoolNoticeCard(compact = false)
            }

            if (!state.formStatusMessage.isNullOrBlank()) {
                ExpressiveCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = ExpressiveTone.SUCCESS,
                    radius = 20.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = state.formStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismissBanner, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "关闭提示", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (!state.formActionError.isNullOrBlank()) {
                InlineErrorCard(
                    message = state.formActionError,
                    onRetry = if (state.unconfirmedSubmitLock) onStartNewForm else null,
                    retryLabel = if (state.unconfirmedSubmitLock) "核实后开新表单" else "重试",
                )
            }

            when {
                state.submittedRequestId != null -> {
                    ExpressiveCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = ExpressiveTone.SUCCESS,
                        radius = 26.dp,
                        contentPadding = PaddingValues(22.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ExpressiveShapeBadge(
                                shape = ExpressiveShapeKind.COOKIE_9,
                                size = 56.dp,
                                tone = ExpressiveTone.SUCCESS,
                                filled = true,
                                icon = Icons.Rounded.CheckCircle,
                            )
                            Text(
                                text = "已提交至学校一站式服务大厅",
                                style = MaterialTheme.typography.titleLargeEmphasized,
                            )
                            Text(
                                text = "流程编号：${state.submittedRequestId}\n工单已进入学校「值班人员处理」节点。如需修改，可在「我发起的」发起撤回重填。",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onGoMyRecords,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("查看 / 撤回管理")
                                }
                                Button(
                                    onClick = onStartNewForm,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("继续发起新问题")
                                }
                            }
                        }
                    }
                }

                state.formLoading -> {
                    ExpressiveCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = ExpressiveTone.SURFACE_LOW,
                        radius = 24.dp,
                        contentPadding = PaddingValues(28.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExpressiveLoadingIndicator(contained = true)
                            Text(
                                text = "正在连接学校门户并加载上报表单…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                state.formError != null -> {
                    ExpressiveStateView(
                        kind = ExpressiveStateKind.ERROR,
                        title = "上报表单加载失败",
                        description = state.formError,
                        actionText = "重新加载",
                        onAction = onStartNewForm,
                    )
                }

                state.formSession != null -> {
                    val session = state.formSession
                    ExpressiveCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = ExpressiveTone.SURFACE_LOW,
                        radius = 26.dp,
                        contentPadding = PaddingValues(18.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (session.isEditMode) "编辑服务端草稿 / 已撤回工单" else "填写校园问题表单",
                                        style = MaterialTheme.typography.titleMediumEmphasized,
                                    )
                                    Text(
                                        text = if (session.isEditMode) {
                                            "流程编号 ${session.requestId} · 保存或提交将更新同一条记录"
                                        } else {
                                            "已连接：${session.workflowName}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (session.isEditMode) {
                                    ExpressivePillTag(text = "编辑态", tone = ExpressiveTone.SECONDARY)
                                }
                            }

                            OutlinedTextField(
                                value = state.contact,
                                onValueChange = onContactChange,
                                label = { Text("联系方式（必填）") },
                                placeholder = { Text("手机号或其他联系方式，便于学校老师联系") },
                                singleLine = true,
                                enabled = !state.isSubmitting && !state.isSavingDraft && !state.isDeletingDraft,
                                shape = OutlinedTextFieldDefaults.roundedShape,
                                colors = OutlinedTextFieldDefaults.tonalColors(),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            OutlinedTextField(
                                value = state.title,
                                onValueChange = onTitleChange,
                                label = { Text("问题标题（必填）") },
                                placeholder = { Text("请简明概括你遇到的校园问题") },
                                singleLine = true,
                                enabled = !state.isSubmitting && !state.isSavingDraft && !state.isDeletingDraft,
                                shape = OutlinedTextFieldDefaults.roundedShape,
                                colors = OutlinedTextFieldDefaults.tonalColors(),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            OutlinedTextField(
                                value = state.description,
                                onValueChange = onDescriptionChange,
                                label = { Text("问题描述（提交必填，保存草稿可选）") },
                                placeholder = { Text("请写明时间、地点及具体情况，便于学校相关部门快速核查处理") },
                                minLines = 5,
                                maxLines = 10,
                                enabled = !state.isSubmitting && !state.isSavingDraft && !state.isDeletingDraft,
                                shape = OutlinedTextFieldDefaults.roundedShape,
                                colors = OutlinedTextFieldDefaults.tonalColors(),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            // 图片附件区
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "图片附件（可选）",
                                            style = MaterialTheme.typography.titleSmallEmphasized,
                                        )
                                        Text(
                                            text = "支持 PNG/JPG/GIF/BMP，单张上限 ${session.maxUploadSizeMb}MB，选中即上传至学校文档服务",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = onPickImages,
                                        enabled = !state.isSubmitting && !state.isSavingDraft && !state.isDeletingDraft,
                                        shape = RoundedCornerShape(16.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AddPhotoAlternate,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("添加图片")
                                    }
                                }

                                state.attachments.forEach { item ->
                                    AttachmentItemRow(
                                        item = item,
                                        onRetry = { onRetryAttachment(item.localId) },
                                        onRequestRemove = { onRequestRemoveAttachment(item.localId) },
                                    )
                                }
                            }

                            Spacer(Modifier.height(4.dp))

                            // 操作按钮区：保存草稿 + 提交给学校（+ 编辑态软删除）
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                FilledTonalButton(
                                    onClick = onSaveDraft,
                                    enabled = state.canSaveDraft,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 13.dp),
                                ) {
                                    if (state.isSavingDraft) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(6.dp))
                                        Text("保存中…")
                                    } else {
                                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("保存草稿")
                                    }
                                }

                                Button(
                                    onClick = onRequestSubmit,
                                    enabled = state.canSubmit,
                                    modifier = Modifier.weight(1.35f),
                                    contentPadding = PaddingValues(vertical = 13.dp),
                                ) {
                                    if (state.isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("提交中…")
                                    } else {
                                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("提交给学校")
                                    }
                                }
                            }

                            if (session.isEditMode) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(
                                        onClick = onStartNewForm,
                                        enabled = !state.isSubmitting && !state.isSavingDraft && !state.isDeletingDraft,
                                    ) {
                                        Text("放弃编辑并新建空白表单")
                                    }
                                    TextButton(
                                        onClick = onRequestDeleteDraft,
                                        enabled = !state.isSubmitting && !state.isSavingDraft && !state.isDeletingDraft,
                                        colors = ButtonDefaults.textButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error,
                                        ),
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (state.isDeletingDraft) "删除中…" else "删除流程")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isWide) {
        AdaptiveTwoPane(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            leftWeight = 0.40f,
            rightWeight = 0.60f,
            horizontalGap = 20.dp,
            isWide = true,
            first = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 6.dp, bottom = bottomPadding),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    OfficialSchoolNoticeCard(compact = false)
                    ExpressiveCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = ExpressiveTone.SURFACE_LOW,
                        radius = 22.dp,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("操作说明", style = MaterialTheme.typography.titleSmallEmphasized)
                            Text(
                                text = "• 「保存草稿」会在学校 workflow 系统创建服务端草稿（非本地草稿），可在「我发起的」或学校门户「我的请求」恢复。\n" +
                                    "• 「删除流程」为软删除，记录会进入学校「流程回收站」。\n" +
                                    "• 提交后如需修改，可在「我发起的」发起「撤回重填」将流程拉回提交人节点。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            second = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 6.dp, bottom = bottomPadding),
                ) {
                    formBody()
                }
            },
        )
    } else {
        ReadableContentBox(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            maxWidth = 760.dp,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomPadding),
            ) {
                formBody()
            }
        }
    }
}

// ==================== Tab 3: 我发起的 ====================

@Composable
private fun OneStopMyRecordsTab(
    records: List<OneStopLocalRecord>,
    isWide: Boolean,
    onOpenEdit: (OneStopLocalRecord) -> Unit,
    onRequestWithdraw: (OneStopLocalRecord) -> Unit,
    onRemoveLocalIndex: (String) -> Unit,
    onRequestClearAll: () -> Unit,
    onGoReport: () -> Unit,
) {
    val bottomPadding = expressiveListBottomPadding()
    val dateFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.CHINA) }

    ReadableContentBox(
        modifier = Modifier.fillMaxSize(),
        maxWidth = 860.dp,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = if (isWide) 24.dp else 16.dp,
                end = if (isWide) 24.dp else 16.dp,
                top = 6.dp,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "local_notice") {
                ExpressiveCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = ExpressiveTone.SURFACE_LOW,
                    radius = 22.dp,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "此处仅索引通过本设备彩带保存或提交过的工单编号（不落盘正文、手机号和附件链接）。学校网页或其他设备提交的历史单据请前往学校门户「流程管理 → 我的请求」查看。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (records.isEmpty()) {
                item(key = "empty_records") {
                    ExpressiveStateView(
                        kind = ExpressiveStateKind.EMPTY,
                        title = "暂无本机发起记录",
                        description = "在「发起上报」中保存草稿或提交给学校后，可在此快速恢复草稿或发起撤回重填",
                        actionText = "去发起上报",
                        onAction = onGoReport,
                    )
                }
            } else {
                item(key = "records_header") {
                    ExpressiveSectionHeader(
                        title = "本机工单索引",
                        trailing = {
                            TextButton(onClick = onRequestClearAll) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("清空本地记录")
                            }
                        },
                    )
                }

                items(
                    count = records.size,
                    key = { idx -> records[idx].requestId },
                ) { idx ->
                    val rec = records[idx]
                    ExpressiveCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = ExpressiveTone.SURFACE_LOW,
                        radius = 22.dp,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ExpressiveShapeBadge(
                                    shape = ExpressiveShapeKind.SQUARE,
                                    size = 42.dp,
                                    tone = localStatusTone(rec.status),
                                    icon = Icons.Rounded.History,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = rec.titlePreview.ifBlank { "未命名草稿" },
                                        style = MaterialTheme.typography.titleMediumEmphasized,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        ExpressivePillTag(
                                            text = rec.status.label,
                                            tone = localStatusTone(rec.status),
                                        )
                                        ExpressivePillTag(
                                            text = "流程 ${rec.requestId}",
                                            tone = ExpressiveTone.NEUTRAL,
                                        )
                                        if (rec.attachmentCount > 0) {
                                            ExpressivePillTag(
                                                text = "${rec.attachmentCount} 张图",
                                                tone = ExpressiveTone.NEUTRAL,
                                            )
                                        }
                                        if (rec.updatedAtMillis > 0L) {
                                            ExpressivePillTag(
                                                text = dateFmt.format(Date(rec.updatedAtMillis)),
                                                tone = ExpressiveTone.NEUTRAL,
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                when (rec.status) {
                                    OneStopLocalRecordStatus.DRAFT,
                                    OneStopLocalRecordStatus.WITHDRAWN,
                                    -> {
                                        FilledTonalButton(
                                            onClick = { onOpenEdit(rec) },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("从学校恢复继续编辑")
                                        }
                                    }
                                    OneStopLocalRecordStatus.SUBMITTED -> {
                                        FilledTonalButton(
                                            onClick = { onRequestWithdraw(rec) },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("撤回重填")
                                        }
                                    }
                                }
                                TextButton(onClick = { onRemoveLocalIndex(rec.requestId) }) {
                                    Text("移除索引")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineErrorCard(
    message: String,
    onRetry: (() -> Unit)? = null,
    retryLabel: String = "重试",
    modifier: Modifier = Modifier,
) {
    ExpressiveCard(
        modifier = modifier.fillMaxWidth(),
        tone = ExpressiveTone.ERROR,
        radius = 18.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            if (onRetry != null) {
                TextButton(onClick = onRetry) {
                    Text(retryLabel)
                }
            }
        }
    }
}
