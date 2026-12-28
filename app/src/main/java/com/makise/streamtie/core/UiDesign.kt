package com.makise.streamtie.core

/** 圆角风格：半圆角（连续曲率超椭圆）为默认，与图标和 UI 的统一视觉语言一致。 */
enum class CornerStyle {
    SQUIRCLE, // 半圆角 · 连续曲率（超椭圆）
    ROUND,    // 标准圆弧圆角
    CAPSULE,  // 胶囊
    SHARP,    // 直角
}

enum class FontChoice {
    SYSTEM,   // 系统默认
    SANS,     // 无衬线
    SERIF,    // 衬线
    MONO,     // 等宽
}

/** 液态玻璃质量：低档位在滑动时显著降低 GPU 采样开销。 */
enum class GlassQuality {
    FULL, // 完整 SDF 折射 + 模糊
    LITE, // 轻量模糊，关闭 SDF 折射（默认，兼顾观感与帧率）
    OFF,  // 纯半透明，最高滑动帧率
}

data class UiDesign(
    val cornerStyle: CornerStyle = CornerStyle.SQUIRCLE,
    val cornerRadius: Int = 20,
    val fontScale: Float = 1f,
    val fontChoice: FontChoice = FontChoice.SYSTEM,
    val refreshRate: Int = 0, // 0 = 跟随系统
    val animationSpeed: Float = 1f,
    val glassQuality: GlassQuality = GlassQuality.LITE,
) {
    val supportedRefreshRates: List<Int>
        get() = listOf(0, 60, 90, 120, 144)

    companion object {
        val DEFAULT = UiDesign()
    }
}
