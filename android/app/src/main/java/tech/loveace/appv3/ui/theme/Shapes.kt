package tech.loveace.appv3.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.compose.material3.toShape

/**
 * M3E 1.5 圆角层级：
 * - small/medium 用于标签、输入、小按钮
 * - large/extraLarge 用于常规卡片与分组容器
 * - extraLargeIncreased / extraExtraLarge 用于 Hero 卡、弹窗与 Sheet
 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
    largeIncreased = RoundedCornerShape(28.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(40.dp),
)

/**
 * 基于官方 M3E [MaterialShapes] 的语义形状索引。
 * 相邻徽章挑选不同形系以形成活力对比，状态页采用固定形状语义。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
enum class ExpressiveShapeKind {
    CIRCLE,
    SQUARE,
    SLANTED,
    ARCH,
    PILL,
    OVAL,
    COOKIE_4,
    COOKIE_6,
    COOKIE_7,
    COOKIE_9,
    COOKIE_12,
    CLOVER_4,
    CLOVER_8,
    FLOWER,
    SOFT_BURST,
    SUNNY,
    PUFFY,
    BUN,
    HEART,
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun ExpressiveShapeKind.toPolygon(): RoundedPolygon = when (this) {
    ExpressiveShapeKind.CIRCLE -> MaterialShapes.Circle
    ExpressiveShapeKind.SQUARE -> MaterialShapes.Square
    ExpressiveShapeKind.SLANTED -> MaterialShapes.Slanted
    ExpressiveShapeKind.ARCH -> MaterialShapes.Arch
    ExpressiveShapeKind.PILL -> MaterialShapes.Pill
    ExpressiveShapeKind.OVAL -> MaterialShapes.Oval
    ExpressiveShapeKind.COOKIE_4 -> MaterialShapes.Cookie4Sided
    ExpressiveShapeKind.COOKIE_6 -> MaterialShapes.Cookie6Sided
    ExpressiveShapeKind.COOKIE_7 -> MaterialShapes.Cookie7Sided
    ExpressiveShapeKind.COOKIE_9 -> MaterialShapes.Cookie9Sided
    ExpressiveShapeKind.COOKIE_12 -> MaterialShapes.Cookie12Sided
    ExpressiveShapeKind.CLOVER_4 -> MaterialShapes.Clover4Leaf
    ExpressiveShapeKind.CLOVER_8 -> MaterialShapes.Clover8Leaf
    ExpressiveShapeKind.FLOWER -> MaterialShapes.Flower
    ExpressiveShapeKind.SOFT_BURST -> MaterialShapes.SoftBurst
    ExpressiveShapeKind.SUNNY -> MaterialShapes.Sunny
    ExpressiveShapeKind.PUFFY -> MaterialShapes.Puffy
    ExpressiveShapeKind.BUN -> MaterialShapes.Bun
    ExpressiveShapeKind.HEART -> MaterialShapes.Heart
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveShapeKind.asComposeShape(startAngle: Int = 0): Shape =
    toPolygon().toShape(startAngle = startAngle)
