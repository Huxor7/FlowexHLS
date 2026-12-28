package com.makise.streamtie.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Shapes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.makise.streamtie.core.CornerStyle
import com.makise.streamtie.core.UiDesign

/**
 * 统一圆角令牌：全部采用 Compose 原生 CornerBasedShape，
 * 与 Material 组件、clip、background 完全兼容，避免自定义 Outline
 * 在无界测量场景下被裁成空白的问题。
 */
val LocalUiDesign = staticCompositionLocalOf { UiDesign.DEFAULT }

/** 卡片与弹窗形状，跟随「界面设计」设置实时生效。 */
fun UiDesign.cardShape(): CornerBasedShape = when (cornerStyle) {
    CornerStyle.SQUIRCLE -> RoundedCornerShape(cornerRadius.dp) // 半圆角 · 饱满圆润
    CornerStyle.ROUND -> RoundedCornerShape((cornerRadius * 0.6f).dp.coerceAtLeast(6.dp))
    CornerStyle.CAPSULE -> RoundedCornerShape(50)
    CornerStyle.SHARP -> RoundedCornerShape(0.dp)
}

/** 图标与按钮容器形状，与卡片保持同一视觉语言。 */
fun UiDesign.iconShape(): CornerBasedShape = when (cornerStyle) {
    CornerStyle.SQUIRCLE -> RoundedCornerShape((cornerRadius * 0.65f).dp.coerceAtLeast(10.dp))
    CornerStyle.ROUND -> RoundedCornerShape((cornerRadius * 0.45f).dp.coerceAtLeast(6.dp))
    CornerStyle.CAPSULE -> CircleShape
    CornerStyle.SHARP -> RoundedCornerShape(0.dp)
}

/** 小控件形状（标签、条目等）。 */
fun UiDesign.smallShape(): CornerBasedShape = when (cornerStyle) {
    CornerStyle.SQUIRCLE -> RoundedCornerShape((cornerRadius * 0.45f).dp.coerceAtLeast(8.dp))
    CornerStyle.ROUND -> RoundedCornerShape((cornerRadius * 0.3f).dp.coerceAtLeast(4.dp))
    CornerStyle.CAPSULE -> RoundedCornerShape(50)
    CornerStyle.SHARP -> RoundedCornerShape(0.dp)
}

val CapsuleShape = RoundedCornerShape(50)

fun shapesFor(design: UiDesign) = Shapes(
    small = design.smallShape(),
    medium = design.iconShape(),
    large = design.cardShape(),
)
