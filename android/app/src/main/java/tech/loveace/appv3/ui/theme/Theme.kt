package tech.loveace.appv3.ui.theme

import android.app.Activity
import android.app.Application
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.materialkolor.palettes.TonalPalette
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tech.loveace.appv3.ui.designsystem.LocalIsWideScreen
import tech.loveace.appv3.ui.designsystem.LocalWindowWidthSizeClass

/** 全局可读的深色模式状态，由 RibbonTheme 提供 */
val LocalIsDarkTheme = staticCompositionLocalOf { false }

class ThemeViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = ThemePreferences(application)

    val themeConfig = prefs.themeConfig.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeConfig()
    )

    fun setPreset(presetId: String) = viewModelScope.launch { prefs.setPreset(presetId) }
    fun setDarkMode(mode: DarkMode) = viewModelScope.launch { prefs.setDarkMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { prefs.setDynamicColor(enabled) }
    fun setCourseNotification(enabled: Boolean) = viewModelScope.launch { prefs.setCourseNotification(enabled) }
}

/**
 * 由 Material Color Utilities（HCT）从预设色相/彩度组装 ColorScheme。
 * 调色板拆分与 tone 映射对齐小程序 DESIGN.md §2.3：
 * secondary = hue+3 & chroma×0.6、tertiary = hue+50 & chroma×0.8、
 * neutral = hue+3 & 4.5、neutralVariant = hue+4 & 8。
 */
private fun schemeFromPreset(preset: ThemePreset, isDark: Boolean): ColorScheme {
    val chroma = preset.chroma
    val primary = TonalPalette.fromHueAndChroma(preset.hue, chroma)
    val secondary = TonalPalette.fromHueAndChroma(preset.hue + 3.0, minOf(13.0, chroma * 0.6))
    val tertiary = TonalPalette.fromHueAndChroma(preset.hue + 50.0, minOf(22.0, chroma * 0.8))
    val neutral = TonalPalette.fromHueAndChroma(preset.hue + 3.0, 4.5)
    val neutralVariant = TonalPalette.fromHueAndChroma(preset.hue + 4.0, 8.0)
    val error = TonalPalette.fromHueAndChroma(25.0, 84.0)

    fun tone(p: TonalPalette, t: Int) = Color(p.tone(t))

    return if (isDark) {
        darkColorScheme(
            primary = tone(primary, 80),
            onPrimary = tone(primary, 20),
            primaryContainer = tone(primary, 30),
            onPrimaryContainer = tone(primary, 90),
            secondary = tone(secondary, 80),
            onSecondary = tone(secondary, 20),
            secondaryContainer = tone(secondary, 30),
            onSecondaryContainer = tone(secondary, 90),
            tertiary = tone(tertiary, 80),
            onTertiary = tone(tertiary, 20),
            tertiaryContainer = tone(tertiary, 30),
            onTertiaryContainer = tone(tertiary, 90),
            error = tone(error, 80),
            onError = tone(error, 20),
            errorContainer = tone(error, 30),
            onErrorContainer = tone(error, 90),
            background = tone(neutral, 6),
            onBackground = tone(neutral, 90),
            surface = tone(neutral, 6),
            onSurface = tone(neutral, 90),
            surfaceVariant = tone(neutralVariant, 30),
            onSurfaceVariant = tone(neutralVariant, 80),
            outline = tone(neutralVariant, 60),
            outlineVariant = tone(neutralVariant, 30),
            surfaceDim = tone(neutral, 6),
            surfaceBright = tone(neutral, 24),
            surfaceContainerLowest = tone(neutral, 4),
            surfaceContainerLow = tone(neutral, 10),
            surfaceContainer = tone(neutral, 12),
            surfaceContainerHigh = tone(neutral, 17),
            surfaceContainerHighest = tone(neutral, 22),
            inverseSurface = tone(neutral, 90),
            inverseOnSurface = tone(neutral, 20),
            inversePrimary = tone(primary, 40),
        )
    } else {
        lightColorScheme(
            primary = tone(primary, 40),
            onPrimary = tone(primary, 100),
            primaryContainer = tone(primary, 90),
            onPrimaryContainer = tone(primary, 10),
            secondary = tone(secondary, 40),
            onSecondary = tone(secondary, 100),
            secondaryContainer = tone(secondary, 90),
            onSecondaryContainer = tone(secondary, 10),
            tertiary = tone(tertiary, 40),
            onTertiary = tone(tertiary, 100),
            tertiaryContainer = tone(tertiary, 90),
            onTertiaryContainer = tone(tertiary, 10),
            error = tone(error, 40),
            onError = tone(error, 100),
            errorContainer = tone(error, 90),
            onErrorContainer = tone(error, 10),
            background = tone(neutral, 99),
            onBackground = tone(neutral, 10),
            surface = tone(neutral, 99),
            onSurface = tone(neutral, 10),
            surfaceVariant = tone(neutralVariant, 90),
            onSurfaceVariant = tone(neutralVariant, 30),
            outline = tone(neutralVariant, 50),
            outlineVariant = tone(neutralVariant, 80),
            surfaceDim = tone(neutral, 87),
            surfaceBright = tone(neutral, 99),
            surfaceContainerLowest = tone(neutral, 100),
            surfaceContainerLow = tone(neutral, 96),
            surfaceContainer = tone(neutral, 93),
            surfaceContainerHigh = tone(neutral, 91),
            surfaceContainerHighest = tone(neutral, 88),
            inverseSurface = tone(neutral, 20),
            inverseOnSurface = tone(neutral, 95),
            inversePrimary = tone(primary, 80),
        )
    }
}

@Composable
fun RibbonTheme(
    themeViewModel: ThemeViewModel = viewModel(),
    windowWidthSizeClass: WindowWidthSizeClass? = null,
    content: @Composable () -> Unit,
) {
    val config by themeViewModel.themeConfig.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()

    val isDark = when (config.darkMode) {
        DarkMode.SYSTEM -> systemDark
        DarkMode.LIGHT -> false
        DarkMode.DARK -> true
    }

    val preset = ThemePresets.byId(config.presetId)
    val colorScheme = when {
        config.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> schemeFromPreset(preset, isDark)
    }
    val extendedColors = remember(preset, isDark) { extendedColorsFromPreset(isDark) }

    val configuration = LocalConfiguration.current
    val widthSizeClass = windowWidthSizeClass ?: when {
        configuration.screenWidthDp >= 840 -> WindowWidthSizeClass.Expanded
        configuration.screenWidthDp >= 600 -> WindowWidthSizeClass.Medium
        else -> WindowWidthSizeClass.Compact
    }
    val isWideScreen = widthSizeClass != WindowWidthSizeClass.Compact

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        shapes = AppShapes,
        typography = AppTypography,
    ) {
        CompositionLocalProvider(
            LocalExtendedColors provides extendedColors,
            LocalIsDarkTheme provides isDark,
            LocalWindowWidthSizeClass provides widthSizeClass,
            LocalIsWideScreen provides isWideScreen,
        ) {
            // 同步 window 背景色，防止深色模式切换时闪白
            val view = LocalView.current
            SideEffect {
                val window = (view.context as? Activity)?.window ?: return@SideEffect
                window.decorView.setBackgroundColor(colorScheme.surface.toArgb())
            }
            content()
        }
    }
}
