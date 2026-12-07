package tech.loveace.appv3.ui.screen

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tech.loveace.appv3.data.service.FcRoom
import tech.loveace.appv3.ui.designsystem.AdaptiveTwoPane
import tech.loveace.appv3.ui.designsystem.ExpressiveBottomSheet
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveIconAction
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressiveSectionHeader
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveSlotGrid
import tech.loveace.appv3.ui.designsystem.ExpressiveStateKind
import tech.loveace.appv3.ui.designsystem.ExpressiveStateView
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveTopAppBar
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.ReadableContentBox
import tech.loveace.appv3.ui.designsystem.expressiveListBottomPadding
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.viewmodel.AuthViewModel
import tech.loveace.appv3.ui.viewmodel.FreeClassroomUiState
import tech.loveace.appv3.ui.viewmodel.FreeClassroomViewModel
import tech.loveace.appv3.ui.viewmodel.buildingKey
import tech.loveace.appv3.ui.viewmodel.roomKey
import tech.loveace.appv3.ui.viewmodel.weekdayName

internal const val PREFS_NAME = "free_classroom"

/** 节次：教务系统 1..10 节 */
private val SECTION_OPTIONS = (1..10).map { it to "$it" }

/** 星期：1..7，显示单字 */
private val WEEKDAY_OPTIONS = (1..7).map { it to weekdayName(it).removePrefix("周") }

/**
 * 空闲教室（更多 → 教务服务）。与 iOS 同一结构：时段（周次、星期、节次）→ 范围（可不选）→ 查询；
 * 结果直接按楼、楼层列出全部教室并标出空闲或占用；右上角“现在有空”一键查询，设置里控制停用教室。
 * 宽屏自动切为左侧时段与范围 + 右侧教学楼/楼层分布双栏。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FreeClassroomScreen(
    authViewModel: AuthViewModel,
    onBack: (() -> Unit)? = null,
    vm: FreeClassroomViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isWide = LocalIsWideScreen.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val bottomPad = expressiveListBottomPadding(hasBottomNav = false)

    LaunchedEffect(authViewModel.freeClassroomService) {
        authViewModel.freeClassroomService?.let { service ->
            vm.init(service, context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
        }
    }

    val subtitle = state.currentWeek?.let { week ->
        "当前第 $week 周 · 第 ${state.currentSection} 节"
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            ExpressiveTopAppBar(
                title = "空闲教室",
                subtitle = subtitle,
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                actions = {
                    FilledTonalButton(
                        onClick = vm::useNow,
                        enabled = !state.initLoading,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "现在有空",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    ExpressiveIconAction(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "设置",
                        onClick = { vm.setSettingsOpen(true) },
                        shape = ExpressiveShapeKind.COOKIE_7,
                        tone = if (state.showStopped) ExpressiveTone.WARNING else ExpressiveTone.SURFACE_HIGH,
                    )
                },
            )
        },
    ) { padding ->
        val modifier = Modifier.fillMaxSize().padding(padding)
        val initError = state.initError
        when {
            state.initLoading && state.buildings.isEmpty() -> ExpressiveStateView(
                kind = ExpressiveStateKind.LOADING,
                title = "正在加载教学楼…",
                modifier = modifier,
            )
            initError != null && state.buildings.isEmpty() -> ExpressiveStateView(
                kind = ExpressiveStateKind.ERROR,
                title = "加载失败",
                description = initError,
                actionText = "重试",
                onAction = vm::retryInit,
                modifier = modifier,
            )
            isWide -> AdaptiveTwoPane(
                modifier = modifier.padding(horizontal = 20.dp),
                leftWeight = 0.40f,
                rightWeight = 0.60f,
                horizontalGap = 20.dp,
                isWide = true,
                first = {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 12.dp, bottom = bottomPad),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        freeClassroomControlItems(state, vm)
                    }
                },
                second = {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 12.dp, bottom = bottomPad),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        freeClassroomResultItems(state, vm)
                    }
                },
            )
            else -> ReadableContentBox(modifier = modifier) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = bottomPad,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    freeClassroomControlItems(state, vm)
                    freeClassroomResultItems(state, vm)
                }
            }
        }
    }

    if (state.settingsOpen) {
        SettingsSheet(
            showStopped = state.showStopped,
            onShowStopped = vm::setShowStopped,
            onDismiss = { vm.setSettingsOpen(false) },
        )
    }

    state.selectedRoom?.let { room ->
        RoomDetailSheet(room = room, state = state, vm = vm)
    }
}

/** 时段与范围条件 + 查询按钮。竖屏与横屏共用。 */
internal fun LazyListScope.freeClassroomControlItems(state: FreeClassroomUiState, vm: FreeClassroomViewModel) {
    item(key = "slot_card") {
        ExpressiveCard(
            modifier = Modifier.fillMaxWidth(),
            tone = ExpressiveTone.SURFACE_LOW,
            radius = 24.dp,
            contentPadding = PaddingValues(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                FcWeekPicker(
                    week = state.week,
                    currentWeek = state.currentWeek,
                    onSelect = vm::setWeek,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FcSubLabel("星期")
                    ExpressiveSlotGrid(
                        options = WEEKDAY_OPTIONS,
                        selected = setOf(state.weekday),
                        columns = 7,
                        onToggle = vm::setWeekday,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FcSubLabel("节次（可多选）")
                        Spacer(Modifier.weight(1f))
                        if (state.sections.isNotEmpty()) {
                            ExpressivePillTag(
                                text = "已选 ${state.sections.size} 节",
                                tone = ExpressiveTone.PRIMARY,
                            )
                        }
                    }
                    ExpressiveSlotGrid(
                        options = SECTION_OPTIONS,
                        selected = state.sections,
                        columns = 5,
                        onToggle = vm::toggleSection,
                    )
                    Text(
                        text = "节次可多选；教室需要在所选的每一节都空闲才算空闲。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    item(key = "range") {
        FcRangeSection(state = state, vm = vm)
    }
    if (state.showStopped) {
        item(key = "stopped_hint") {
            ExpressiveCard(
                modifier = Modifier.fillMaxWidth(),
                tone = ExpressiveTone.WARNING,
                radius = 20.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                onClick = { vm.setSettingsOpen(true) },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "已开启「显示停用教室」，点此可在设置中调整",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
    item(key = "search") {
        Button(
            onClick = vm::search,
            enabled = state.sections.isNotEmpty() && !state.searching,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = CircleShape,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("查询空教室", style = MaterialTheme.typography.titleMediumEmphasized)
        }
    }
}

/**
 * 结果：查询中、未查询引导、整页失败、空结果，或按楼分组（楼头 → 楼层 → 教室格子）。
 * 竖屏与横屏共用。
 */
internal fun LazyListScope.freeClassroomResultItems(state: FreeClassroomUiState, vm: FreeClassroomViewModel) {
    val distribution = state.distribution
    val searchError = state.searchError
    when {
        state.searching -> item(key = "searching") { FcLoadingRow("正在查询…") }
        distribution == null && searchError != null -> item(key = "error") {
            ExpressiveStateView(
                kind = ExpressiveStateKind.ERROR,
                title = "查询失败",
                description = searchError,
                actionText = "重试",
                onAction = vm::search,
            )
        }
        distribution == null -> item(key = "guide") {
            ExpressiveStateView(
                kind = ExpressiveStateKind.EMPTY,
                title = "选择时段后查询",
                description = "默认是本周和今天的当前节次，结果按楼和楼层展示。",
            )
        }
        else -> {
            if (searchError != null) {
                item(key = "partial-error") {
                    ExpressiveCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = ExpressiveTone.ERROR,
                        radius = 20.dp,
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = searchError,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
            if (distribution.isEmpty()) {
                item(key = "none") {
                    ExpressiveStateView(
                        kind = ExpressiveStateKind.EMPTY,
                        title = "没有可显示的教室",
                        description = "换个节次或范围试试，也可以在设置里打开“显示停用教室”。",
                    )
                }
            } else {
                item(key = "legend") {
                    val totalFree = distribution.sumOf { it.freeCount }
                    val totalVisible = distribution.sumOf { it.totalCount }
                    val hasStopped = distribution.any { b ->
                        b.building.stopped || b.floors.any { f -> f.rooms.any { it.stopped } }
                    }
                    FcResultLegend(
                        totalFree = totalFree,
                        totalVisible = totalVisible,
                        hasStopped = hasStopped,
                    )
                }
                distribution.forEach { entry ->
                    val bk = buildingKey(entry.building.campusNo, entry.building.no)
                    item(key = "b_$bk") {
                        FcBuildingHeader(distribution = entry)
                    }
                    entry.floors.forEach { group ->
                        item(key = "f_${bk}_${group.floor ?: "other"}") {
                            val freeInFloor = group.rooms.count { roomKey(it) in state.freeKeys }
                            ExpressiveCard(
                                modifier = Modifier.fillMaxWidth(),
                                tone = ExpressiveTone.SURFACE_LOW,
                                radius = 24.dp,
                                contentPadding = PaddingValues(14.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ExpressiveSectionHeader(
                                        title = floorLabel(group.floor),
                                        count = group.rooms.size,
                                        countTone = ExpressiveTone.NEUTRAL,
                                        trailing = {
                                            ExpressivePillTag(
                                                text = "空闲 $freeInFloor",
                                                tone = if (freeInFloor > 0) ExpressiveTone.SUCCESS else ExpressiveTone.NEUTRAL,
                                            )
                                        },
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        group.rooms.forEach { room ->
                                            FcRoomTile(
                                                room = room,
                                                free = roomKey(room) in state.freeKeys,
                                                onClick = { vm.selectRoom(room) },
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
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSheet(
    showStopped: Boolean,
    onShowStopped: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ExpressiveBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "高级设置",
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
            ExpressiveCard(
                modifier = Modifier.fillMaxWidth(),
                tone = ExpressiveTone.SURFACE,
                radius = 22.dp,
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "显示停用教室",
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                        Text(
                            text = "默认隐藏停用教学楼的教室，以及状态码为 02 或 03 的教室。打开后全部显示：停用楼的教室排在最后；状态码 02、03 和名称含“停用”的教室带标记。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = showStopped, onCheckedChange = onShowStopped)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RoomDetailSheet(room: FcRoom, state: FreeClassroomUiState, vm: FreeClassroomViewModel) {
    val isFreeNow = roomKey(room) in state.freeKeys
    val badgeTone = when {
        room.stopped -> ExpressiveTone.WARNING
        isFreeNow -> ExpressiveTone.SUCCESS
        else -> ExpressiveTone.NEUTRAL
    }

    ExpressiveBottomSheet(onDismissRequest = vm::dismissRoom) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ExpressiveShapeBadge(
                    shape = if (room.stopped) ExpressiveShapeKind.FLOWER else ExpressiveShapeKind.COOKIE_7,
                    size = 48.dp,
                    tone = badgeTone,
                    icon = Icons.Rounded.MeetingRoom,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = room.title,
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                    Text(
                        text = "${room.campusName} · ${room.buildingName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.distribution != null) {
                    ExpressivePillTag(
                        text = if (isFreeNow) "所选时段空闲" else "所选时段占用",
                        tone = if (isFreeNow) ExpressiveTone.SUCCESS else ExpressiveTone.NEUTRAL,
                    )
                }
                ExpressivePillTag(
                    text = "${room.seats ?: "-"} 座",
                    tone = ExpressiveTone.PRIMARY,
                )
                ExpressivePillTag(
                    text = room.typeName ?: "类型待定",
                    tone = ExpressiveTone.SECONDARY,
                )
                roomChipText(room)?.let { chip ->
                    ExpressivePillTag(
                        text = chip,
                        tone = ExpressiveTone.WARNING,
                        filled = true,
                        icon = Icons.Rounded.WarningAmber,
                    )
                }
            }

            stopText(room)?.let { text ->
                ExpressiveCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = ExpressiveTone.WARNING,
                    radius = 20.dp,
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "停用标记：$text",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            ExpressiveSectionHeader(title = "占用情况")
            FcOccupancyText(state = state)
            if (state.occupancyError != null) {
                FilledTonalButton(
                    onClick = vm::retryOccupancy,
                    shape = CircleShape,
                ) {
                    Text("重试获取占用")
                }
            }
        }
    }
}
