package tech.loveace.appv3.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.loveace.appv3.data.service.FcRoom
import tech.loveace.appv3.data.service.FcStopReason
import tech.loveace.appv3.ui.designsystem.ExpressiveCard
import tech.loveace.appv3.ui.designsystem.ExpressiveDropdownField
import tech.loveace.appv3.ui.designsystem.ExpressiveLoadingIndicator
import tech.loveace.appv3.ui.designsystem.ExpressivePillTag
import tech.loveace.appv3.ui.designsystem.ExpressiveSectionHeader
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedColumn
import tech.loveace.appv3.ui.designsystem.ExpressiveSegmentedRow
import tech.loveace.appv3.ui.designsystem.ExpressiveShapeBadge
import tech.loveace.appv3.ui.designsystem.ExpressiveTone
import tech.loveace.appv3.ui.designsystem.ExpressiveWeekStrip
import tech.loveace.appv3.ui.designsystem.expressivePressMorph
import tech.loveace.appv3.ui.designsystem.expressiveToneColors
import tech.loveace.appv3.ui.designsystem.rememberExpressiveHaptics
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.viewmodel.FcBuildingDistribution
import tech.loveace.appv3.ui.viewmodel.FreeClassroomUiState
import tech.loveace.appv3.ui.viewmodel.FreeClassroomViewModel
import tech.loveace.appv3.ui.viewmodel.busyWeeksFor
import tech.loveace.appv3.ui.viewmodel.formatWeeks
import tech.loveace.appv3.ui.viewmodel.scopeBuildings
import tech.loveace.appv3.ui.viewmodel.weekdayName

/** 小节标题（星期、节次等选择项的说明）。 */
@Composable
internal fun FcSubLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** 教学周：标题行显示“第 N 周”与“本周”标记，下面是 1–24 周的横向条。 */
@Composable
internal fun FcWeekPicker(week: Int, currentWeek: Int?, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FcSubLabel("教学周")
            Spacer(Modifier.weight(1f))
            Text(
                text = "第 $week 周",
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            if (week == currentWeek) {
                ExpressivePillTag(text = "本周", tone = ExpressiveTone.PRIMARY)
            }
        }
        ExpressiveWeekStrip(selected = week, currentWeek = currentWeek, onSelect = onSelect)
    }
}

/** 范围条件折叠区：标题行显示已选数量，展开后才渲染下拉。 */
@Composable
internal fun FcRangeSection(state: FreeClassroomUiState, vm: FreeClassroomViewModel) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val activeCount = listOf(state.queryCampus, state.queryBuilding, state.queryType).count { it.isNotEmpty() }

    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        tone = ExpressiveTone.SURFACE_LOW,
        radius = 24.dp,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "范围（可不选）",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    modifier = Modifier.weight(1f),
                )
                if (activeCount > 0) {
                    ExpressivePillTag(text = "已选 $activeCount", tone = ExpressiveTone.PRIMARY)
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "收起范围" else "展开范围",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AnimatedVisibility(visible = expanded) {
                FcRangeFilters(state = state, vm = vm)
            }
        }
    }
}

/** 范围：校区 → 教学楼（选了校区才可选，避免两校楼号相同时混淆）→ 教室类型 */
@Composable
internal fun FcRangeFilters(state: FreeClassroomUiState, vm: FreeClassroomViewModel) {
    val campusOptions = listOf("" to "全部校区", "2" to "西校", "1" to "东校")
    val buildingOptions = listOf("" to "全部教学楼") +
        scopeBuildings(state.buildings, state.queryCampus, "", state.showStopped)
            .map { it.no to if (it.stopped) "${it.name}（停用）" else it.name }
    val typeOptions = listOf("" to "全部类型") + state.types.map { it.code to it.name }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FcDropdown(
            label = "校区",
            options = campusOptions,
            selectedCode = state.queryCampus,
            onSelect = vm::setQueryCampus,
            placeholder = "全部校区",
        )
        FcDropdown(
            label = "教学楼",
            options = buildingOptions,
            selectedCode = state.queryBuilding,
            onSelect = vm::setQueryBuilding,
            placeholder = if (state.queryCampus.isEmpty()) "请先选择校区" else "全部教学楼",
            enabled = state.queryCampus.isNotEmpty(),
        )
        FcDropdown(
            label = "教室类型",
            options = typeOptions,
            selectedCode = state.queryType,
            onSelect = vm::setQueryType,
            placeholder = "全部类型",
        )
    }
}

/** 通用下拉。选项中代码为空字符串的是“全部/不限”；未选时字段为空、只显示标签与占位符。 */
@Composable
private fun FcDropdown(
    label: String,
    options: List<Pair<String, String>>,
    selectedCode: String,
    onSelect: (String) -> Unit,
    placeholder: String,
    enabled: Boolean = true,
) {
    val selectedName = if (selectedCode.isEmpty()) {
        ""
    } else {
        options.firstOrNull { it.first == selectedCode }?.second.orEmpty()
    }
    ExpressiveDropdownField(
        label = label,
        selectedText = selectedName,
        options = options,
        onSelect = onSelect,
        placeholder = placeholder,
        enabled = enabled,
    )
}

/** 结果总览与图例条：空闲总数 + 状态语义图例。 */
@Composable
internal fun FcResultLegend(
    totalFree: Int,
    totalVisible: Int,
    hasStopped: Boolean,
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ExpressivePillTag(
            text = "共空闲 $totalFree / $totalVisible 间",
            tone = if (totalFree > 0) ExpressiveTone.SUCCESS else ExpressiveTone.NEUTRAL,
            filled = totalFree > 0,
        )
        ExpressivePillTag(text = "空闲", tone = ExpressiveTone.SUCCESS)
        ExpressivePillTag(text = "占用", tone = ExpressiveTone.NEUTRAL)
        if (hasStopped) {
            ExpressivePillTag(
                text = "停用标记",
                tone = ExpressiveTone.WARNING,
                icon = Icons.Rounded.WarningAmber,
            )
        }
    }
}

/** 楼头：楼名（校区 · 楼）、空闲数 / 可见数；停用楼带警告标记。 */
@Composable
internal fun FcBuildingHeader(distribution: FcBuildingDistribution) {
    ExpressiveSectionHeader(
        title = "${distribution.building.campusName} · ${distribution.building.name}",
        countText = "${distribution.freeCount}/${distribution.totalCount}",
        countTone = if (distribution.freeCount > 0) ExpressiveTone.SUCCESS else ExpressiveTone.NEUTRAL,
        prominent = true,
        trailing = {
            if (distribution.building.stopped) {
                ExpressivePillTag(
                    text = "停用楼",
                    tone = ExpressiveTone.WARNING,
                    filled = true,
                    icon = Icons.Rounded.WarningAmber,
                )
            }
        },
    )
}

/** 楼层标签：数字楼层为“N 层”，推不出楼层为“其他”。 */
internal fun floorLabel(floor: Int?): String = if (floor == null) "其他（推测不出楼层）" else "$floor 层"

/**
 * 教室格子：
 * - 空闲：`SUCCESS` 语义容器
 * - 占用：`NEUTRAL` 降对比容器
 * - 带停用标记：`WARNING` 语义容器 + 停用标签（状态同时用文字表达，不只靠颜色）
 */
@Composable
internal fun FcRoomTile(room: FcRoom, free: Boolean, onClick: () -> Unit) {
    val tone = when {
        room.stopped -> ExpressiveTone.WARNING
        free -> ExpressiveTone.SUCCESS
        else -> ExpressiveTone.NEUTRAL
    }
    val (bg, fg) = expressiveToneColors(tone, filled = false)
    val dimmed = !free && !room.stopped
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = rememberExpressiveHaptics()

    Column(
        modifier = Modifier
            .width(98.dp)
            .expressivePressMorph(
                interactionSource = interactionSource,
                radius = 18.dp,
                pressedRadius = 11.dp,
            )
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .graphicsLayer { alpha = if (dimmed) 0.72f else 1f }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = room.code,
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (free) "空闲" else "占用",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (free) FontWeight.SemiBold else FontWeight.Medium,
            color = fg.copy(alpha = if (free || room.stopped) 0.88f else 0.78f),
        )
        roomChipText(room)?.let { chip ->
            ExpressivePillTag(
                text = chip,
                tone = ExpressiveTone.WARNING,
                filled = true,
            )
        }
    }
}

/** 占用说明：列出所选每个节次在哪些周被占用，并标出所选教学周的状态。 */
@Composable
internal fun FcOccupancyText(state: FreeClassroomUiState) {
    val occupancy = state.occupancy
    when {
        state.occupancyLoading -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveLoadingIndicator(modifier = Modifier.size(28.dp))
            Text(
                text = "正在读取占用情况…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.occupancyError != null -> ExpressiveCard(
            modifier = Modifier.fillMaxWidth(),
            tone = ExpressiveTone.ERROR,
            radius = 18.dp,
            contentPadding = PaddingValues(14.dp),
        ) {
            Text(
                text = state.occupancyError,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        occupancy == null -> Unit
        state.sections.isEmpty() -> Text(
            text = "选择周次、星期和节次后，这里会显示占用情况。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> {
            val sortedSections = state.sections.sorted()
            ExpressiveSegmentedColumn {
                sortedSections.forEachIndexed { index, section ->
                    val busy = busyWeeksFor(occupancy, state.weekday, section)
                    val busyNow = state.week in busy
                    val detail = when {
                        busy.isEmpty() -> "全周空闲"
                        busyNow -> "第 ${state.week} 周占用 · 占用周次 ${formatWeeks(busy)}"
                        else -> "第 ${state.week} 周空闲 · 占用周次 ${formatWeeks(busy)}"
                    }
                    val statusTag = when {
                        busy.isEmpty() -> "全周空闲" to ExpressiveTone.SUCCESS
                        busyNow -> "第 ${state.week} 周占用" to ExpressiveTone.ERROR
                        else -> "第 ${state.week} 周空闲" to ExpressiveTone.SUCCESS
                    }
                    ExpressiveSegmentedRow(
                        index = index,
                        count = sortedSections.size,
                        title = "${weekdayName(state.weekday)} 第 $section 节",
                        subtitle = detail,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        leadingContent = {
                            ExpressiveShapeBadge(
                                shape = ExpressiveShapeKind.COOKIE_6,
                                size = 38.dp,
                                tone = if (busyNow) ExpressiveTone.ERROR else ExpressiveTone.SUCCESS,
                            ) {
                                Text(
                                    text = "$section",
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                )
                            }
                        },
                        trailingContent = {
                            ExpressivePillTag(
                                text = statusTag.first,
                                tone = statusTag.second,
                            )
                        },
                    )
                }
            }
        }
    }
}

/** 加载中：居中的 M3E 变形 loader 与说明文字。 */
@Composable
internal fun FcLoadingRow(text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ExpressiveLoadingIndicator(
            modifier = Modifier.size(52.dp),
            contained = true,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 教室标记文字：状态 02 优先；其它停用（名称含停用、状态 03）显示"停用"；无停用返回 null。 */
internal fun roomChipText(room: FcRoom): String? = when {
    FcStopReason.STATUS_02 in room.stopReasons -> "状态 02"
    room.stopped -> "停用"
    else -> null
}

/** 教室的停用原因文字；无停用返回 null。 */
internal fun stopText(room: FcRoom): String? {
    if (room.stopReasons.isEmpty()) return null
    val parts = mutableListOf<String>()
    if (FcStopReason.NAME in room.stopReasons) parts.add("房间名称含\"停用\"")
    if (FcStopReason.STATUS_02 in room.stopReasons) parts.add("状态码 02")
    if (FcStopReason.STATUS_03 in room.stopReasons) parts.add("状态码 03")
    return parts.joinToString("；")
}
