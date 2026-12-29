package com.makise.flowexhls.core

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.makise.flowexhls.ui.theme.LocalUiDesign
import kotlin.math.roundToInt

/**
 * 全局动效令牌：统一 EaseOutCubic 插值器与 250–350ms 标准基准时长。
 * 同时遵循系统「动画缩放」设置与「界面设计 → 动效速度」；四档速度对应不同倍率与时长说明。
 */
object MotionTokens {
    /** EaseOutCubic：起步柔和、收尾平稳，无过冲，适合页面、列表、弹窗与选中态切换。 */
    val EaseOutCubic = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)

    val EaseGentle = EaseOutCubic
    val EaseExit = EaseOutCubic
    val EasingEmphasized = EaseOutCubic
    val EasingStandard = EaseOutCubic

    /** 1x（标准）倍速基准时长（毫秒），常规过渡落在 250–350ms 区间。 */
    const val DurationShort = 250
    const val DurationStandard = 280
    const val DurationSheet = 280
    const val DurationPage = 300
    const val DurationEntrance = 320
    const val DurationProgress = 300
    const val DurationExit = 250

    /** 仅用于按压缩放的极短反馈，避免手感发黏。 */
    const val DurationPressDown = 90

    /** 列表交错入场：每项递增延迟与最大参与错开的条目数。 */
    const val StaggerStep = 36
    const val StaggerMaxIndex = 7

    /** 动效速度四档：倍速越大，实际动画时长越短。 */
    const val SLOW_SPEED = 0.75f
    const val STANDARD_SPEED = 1f
    const val FAST_SPEED = 1.5f
    const val INSTANT_SPEED = 2f

    val speedOptions: List<Pair<Float, String>> = listOf(
        SLOW_SPEED to "柔和",
        STANDARD_SPEED to "标准",
        FAST_SPEED to "轻快",
        INSTANT_SPEED to "极速",
    )

    /** 每档动画的实际时长范围说明，与 [scaled] 的倍速计算保持一致。 */
    fun speedDescription(speed: Float): String {
        val safe = speed.coerceIn(0.5f, 2.5f)
        val minMs = (DurationShort / safe).roundToInt()
        val maxMs = (DurationEntrance / safe).roundToInt()
        val feel = when {
            safe <= 0.8f -> "从容舒缓，过渡最柔"
            safe <= 1.1f -> "均衡自然，推荐日常使用"
            safe <= 1.7f -> "响应利落，切换更跟手"
            else -> "几乎即时，弱化过渡"
        }
        return "EaseOutCubic · 约 $minMs–$maxMs ms，$feel"
    }

    @Composable
    fun scaled(baseMillis: Int): Int {
        val context = LocalContext.current
        val systemScale = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f).coerceIn(0f, 2f)
        val userSpeed = LocalUiDesign.current.animationSpeed.coerceIn(0.5f, 2.5f)
        return (baseMillis * systemScale / userSpeed).toInt().coerceAtLeast(1)
    }

    @Composable
    fun <T> standard(duration: Int = DurationStandard): TweenSpec<T> =
        tween(durationMillis = scaled(duration), easing = EaseOutCubic)

    @Composable
    fun <T> gentle(duration: Int = DurationStandard): TweenSpec<T> =
        tween(durationMillis = scaled(duration), easing = EaseOutCubic)

    @Composable
    fun <T> enter(duration: Int = DurationEntrance): TweenSpec<T> =
        tween(durationMillis = scaled(duration), easing = EaseOutCubic)

    @Composable
    fun <T> exit(duration: Int = DurationExit): TweenSpec<T> =
        tween(durationMillis = scaled(duration), easing = EaseOutCubic)

    @Composable
    fun <T> sheet(duration: Int = DurationSheet): TweenSpec<T> =
        tween(durationMillis = scaled(duration), easing = EaseOutCubic)
}
