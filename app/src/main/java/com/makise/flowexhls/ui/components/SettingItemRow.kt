package com.makise.flowexhls.ui.components
import androidx.compose.foundation.layout.height

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makise.flowexhls.ui.theme.Dimens
import com.makise.flowexhls.ui.theme.LocalFlowexColors

/** 设置分组标题，风格贴近 Material 3 轻量分组标签。 */
@Composable
fun SettingSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlowexColors.current
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = colors.onCardSecondary,
        modifier = modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * 全应用统一的设置列表行：左侧图标 + 标题 + 小字描述，右侧当前值与 > 箭头。
 * 整行保持足够触控热区（≥80dp），文字自动换行并做溢出省略，杜绝超出屏幕。
 */
@Composable
fun SettingItemRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    currentValue: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showArrow: Boolean = onClick != null && trailing == null,
    showDivider: Boolean = true,
    index: Int? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlowexColors.current
    val interaction = remember { MutableInteractionSource() }
    val base = modifier
        .fillMaxWidth()
        .heightIn(min = Dimens.SettingRowMinHeight)
        .then(if (index != null) Modifier.staggeredEntrance(index) else Modifier)
        .pressScale(interaction, 0.985f)
        .then(if (onClick != null) Modifier.clickable(interactionSource = interaction, onClick = onClick) else Modifier)
        .padding(horizontal = Dimens.SettingRowHorizontal, vertical = Dimens.SettingRowVertical)

    Column {
        Row(
            modifier = base,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.onCardSecondary,
                        modifier = Modifier.size(Dimens.IconSizeLarge),
                    )
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onCard,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = colors.onCardSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(10.dp))
                trailing()
            } else {
                if (!currentValue.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = currentValue,
                        fontSize = 13.sp,
                        color = colors.onCardSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 148.dp),
                    )
                }
                if (showArrow) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.onCardSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = Dimens.SettingRowHorizontal),
                thickness = 0.75.dp,
                color = colors.divider,
            )
        }
    }
}

/** 列表行内嵌滑块：上方标题与当前值对齐，下方绝对定位滑块，保持统一热区与间距。 */
@Composable
fun SettingSliderRow(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    subtitle: String? = null,
    steps: Int = 0,
    icon: ImageVector? = null,
    showDivider: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlowexColors.current
    Column {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.SettingRowHorizontal, vertical = Dimens.SettingRowVertical),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = colors.onCardSecondary, modifier = Modifier.size(Dimens.IconSizeLarge))
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onCard,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = colors.onCardSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = valueText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 120.dp),
            )
        }
        AbsoluteSlider(
            value = value,
            valueRange = valueRange,
            steps = steps,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            modifier = Modifier.padding(horizontal = Dimens.SettingRowHorizontal),
        )
        Spacer(Modifier.height(8.dp))
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = Dimens.SettingRowHorizontal),
                thickness = 0.75.dp,
                color = colors.divider,
            )
        }
    }
}
