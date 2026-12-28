package com.makise.streamtie.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makise.streamtie.ui.theme.LocalExtendedColors
import com.makise.streamtie.ui.theme.LocalUiDesign
import com.makise.streamtie.ui.theme.cardShape

@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val ext = LocalExtendedColors.current
    val shape = LocalUiDesign.current.cardShape()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (ext.isAmoled) ext.surfaceContainerLowest else ext.surfaceContainer,
                shape,
            )
            .padding(16.dp),
    ) { content() }
}

@Composable
fun SectionTitle(title: String, subtitle: String? = null) {
    val ext = LocalExtendedColors.current
    Text(
        text = title,
        color = MaterialTheme.colors.onSurface,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
    )
    if (subtitle != null) {
        Spacer(Modifier.height(2.dp))
        Text(text = subtitle, color = ext.onSurfaceVariant, fontSize = 12.sp)
    }
}

@Composable
fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val ext = LocalExtendedColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = MaterialTheme.colors.onSurface)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 12.sp, color = ext.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colors.onPrimary,
                checkedTrackColor = MaterialTheme.colors.primary,
            ),
        )
    }
}
