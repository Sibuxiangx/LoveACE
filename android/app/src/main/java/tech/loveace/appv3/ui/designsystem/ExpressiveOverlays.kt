package tech.loveace.appv3.ui.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import tech.loveace.appv3.ui.theme.ExpressiveShapeKind
import kotlin.math.roundToInt

/**
 * 统一 M3 1.5 Expressive BottomSheet：
 * 使用确定性 [rememberBottomSheetState]，统一 32dp 顶部圆角与 surfaceContainerLow 底色。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    skipPartiallyExpanded: Boolean = true,
    sheetState: SheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = if (skipPartiallyExpanded) {
            setOf(SheetValue.Hidden, SheetValue.Expanded)
        } else {
            setOf(SheetValue.Hidden, SheetValue.PartiallyExpanded, SheetValue.Expanded)
        },
    ),
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        content = content,
    )
}

// ---------------------------------------------------------------------------
// ExpressiveSnackHost（参考 BunPod expressive_snack：堆叠胶囊 + Arch 图标徽章 + 去重抖动）
// ---------------------------------------------------------------------------

data class ExpressiveSnackItem(
    val id: Long,
    val message: String,
    val icon: ImageVector?,
    val tone: ExpressiveTone,
    val durationMillis: Long,
    val shakeNonce: Int = 0,
)

@Stable
class ExpressiveSnackController {
    private var nextId = 1L
    internal val items = mutableStateListOf<ExpressiveSnackItem>()

    fun show(
        message: String,
        icon: ImageVector? = Icons.Rounded.Info,
        tone: ExpressiveTone = ExpressiveTone.INVERSE,
        durationMillis: Long = 3500L,
    ) {
        val existingIdx = items.indexOfFirst { it.message == message && it.icon == icon }
        if (existingIdx >= 0) {
            val existing = items.removeAt(existingIdx)
            items.add(existing.copy(shakeNonce = existing.shakeNonce + 1))
            return
        }
        while (items.size >= 3) {
            items.removeAt(0)
        }
        items.add(
            ExpressiveSnackItem(
                id = nextId++,
                message = message,
                icon = icon,
                tone = tone,
                durationMillis = durationMillis,
            ),
        )
    }

    fun dismiss(id: Long) {
        items.removeAll { it.id == id }
    }
}

val LocalExpressiveSnack = staticCompositionLocalOf<ExpressiveSnackController?> { null }

@Composable
fun rememberExpressiveSnackController(): ExpressiveSnackController =
    remember { ExpressiveSnackController() }

/**
 * 底部堆叠胶囊提示宿主：最新一条在前，最多堆叠 3 条，支持点击/下滑关闭与重复消息抖动。
 */
@Composable
fun ExpressiveSnackHost(
    controller: ExpressiveSnackController,
    modifier: Modifier = Modifier,
) {
    val items = controller.items
    if (items.isEmpty()) return

    val reduceMotion = rememberReduceMotion()
    val spatialSpecDp = if (reduceMotion) snap() else MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.Dp>()
    val spatialSpecFloat = if (reduceMotion) snap() else MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        items.forEachIndexed { idx, item ->
            val depthFromFront = (items.size - 1 - idx).coerceAtLeast(0)
            val targetOffsetY by animateDpAsState(
                targetValue = (-10 * depthFromFront).dp,
                animationSpec = spatialSpecDp,
                label = "snack_offset_${item.id}",
            )
            val targetScale by animateFloatAsState(
                targetValue = 1f - 0.045f * depthFromFront,
                animationSpec = spatialSpecFloat,
                label = "snack_scale_${item.id}",
            )
            val shakeX = remember(item.id) { Animatable(0f) }

            LaunchedEffect(item.id, item.shakeNonce) {
                if (item.shakeNonce > 0 && !reduceMotion) {
                    shakeX.animateTo(12f, tween(55))
                    shakeX.animateTo(-10f, tween(55))
                    shakeX.animateTo(6f, tween(55))
                    shakeX.animateTo(0f, tween(55))
                }
            }

            var resetKey by remember(item.id) { mutableLongStateOf(0L) }
            LaunchedEffect(item.id, item.shakeNonce) {
                resetKey++
                delay(item.durationMillis)
                controller.dismiss(item.id)
            }

            val (bg, fg) = expressiveToneColors(item.tone, filled = item.tone != ExpressiveTone.INVERSE)
            val badgeBg = if (item.tone == ExpressiveTone.INVERSE) {
                MaterialTheme.colorScheme.inversePrimary
            } else {
                fg.copy(alpha = 0.16f)
            }
            val badgeFg = if (item.tone == ExpressiveTone.INVERSE) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                fg
            }

            Row(
                modifier = Modifier
                    .offset { IntOffset(shakeX.value.roundToInt(), targetOffsetY.roundToPx()) }
                    .graphicsLayer {
                        scaleX = targetScale
                        scaleY = targetScale
                        alpha = (1f - 0.18f * depthFromFront).coerceAtLeast(0.55f)
                    }
                    .widthIn(max = 460.dp)
                    .shadow(elevation = 6.dp, shape = CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(bg)
                    .pointerInput(item.id) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (dragAmount > 14f) controller.dismiss(item.id)
                        }
                    }
                    .clickable { controller.dismiss(item.id) }
                    .padding(start = 8.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (item.icon != null) {
                    ExpressiveShapeBadge(
                        shape = ExpressiveShapeKind.CIRCLE,
                        size = 34.dp,
                        containerColor = badgeBg,
                        contentColor = badgeFg,
                        icon = item.icon,
                        iconFraction = 0.52f,
                    )
                    Spacer(Modifier.width(10.dp))
                } else {
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = item.message,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = fg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// ExpressiveStateView（全页 / 区域状态展示：基于官方 MaterialShapes）
// ---------------------------------------------------------------------------

enum class ExpressiveStateKind { LOADING, EMPTY, ERROR, OFFLINE, LOGIN }

@Composable
fun ExpressiveStateView(
    kind: ExpressiveStateKind,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (kind == ExpressiveStateKind.LOADING) {
            ExpressiveLoadingIndicator(
                modifier = Modifier.size(56.dp),
                contained = true,
            )
        } else {
            val (shape, tone, icon) = when (kind) {
                ExpressiveStateKind.EMPTY -> Triple(ExpressiveShapeKind.COOKIE_6, ExpressiveTone.SECONDARY, Icons.Rounded.Inbox)
                ExpressiveStateKind.ERROR -> Triple(ExpressiveShapeKind.FLOWER, ExpressiveTone.ERROR, Icons.Rounded.SyncProblem)
                ExpressiveStateKind.OFFLINE -> Triple(ExpressiveShapeKind.COOKIE_12, ExpressiveTone.NEUTRAL, Icons.Rounded.WifiOff)
                ExpressiveStateKind.LOGIN -> Triple(ExpressiveShapeKind.COOKIE_9, ExpressiveTone.PRIMARY, Icons.Rounded.Person)
                ExpressiveStateKind.LOADING -> Triple(ExpressiveShapeKind.CIRCLE, ExpressiveTone.PRIMARY, Icons.Rounded.Inbox)
            }
            ExpressiveShapeBadge(
                shape = shape,
                size = 92.dp,
                tone = tone,
                icon = icon,
                iconFraction = 0.44f,
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (!description.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (!actionText.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onAction,
                shape = CircleShape,
            ) {
                Text(actionText, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
