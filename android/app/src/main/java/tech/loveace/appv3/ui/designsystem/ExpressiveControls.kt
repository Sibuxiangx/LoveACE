package tech.loveace.appv3.ui.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.asComposeShape

/**
 * 多边形 Tonal 动作按钮（参考 BunPod FeedAppBar 的 Cookie7Sided / Pill 操作按钮）。
 */
@Composable
fun ExpressiveIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: ExpressiveShapeKind = ExpressiveShapeKind.COOKIE_7,
    tone: ExpressiveTone = ExpressiveTone.SURFACE_HIGH,
    filled: Boolean = false,
    enabled: Boolean = true,
    size: Dp = 40.dp,
) {
    val (bg, fg) = expressiveToneColors(tone, filled)
    val haptics = rememberExpressiveHaptics()
    val composeShape = shape.asComposeShape()
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(size)
            .clip(composeShape)
            .background(if (enabled) bg else bg.copy(alpha = 0.45f))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = {
                    haptics.tick()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
            tint = if (enabled) fg else fg.copy(alpha = 0.45f),
        )
    }
}

/**
 * 统一 M3E 1.5 顶栏：
 * - [flexible]=true 时使用 [MediumFlexibleTopAppBar]（适合主页面/带副标题的详情页）
 * - 常规使用 [TopAppBar]（紧凑，适合高频工具页）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    flexible: Boolean = false,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val navIcon: @Composable () -> Unit = {
        if (onBack != null) {
            Box(Modifier.padding(start = 8.dp, end = 4.dp)) {
                ExpressiveIconAction(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    onClick = onBack,
                    shape = ExpressiveShapeKind.CIRCLE,
                    tone = ExpressiveTone.SURFACE_HIGH,
                )
            }
        }
    }
    val colors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.surface,
        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
    )

    val topBarInsets = TopAppBarDefaults.windowInsets.add(WindowInsets(top = 8.dp))

    if (flexible) {
        MediumFlexibleTopAppBar(
            title = {
                Text(
                    text = title,
                    style = LocalTextStyle.current.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            subtitle = subtitle?.let { sub ->
                {
                    Text(
                        text = sub,
                        style = LocalTextStyle.current,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            modifier = modifier,
            navigationIcon = navIcon,
            actions = {
                Row(
                    modifier = Modifier.padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            },
            collapsedHeight = if (!subtitle.isNullOrBlank()) 76.dp else 68.dp,
            expandedHeight = if (!subtitle.isNullOrBlank()) 148.dp else 120.dp,
            windowInsets = topBarInsets,
            colors = colors,
            scrollBehavior = scrollBehavior,
        )
    } else {
        TopAppBar(
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
            modifier = modifier,
            navigationIcon = navIcon,
            actions = {
                Row(
                    modifier = Modifier.padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            },
            expandedHeight = if (!subtitle.isNullOrBlank()) 72.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
            windowInsets = topBarInsets,
            colors = colors,
            scrollBehavior = scrollBehavior,
        )
    }
}

/**
 * 基于官方 M3 1.5 [ButtonGroup] + [FilledTonalToggleButton] 的连接式单选按钮组：
 * 具备原生按压宽度挤压反馈与选中态圆角形变。
 */
@Composable
fun <T> ExpressiveSegmentedSelector(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconFor: ((T) -> ImageVector?)? = null,
) {
    val haptics = rememberExpressiveHaptics()
    ButtonGroup(
        overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) },
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, (value, label) ->
            val isSelected = value == selected
            val icon = iconFor?.invoke(value)
            customItem(
                buttonGroupContent = {
                    val interactionSource = remember { MutableInteractionSource() }
                    val shape = when {
                        options.size <= 1 -> ToggleButtonDefaults.shapesFor(ToggleButtonDefaults.size)
                        index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                    FilledTonalToggleButton(
                        checked = isSelected,
                        onCheckedChange = {
                            if (enabled && !isSelected) {
                                haptics.tick()
                                onSelect(value)
                            }
                        },
                        enabled = enabled,
                        modifier = Modifier
                            .weight(1f)
                            .animateWidth(interactionSource),
                        shapes = shape,
                        interactionSource = interactionSource,
                        icon = icon?.let {
                            {
                                Icon(
                                    imageVector = it,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                    ) {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                },
                menuContent = { state ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            if (enabled) onSelect(value)
                            state.dismiss()
                        },
                    )
                },
            )
        }
    }
}

/**
 * 横向单选筛选条（参考 BunPod FeedChannelTabs）：
 * 使用 M3 1.5 原生形变 [FilterChip]，选中时自动平滑滚动到视口并带触觉反馈。
 */
@Composable
fun <T> ExpressiveFilterStrip(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
) {
    val listState = rememberLazyListState()
    val haptics = rememberExpressiveHaptics()
    val selectedIndex = options.indexOfFirst { it.first == selected }

    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) {
            listState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(options, key = { idx, item -> "${idx}_${item.second}" }) { _, (value, label) ->
            val isSelected = value == selected
            FilterChip(
                selected = isSelected,
                onClick = {
                    if (!isSelected) {
                        haptics.tick()
                        onSelect(value)
                    }
                },
                label = {
                    Text(
                        text = label,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                } else null,
                shape = if (isSelected) CircleShape else RoundedCornerShape(14.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                border = null,
            )
        }
    }
}

/**
 * 选项格（节次多选 / 星期单选等共用）：
 * 选中时通过 MotionScheme 弹簧变形为胶囊，带轻触觉反馈。
 */
@Composable
fun <T> ExpressiveSlotGrid(
    options: List<Pair<T, String>>,
    selected: Set<T>,
    columns: Int,
    onToggle: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember(options, columns) { options.chunked(columns.coerceAtLeast(1)) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { (value, label) ->
                    ExpressiveSlotTile(
                        label = label,
                        selected = value in selected,
                        onClick = { onToggle(value) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(columns - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ExpressiveSlotTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    val haptics = rememberExpressiveHaptics()
    val dpSpec = if (reduceMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val colorSpec = if (reduceMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec<Color>()

    val corner by animateDpAsState(
        targetValue = if (selected) 22.dp else 12.dp,
        animationSpec = dpSpec,
        label = "slot_corner",
    )
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = colorSpec,
        label = "slot_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = colorSpec,
        label = "slot_fg",
    )

    Box(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .clickable {
                haptics.tick()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
        )
    }
}

private val EXPRESSIVE_WEEKS = (1..24).toList()

/**
 * 教学周横向选择器（1–24 周）：
 * 选中周为实心圆，本周（未选中）带高对比描边，切换时自动滚动对齐。
 */
@Composable
fun ExpressiveWeekStrip(
    selected: Int,
    currentWeek: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    weeks: List<Int> = EXPRESSIVE_WEEKS,
    contentPadding: PaddingValues = PaddingValues(horizontal = 4.dp),
) {
    val state = rememberLazyListState()
    val haptics = rememberExpressiveHaptics()

    LaunchedEffect(selected) {
        val idx = weeks.indexOf(selected)
        if (idx >= 0) {
            state.animateScrollToItem((idx - 2).coerceAtLeast(0))
        }
    }

    LazyRow(
        state = state,
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(weeks, key = { _, w -> w }) { _, week ->
            val isSelected = week == selected
            val isCurrent = week == currentWeek
            val reduceMotion = rememberReduceMotion()
            val dpSpec = if (reduceMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
            val corner by animateDpAsState(
                targetValue = if (isSelected) 22.dp else 14.dp,
                animationSpec = dpSpec,
                label = "week_corner_$week",
            )
            val bg = when {
                isSelected -> MaterialTheme.colorScheme.primary
                isCurrent -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            }
            val fg = when {
                isSelected -> MaterialTheme.colorScheme.onPrimary
                isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(corner))
                    .background(bg)
                    .then(
                        if (isCurrent && !isSelected) {
                            Modifier.border(
                                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                                RoundedCornerShape(corner),
                            )
                        } else Modifier
                    )
                    .clickable {
                        if (!isSelected) {
                            haptics.tick()
                            onSelect(week)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = week.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected || isCurrent) FontWeight.Bold else FontWeight.Medium,
                    color = fg,
                )
            }
        }
    }
}

/**
 * 统一 M3 1.5 Expressive 下拉选择框：
 * 使用 [OutlinedTextFieldDefaults.roundedShape]、[OutlinedTextFieldDefaults.tonalColors] 与新锚点 API。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ExpressiveDropdownField(
    label: String,
    selectedText: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "请选择",
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { if (enabled) expanded = it },
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded && enabled) },
            shape = OutlinedTextFieldDefaults.roundedShape,
            colors = OutlinedTextFieldDefaults.tonalColors(),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = enabled),
        )
        ExposedDropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}
