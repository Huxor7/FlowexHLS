package com.makise.xixia.ui.theme

import android.app.WallpaperManager
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.makise.xixia.core.AppSettings
import com.makise.xixia.core.ThemeMode

/** 原生 Material 3 主题：Material You 动态取色 + 浅色 / 深色 / AMOLED 纯黑。 */
@Composable
fun XixiaTheme(
    settings: AppSettings,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val isDark = settings.themeMode == ThemeMode.DARK ||
        settings.themeMode == ThemeMode.AMOLED ||
        (settings.themeMode == ThemeMode.SYSTEM && systemDark)
    val isAmoled = settings.themeMode == ThemeMode.AMOLED
    val design = settings.ui

    // 壁纸主色属于跨进程调用，按开关缓存，避免高频重组重复查询
    val wallpaperSeed = remember(settings.dynamicColor) {
        // getWallpaperColors 需要 API 27+，Android 8.0 上直接回退到自定义种子色
        if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            runCatching {
                WallpaperManager.getInstance(context)
                    .getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                    ?.primaryColor?.toArgb()?.let { Color(it) }
            }.getOrNull()
        } else null
    }
    val seed = wallpaperSeed ?: Color(settings.seedColor)
    val style = runCatching { PaletteStyle.valueOf(settings.paletteStyle) }
        .getOrDefault(PaletteStyle.TonalSpot)

    // Material You：Android 12+ 优先使用系统原生动态配色；其余情况由 MaterialKolor 按 HCT 从种子色生成 M3 ColorScheme
    val scheme: ColorScheme = remember(settings.dynamicColor, seed, isDark, isAmoled, style, context) {
        val systemDynamic: ColorScheme? = if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }.getOrNull()
        } else null
        val base: ColorScheme = systemDynamic ?: dynamicColorScheme(
            seedColor = seed,
            isDark = isDark,
            isAmoled = isAmoled && isDark,
            style = style,
        )
        if (isAmoled && isDark) {
            base.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF0A0A0C),
                surfaceContainer = Color(0xFF101012),
                surfaceContainerHigh = Color(0xFF17171A),
                surfaceContainerHighest = Color(0xFF1F1F23),
            )
        } else base
    }

    val streamColors = remember(scheme, isDark, isAmoled) {
        buildXixiaColors(scheme, isDark, isAmoled)
    }
    val density = LocalDensity.current
    val scale = design.uiScale.coerceIn(0.8f, 1.3f)
    val scaledDensity = Density(
        density.density * scale,
        density.fontScale * design.fontScale * scale,
    )

    CompositionLocalProvider(
        LocalXixiaColors provides streamColors,
        LocalUiDesign provides design,
        LocalDensity provides scaledDensity,
        LocalContentColor provides scheme.onSurface,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typographyFor(design.fontChoice),
            shapes = shapesFor(design),
            content = content,
        )
    }
}

/** 统一的低对比度表面与语义色，全部由 M3 ColorScheme 派生。 */
private fun buildXixiaColors(
    scheme: ColorScheme,
    isDark: Boolean,
    isAmoled: Boolean,
): XixiaColors = XixiaColors(
    isDark = isDark,
    isAmoled = isAmoled && isDark,
    background = scheme.background,
    surface = scheme.surface,
    card = scheme.surfaceContainerLow,
    cardElevated = scheme.surfaceContainer,
    cardBorder = scheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.55f),
    onCard = scheme.onSurface,
    onCardSecondary = scheme.onSurfaceVariant,
    accent = scheme.primary,
    onAccent = scheme.onPrimary,
    accentSoft = scheme.primaryContainer,
    onAccentSoft = scheme.onPrimaryContainer,
    progressTrack = scheme.surfaceContainerHighest,
    outline = scheme.outline,
    divider = scheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.45f),
    error = scheme.error,
    onError = scheme.onError,
    errorSoft = scheme.errorContainer,
    onErrorSoft = scheme.onErrorContainer,
    success = if (isDark) scheme.primaryContainer else scheme.primary,
    shadow = if (isDark) Color.Black.copy(alpha = 0.42f) else Color.Black.copy(alpha = 0.10f),
    scrim = Color.Black,
    sheet = scheme.surfaceContainerLow,
    navContainer = scheme.surfaceContainerHigh,
    navSelected = scheme.primaryContainer,
    onNavSelected = scheme.onPrimaryContainer,
)
