package com.makise.flowexhls.ui.theme

import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable

/** 全应用统一的 Material 3 输入框配色：深浅色主题下文字始终清晰可读。 */
@Composable
fun flowexTextFieldColors(): TextFieldColors {
    val colors = LocalFlowexColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.onCard,
        unfocusedTextColor = colors.onCard,
        cursorColor = colors.accent,
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.outline.copy(alpha = 0.55f),
        focusedPlaceholderColor = colors.onCardSecondary,
        unfocusedPlaceholderColor = colors.onCardSecondary,
        focusedLeadingIconColor = colors.onCardSecondary,
        unfocusedLeadingIconColor = colors.onCardSecondary,
        focusedTrailingIconColor = colors.onCardSecondary,
        unfocusedTrailingIconColor = colors.onCardSecondary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.onCardSecondary,
    )
}
