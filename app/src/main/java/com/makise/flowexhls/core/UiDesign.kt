package com.makise.flowexhls.core

/** 圆角风格在代码层统一锁定为「半圆角 30dp」，不再提供用户设置项。 */
const val LOCKED_CORNER_RADIUS_DP = 30

enum class FontChoice {
    SYSTEM,   // 系统默认
    SANS,     // 无衬线
    SERIF,    // 衬线
    MONO,     // 等宽
}

data class UiDesign(
    val fontScale: Float = 1f,
    val fontChoice: FontChoice = FontChoice.SYSTEM,
    val refreshRate: Int = 0, // 0 = 跟随系统
    val animationSpeed: Float = 1f,
) {
    val supportedRefreshRates: List<Int>
        get() = listOf(0, 60, 90, 120, 144)

    companion object {
        val DEFAULT = UiDesign()
    }
}
