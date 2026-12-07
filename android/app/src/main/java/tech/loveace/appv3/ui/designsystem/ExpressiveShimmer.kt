package tech.loveace.appv3.ui.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tech.loveace.appv3.ui.theme.LocalIsDarkTheme

private val LocalShimmerProgress = compositionLocalOf<Float?> { null }
private val ShimmerSweepEasing = CubicBezierEasing(0.3f, 0f, 0.7f, 1f)

/**
 * 同源单时钟扫光骨架作用域（参考 BunPod ShimmerScope）：
 * 作用域内所有 [ShimmerPlaceholder] 共享同一动画相位，整齐划一地扫光。
 * 开启系统减弱动效或 [active]=false 时退化为静态占位块。
 */
@Composable
fun ShimmerScope(
    active: Boolean = true,
    content: @Composable () -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    if (!active || reduceMotion) {
        CompositionLocalProvider(LocalShimmerProgress provides null, content = content)
        return
    }
    val transition = rememberInfiniteTransition(label = "expressive_shimmer_clock")
    val phase by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = ShimmerSweepEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "expressive_shimmer_phase",
    )
    CompositionLocalProvider(LocalShimmerProgress provides phase, content = content)
}

@Composable
fun ShimmerPlaceholder(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
) {
    val phase = LocalShimmerProgress.current
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val baseColor = cs.surfaceContainerHigh
    val highlightColor = if (isDark) cs.surfaceBright else cs.surfaceContainerLowest

    Box(
        modifier = modifier
            .clip(shape)
            .background(baseColor)
            .then(
                if (phase != null) {
                    Modifier.drawWithCache {
                        val w = size.width.coerceAtLeast(1f)
                        val band = (w * 0.55f).coerceAtLeast(120f)
                        val center = phase * (w + band * 2f) - band
                        val brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                highlightColor.copy(alpha = if (isDark) 0.35f else 0.75f),
                                Color.Transparent,
                            ),
                            start = Offset(center - band / 2f, 0f),
                            end = Offset(center + band / 2f, size.height * 0.4f),
                        )
                        onDrawBehind {
                            drawRect(brush = brush)
                        }
                    }
                } else {
                    Modifier
                }
            ),
    )
}

/** 通用分段列表骨架屏（贴合 SegmentedListItem 形态）。 */
@Composable
fun SegmentedListSkeleton(
    rows: Int = 5,
    modifier: Modifier = Modifier,
    showLeading: Boolean = true,
) {
    ShimmerScope {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            repeat(rows) { index ->
                val outer = 24.dp
                val inner = 6.dp
                val shape = when {
                    rows <= 1 -> RoundedCornerShape(outer)
                    index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
                    index == rows - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
                    else -> RoundedCornerShape(inner)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showLeading) {
                        ShimmerPlaceholder(
                            modifier = Modifier.size(42.dp),
                            shape = CircleShape,
                        )
                        Spacer(Modifier.width(14.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShimmerPlaceholder(
                            modifier = Modifier
                                .fillMaxWidth(if (index % 2 == 0) 0.58f else 0.72f)
                                .height(16.dp),
                            shape = RoundedCornerShape(8.dp),
                        )
                        ShimmerPlaceholder(
                            modifier = Modifier
                                .fillMaxWidth(if (index % 2 == 0) 0.38f else 0.48f)
                                .height(12.dp),
                            shape = RoundedCornerShape(6.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    ShimmerPlaceholder(
                        modifier = Modifier
                            .width(44.dp)
                            .height(22.dp),
                        shape = RoundedCornerShape(10.dp),
                    )
                }
            }
        }
    }
}

/** 通用 Hero + 列表骨架屏。 */
@Composable
fun HeroAndListSkeleton(
    modifier: Modifier = Modifier,
    heroHeight: Dp = 156.dp,
    rows: Int = 4,
) {
    ShimmerScope {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ShimmerPlaceholder(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight),
                shape = HeroAsymmetricShape,
            )
            SegmentedListSkeleton(rows = rows)
        }
    }
}
