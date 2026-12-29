package com.makise.flowexhls.ui.components
import androidx.compose.foundation.layout.height

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makise.flowexhls.core.MotionTokens
import com.makise.flowexhls.ui.theme.Dimens
import com.makise.flowexhls.ui.theme.LocalFlowexColors

/**
 * Material 3 底部单选选择弹窗：所有枚举选项集中放在弹窗内，
 * 选中后立即关闭并同步当前显示值，避免在主页面铺满单选按钮。
 * 内容入场采用 EaseOutCubic、280–320ms 柔和淡入 + 小幅上移。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> BottomSelectDialog(
    title: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    optionLabel: (T) -> String,
    optionSubtitle: ((T) -> String?)? = null,
    leading: (@Composable (T) -> Unit)? = null,
) {
    val colors = LocalFlowexColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val enterMs = MotionTokens.scaled(MotionTokens.DurationStandard)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.sheet,
        contentColor = colors.onCard,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onCard,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = Dimens.SettingRowHorizontal, vertical = 14.dp),
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = Dimens.SettingRowHorizontal),
                thickness = 0.75.dp,
                color = colors.divider,
            )
            LazyColumn(
                contentPadding = PaddingValues(bottom = 28.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
            ) {
                itemsIndexed(options, key = { index, _ -> index }) { index, option ->
                    val isSelected = option == selected
                    val interaction = remember { MutableInteractionSource() }
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(enterMs, easing = MotionTokens.EaseOutCubic)) +
                            slideInVertically(tween(enterMs, easing = MotionTokens.EaseOutCubic)) { it / 4 },
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Dimens.SelectRowMinHeight)
                                    .pressScale(interaction, 0.985f)
                                    .clickable(interactionSource = interaction) {
                                        onSelect(option)
                                        onDismiss()
                                    }
                                    .padding(
                                        horizontal = Dimens.SettingRowHorizontal,
                                        vertical = Dimens.SettingRowVertical,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (leading != null) {
                                    leading(option)
                                    Spacer(Modifier.width(12.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = optionLabel(option),
                                        fontSize = 16.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else colors.onCard,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val sub = optionSubtitle?.invoke(option)
                                    if (!sub.isNullOrBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = sub,
                                            fontSize = 12.sp,
                                            color = colors.onCardSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Spacer(Modifier.width(12.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "已选中",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            if (index < options.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = Dimens.SettingRowHorizontal),
                                    thickness = 0.75.dp,
                                    color = colors.divider,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
