package tech.loveace.appv3.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import tech.loveace.appv3.ui.theme.LocalExtendedColors
import tech.loveace.appv3.ui.theme.asComposeShape

/**
 * 全站统一语义色阶：通过 tone 分层表达信息权重，不使用硬边框与重阴影。
 */
enum class ExpressiveTone {
    NEUTRAL,
    SURFACE_LOW,
    SURFACE,
    SURFACE_HIGH,
    PRIMARY,
    SECONDARY,
    TERTIARY,
    SUCCESS,
    WARNING,
    ERROR,
    INVERSE,
}

@Composable
fun expressiveToneColors(
    tone: ExpressiveTone,
    filled: Boolean = false,
): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    val extended = LocalExtendedColors.current
    return when (tone) {
        ExpressiveTone.NEUTRAL ->
            if (filled) scheme.surfaceContainerHighest to scheme.onSurface
            else scheme.surfaceContainerHigh to scheme.onSurfaceVariant
        ExpressiveTone.SURFACE_LOW ->
            scheme.surfaceContainerLow to scheme.onSurface
        ExpressiveTone.SURFACE ->
            scheme.surfaceContainer to scheme.onSurface
        ExpressiveTone.SURFACE_HIGH ->
            scheme.surfaceContainerHigh to scheme.onSurface
        ExpressiveTone.PRIMARY ->
            if (filled) scheme.primary to scheme.onPrimary
            else scheme.primaryContainer to scheme.onPrimaryContainer
        ExpressiveTone.SECONDARY ->
            if (filled) scheme.secondary to scheme.onSecondary
            else scheme.secondaryContainer to scheme.onSecondaryContainer
        ExpressiveTone.TERTIARY ->
            if (filled) scheme.tertiary to scheme.onTertiary
            else scheme.tertiaryContainer to scheme.onTertiaryContainer
        ExpressiveTone.SUCCESS ->
            if (filled) extended.success to extended.onSuccess
            else extended.successContainer to extended.onSuccessContainer
        ExpressiveTone.WARNING ->
            if (filled) extended.warning to extended.onWarning
            else extended.warningContainer to extended.onWarningContainer
        ExpressiveTone.ERROR ->
            if (filled) scheme.error to scheme.onError
            else scheme.errorContainer to scheme.onErrorContainer
        ExpressiveTone.INVERSE ->
            scheme.inverseSurface to scheme.inverseOnSurface
    }
}

/**
 * M3E 通用卡片：纯 Tonal 分层 + 可选弹簧按压圆角变形。
 */
@Composable
fun ExpressiveCard(
    modifier: Modifier = Modifier,
    tone: ExpressiveTone = ExpressiveTone.SURFACE_LOW,
    filled: Boolean = false,
    radius: Dp = 22.dp,
    pressedRadius: Dp = 12.dp,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val (container, contentColor) = expressiveToneColors(tone, filled)
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = rememberExpressiveHaptics()

    val baseModifier = if (onClick != null) {
        modifier
            .expressivePressMorph(
                interactionSource = interactionSource,
                radius = radius,
                pressedRadius = pressedRadius,
            )
            .background(container)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
    } else {
        modifier
            .clip(RoundedCornerShape(radius))
            .background(container)
    }

    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Column(
            modifier = baseModifier.padding(contentPadding),
            content = content,
        )
    }
}

/**
 * 非对称或大圆角 Hero 卡片：用于首页绩点、余额、电量、学分总览等视觉锚点。
 */
val HeroAsymmetricShape: Shape = RoundedCornerShape(
    topStart = 22.dp,
    topEnd = 40.dp,
    bottomStart = 22.dp,
    bottomEnd = 22.dp,
)

@Composable
fun HeroCard(
    modifier: Modifier = Modifier,
    tone: ExpressiveTone = ExpressiveTone.PRIMARY,
    filled: Boolean = true,
    shape: Shape = HeroAsymmetricShape,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val (container, contentColor) = expressiveToneColors(tone, filled)
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = rememberExpressiveHaptics()

    val cardModifier = if (onClick != null) {
        modifier
            .clip(shape)
            .background(container)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
    } else {
        modifier
            .clip(shape)
            .background(container)
    }

    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Column(
            modifier = cardModifier.padding(contentPadding),
            content = content,
        )
    }
}

/**
 * 官方 [MaterialShapes] 多边形徽章容器（参考 BunPod 几何符号系统）。
 */
@Composable
fun ExpressiveShapeBadge(
    shape: ExpressiveShapeKind,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    tone: ExpressiveTone = ExpressiveTone.PRIMARY,
    filled: Boolean = false,
    containerColor: Color? = null,
    contentColor: Color? = null,
    icon: ImageVector? = null,
    iconFraction: Float = 0.48f,
    startAngle: Int = 0,
    content: (@Composable () -> Unit)? = null,
) {
    val (defaultBg, defaultFg) = expressiveToneColors(tone, filled)
    val bg = containerColor ?: defaultBg
    val fg = contentColor ?: defaultFg
    val composeShape = shape.asComposeShape(startAngle = startAngle)

    Box(
        modifier = modifier
            .size(size)
            .clip(composeShape)
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides fg) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(size * iconFraction),
                    tint = fg,
                )
            }
            content?.invoke()
        }
    }
}

/** 状态语义胶囊标签。 */
@Composable
fun ExpressivePillTag(
    text: String,
    modifier: Modifier = Modifier,
    tone: ExpressiveTone = ExpressiveTone.NEUTRAL,
    filled: Boolean = false,
    icon: ImageVector? = null,
    shape: Shape = RoundedCornerShape(8.dp),
) {
    val (bg, fg) = expressiveToneColors(tone, filled)
    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = fg,
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 计数徽章（参考 BunPod FeedSectionHeader 的圆角计数方块）。
 */
@Composable
fun ExpressiveCountBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: ExpressiveTone = ExpressiveTone.PRIMARY,
    filled: Boolean = false,
) {
    val (bg, fg) = expressiveToneColors(tone, filled)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 24.dp, minHeight = 22.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = fg,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
