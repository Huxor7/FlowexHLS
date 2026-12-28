package com.makise.streamtie.core

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import com.makise.streamtie.ui.theme.LocalUiDesign

/** 与 FluxTie 一致的统一动效令牌，时长与弹性随「界面设计」的动画速度缩放 */
object MotionTokens {
    val EasingEmphasized = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val EasingStandard = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    const val DurationShort = 180
    const val DurationMedium = 300
    const val DurationLong = 420

    @Composable
    fun <T> standard(duration: Int = DurationMedium): TweenSpec<T> {
        val speed = LocalUiDesign.current.animationSpeed
        return tween(durationMillis = (duration / speed).toInt().coerceAtLeast(1), easing = EasingStandard)
    }

    @Composable
    fun <T> emphasized(duration: Int = DurationLong): TweenSpec<T> {
        val speed = LocalUiDesign.current.animationSpeed
        return tween(durationMillis = (duration / speed).toInt().coerceAtLeast(1), easing = EasingEmphasized)
    }

    @Composable
    fun <T> spring(stiffness: Float = Spring.StiffnessMediumLow): SpringSpec<T> {
        val speed = LocalUiDesign.current.animationSpeed
        return SpringSpec(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = stiffness * speed,
        )
    }

    val DockSpring = SpringSpec<Dp>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium,
    )
}
