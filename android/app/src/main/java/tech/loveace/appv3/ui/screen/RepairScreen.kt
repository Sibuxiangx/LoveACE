package tech.loveace.appv3.ui.screen

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tech.loveace.appv3.data.model.RepairAreaItem
import tech.loveace.appv3.data.model.RepairOrder
import tech.loveace.appv3.data.model.RepairOrderDetail
import tech.loveace.appv3.data.model.RepairProjectItem
import tech.loveace.appv3.data.model.RepairSubmitRequest
import tech.loveace.appv3.data.service.RepairService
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
import tech.loveace.appv3.ui.designsystem.LocalExpressiveSnack
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.designsystem.SegmentedListSkeleton
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.expressiveSegmentedItems
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.RepairUiState
import tech.loveace.appv3.ui.viewmodel.RepairViewModel
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepairScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: RepairViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val isWide = LocalIsWideScreen.current
    val snack = LocalExpressiveSnack.current
    val repairService = authViewModel.repairService

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedTaskId by remember { mutableStateOf<String?>(null) }
    var showSubmitSheet by remember { mutableStateOf(false) }

    LaunchedEffect(repairService) {
        repairService?.let {
            vm.init(it)
            vm.loadOrders()
        }
    }

    LaunchedEffect(selectedTaskId) {
        val taskId = selectedTaskId
        if (taskId != null) {
            vm.loadDetail(taskId)
        }
    }

    LaunchedEffect(state.submitSuccess) {
        if (state.submitSuccess) {
            showSubmitSheet = false
            snack?.show(
                message = "报修已提交",
                icon = Icons.Rounded.CheckCircle,
                tone = ExpressiveTone.SUCCESS,
            )
            vm.clearSubmitState()
            vm.clearImages()
            vm.loadOrders()
        }
    }

    val hasAnyOrders = state.pending.isNotEmpty() || state.completed.isNotEmpty()
    val isRefreshing = state.isLoading && hasAnyOrders

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "零星维修",
                onBack = onBack,
                actions = {
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Add,
                        contentDescription = "报修",
                        onClick = { showSubmitSheet = true },
                        shape = ExpressiveShapeKind.COOKIE_7,
                        tone = ExpressiveTone.PRIMARY,
                        filled = true,
                        enabled = repairService != null,
                    )
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                        onClick = { vm.loadOrders() },
                        enabled = !state.isLoading && repairService != null,
                    )
                },
            )
        },
    ) { padding ->
        ExpressivePullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { vm.loadOrders() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                repairService == null -> {
                    ReadableContentBox(maxWidth = 760.dp, modifier = Modifier.fillMaxSize()) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.LOGIN,
                            title = "请先登录",
                        )
                    }
                }

                state.isLoading && !hasAnyOrders -> {
                    ReadableContentBox(maxWidth = 760.dp, modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RepairWarningBanner(modifier = Modifier.fillMaxWidth())
                            SegmentedListSkeleton(rows = 5)
                        }
                    }
                }

                state.error != null && !hasAnyOrders -> {
                    ReadableContentBox(maxWidth = 760.dp, modifier = Modifier.fillMaxSize()) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.ERROR,
                            title = "无法加载维修工单",
                            description = state.error,
                            actionText = "重试",
                            onAction = { vm.loadOrders() },
                        )
                    }
                }

                isWide -> {
                    AdaptiveTwoPane(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        leftWeight = 0.44f,
                        rightWeight = 0.56f,
                        horizontalGap = 20.dp,
                        isWide = true,
                        first = {
                            RepairOrdersPane(
                                state = state,
                                selectedTab = selectedTab,
                                onSelectTab = { selectedTab = it },
                                selectedTaskId = selectedTaskId,
                                isWide = true,
                                onRetry = { vm.loadOrders() },
                                onSelectOrder = { order -> selectedTaskId = order.taskId },
                                contentPadding = PaddingValues(
                                    top = 12.dp,
                                    bottom = expressiveListBottomPadding(),
                                ),
                            )
                        },
                        second = {
                            val activeTaskId = selectedTaskId
                            if (activeTaskId != null) {
                                val selectedOrder = (state.pending + state.completed)
                                    .firstOrNull { it.taskId == activeTaskId }
                                RepairDetailInlinePane(
                                    state = state,
                                    order = selectedOrder,
                                    onRetry = { vm.loadDetail(activeTaskId) },
                                )
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(24.dp),
                                    ) {
                                        ExpressiveShapeBadge(
                                            shape = ExpressiveShapeKind.COOKIE_9,
                                            size = 76.dp,
                                            tone = ExpressiveTone.SURFACE_HIGH,
                                            icon = Icons.Rounded.Build,
                                            iconFraction = 0.44f,
                                        )
                                        Text(
                                            text = "选择左侧工单查看详情",
                                            style = MaterialTheme.typography.titleMediumEmphasized,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "或点击右上角 + 发起新的零星报修",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        },
                    )
                }

                else -> {
                    ReadableContentBox(
                        maxWidth = 760.dp,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        RepairOrdersPane(
                            state = state,
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it },
                            selectedTaskId = null,
                            isWide = false,
                            onRetry = { vm.loadOrders() },
                            onSelectOrder = { order -> selectedTaskId = order.taskId },
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = expressiveListBottomPadding(),
                            ),
                        )
                    }
                }
            }
        }

        // 窄屏工单详情 BottomSheet
        if (!isWide && selectedTaskId != null) {
            val activeTaskId = selectedTaskId!!
            val selectedOrder = (state.pending + state.completed)
                .firstOrNull { it.taskId == activeTaskId }
            ExpressiveBottomSheet(
                onDismissRequest = {
                    selectedTaskId = null
                    vm.clearDetail()
                },
            ) {
                RepairDetailSheetBody(
                    state = state,
                    order = selectedOrder,
                    onRetry = { vm.loadDetail(activeTaskId) },
                )
            }
        }

        // 发起报修 BottomSheet（窄屏与宽屏共用）
        if (showSubmitSheet) {
            ExpressiveBottomSheet(
                onDismissRequest = {
                    if (!state.isSubmitting) {
                        showSubmitSheet = false
                        vm.clearSubmitState()
                    }
                },
                skipPartiallyExpanded = true,
            ) {
                RepairSubmitSheetBody(
                    vm = vm,
                    authViewModel = authViewModel,
                    onClose = {
                        if (!state.isSubmitting) {
                            showSubmitSheet = false
                            vm.clearSubmitState()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun RepairOrdersPane(
    state: RepairUiState,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    selectedTaskId: String?,
    isWide: Boolean,
    onRetry: () -> Unit,
    onSelectOrder: (RepairOrder) -> Unit,
    contentPadding: PaddingValues,
) {
    val tabOptions = listOf(
        0 to "待完成 (${state.pending.size})",
        1 to "已完成 (${state.completed.size})",
    )
    val orders = if (selectedTab == 0) state.pending else state.completed

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "warning_banner") {
            RepairWarningBanner(modifier = Modifier.fillMaxWidth())
        }

        if (state.error != null) {
            item(key = "refresh_error") {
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
                            text = state.error,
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
        }

        item(key = "tab_selector") {
            ExpressiveSegmentedSelector(
                options = tabOptions,
                selected = selectedTab,
                onSelect = onSelectTab,
            )
        }

        if (orders.isEmpty()) {
            item(key = "empty_orders") {
                ExpressiveStateView(
                    kind = ExpressiveStateKind.EMPTY,
                    title = "暂无${if (selectedTab == 0) "待完成" else "已完成"}的工单",
                )
            }
        } else {
            item(key = "orders_header") {
                ExpressiveSectionHeader(
                    title = if (selectedTab == 0) "待完成工单" else "已完成工单",
                    count = orders.size,
                    countTone = if (selectedTab == 0) ExpressiveTone.TERTIARY else ExpressiveTone.SUCCESS,
                )
            }

            expressiveSegmentedItems(
                items = orders,
                key = { index, order -> "${order.taskId}_$index" },
            ) { index, count, order ->
                val subtitle = listOfNotNull(
                    order.location.takeIf { it.isNotEmpty() },
                    order.createTime.takeIf { it.isNotEmpty() },
                ).joinToString(" · ").takeIf { it.isNotEmpty() }

                ExpressiveSegmentedRow(
                    index = index,
                    count = count,
                    title = order.title.ifBlank { "维修工单" },
                    overline = order.orderNumber.takeIf { it.isNotEmpty() },
                    subtitle = subtitle,
                    icon = if (order.isPending) Icons.Rounded.Build else Icons.Rounded.TaskAlt,
                    badgeShape = if (order.isPending) ExpressiveShapeKind.COOKIE_7 else ExpressiveShapeKind.CLOVER_4,
                    badgeTone = repairStatusTone(order),
                    trailingContent = order.statusText.takeIf { it.isNotEmpty() }?.let { text ->
                        {
                            ExpressivePillTag(
                                text = text,
                                tone = repairStatusTone(order),
                            )
                        }
                    },
                    chevron = !isWide,
                    selected = if (isWide) selectedTaskId == order.taskId else null,
                    onClick = { onSelectOrder(order) },
                )
            }
        }
    }
}

private fun repairStatusTone(order: RepairOrder): ExpressiveTone = when (order.status) {
    0 -> ExpressiveTone.WARNING
    1 -> ExpressiveTone.TERTIARY
    2 -> ExpressiveTone.PRIMARY
    3 -> ExpressiveTone.SUCCESS
    else -> if (order.isPending) ExpressiveTone.TERTIARY else ExpressiveTone.SECONDARY
}

// ==================== 永久警告横幅 ====================

@Composable
internal fun RepairWarningBanner(
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 8.dp),
) {
    ExpressiveCard(
        tone = ExpressiveTone.ERROR,
        radius = 24.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = modifier,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(20.dp),
                tint = LocalContentColor.current,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "部分接口未经完整测试，功能不一定可用。如果提交报修后没有反应，请前往学校零星维修平台提交报修。",
                style = MaterialTheme.typography.bodySmall,
                color = LocalContentColor.current,
            )
        }
    }
}

@Composable
internal fun RepairOrderCard(order: RepairOrder, onClick: () -> Unit) {
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE_LOW,
        radius = 24.dp,
        contentPadding = PaddingValues(18.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = order.title,
                style = MaterialTheme.typography.titleSmallEmphasized,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (order.statusText.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                ExpressivePillTag(
                    text = order.statusText,
                    tone = repairStatusTone(order),
                )
            }
        }
        if (order.location.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = order.location,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (order.createTime.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = order.createTime,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (order.orderNumber.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = order.orderNumber,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ==================== 工单详情（Sheet 与宽屏右栏共用内容） ====================

@Composable
private fun RepairDetailInlinePane(
    state: RepairUiState,
    order: RepairOrder?,
    onRetry: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 12.dp,
            bottom = expressiveListBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "detail_header") {
            RepairDetailHeader(order = order)
        }
        item(key = "detail_body") {
            RepairDetailStateContent(
                state = state,
                onRetry = onRetry,
            )
        }
    }
}

@Composable
private fun RepairDetailSheetBody(
    state: RepairUiState,
    order: RepairOrder?,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RepairDetailHeader(order = order)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            RepairDetailStateContent(
                state = state,
                onRetry = onRetry,
            )
        }
    }
}

@Composable
private fun RepairDetailHeader(order: RepairOrder?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = order?.title?.takeIf { it.isNotBlank() } ?: "维修详情",
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!order?.orderNumber.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = order!!.orderNumber,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (order != null && order.statusText.isNotEmpty()) {
            Spacer(Modifier.width(12.dp))
            ExpressivePillTag(
                text = order.statusText,
                tone = repairStatusTone(order),
                filled = true,
            )
        }
    }
}

@Composable
private fun RepairDetailStateContent(
    state: RepairUiState,
    onRetry: () -> Unit,
) {
    when {
        state.isDetailLoading -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                contentAlignment = Alignment.Center,
            ) {
                ExpressiveLoadingIndicator(modifier = Modifier.size(48.dp), contained = true)
            }
        }

        state.detailError != null -> {
            ExpressiveStateView(
                kind = ExpressiveStateKind.ERROR,
                title = "无法加载维修详情",
                description = state.detailError,
                actionText = "重试",
                onAction = onRetry,
            )
        }

        state.detail != null -> {
            RepairDetailSections(detail = state.detail)
        }
    }
}

@Composable
private fun RepairDetailSections(detail: RepairOrderDetail) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ExpressiveSectionHeader("报修信息")
        ExpressiveCard(
            tone = ExpressiveTone.SURFACE,
            radius = 24.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RepairDetailRow("故障区域", detail.faultArea)
                RepairDetailRow("维修项目", detail.repairProject)
                RepairDetailRow("联系电话", detail.phone)
                RepairDetailRow("故障地址", detail.faultAddress)
            }
        }

        if (detail.description.isNotEmpty()) {
            ExpressiveSectionHeader("故障详情")
            ExpressiveCard(
                tone = ExpressiveTone.SURFACE,
                radius = 24.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = detail.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        if (detail.progress.isNotEmpty()) {
            ExpressiveSectionHeader(
                title = "维修进度",
                count = detail.progress.size,
                countTone = ExpressiveTone.PRIMARY,
            )
            ExpressiveCard(
                tone = ExpressiveTone.SURFACE,
                radius = 24.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    detail.progress.forEachIndexed { index, item ->
                        Row(verticalAlignment = Alignment.Top) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(64.dp),
                            ) {
                                Icon(
                                    imageVector = if (index == 0) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.RadioButtonUnchecked
                                    },
                                    contentDescription = null,
                                    tint = if (index == 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                                if (item.stage.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = item.stage,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (index == 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                if (item.time.isNotEmpty()) {
                                    Text(
                                        text = item.time,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (item.description.isNotEmpty()) {
                                    Text(
                                        text = item.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (detail.settlements.isNotEmpty()) {
            ExpressiveSectionHeader(
                title = "决算单",
                count = detail.settlements.size,
                countTone = ExpressiveTone.SECONDARY,
            )
            ExpressiveCard(
                tone = ExpressiveTone.SURFACE,
                radius = 24.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            text = "服务内容",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "材料",
                            modifier = Modifier.width(80.dp),
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "工分",
                            modifier = Modifier.width(60.dp),
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    detail.settlements.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        ) {
                            Text(
                                text = item.serviceName,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = item.material,
                                modifier = Modifier.width(80.dp),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = item.workPoints,
                                modifier = Modifier.width(60.dp),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RepairDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(80.dp),
        )
        Text(
            text = value.ifBlank { "-" },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

// ==================== 图片压缩工具 ====================

internal fun compressAndEncodeImage(context: android.content.Context, uri: Uri, maxWidth: Int = 640): String? {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val original = BitmapFactory.decodeStream(inputStream)
        inputStream.close()
        if (original == null) return null
        val ratio = if (original.width > maxWidth) maxWidth.toFloat() / original.width else 1f
        val scaled = if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                original,
                (original.width * ratio).toInt(),
                (original.height * ratio).toInt(),
                true,
            )
        } else {
            original
        }
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, baos)
        val bytes = baos.toByteArray()
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}

// ==================== 报修提交 BottomSheet ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RepairSubmitSheetBody(
    vm: RepairViewModel,
    authViewModel: AuthViewModel,
    onClose: () -> Unit,
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedAreaGroupName by remember { mutableStateOf("") }
    var selectedArea by remember { mutableStateOf<RepairAreaItem?>(null) }
    var selectedProjectGroupName by remember { mutableStateOf("") }
    var selectedProject by remember { mutableStateOf<RepairProjectItem?>(null) }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var showAreaPicker by remember { mutableStateOf(false) }
    var showProjectPicker by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    // 单次写入保护：确认提交后立即锁定，仅在服务端明确返回错误时允许再次提交
    var submitDispatched by remember { mutableStateOf(false) }

    LaunchedEffect(state.submitError) {
        if (state.submitError != null) {
            submitDispatched = false
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val base64 = withContext(Dispatchers.IO) {
                    compressAndEncodeImage(context, uri)
                }
                if (base64 != null) {
                    vm.uploadImage(base64)
                }
            }
        }
    }

    LaunchedEffect(authViewModel.repairService) {
        authViewModel.repairService?.let {
            vm.init(it)
            if (state.formData == null && !state.isFormLoading) {
                vm.loadFormData()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "快速报修",
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            ExpressiveIconAction(
                icon = Icons.Rounded.Close,
                contentDescription = "关闭",
                onClick = onClose,
                shape = ExpressiveShapeKind.CIRCLE,
                enabled = !state.isSubmitting,
            )
        }

        when {
            state.isFormLoading && state.formData == null -> {
                ExpressiveStateView(
                    kind = ExpressiveStateKind.LOADING,
                    title = "正在加载报修信息",
                )
            }

            state.formError != null && state.formData == null -> {
                ExpressiveStateView(
                    kind = ExpressiveStateKind.ERROR,
                    title = "无法加载报修信息",
                    description = state.formError,
                    actionText = "重试",
                    onAction = { vm.loadFormData() },
                )
            }

            state.formData != null -> {
                val formData = state.formData!!
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // 故障区域
                    ExpressiveSectionHeader("故障区域")
                    RepairPickerField(
                        icon = Icons.Rounded.LocationOn,
                        value = selectedArea?.let { "$selectedAreaGroupName/${it.name}" },
                        placeholder = "请选择故障区域和楼宇",
                        onClick = { showAreaPicker = true },
                    )

                    // 维修项目
                    ExpressiveSectionHeader("维修项目")
                    RepairPickerField(
                        icon = Icons.Rounded.Category,
                        value = selectedProject?.let { "$selectedProjectGroupName/${it.name}" },
                        placeholder = "请选择维修项目",
                        onClick = { showProjectPicker = true },
                    )

                    // 联系电话
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(11) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("联系电话") },
                        placeholder = { Text("请填写您的联系电话") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = OutlinedTextFieldDefaults.roundedShape,
                        colors = OutlinedTextFieldDefaults.tonalColors(),
                    )

                    // 故障地址
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("故障地址") },
                        placeholder = { Text("请填写故障的详细地址") },
                        singleLine = true,
                        shape = OutlinedTextFieldDefaults.roundedShape,
                        colors = OutlinedTextFieldDefaults.tonalColors(),
                    )

                    // 故障详情
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(200) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 108.dp),
                        label = { Text("故障详情") },
                        placeholder = { Text("请详细描述故障信息") },
                        supportingText = { Text("${description.length}/200") },
                        shape = OutlinedTextFieldDefaults.roundedShape,
                        colors = OutlinedTextFieldDefaults.tonalColors(),
                    )

                    // 故障图片
                    ExpressiveSectionHeader(
                        title = "故障图片",
                        count = state.uploadedImageUrls.size.takeIf { it > 0 },
                        countTone = ExpressiveTone.SECONDARY,
                    )
                    RepairImagePicker(
                        imageUrls = state.uploadedImageUrls,
                        isUploading = state.isUploading,
                        onAddImage = { imagePicker.launch("image/*") },
                        onRemoveImage = { vm.removeImage(it) },
                    )
                    if (state.uploadError != null) {
                        Text(
                            text = state.uploadError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    // 提交错误
                    AnimatedVisibility(state.submitError != null) {
                        ExpressiveCard(
                            tone = ExpressiveTone.ERROR,
                            radius = 18.dp,
                            contentPadding = PaddingValues(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = state.submitError ?: "",
                                color = LocalContentColor.current,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    // 提交按钮
                    val canSubmit = !state.isSubmitting &&
                        !state.isUploading &&
                        !submitDispatched &&
                        selectedArea != null &&
                        selectedProject != null &&
                        phone.isNotBlank() &&
                        address.isNotBlank() &&
                        description.isNotBlank()

                    Button(
                        onClick = { showConfirmDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        enabled = canSubmit,
                        shape = CircleShape,
                    ) {
                        if (state.isSubmitting) {
                            ExpressiveLoadingIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("提交报修", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(8.dp))
                }

                // 提交确认弹窗（单次提交保护）
                if (showConfirmDialog) {
                    AlertDialog(
                        onDismissRequest = { showConfirmDialog = false },
                        icon = { Icon(Icons.Rounded.Warning, contentDescription = null) },
                        title = { Text("确认提交") },
                        text = { Text("请勿随意提交报修，请仔细检查您填写的信息是否正确。确认提交？") },
                        confirmButton = {
                            Button(
                                enabled = !submitDispatched && !state.isSubmitting,
                                onClick = {
                                    if (submitDispatched || state.isSubmitting) return@Button
                                    val area = selectedArea ?: return@Button
                                    val project = selectedProject ?: return@Button
                                    submitDispatched = true
                                    showConfirmDialog = false
                                    val picUrls = state.uploadedImageUrls
                                        .joinToString(",")
                                        .let { if (it.isNotEmpty()) ",$it" else "" }
                                    vm.submitRepair(
                                        RepairSubmitRequest(
                                            areaId = area.id,
                                            areaName = "$selectedAreaGroupName/${area.name}",
                                            projectId = project.id,
                                            projectName = "$selectedProjectGroupName/${project.name}",
                                            phone = phone.trim(),
                                            address = address.trim(),
                                            description = description.trim(),
                                            picUrls = picUrls,
                                        ),
                                    )
                                },
                                shape = CircleShape,
                            ) {
                                Text("确认提交")
                            }
                        },
                        dismissButton = {
                            OutlinedButton(
                                onClick = { showConfirmDialog = false },
                                shape = CircleShape,
                            ) {
                                Text("取消")
                            }
                        },
                    )
                }

                if (showAreaPicker) {
                    PickerDialog(
                        title = "选择故障区域",
                        groups = formData.areas.map { it.groupName },
                        items = { gi -> formData.areas[gi].items.map { it.name } },
                        onSelect = { gi, ii ->
                            selectedAreaGroupName = formData.areas[gi].groupName
                            selectedArea = formData.areas[gi].items[ii]
                            showAreaPicker = false
                        },
                        onDismiss = { showAreaPicker = false },
                    )
                }

                if (showProjectPicker) {
                    PickerDialog(
                        title = "选择维修项目",
                        groups = formData.projects.map { it.groupName },
                        items = { gi -> formData.projects[gi].items.map { it.name } },
                        onSelect = { gi, ii ->
                            selectedProjectGroupName = formData.projects[gi].groupName
                            selectedProject = formData.projects[gi].items[ii]
                            showProjectPicker = false
                        },
                        onDismiss = { showProjectPicker = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun RepairPickerField(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String?,
    placeholder: String,
    onClick: () -> Unit,
) {
    ExpressiveCard(
        tone = ExpressiveTone.SURFACE_HIGH,
        radius = 20.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (value != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = value ?: placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = if (value != null) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ==================== 图片选择器组件 ====================

@Composable
internal fun RepairImagePicker(
    imageUrls: List<String>,
    isUploading: Boolean,
    onAddImage: () -> Unit,
    onRemoveImage: (String) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        itemsIndexed(imageUrls, key = { index, url -> "${url}_$index" }) { _, url ->
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(18.dp)),
            ) {
                AsyncImage(
                    model = "${RepairService.BASE_URL}$url",
                    contentDescription = "故障图片",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f))
                        .clickable { onRemoveImage(url) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "删除",
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
        item(key = "add_image_button") {
            ExpressiveCard(
                tone = ExpressiveTone.SURFACE_HIGH,
                radius = 18.dp,
                contentPadding = PaddingValues(0.dp),
                onClick = if (isUploading) null else onAddImage,
                modifier = Modifier.size(84.dp),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isUploading) {
                        ExpressiveLoadingIndicator(modifier = Modifier.size(28.dp))
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.AddAPhoto,
                                contentDescription = "添加图片",
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "添加图片",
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

// ==================== 分组选择弹窗 ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickerDialog(
    title: String,
    groups: List<String>,
    items: (Int) -> List<String>,
    onSelect: (groupIndex: Int, itemIndex: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    if (groups.isEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title) },
            text = { Text("暂无可选数据，请稍后重试") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("确定") } },
        )
        return
    }
    var selectedGroupIndex by remember { mutableIntStateOf(0) }
    val groupOptions = remember(groups) {
        groups.mapIndexed { index, name -> index to name }
    }

    ExpressiveBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            ExpressiveFilterStrip(
                options = groupOptions,
                selected = selectedGroupIndex,
                onSelect = { selectedGroupIndex = it },
                contentPadding = PaddingValues(horizontal = 20.dp),
            )
            val safeGroupIndex = selectedGroupIndex.coerceIn(0, (groups.size - 1).coerceAtLeast(0))
            val currentItems = items(safeGroupIndex)
            if (currentItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "该分类下暂无选项",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    expressiveSegmentedItems(
                        items = currentItems,
                        key = { index, label -> "${safeGroupIndex}_${index}_$label" },
                    ) { index, count, label ->
                        ExpressiveSegmentedRow(
                            index = index,
                            count = count,
                            title = label,
                            chevron = true,
                            onClick = { onSelect(safeGroupIndex, index) },
                        )
                    }
                }
            }
        }
    }
}
