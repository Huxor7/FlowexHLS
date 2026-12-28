package com.makise.streamtie.ui.theme

import android.app.WallpaperManager
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.LocalContentColor
import androidx.compose.material.MaterialTheme
import androidx.compose.material.darkColors
import androidx.compose.material.lightColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.makise.streamtie.core.AppSettings
import com.makise.streamtie.core.ThemeMode

val LocalExtendedColors = staticCompositionLocalOf {
    ExtendedColors(
        isDark = false,
        isAmoled = false,
        surfaceContainer = Color(0xFFF3F5F9),
        surfaceContainerHigh = Color(0xFFE9ECF2),
        surfaceContainerLowest = Color.White,
        onSurfaceVariant = Color(0xFF5F6673),
        outline = Color(0xFFC7CDD8),
        primaryContainer = Color(0xFFD9E5FF),
        onPrimaryContainer = Color(0xFF0A254F),
        secondaryContainer = Color(0xFFE3EEFF),
        onSecondaryContainer = Color(0xFF12315F),
        tertiary = Color(0xFF7A5FA8),
        glassTint = Color(0x66FFFFFF),
    )
}

/** Material 2 组件基座 + MaterialKolor (Material You / M3 HCT) 动态配色 + 界面设计令牌 */
@Composable
fun StreamTieTheme(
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

    // 壁纸取色属于跨进程调用，按开关缓存，避免每次重组（如滑动进度更新）重复查询
    val wallpaperSeed = remember(settings.dynamicColor) {
        if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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
    // HCT 调色板生成开销较高，仅在种子色、明暗或风格变化时重算
    val scheme = remember(seed, isDark, isAmoled, style) {
        dynamicColorScheme(
            seedColor = seed,
            isDark = isDark,
            isAmoled = isAmoled && isDark,
            style = style,
        )
    }

    val colors = if (isDark) {
        darkColors(
            primary = scheme.primary,
            primaryVariant = scheme.primaryContainer,
            secondary = scheme.tertiary,
            secondaryVariant = scheme.tertiaryContainer,
            background = scheme.background,
            surface = scheme.surface,
            error = scheme.error,
            onPrimary = scheme.onPrimary,
            onSecondary = scheme.onTertiary,
            onBackground = scheme.onBackground,
            onSurface = scheme.onSurface,
            onError = scheme.onError,
        )
    } else {
        lightColors(
            primary = scheme.primary,
            primaryVariant = scheme.primaryContainer,
            secondary = scheme.tertiary,
            secondaryVariant = scheme.tertiaryContainer,
            background = scheme.background,
            surface = scheme.surface,
            error = scheme.error,
            onPrimary = scheme.onPrimary,
            onSecondary = scheme.onTertiary,
            onBackground = scheme.onBackground,
            onSurface = scheme.onSurface,
            onError = scheme.onError,
        )
    }

    val density = LocalDensity.current
    val scaledDensity = Density(density.density, density.fontScale * design.fontScale)

    CompositionLocalProvider(
        LocalExtendedColors provides ExtendedColors(
            isDark = isDark,
            isAmoled = isAmoled,
            surfaceContainer = scheme.surfaceContainer,
            surfaceContainerHigh = scheme.surfaceContainerHigh,
            surfaceContainerLowest = scheme.surfaceContainerLowest,
            onSurfaceVariant = scheme.onSurfaceVariant,
            outline = scheme.outline,
            primaryContainer = scheme.primaryContainer,
            onPrimaryContainer = scheme.onPrimaryContainer,
            secondaryContainer = scheme.secondaryContainer,
            onSecondaryContainer = scheme.onSecondaryContainer,
            tertiary = scheme.tertiary,
            glassTint = if (isDark) Color(0x4D1E293B) else Color(0x66FFFFFF),
        ),
        LocalUiDesign provides design,
        LocalDensity provides scaledDensity,
        LocalContentColor provides colors.onBackground,
    ) {
        MaterialTheme(
            colors = colors,
            typography = typographyFor(design.fontChoice),
            shapes = shapesFor(design),
            content = content,
        )
    }
}
