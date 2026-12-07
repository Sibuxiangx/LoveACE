package tech.loveace.appv3.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val AppTypography = Typography(
    displayLarge = TextStyle(fontSize = 57.sp, fontWeight = FontWeight.Normal, lineHeight = 64.sp, letterSpacing = (-0.25).sp, fontFeatureSettings = "tnum"),
    displayMedium = TextStyle(fontSize = 45.sp, fontWeight = FontWeight.Normal, lineHeight = 52.sp, fontFeatureSettings = "tnum"),
    displaySmall = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Normal, lineHeight = 44.sp, fontFeatureSettings = "tnum"),
    headlineLarge = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.SemiBold, lineHeight = 40.sp, letterSpacing = (-0.25).sp),
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold, lineHeight = 36.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 32.sp, letterSpacing = (-0.15).sp),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp, letterSpacing = 0.15.sp),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal, lineHeight = 24.sp, letterSpacing = 0.25.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp, letterSpacing = 0.25.sp),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 16.sp, letterSpacing = 0.3.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    displayLargeEmphasized = TextStyle(fontSize = 57.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 62.sp, letterSpacing = (-1.0).sp, fontFeatureSettings = "tnum"),
    displayMediumEmphasized = TextStyle(fontSize = 45.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 50.sp, letterSpacing = (-0.75).sp, fontFeatureSettings = "tnum"),
    displaySmallEmphasized = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Bold, lineHeight = 42.sp, letterSpacing = (-0.5).sp, fontFeatureSettings = "tnum"),
    headlineLargeEmphasized = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp, letterSpacing = (-0.4).sp),
    headlineMediumEmphasized = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp, letterSpacing = (-0.3).sp),
    headlineSmallEmphasized = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp, letterSpacing = (-0.25).sp),
    titleLargeEmphasized = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp, letterSpacing = (-0.2).sp),
    titleMediumEmphasized = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 22.sp, letterSpacing = 0.1.sp),
    titleSmallEmphasized = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp, letterSpacing = 0.2.sp),
    bodyLargeEmphasized = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 24.sp, letterSpacing = 0.25.sp),
    bodyMediumEmphasized = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp, letterSpacing = 0.2.sp),
    bodySmallEmphasized = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp, letterSpacing = 0.3.sp),
    labelLargeEmphasized = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelMediumEmphasized = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    labelSmallEmphasized = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 16.sp, letterSpacing = 0.4.sp),
)

/**
 * M3E 重数字样式：统计数字、绩点、余额、电量、倒计时统一使用等宽数字（tnum）+ 800 字重。
 */
object RibbonNumeric {
    val XL = TextStyle(fontSize = 54.sp, fontWeight = FontWeight(800), lineHeight = 58.sp, letterSpacing = (-1.2).sp, fontFeatureSettings = "tnum")
    val Large = TextStyle(fontSize = 30.sp, fontWeight = FontWeight(800), lineHeight = 34.sp, letterSpacing = (-0.6).sp, fontFeatureSettings = "tnum")
    val Medium = TextStyle(fontSize = 20.sp, fontWeight = FontWeight(800), lineHeight = 24.sp, letterSpacing = (-0.2).sp, fontFeatureSettings = "tnum")
    val Caption = TextStyle(fontSize = 11.sp, fontWeight = FontWeight(700), lineHeight = 14.sp, letterSpacing = 0.4.sp)
}
