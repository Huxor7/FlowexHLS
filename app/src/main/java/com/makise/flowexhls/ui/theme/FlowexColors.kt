package com.makise.flowexhls.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * FlowexHLS 统一语义色板：所有页面、列表行、卡片、弹窗与悬浮导航栏都从这里读取，
 * 在原生 Material 3 ColorScheme 之上提供一层低对比度、柔和层次的派生色。
 */
@Immutable
data class FlowexColors(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val background: Color,
    val surface: Color,
    val card: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val onCard: Color,
    val onCardSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val onAccentSoft: Color,
    val progressTrack: Color,
    val outline: Color,
    val divider: Color,
    val error: Color,
    val onError: Color,
    val errorSoft: Color,
    val onErrorSoft: Color,
    val success: Color,
    val shadow: Color,
    val scrim: Color,
    val sheet: Color,
    val navContainer: Color,
    val navSelected: Color,
    val onNavSelected: Color,
)

val LocalFlowexColors = staticCompositionLocalOf {
    FlowexColors(
        isDark = false,
        isAmoled = false,
        background = Color(0xFFFDFBFF),
        surface = Color(0xFFFDFBFF),
        card = Color(0xFFF4F1F8),
        cardElevated = Color(0xFFECE7F2),
        cardBorder = Color(0xFFD8D2E2),
        onCard = Color(0xFF1D1A25),
        onCardSecondary = Color(0xFF5C5767),
        accent = Color(0xFF5B5BD6),
        onAccent = Color.White,
        accentSoft = Color(0xFFE4E1FF),
        onAccentSoft = Color(0xFF1B1A4A),
        progressTrack = Color(0xFFE2DDEB),
        outline = Color(0xFF8A8496),
        divider = Color(0xFFDDD8E4),
        error = Color(0xFFBA1A1A),
        onError = Color.White,
        errorSoft = Color(0xFFFFDAD6),
        onErrorSoft = Color(0xFF410002),
        success = Color(0xFF2E7D5B),
        shadow = Color(0x1A000000),
        scrim = Color(0x99000000),
        sheet = Color(0xFFF4F1F8),
        navContainer = Color(0xFFE9E4F0),
        navSelected = Color(0xFFD9E5FF),
        onNavSelected = Color(0xFF0A254F),
    )
}
