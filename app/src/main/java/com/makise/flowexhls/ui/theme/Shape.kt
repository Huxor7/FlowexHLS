package com.makise.flowexhls.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.makise.flowexhls.core.LOCKED_CORNER_RADIUS_DP
import com.makise.flowexhls.core.UiDesign

/** 全局界面设计令牌（由主题注入）。 */
val LocalUiDesign = staticCompositionLocalOf { UiDesign.DEFAULT }

/** 代码层统一锁定的半圆角 30dp 形状，全应用卡片、容器与控件共用。 */
val LockedSquircleShape: CornerBasedShape = RoundedCornerShape(LOCKED_CORNER_RADIUS_DP.dp)

fun UiDesign.cardShape(): CornerBasedShape = LockedSquircleShape

fun UiDesign.iconShape(): CornerBasedShape = LockedSquircleShape

fun UiDesign.smallShape(): CornerBasedShape = LockedSquircleShape

val CapsuleShape = RoundedCornerShape(50)

fun shapesFor(design: UiDesign) = Shapes(
    extraSmall = design.smallShape(),
    small = design.smallShape(),
    medium = design.iconShape(),
    large = design.cardShape(),
    extraLarge = design.cardShape(),
)
