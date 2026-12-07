package tech.loveace.appv3.ui.designsystem

import android.provider.Settings
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * 读取系统“移除动画 / 减弱动效”设置，所有装饰性弹簧动画均尊重该开关。
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

/** 轻量触觉反馈封装（参考 BunPod HapticsHelper）。 */
class ExpressiveHaptics(
    private val feedback: androidx.compose.ui.hapticfeedback.HapticFeedback,
) {
    fun tick() = feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    fun confirm() = feedback.performHapticFeedback(HapticFeedbackType.LongPress)
}

@Composable
fun rememberExpressiveHaptics(): ExpressiveHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { ExpressiveHaptics(feedback) }
}

/**
 * M3E 按压形态变形修饰符：
 * 按下时沿 [MaterialTheme.motionScheme] 的 fastSpatialSpec 将圆角从 [radius] 变形到 [pressedRadius]，
 * 并附带克制的缩放反馈 [pressedScale]。
 */
@Composable
fun Modifier.expressivePressMorph(
    interactionSource: InteractionSource,
    radius: Dp = 28.dp,
    pressedRadius: Dp = 14.dp,
    pressedScale: Float = 0.985f,
    enabled: Boolean = true,
): Modifier {
    val reduceMotion = rememberReduceMotion()
    val pressed by interactionSource.collectIsPressedAsState()
    val active = enabled && pressed && !reduceMotion

    val spatialSpecDp = if (reduceMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val spatialSpecFloat = if (reduceMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    val animatedRadius by animateDpAsState(
        targetValue = if (active) pressedRadius else radius,
        animationSpec = spatialSpecDp,
        label = "expressive_press_radius",
    )
    val animatedScale by animateFloatAsState(
        targetValue = if (active) pressedScale else 1f,
        animationSpec = spatialSpecFloat,
        label = "expressive_press_scale",
    )

    return this
        .graphicsLayer {
            scaleX = animatedScale
            scaleY = animatedScale
        }
        .clip(RoundedCornerShape(animatedRadius))
}

/**
 * 错峰弹簧入场容器（参考 BunPod FeedArrival）：
 * - [order] 为 null 或系统减弱动效时直接显示，不做延迟
 * - 最多错峰 6 项，避免长列表底部等待过久
 */
@Composable
fun ExpressiveArrival(
    order: Int?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    val clampedOrder = order?.coerceIn(0, 6)
    var shown by remember(clampedOrder, reduceMotion) {
        mutableStateOf(clampedOrder == null || reduceMotion)
    }

    LaunchedEffect(clampedOrder, reduceMotion) {
        if (clampedOrder != null && !reduceMotion && !shown) {
            delay(36L * clampedOrder)
            shown = true
        }
    }

    val spatialSpec = if (reduceMotion) snap() else MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val effectsSpec = if (reduceMotion) snap() else MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = spatialSpec,
        label = "arrival_spatial",
    )
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = effectsSpec,
        label = "arrival_alpha",
    )

    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha.coerceIn(0f, 1f)
            val s = 0.94f + 0.06f * progress
            scaleX = s
            scaleY = s
            translationY = (1f - progress) * 18f
            transformOrigin = TransformOrigin(0.5f, 0f)
        },
    ) {
        content()
    }
}
