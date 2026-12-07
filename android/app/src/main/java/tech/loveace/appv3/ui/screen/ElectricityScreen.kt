@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.data.model.ElectricityBalance
import tech.loveace.appv3.data.model.ElectricityInfo
import tech.loveace.appv3.data.model.ElectricityUsageRecord
import tech.loveace.appv3.data.model.PaymentRecord
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveArrival
import tech.loveace.appv3.ui.designsystem.ExpressiveBottomSheet
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveDropdownField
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
import tech.loveace.appv3.ui.designsystem.HeroCard
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.designsystem.expressiveSegmentedItems
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.LocalExtendedColors
import tech.loveace.appv3.ui.theme.RibbonNumeric
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.ElectricityViewModel

private enum class ElectricityRecordTab(val label: String) {
    USAGE("用电记录"),
    PAYMENT("充值记录"),
}

private const val CRITICAL_ELECTRICITY_KWH = 10.0
private const val LOW_ELECTRICITY_KWH = 20.0

@Composable
fun ElectricityScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: ElectricityViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val isWide = LocalIsWideScreen.current
    var showRoomSheet by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf(ElectricityRecordTab.USAGE) }

    LaunchedEffect(authViewModel.isimService) {
        authViewModel.isimService?.let {
            vm.init(it)
            vm.autoLoad()
        }
    }

    val bottomPadding = expressiveListBottomPadding(hasBottomNav = onBack == null)

    Scaffold(
        topBar = {
            ExpressiveTopAppBar(
                title = "电费查询",
                subtitle = state.boundRoomDisplay,
                onBack = onBack,
                actions = {
                    if (state.boundRoomCode != null) {
                        ExpressiveIconAction(
                            icon = Icons.Rounded.Edit,
                            contentDescription = "更换房间",
                            onClick = { showRoomSheet = true },
                            shape = ExpressiveShapeKind.COOKIE_6,
                        )
                        ExpressiveIconAction(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "刷新",
                            onClick = { vm.autoLoad() },
                            shape = ExpressiveShapeKind.COOKIE_7,
                            enabled = !state.isLoading,
                        )
                    }
                },
            )
        },
    ) { padding ->
        when {
            // 未绑定房间
            state.boundRoomCode == null && state.electricityInfo == null && !state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    ReadableContentBox {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.EMPTY,
                            title = "未绑定房间",
                            description = "请先绑定您的宿舍房间，以便查询剩余电量与用电记录",
                            actionText = "绑定房间",
                            onAction = { showRoomSheet = true },
                        )
                    }
                }
            }
            // 首次加载中且无数据
            state.isLoading && state.electricityInfo == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = if (isWide) 24.dp else 16.dp, vertical = 16.dp),
                ) {
                    HeroAndListSkeleton(heroHeight = 196.dp, rows = 5)
                }
            }
            // 首次加载失败且无数据
            state.error != null && state.electricityInfo == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    ReadableContentBox {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ExpressiveStateView(
                                kind = ExpressiveStateKind.ERROR,
                                title = "电费信息加载失败",
                                description = state.error,
                                actionText = "重试",
                                onAction = { vm.autoLoad() },
                            )
                            OutlinedButton(
                                onClick = { showRoomSheet = true },
                                shape = CircleShape,
                            ) {
                                Icon(Icons.Rounded.MeetingRoom, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("重新绑定房间")
                            }
                        }
                    }
                }
            }
            // 有数据（或加载中已有旧数据）
            else -> {
                val info = state.electricityInfo
                ExpressivePullToRefreshBox(
                    isRefreshing = state.isLoading && info != null,
                    onRefresh = { vm.autoLoad() },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    if (isWide) {
                        AdaptiveTwoPane(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            leftWeight = 0.42f,
                            rightWeight = 0.58f,
                            horizontalGap = 24.dp,
                            isWide = true,
                            first = {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(top = 12.dp, bottom = bottomPadding),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    state.boundRoomDisplay?.let { display ->
                                        ExpressiveArrival(order = 0) {
                                            BoundRoomCard(
                                                roomDisplay = display,
                                                onSwitchRoom = { showRoomSheet = true },
                                            )
                                        }
                                    }
                                    if (info != null) {
                                        ExpressiveArrival(order = 1) {
                                            ElectricityBalanceHero(balance = info.balance)
                                        }
                                    }
                                    state.error?.let { errMsg ->
                                        ElectricityInlineErrorCard(
                                            message = errMsg,
                                            onRetry = { vm.autoLoad() },
                                        )
                                    }
                                }
                            },
                            second = {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding),
                                ) {
                                    if (info != null) {
                                        electricityRecordsSection(
                                            info = info,
                                            selectedTab = selectedTab,
                                            onSelectTab = { selectedTab = it },
                                        )
                                    }
                                }
                            },
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = bottomPadding,
                            ),
                        ) {
                            state.boundRoomDisplay?.let { display ->
                                item(key = "bound_room") {
                                    ExpressiveArrival(order = 0) {
                                        Box(Modifier.padding(bottom = 12.dp)) {
                                            BoundRoomCard(
                                                roomDisplay = display,
                                                onSwitchRoom = { showRoomSheet = true },
                                            )
                                        }
                                    }
                                }
                            }

                            if (info != null) {
                                item(key = "balance_hero") {
                                    ExpressiveArrival(order = 1) {
                                        Box(Modifier.padding(bottom = 14.dp)) {
                                            ElectricityBalanceHero(balance = info.balance)
                                        }
                                    }
                                }
                            }

                            state.error?.let { errMsg ->
                                item(key = "inline_error") {
                                    Box(Modifier.padding(bottom = 14.dp)) {
                                        ElectricityInlineErrorCard(
                                            message = errMsg,
                                            onRetry = { vm.autoLoad() },
                                        )
                                    }
                                }
                            }

                            if (info != null) {
                                electricityRecordsSection(
                                    info = info,
                                    selectedTab = selectedTab,
                                    onSelectTab = { selectedTab = it },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRoomSheet) {
        RoomSelectionSheet(
            vm = vm,
            onDismiss = { showRoomSheet = false },
            onConfirm = {
                vm.confirmBinding()
                showRoomSheet = false
            },
        )
    }
}

// ── 当前绑定房间卡片 ──

@Composable
private fun BoundRoomCard(
    roomDisplay: String,
    onSwitchRoom: () -> Unit,
) {
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE_LOW,
        radius = 24.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onSwitchRoom,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.SQUARE,
                size = 40.dp,
                tone = ExpressiveTone.PRIMARY,
                icon = Icons.Rounded.Home,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "当前绑定房间",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = roomDisplay,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            ExpressivePillTag(
                text = "更换",
                tone = ExpressiveTone.PRIMARY,
                icon = Icons.Rounded.Edit,
            )
        }
    }
}

// ── 剩余电量 Hero 卡（低电量语义告警） ──

@Composable
private fun ElectricityBalanceHero(balance: ElectricityBalance) {
    val total = balance.total
    val isCritical = total < CRITICAL_ELECTRICITY_KWH
    val isLow = total < LOW_ELECTRICITY_KWH

    val heroTone = when {
        isCritical -> ExpressiveTone.ERROR
        isLow -> ExpressiveTone.WARNING
        else -> ExpressiveTone.PRIMARY
    }
    val onHero = when {
        isCritical -> MaterialTheme.colorScheme.onError
        isLow -> LocalExtendedColors.current.onWarning
        else -> MaterialTheme.colorScheme.onPrimary
    }
    val statusText = when {
        isCritical -> "电量告急"
        isLow -> "电量偏低"
        else -> "电量充足"
    }
    val statusTone = when {
        isCritical -> ExpressiveTone.ERROR
        isLow -> ExpressiveTone.WARNING
        else -> ExpressiveTone.SUCCESS
    }

    HeroCard(
        modifier = Modifier.fillMaxWidth(),
        tone = heroTone,
        filled = true,
        contentPadding = PaddingValues(22.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveShapeBadge(
                shape = ExpressiveShapeKind.COOKIE_12,
                size = 44.dp,
                containerColor = onHero.copy(alpha = 0.18f),
                contentColor = onHero,
                icon = if (isLow) Icons.Rounded.WarningAmber else Icons.Rounded.Bolt,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "剩余电量",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = onHero,
                )
                if (isLow) {
                    Text(
                        text = if (isCritical) "请尽快前往一卡通充值电费" else "剩余电量不多，注意及时购电",
                        style = MaterialTheme.typography.labelSmall,
                        color = onHero.copy(alpha = 0.85f),
                    )
                }
            }
            ExpressivePillTag(
                text = statusText,
                tone = statusTone,
                filled = false,
            )
        }

        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = "%.1f".format(total),
                style = RibbonNumeric.XL,
                color = onHero,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "度",
                style = RibbonNumeric.Caption,
                color = onHero.copy(alpha = 0.8f),
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BalanceSubTile(
                label = "购电剩余",
                value = balance.remainingPurchased,
                accentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            BalanceSubTile(
                label = "补助剩余",
                value = balance.remainingSubsidy,
                accentColor = LocalExtendedColors.current.success,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BalanceSubTile(
    label: String,
    value: Double,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    ExpressiveCard(
        modifier = modifier,
        tone = ExpressiveTone.SURFACE,
        radius = 20.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "%.1f".format(value),
                    style = RibbonNumeric.Medium,
                    color = accentColor,
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "度",
                    style = RibbonNumeric.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ElectricityInlineErrorCard(
    message: String,
    onRetry: () -> Unit,
) {
    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.ERROR,
        filled = false,
        radius = 22.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onRetry,
                shape = CircleShape,
            ) {
                Text("重试", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ── 用电记录 / 充值记录分段列表 ──

private fun LazyListScope.electricityRecordsSection(
    info: ElectricityInfo,
    selectedTab: ElectricityRecordTab,
    onSelectTab: (ElectricityRecordTab) -> Unit,
) {
    item(key = "records_tab_selector") {
        Box(Modifier.padding(bottom = 14.dp)) {
            ExpressiveSegmentedSelector(
                options = listOf(
                    ElectricityRecordTab.USAGE to "用电记录 (${info.usageRecords.size})",
                    ElectricityRecordTab.PAYMENT to "充值记录 (${info.payments.size})",
                ),
                selected = selectedTab,
                onSelect = onSelectTab,
                iconFor = { tab ->
                    when (tab) {
                        ElectricityRecordTab.USAGE -> Icons.Rounded.Bolt
                        ElectricityRecordTab.PAYMENT -> Icons.Rounded.Paid
                    }
                },
            )
        }
    }

    when (selectedTab) {
        ElectricityRecordTab.USAGE -> {
            item(key = "usage_header") {
                Box(Modifier.padding(bottom = 8.dp)) {
                    ExpressiveSectionHeader(
                        title = "用电记录",
                        count = info.usageRecords.size,
                        countTone = ExpressiveTone.WARNING,
                        prominent = true,
                    )
                }
            }
            if (info.usageRecords.isEmpty()) {
                item(key = "usage_empty") {
                    ExpressiveCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = ExpressiveTone.SURFACE_LOW,
                        radius = 28.dp,
                        contentPadding = PaddingValues(8.dp),
                    ) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.EMPTY,
                            title = "暂无用电记录",
                            description = "当前房间还没有查询到近期用电明细",
                        )
                    }
                }
            } else {
                expressiveSegmentedItems(
                    items = info.usageRecords,
                    key = { index, record -> "usage_${record.recordTime}_${record.meterName}_$index" },
                ) { index, count, record ->
                    UsageSegmentedRow(
                        index = index,
                        count = count,
                        record = record,
                    )
                }
            }
        }
        ElectricityRecordTab.PAYMENT -> {
            item(key = "payment_header") {
                Box(Modifier.padding(bottom = 8.dp)) {
                    ExpressiveSectionHeader(
                        title = "充值记录",
                        count = info.payments.size,
                        countTone = ExpressiveTone.SUCCESS,
                        prominent = true,
                    )
                }
            }
            if (info.payments.isEmpty()) {
                item(key = "payment_empty") {
                    ExpressiveCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = ExpressiveTone.SURFACE_LOW,
                        radius = 28.dp,
                        contentPadding = PaddingValues(8.dp),
                    ) {
                        ExpressiveStateView(
                            kind = ExpressiveStateKind.EMPTY,
                            title = "暂无充值记录",
                            description = "当前房间还没有查询到近期购电记录",
                        )
                    }
                }
            } else {
                expressiveSegmentedItems(
                    items = info.payments,
                    key = { index, record -> "payment_${record.paymentTime}_${record.amount}_$index" },
                ) { index, count, record ->
                    PaymentSegmentedRow(
                        index = index,
                        count = count,
                        record = record,
                    )
                }
            }
        }
    }
}

@Composable
private fun UsageSegmentedRow(
    index: Int,
    count: Int,
    record: ElectricityUsageRecord,
) {
    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = record.recordTime,
        subtitle = record.meterName.takeIf { it.isNotBlank() },
        icon = Icons.Rounded.Bolt,
        badgeShape = ExpressiveShapeKind.COOKIE_6,
        badgeTone = ExpressiveTone.WARNING,
        trailingContent = {
            ExpressivePillTag(
                text = "-${"%.1f".format(record.usageAmount)} 度",
                tone = ExpressiveTone.WARNING,
            )
        },
    )
}

@Composable
private fun PaymentSegmentedRow(
    index: Int,
    count: Int,
    record: PaymentRecord,
) {
    ExpressiveSegmentedRow(
        index = index,
        count = count,
        title = record.paymentTime,
        subtitle = record.paymentType.takeIf { it.isNotBlank() },
        icon = Icons.Rounded.Paid,
        badgeShape = ExpressiveShapeKind.CLOVER_4,
        badgeTone = ExpressiveTone.SUCCESS,
        trailingContent = {
            ExpressivePillTag(
                text = "+${"%.2f".format(record.amount)} 元",
                tone = ExpressiveTone.SUCCESS,
            )
        },
    )
}

// ── 房间选择 ExpressiveBottomSheet（楼栋 -> 楼层 -> 房间级联） ──

@Composable
private fun RoomSelectionSheet(
    vm: ElectricityViewModel,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val state by vm.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.loadBuildings() }

    val buildingOptions = remember(state.buildings) {
        state.buildings.map { it to (it["name"] ?: "") }
    }
    val floorOptions = remember(state.floors) {
        state.floors.map { it to (it["name"] ?: "") }
    }
    val roomOptions = remember(state.rooms) {
        state.rooms.map { it to (it["name"] ?: "") }
    }

    ExpressiveBottomSheet(
        onDismissRequest = onDismiss,
        skipPartiallyExpanded = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExpressiveShapeBadge(
                    shape = ExpressiveShapeKind.COOKIE_9,
                    size = 44.dp,
                    tone = ExpressiveTone.PRIMARY,
                    icon = Icons.Rounded.MeetingRoom,
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "选择房间",
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "请依次选择楼栋、楼层和房间",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ExpressiveDropdownField(
                label = "楼栋",
                selectedText = state.selectedBuilding?.name ?: "",
                options = buildingOptions,
                onSelect = { item ->
                    val code = item["code"]
                    val name = item["name"]
                    if (code != null && name != null) {
                        vm.selectBuilding(code, name)
                    }
                },
                placeholder = "请选择楼栋",
                enabled = state.buildings.isNotEmpty(),
            )

            ExpressiveCard(
                modifier = Modifier.fillMaxWidth(),
                tone = ExpressiveTone.SURFACE,
                radius = 16.dp,
                contentPadding = PaddingValues(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "部分楼栋由于学校系统也没有提供查询，故彩带也无法查询",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ExpressiveDropdownField(
                label = "楼层",
                selectedText = state.selectedFloor?.name ?: "",
                options = floorOptions,
                onSelect = { item ->
                    val code = item["code"]
                    val name = item["name"]
                    if (code != null && name != null) {
                        vm.selectFloor(code, name)
                    }
                },
                placeholder = "请选择楼层",
                enabled = state.selectedBuilding != null && state.floors.isNotEmpty(),
            )

            ExpressiveDropdownField(
                label = "房间",
                selectedText = state.selectedRoom?.name ?: "",
                options = roomOptions,
                onSelect = { item ->
                    val code = item["code"]
                    val name = item["name"]
                    if (code != null && name != null) {
                        vm.selectRoom(code, name)
                    }
                },
                placeholder = "请选择房间",
                enabled = state.selectedFloor != null && state.rooms.isNotEmpty(),
            )

            if (state.isLoading) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExpressiveLoadingIndicator(modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "正在加载房间列表...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (state.error != null && state.buildings.isEmpty()) {
                ElectricityInlineErrorCard(
                    message = state.error!!,
                    onRetry = { vm.loadBuildings() },
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = CircleShape,
                ) {
                    Text("取消")
                }
                Button(
                    onClick = onConfirm,
                    enabled = state.selectedRoom != null && !state.isLoading,
                    shape = CircleShape,
                ) {
                    Text("确认绑定", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
