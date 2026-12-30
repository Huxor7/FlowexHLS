package com.makise.flowexhls.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makise.flowexhls.core.MotionTokens
import com.makise.flowexhls.ui.theme.Dimens
import com.makise.flowexhls.ui.theme.LocalFlowexColors
import kotlin.math.roundToInt

data class NavItem(
    val label: String,
    val icon: ImageVector,
)

/**
 * 悬浮底部标签栏：
 * - 合并模式：圆角浮岛 + 同心圆形选中指示，EaseOutCubic 280ms 平滑滑动；
 * - 图标分离模式：四个带间隔的独立圆形图标，间隙透明，点击时从图标中心向外扩散轻柔水波纹；
 * - 背景透明度 0%–100%（0% 时只显示图标）；
 * - 支持按住左右滑动实时切换页面。
 */
@Composable
fun FloatingNavigationBar(
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backgroundAlpha: Float = 1f,
    splitIcons: Boolean = false,
    splitIconSize: Dp = 52.dp,
    splitIconGap: Dp = 14.dp,
    onDragStateChange: (Boolean) -> Unit = {},
) {
    val colors = LocalFlowexColors.current
    val density = LocalDensity.current
    val shape = RoundedCornerShape(30.dp)
    val horizontalPad = 10.dp
    val indicatorSize = Dimens.FloatingNavIndicator
    val itemCount = items.size.coerceAtLeast(1)
    val alpha = backgroundAlpha.coerceIn(0f, 1f)
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)

    // 按住底栏左右滑动：跨越阈值即实时切换页面，拖动结束恢复常规转场时长
    val dragModifier = Modifier.pointerInput(itemCount) {
        var accumulated = 0f
        val threshold = with(density) { 52.dp.toPx() }
        detectHorizontalDragGestures(
            onDragStart = {
                accumulated = 0f
                onDragStateChange(true)
            },
            onHorizontalDrag = { change, dragAmount ->
                change.consume()
                accumulated += dragAmount
                if (kotlin.math.abs(accumulated) >= threshold) {
                    val step = if (accumulated > 0) 1 else -1
                    val target = (currentSelected + step).coerceIn(0, itemCount - 1)
                    accumulated -= step * threshold
                    if (target != currentSelected) currentOnSelect(target)
                }
            },
            onDragEnd = {
                accumulated = 0f
                onDragStateChange(false)
            },
            onDragCancel = {
                accumulated = 0f
                onDragStateChange(false)
            },
        )
    }

    if (splitIcons) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .height(maxOf(Dimens.FloatingNavHeight, splitIconSize + 12.dp))
                .then(dragModifier),
        ) {
            val gap = splitIconGap.coerceIn(4.dp, 32.dp)
            val circleSize = splitIconSize.coerceIn(40.dp, 72.dp)
            val rowWidth = circleSize * itemCount + gap * (itemCount - 1)
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(width = rowWidth, height = circleSize),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == selected
                    SplitNavButton(
                        item = item,
                        isSelected = isSelected,
                        alpha = alpha,
                        buttonSize = circleSize,
                        onClick = { onSelect(index) },
                    )
                }
            }
        }
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(Dimens.FloatingNavHeight)
            .then(
                if (alpha > 0.02f) {
                    Modifier.shadow(
                        elevation = 10.dp * alpha,
                        shape = shape,
                        clip = false,
                        ambientColor = colors.shadow,
                        spotColor = colors.shadow,
                    )
                } else Modifier,
            )
            .clip(shape)
            .background(colors.navContainer.copy(alpha = alpha))
            .border(Dimens.CardBorder, colors.cardBorder.copy(alpha = alpha), shape)
            .then(dragModifier),
    ) {
        val slotWidth = (maxWidth - horizontalPad * 2) / itemCount
        val animatedIndex by animateFloatAsState(
            targetValue = selected.toFloat().coerceIn(0f, (itemCount - 1).toFloat()),
            animationSpec = MotionTokens.gentle(MotionTokens.DurationStandard),
            label = "nav_indicator_position",
        )

        // 圆形选中指示：与 Row 中每个 weight(1f) 槽位共用同一套坐标，保证同心
        if (alpha > 0.01f) {
            Box(
                modifier = Modifier
                    .size(indicatorSize)
                    .offset {
                        IntOffset(
                            x = with(density) {
                                (horizontalPad.toPx() +
                                    animatedIndex * slotWidth.toPx() +
                                    (slotWidth.toPx() - indicatorSize.toPx()) / 2f).roundToInt()
                            },
                            y = with(density) { ((maxHeight - indicatorSize) / 2).toPx().roundToInt() },
                        )
                    }
                    .clip(CircleShape)
                    .background(colors.navSelected.copy(alpha = alpha)),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.FloatingNavHeight)
                .padding(horizontal = horizontalPad),
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = index == selected
                val interaction = remember { MutableInteractionSource() }
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.06f else 1f,
                    animationSpec = MotionTokens.gentle(MotionTokens.DurationStandard),
                    label = "nav_icon_scale_$index",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(Dimens.FloatingNavHeight)
                        .pressScale(interaction, 0.94f)
                        .clickable(interactionSource = interaction, indication = null) { onSelect(index) }
                        .semantics { contentDescription = item.label },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = if (isSelected) colors.onNavSelected else colors.onCardSecondary,
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                    )
                }
            }
        }
    }
}

/** 图标分离模式下的独立圆形按钮：点击时由图标中心向外扩散柔和的水波纹。 */
@Composable
private fun SplitNavButton(
    item: NavItem,
    isSelected: Boolean,
    alpha: Float,
    buttonSize: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    val colors = LocalFlowexColors.current
    val interaction = remember { MutableInteractionSource() }
    val ripple = remember { Animatable(0f) }
    var clickCount by remember { mutableIntStateOf(0) }
    val rippleMs = MotionTokens.scaled(360)
    val background by animateColorAsState(
        targetValue = when {
            isSelected -> colors.navSelected.copy(alpha = alpha)
            else -> colors.navContainer.copy(alpha = alpha * 0.88f)
        },
        animationSpec = MotionTokens.gentle(),
        label = "split_nav_background",
    )

    LaunchedEffect(clickCount) {
        if (clickCount == 0) return@LaunchedEffect
        ripple.snapTo(0f)
        ripple.animateTo(
            targetValue = 1f,
            animationSpec = tween(rippleMs, easing = MotionTokens.EaseOutCubic),
        )
    }

    Box(
        modifier = Modifier
            .size(buttonSize)
            .pressScale(interaction, 0.93f)
            .clip(CircleShape)
            .background(background)
            .then(
                if (alpha > 0.01f) Modifier.border(Dimens.CardBorder, colors.cardBorder.copy(alpha = alpha), CircleShape)
                else Modifier,
            )
            .clickable(interactionSource = interaction, indication = null) {
                clickCount++
                onClick()
            }
            .semantics { contentDescription = item.label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val phase = ripple.value
            if (phase > 0f && phase < 1f) {
                val radius = (size.minDimension / 2f) * (0.28f + 0.92f * phase)
                drawCircle(
                    color = (if (isSelected) colors.onNavSelected else colors.accent)
                        .copy(alpha = 0.32f * (1f - phase)),
                    radius = radius,
                )
            }
        }
        val iconSize = (buttonSize * 0.46f).coerceIn(20.dp, 30.dp)
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = if (isSelected) colors.onNavSelected else colors.onCardSecondary,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** 仅在宽屏或需要文字标签时可选用：带小字的悬浮导航项。 */
@Composable
fun FloatingNavLabel(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlowexColors.current
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) colors.onNavSelected else colors.onCardSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}
