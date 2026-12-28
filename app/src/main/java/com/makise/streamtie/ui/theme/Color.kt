package com.makise.streamtie.ui.theme

import androidx.compose.ui.graphics.Color

/** 与 FluxTie 一致的 14 套预置种子色 */
val SeedColors: List<Pair<String, Color>> = listOf(
    "钴蓝" to Color(0xFF5B8FE6),
    "靛青" to Color(0xFF4F6CBD),
    "群青" to Color(0xFF3B5BDB),
    "天青" to Color(0xFF0CA678),
    "松绿" to Color(0xFF2F9E44),
    "琥珀" to Color(0xFFE67700),
    "赤陶" to Color(0xFFE8590C),
    "绯红" to Color(0xFFE03131),
    "玫红" to Color(0xFFD6336C),
    "紫罗兰" to Color(0xFF7048E8),
    "鸢尾" to Color(0xFF9C36B5),
    "青灰" to Color(0xFF495057),
    "茶棕" to Color(0xFF9C6644),
    "深海" to Color(0xFF1864AB),
)

val PaletteStyles: List<Pair<String, String>> = listOf(
    "TonalSpot" to "色调焦点",
    "Neutral" to "中性",
    "Vibrant" to "鲜明",
    "Expressive" to "表现力",
    "HighContrast" to "高对比",
    "Fidelity" to "保真",
    "Content" to "内容",
    "Rainbow" to "虹彩",
    "FruitSalad" to "缤纷",
)

data class ExtendedColors(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerLowest: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val glassTint: Color,
)
