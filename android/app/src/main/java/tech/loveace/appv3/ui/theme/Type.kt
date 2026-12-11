package tech.loveace.appv3.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val AppTypography = Typography(
    displayLarge = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Normal, lineHeight = 50.sp, letterSpacing = (-0.25).sp, fontFeatureSettings = "tnum"),
    displayMedium = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Normal, lineHeight = 42.sp, fontFeatureSettings = "tnum"),
    displaySmall = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Normal, lineHeight = 34.sp, fontFeatureSettings = "tnum"),
    headlineLarge = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold, lineHeight = 32.sp, letterSpacing = (-0.25).sp),
    headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, lineHeight = 25.sp, letterSpacing = (-0.15).sp),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    titleMedium = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp, letterSpacing = 0.2.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.5.sp, letterSpacing = 0.2.sp),
    bodySmall = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Normal, lineHeight = 16.sp, letterSpacing = 0.25.sp),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, lineHeight = 15.sp, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 14.sp, letterSpacing = 0.3.sp),
    displayLargeEmphasized = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 48.sp, letterSpacing = (-0.8).sp, fontFeatureSettings = "tnum"),
    displayMediumEmphasized = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 40.sp, letterSpacing = (-0.6).sp, fontFeatureSettings = "tnum"),
    displaySmallEmphasized = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 33.sp, letterSpacing = (-0.4).sp, fontFeatureSettings = "tnum"),
    headlineLargeEmphasized = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 31.sp, letterSpacing = (-0.3).sp),
    headlineMediumEmphasized = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 27.sp, letterSpacing = (-0.25).sp),
    headlineSmallEmphasized = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp, letterSpacing = (-0.2).sp),
    titleLargeEmphasized = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp, letterSpacing = (-0.15).sp),
    titleMediumEmphasized = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    titleSmallEmphasized = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp, letterSpacing = 0.15.sp),
    bodyLargeEmphasized = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp, letterSpacing = 0.2.sp),
    bodyMediumEmphasized = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 18.5.sp, letterSpacing = 0.2.sp),
    bodySmallEmphasized = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp, letterSpacing = 0.25.sp),
    labelLargeEmphasized = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp, letterSpacing = 0.1.sp),
    labelMediumEmphasized = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 15.sp, letterSpacing = 0.3.sp),
    labelSmallEmphasized = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Bold, lineHeight = 14.sp, letterSpacing = 0.3.sp),
)

/**
 * M3E 重数字样式：统计数字、绩点、余额、电量、倒计时统一使用等宽数字（tnum）+ 800 字重。
 */
object RibbonNumeric {
    val XL = TextStyle(fontSize = 42.sp, fontWeight = FontWeight(800), lineHeight = 46.sp, letterSpacing = (-1.0).sp, fontFeatureSettings = "tnum")
    val Large = TextStyle(fontSize = 24.sp, fontWeight = FontWeight(800), lineHeight = 28.sp, letterSpacing = (-0.4).sp, fontFeatureSettings = "tnum")
    val Medium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight(800), lineHeight = 21.sp, letterSpacing = (-0.15).sp, fontFeatureSettings = "tnum")
    val Caption = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight(700), lineHeight = 14.sp, letterSpacing = 0.3.sp)
}
