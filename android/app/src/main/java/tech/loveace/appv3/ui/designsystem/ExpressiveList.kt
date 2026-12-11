package tech.loveace.appv3.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind

/**
 * 区块标题（参考 BunPod FeedSectionHeader）：
 * 可选左侧圆角计数胶囊 + 紧字距粗体标题 + 右侧操作槽。
 */
@Composable
fun ExpressiveSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    countText: String? = count?.toString(),
    countTone: ExpressiveTone = ExpressiveTone.PRIMARY,
    prominent: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!countText.isNullOrBlank()) {
            ExpressiveCountBadge(text = countText, tone = countTone)
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = title,
            style = if (prominent) MaterialTheme.typography.titleLargeEmphasized else MaterialTheme.typography.titleSmallEmphasized,
            color = if (prominent) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * 分段列表圆角工具（对齐 BunPod 28dp 外圆角 / 6dp 内圆角 / 2dp 间距 + M3 1.5 SegmentedListItem）。
 */
@Composable
fun expressiveSegmentedShapes(
    index: Int,
    count: Int,
): ListItemShapes {
    val outer = 20.dp
    val inner = 6.dp
    val shape = remember(index, count) {
        when {
            count <= 1 -> RoundedCornerShape(outer)
            index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
            index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
            else -> RoundedCornerShape(inner)
        }
    }
    return ListItemDefaults.shapes(
        shape = shape,
        selectedShape = RoundedCornerShape(16.dp),
        pressedShape = RoundedCornerShape(14.dp),
    )
}

@Composable
fun expressiveSegmentedColors(
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    supportingColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
): ListItemColors = ListItemDefaults.segmentedColors(
    containerColor = containerColor,
    contentColor = contentColor,
    supportingContentColor = supportingColor,
    overlineContentColor = supportingColor,
    leadingContentColor = supportingColor,
    trailingContentColor = supportingColor,
    selectedContainerColor = selectedContainerColor,
    selectedContentColor = selectedContentColor,
    selectedLeadingContentColor = selectedContentColor,
    selectedTrailingContentColor = selectedContentColor,
    selectedSupportingContentColor = selectedContentColor.copy(alpha = 0.8f),
)

/**
 * 分段组合列表容器（对应 BunPod MenuSection）：用 2dp 间隙和内外圆角替代传统分割线。
 */
@Composable
fun ExpressiveSegmentedColumn(
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        if (header != null) {
            Column(Modifier.padding(bottom = 6.dp)) {
                header()
            }
        }
        content()
    }
}

/**
 * 基于官方 M3 1.5 [SegmentedListItem] 的统一分段列表行。
 */
@Composable
fun ExpressiveSegmentedRow(
    index: Int,
    count: Int,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleMaxLines: Int = 4,
    supportingContent: (@Composable () -> Unit)? = null,
    overline: String? = null,
    icon: ImageVector? = null,
    badgeShape: ExpressiveShapeKind = ExpressiveShapeKind.COOKIE_9,
    badgeTone: ExpressiveTone = ExpressiveTone.PRIMARY,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    chevron: Boolean = false,
    dimmed: Boolean = false,
    enabled: Boolean = true,
    selected: Boolean? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
) {
    val shapes = expressiveSegmentedShapes(index = index, count = count)
    val colors = expressiveSegmentedColors(
        containerColor = containerColor,
        contentColor = contentColor,
    )
    val haptics = rememberExpressiveHaptics()

    val resolvedLeading: (@Composable () -> Unit)? = leadingContent ?: icon?.let {
        {
            ExpressiveShapeBadge(
                shape = badgeShape,
                size = 36.dp,
                tone = badgeTone,
                icon = it,
            )
        }
    }

    val resolvedTrailing: (@Composable () -> Unit)? = if (trailingContent != null || chevron) {
        {
            Row(verticalAlignment = Alignment.CenterVertically) {
                trailingContent?.invoke()
                if (chevron) {
                    if (trailingContent != null) Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    } else null

    val rowModifier = modifier
        .fillMaxWidth()
        .graphicsLayer { alpha = if (dimmed) 0.56f else 1f }

    val contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)

    val titleSlot: @Composable () -> Unit = {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    val subtitleSlot: (@Composable () -> Unit)? = supportingContent ?: subtitle?.let {
        {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                maxLines = subtitleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    val overlineSlot: (@Composable () -> Unit)? = overline?.let {
        {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    when {
        selected != null && onClick != null -> {
            SegmentedListItem(
                selected = selected,
                onClick = {
                    haptics.tick()
                    onClick()
                },
                shapes = shapes,
                modifier = rowModifier,
                enabled = enabled,
                leadingContent = resolvedLeading,
                trailingContent = resolvedTrailing,
                overlineContent = overlineSlot,
                supportingContent = subtitleSlot,
                colors = colors,
                contentPadding = contentPadding,
                content = titleSlot,
            )
        }
        onClick != null -> {
            SegmentedListItem(
                onClick = {
                    haptics.tick()
                    onClick()
                },
                shapes = shapes,
                modifier = rowModifier,
                enabled = enabled,
                leadingContent = resolvedLeading,
                trailingContent = resolvedTrailing,
                overlineContent = overlineSlot,
                supportingContent = subtitleSlot,
                colors = colors,
                contentPadding = contentPadding,
                content = titleSlot,
            )
        }
        else -> {
            SegmentedListItem(
                shapes = shapes,
                modifier = rowModifier,
                enabled = enabled,
                leadingContent = resolvedLeading,
                trailingContent = resolvedTrailing,
                overlineContent = overlineSlot,
                supportingContent = subtitleSlot,
                colors = colors,
                contentPadding = contentPadding,
                content = titleSlot,
            )
        }
    }
}

/**
 * LazyColumn 用的分段列表扩展：在虚拟列表中保持 2dp 间隙和首尾大圆角。
 */
inline fun <T> LazyListScope.expressiveSegmentedItems(
    items: List<T>,
    noinline key: ((index: Int, item: T) -> Any)? = null,
    crossinline itemContent: @Composable (index: Int, count: Int, item: T) -> Unit,
) {
    val count = items.size
    itemsIndexed(
        items = items,
        key = key,
    ) { index, item ->
        Column(
            modifier = Modifier.padding(
                bottom = if (index < count - 1) ListItemDefaults.SegmentedGap else 0.dp,
            ),
        ) {
            itemContent(index, count, item)
        }
    }
}
