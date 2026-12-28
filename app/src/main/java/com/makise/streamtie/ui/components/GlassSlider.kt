package com.makise.streamtie.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.makise.streamtie.ui.theme.LocalExtendedColors
import kotlin.math.roundToInt

/**
 * 绝对定位滑块：手指按下的位置立即对应滑块值，拖动时滑块严格跟随手指，
 * 而不是按相对位移滚动；取整在内部完成，配合 onValueChangeFinished 只在松手时持久化。
 */
@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val ext = LocalExtendedColors.current
    val primary = MaterialTheme.colors.primary
    val inactiveTrack = if (ext.isDark) ext.surfaceContainerHigh else ext.outline.copy(alpha = 0.45f)
    val thumbInner = if (ext.isDark) ext.surfaceContainerLowest else Color.White

    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val thumbRadius = 11.dp
    val trackHeight = 6.dp
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val density = LocalDensity.current

    fun snap(raw: Float): Float {
        val fraction = ((raw - valueRange.start) / span).coerceIn(0f, 1f)
        if (steps <= 0) return valueRange.start + fraction * span
        val segments = steps + 1
        val snapped = (fraction * segments).roundToInt().coerceIn(0, segments) / segments.toFloat()
        return valueRange.start + snapped * span
    }

    fun toFraction(v: Float): Float = ((v - valueRange.start) / span).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(latestValue, valueRange, steps)
                setProgress { target ->
                    latestOnChange(snap(target))
                    latestOnFinished?.invoke()
                    true
                }
            }
            .pointerInput(valueRange, steps) {
                val radiusPx = with(density) { thumbRadius.toPx() }
                fun valueAt(x: Float): Float {
                    val usable = (size.width - 2f * radiusPx).coerceAtLeast(1f)
                    val fraction = ((x - radiusPx) / usable).coerceIn(0f, 1f)
                    return snap(valueRange.start + fraction * span)
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // 按下即定位到手指所在位置
                    latestOnChange(valueAt(down.position.x))
                    down.consume()
                    drag(down.id) { change ->
                        latestOnChange(valueAt(change.position.x))
                        change.consume()
                    }
                    latestOnFinished?.invoke()
                }
            },
    ) {
        val fraction = toFraction(value)
        Canvas(Modifier.fillMaxSize()) {
            val radius = thumbRadius.toPx()
            val trackH = trackHeight.toPx()
            val centerY = size.height / 2f
            val startX = radius
            val endX = (size.width - radius).coerceAtLeast(startX + 1f)
            val thumbX = startX + (endX - startX) * fraction

            drawRoundRect(
                color = inactiveTrack,
                topLeft = Offset(startX, centerY - trackH / 2f),
                size = Size(endX - startX, trackH),
                cornerRadius = CornerRadius(trackH / 2f),
            )
            if (thumbX > startX + 0.5f) {
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(startX, centerY - trackH / 2f),
                    size = Size(thumbX - startX, trackH),
                    cornerRadius = CornerRadius(trackH / 2f),
                )
            }
            drawCircle(color = primary, radius = radius, center = Offset(thumbX, centerY))
            drawCircle(color = thumbInner, radius = radius * 0.4f, center = Offset(thumbX, centerY))
        }
    }
}
