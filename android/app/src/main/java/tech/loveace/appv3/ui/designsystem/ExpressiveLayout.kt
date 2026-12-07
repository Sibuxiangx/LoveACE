package tech.loveace.appv3.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 当前窗口宽度分级，由 MainActivity / RibbonTheme 注入。 */
val LocalWindowWidthSizeClass = staticCompositionLocalOf { WindowWidthSizeClass.Compact }

/** Medium (>=600dp) 或 Expanded (>=840dp) 均进入宽屏自适应模式（涵盖横屏手机、折叠屏展开与平板）。 */
val LocalIsWideScreen = staticCompositionLocalOf { false }

/** 单栏页面宽屏可读宽度居中容器，避免在大屏设备上被无限拉宽。 */
@Composable
fun ReadableContentBox(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 760.dp,
    contentAlignment: Alignment = Alignment.TopCenter,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = contentAlignment,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxWidth),
            content = content,
        )
    }
}

/**
 * 响应式双栏布局原语：
 * - 宽屏（[LocalIsWideScreen] == true）下左右双栏展示，支持自定义权重与间距；
 * - 窄屏下自动退化为纵向单栏堆叠，避免维护两套重复页面代码。
 */
@Composable
fun AdaptiveTwoPane(
    modifier: Modifier = Modifier,
    leftWeight: Float = 0.42f,
    rightWeight: Float = 0.58f,
    horizontalGap: Dp = 20.dp,
    verticalGap: Dp = 16.dp,
    isWide: Boolean = LocalIsWideScreen.current,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
) {
    if (isWide) {
        Row(
            modifier = modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(horizontalGap),
        ) {
            Box(
                modifier = Modifier
                    .weight(leftWeight)
                    .fillMaxHeight(),
            ) {
                first()
            }
            Box(
                modifier = Modifier
                    .weight(rightWeight)
                    .fillMaxHeight(),
            ) {
                second()
            }
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(verticalGap),
        ) {
            first()
            second()
        }
    }
}

/** 列表底部防遮挡留白：窄屏留出浮动导航栏高度，宽屏留适度呼吸空间。 */
@Composable
fun expressiveListBottomPadding(hasBottomNav: Boolean = false): Dp {
    val wide = LocalIsWideScreen.current
    return when {
        hasBottomNav && !wide -> 108.dp
        else -> 28.dp
    }
}
