package com.makise.flowexhls.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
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
 * 悬浮底部标签栏：独立圆角浮岛脱离屏幕边缘，选中圆形高亮与对应图标精确同心，
 * 以 EaseOutCubic 280ms 平滑滑动，不随页面滚动，也不占用全宽背景。
 */
@Composable
fun FloatingNavigationBar(
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlowexColors.current
    val density = LocalDensity.current
    val shape = RoundedCornerShape(30.dp)
    val horizontalPad = 10.dp
    val indicatorSize = Dimens.FloatingNavIndicator
    val itemCount = items.size.coerceAtLeast(1)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(Dimens.FloatingNavHeight)
            .shadow(
                elevation = 10.dp,
                shape = shape,
                clip = false,
                ambientColor = colors.shadow,
                spotColor = colors.shadow,
            )
            .clip(shape)
            .background(colors.navContainer)
            .border(Dimens.CardBorder, colors.cardBorder, shape),
    ) {
        // BoxWithConstraints 的 maxWidth / maxHeight 即浮岛内容区尺寸（不含外部 modifier 的 padding）
        val slotWidth = (maxWidth - horizontalPad * 2) / itemCount
        val animatedIndex by animateFloatAsState(
            targetValue = selected.toFloat().coerceIn(0f, (itemCount - 1).toFloat()),
            animationSpec = MotionTokens.gentle(MotionTokens.DurationStandard),
            label = "nav_indicator_position",
        )

        // 圆形选中指示：与 Row 中每个 weight(1f) 槽位共用同一套坐标，保证水平、垂直都同心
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
                .background(colors.navSelected),
        )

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
