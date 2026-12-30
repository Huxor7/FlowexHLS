package com.makise.flowexhls.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makise.flowexhls.core.MotionTokens
import com.makise.flowexhls.ui.theme.Dimens
import com.makise.flowexhls.ui.theme.LocalFlowexColors
import com.makise.flowexhls.ui.theme.LocalUiDesign
import com.makise.flowexhls.ui.theme.cardShape
import kotlinx.coroutines.delay

/**
 * 列表 / 卡片交错入场：淡入 + 小幅上移 + 极轻缩放。
 * EaseOutCubic、320ms，按 [index] 阶梯错开，系统关闭动画时直接落到终态。
 */
@Composable
fun Modifier.staggeredEntrance(
    index: Int = 0,
    lift: Dp = 12.dp,
    initialScale: Float = 0.985f,
): Modifier {
    val progress = remember { Animatable(0f) }
    val delayStepMs = MotionTokens.scaled(MotionTokens.StaggerStep)
    val enterMs = MotionTokens.scaled(MotionTokens.DurationEntrance)
    LaunchedEffect(Unit) {
        val motionScale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (motionScale == 0f) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        val delayMs = index.coerceIn(0, MotionTokens.StaggerMaxIndex) * delayStepMs
        if (delayMs > 0) delay(delayMs.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = enterMs,
                easing = MotionTokens.EaseOutCubic,
            ),
        )
    }
    return graphicsLayer {
        val phase = progress.value
        val remaining = 1f - phase
        alpha = phase.coerceIn(0f, 1f)
        translationY = lift.toPx() * remaining
        scaleX = 1f - (1f - initialScale) * remaining
        scaleY = scaleX
    }
}

/** 带动画封装的列表条目容器，配合 LazyColumn 的 key 使用。 */
@Composable
fun AnimatedListItem(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxWidth().staggeredEntrance(index)) { content() }
}

/** 柔和按压缩放反馈：按下 90ms 收缩，松手以 EaseOutCubic 280ms 平滑回弹。 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val downMs = MotionTokens.scaled(MotionTokens.DurationPressDown)
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (pressed) tween(downMs, easing = MotionTokens.EaseOutCubic)
        else MotionTokens.gentle(MotionTokens.DurationStandard),
        label = "press_scale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** 带按压缩放反馈的 Material 3 按钮（填充 / 描边 / 文字三种形态）。 */
@Composable
fun AnimatedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    outlined: Boolean = false,
    textOnly: Boolean = false,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressModifier = Modifier.pressScale(interaction, 0.975f)
    when {
        textOnly -> TextButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.then(pressModifier),
            contentPadding = contentPadding,
            interactionSource = interaction,
            content = content,
        )
        outlined -> OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.then(pressModifier),
            contentPadding = contentPadding,
            interactionSource = interaction,
            content = content,
        )
        else -> Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.then(pressModifier),
            contentPadding = contentPadding,
            interactionSource = interaction,
            content = content,
        )
    }
}

/** 带按压缩放的 Material 3 图标按钮，用于取消、删除、播放等轻量操作。 */
@Composable
fun AnimatedIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        modifier = modifier.pressScale(interaction, 0.92f),
        enabled = enabled,
        interactionSource = interaction,
        content = content,
    )
}

/**
 * 平滑进度条：
 * - [progress] 为 null 时显示不确定进度（柔和横向滑动）；
 * - 传入 0..1 时对数值做 300ms EaseOutCubic 过渡，避免分片进度跳变与闪烁。
 */
@Composable
fun AnimatedProgressBar(
    progress: Float?,
    modifier: Modifier = Modifier,
    color: Color? = null,
) {
    val colors = LocalFlowexColors.current
    val barColor = color ?: colors.accent
    val trackColor = colors.progressTrack

    if (progress == null) {
        val transition = rememberInfiniteTransition(label = "progress_indeterminate")
        val cycleMs = MotionTokens.scaled(1300)
        val shift by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(cycleMs, easing = MotionTokens.EaseOutCubic),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "progress_shift",
        )
        Canvas(modifier.height(Dimens.ProgressHeight).clipToBounds()) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(color = trackColor, cornerRadius = radius)
            val barWidth = (size.width * 0.36f).coerceAtMost(size.width)
            // 滑块始终留在轨道内部（0 .. width-barWidth）往复，绝不越出左/右边界
            val travel = (size.width - barWidth).coerceAtLeast(0f)
            val left = travel * shift
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = radius,
            )
        }
    } else {
        val animated by animateFloatAsState(
            targetValue = progress.coerceIn(0f, 1f),
            animationSpec = MotionTokens.gentle(MotionTokens.DurationProgress),
            label = "progress_value",
        )
        Canvas(modifier.height(Dimens.ProgressHeight).clipToBounds()) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(color = trackColor, cornerRadius = radius)
            if (animated > 0f) {
                val rawWidth = size.width * animated
                val fillWidth = rawWidth.coerceAtLeast(size.height.coerceAtMost(size.width))
                drawRoundRect(
                    color = barColor,
                    size = Size(fillWidth.coerceAtMost(size.width), size.height),
                    cornerRadius = radius,
                )
            }
        }
    }
}

enum class TaskCardState { ACTIVE, DONE, FAILED, CANCELLED }

/** 带动画的任务卡片：状态色平滑过渡、高度自适应、阶段文案淡入缓动、进度条平滑推进。 */
@Composable
fun AnimatedTaskCard(
    title: String,
    state: TaskCardState,
    statusText: String,
    detailText: String? = null,
    /** 独立一行的胶囊指标（如「已下载」「预计」「速度」），每项等宽单行，避免数字变化引起跳动 */
    metrics: List<String> = emptyList(),
    progress: Float? = null,
    showProgress: Boolean = false,
    index: Int = 0,
    modifier: Modifier = Modifier,
    headerActions: @Composable RowScope.() -> Unit = {},
    footer: @Composable ColumnScope.() -> Unit = {},
) {
    val colors = LocalFlowexColors.current
    val shape = LocalUiDesign.current.cardShape()

    val targetContainer = when (state) {
        TaskCardState.ACTIVE -> colors.accentSoft
        TaskCardState.FAILED -> colors.errorSoft
        TaskCardState.DONE, TaskCardState.CANCELLED -> colors.card
    }
    val container by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = MotionTokens.gentle(),
        label = "task_container",
    )
    val targetBorder = when (state) {
        TaskCardState.ACTIVE -> colors.accent.copy(alpha = 0.26f)
        TaskCardState.FAILED -> colors.error.copy(alpha = 0.32f)
        TaskCardState.DONE, TaskCardState.CANCELLED -> colors.cardBorder
    }
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = MotionTokens.gentle(),
        label = "task_border",
    )
    val targetStatus = when (state) {
        TaskCardState.ACTIVE -> colors.onAccentSoft
        TaskCardState.FAILED -> colors.error
        TaskCardState.DONE, TaskCardState.CANCELLED -> colors.onCardSecondary
    }
    val statusColor by animateColorAsState(
        targetValue = targetStatus,
        animationSpec = MotionTokens.gentle(),
        label = "task_status_color",
    )
    val stageMs = MotionTokens.scaled(MotionTokens.DurationShort)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .staggeredEntrance(index)
            .then(
                if (!colors.isDark) {
                    Modifier.shadow(
                        elevation = Dimens.CardShadow,
                        shape = shape,
                        clip = false,
                        ambientColor = colors.shadow,
                        spotColor = colors.shadow,
                    )
                } else Modifier,
            )
            .clip(shape)
            .background(container)
            .border(Dimens.CardBorder, borderColor, shape)
            .clip(shape),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onCard,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    AnimatedContent(
                        targetState = statusText,
                        transitionSpec = {
                            (fadeIn(tween(stageMs, easing = MotionTokens.EaseOutCubic)) +
                                slideInVertically(tween(stageMs, easing = MotionTokens.EaseOutCubic)) { it / 5 }) togetherWith
                                (fadeOut(tween(stageMs, easing = MotionTokens.EaseOutCubic)) +
                                    slideOutVertically(tween(stageMs, easing = MotionTokens.EaseOutCubic)) { -it / 6 })
                        },
                        label = "task_stage_text",
                    ) { text ->
                        Text(
                            text = text,
                            fontSize = 12.sp,
                            color = statusColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!detailText.isNullOrBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = detailText,
                            fontSize = 11.sp,
                            color = colors.onCardSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                ) { headerActions() }
            }
            if (metrics.isNotEmpty()) {
                Spacer(Modifier.height(Dimens.Space8))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space6),
                ) {
                    val chipShape = RoundedCornerShape(30.dp)
                    val chipBg = if (colors.isDark) colors.card.copy(alpha = 0.38f)
                    else Color.White.copy(alpha = 0.62f)
                    val chipBorder = if (colors.isDark) colors.cardBorder.copy(alpha = 0.5f)
                    else colors.onCard.copy(alpha = 0.08f)
                    metrics.forEach { label ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(chipShape)
                                .background(chipBg)
                                .border(Dimens.CardBorder, chipBorder, chipShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.onCardSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (showProgress) {
                Spacer(Modifier.height(10.dp))
                AnimatedProgressBar(
                    progress = if (state == TaskCardState.DONE) 1f else progress,
                    modifier = Modifier.fillMaxWidth(),
                    color = if (state == TaskCardState.FAILED) colors.error else colors.accent,
                )
            }
            footer()
        }
    }
}

/**
 * 首页解析加载条：一条中空的粗体圆角轨道，轨道内有一条胶囊形的实心圆角条来回滑动。
 * 实心条采用当前主题的鲜艳显眼色：浅色模式为蓝色，深色模式为白色。
 */
@Composable
fun CapsuleLoadingBar(
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
) {
    val colors = LocalFlowexColors.current
    val trackColor = colors.outline.copy(alpha = if (colors.isDark) 0.55f else 0.45f)
    val fillColor = if (colors.isDark) Color.White else Color(0xFF2979FF)
    val transition = rememberInfiniteTransition(label = "capsule_loading")
    val cycleMs = MotionTokens.scaled(1400)
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(cycleMs, easing = MotionTokens.EaseOutCubic),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "capsule_shift",
    )
    Canvas(modifier.fillMaxWidth().height(height)) {
        val stroke = 2.dp.toPx()
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        // 中空圆角轨道
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = radius,
            style = Stroke(width = stroke),
        )
        // 轨道内的实心胶囊
        val gap = stroke + 2.dp.toPx()
        val innerHeight = (size.height - gap * 2f).coerceAtLeast(2f)
        val innerRadius = CornerRadius(innerHeight / 2f, innerHeight / 2f)
        val capsuleWidth = (size.width * 0.34f).coerceAtLeast(innerHeight)
        val travel = (size.width - gap * 2f - capsuleWidth).coerceAtLeast(0f)
        drawRoundRect(
            color = fillColor,
            topLeft = Offset(gap + travel * shift, gap),
            size = Size(capsuleWidth, innerHeight),
            cornerRadius = innerRadius,
        )
    }
}
