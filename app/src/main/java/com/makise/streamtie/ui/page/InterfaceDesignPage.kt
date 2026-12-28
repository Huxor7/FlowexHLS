@file:OptIn(androidx.compose.material.ExperimentalMaterialApi::class)

package com.makise.streamtie.ui.page

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.Button
import androidx.compose.material.FilterChip
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makise.streamtie.core.CornerStyle
import com.makise.streamtie.core.FontChoice
import com.makise.streamtie.core.GlassQuality
import com.makise.streamtie.core.MainViewModel
import com.makise.streamtie.ui.components.BentoCard
import com.makise.streamtie.ui.components.GlassSlider
import com.makise.streamtie.ui.components.SectionTitle
import com.makise.streamtie.ui.theme.LocalExtendedColors
import kotlin.math.roundToInt

/** 设置 → 界面设计：圆角、字体、帧率、动效与液态玻璃性能集中自定义。 */
@Composable
fun InterfaceDesignPage(
    vm: MainViewModel,
    onBack: () -> Unit,
) {
    val s by vm.settings.collectAsState()
    val ui = s.ui
    val ext = LocalExtendedColors.current
    val context = LocalContext.current

    val maxSupportedHz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        @Suppress("DEPRECATION")
        runCatching { context.display.supportedModes.maxOfOrNull { it.refreshRate }?.toInt() }
            .getOrNull() ?: 60
    } else 60

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回设置", tint = MaterialTheme.colors.onBackground)
                }
                Spacer(Modifier.size(6.dp))
                Column {
                    Text("界面设计", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colors.onBackground)
                    Text("圆角 · 字体 · 帧率 · 动效", fontSize = 13.sp, color = ext.onSurfaceVariant)
                }
            }
        }

        item {
            BentoCard {
                SectionTitle("圆角与图标", "图标与界面卡片统一采用半圆角风格")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        CornerStyle.SQUIRCLE to "半圆角",
                        CornerStyle.ROUND to "标准圆角",
                        CornerStyle.CAPSULE to "胶囊",
                        CornerStyle.SHARP to "直角",
                    ).forEach { (style, label) ->
                        FilterChip(
                            selected = ui.cornerStyle == style,
                            onClick = { vm.setCornerStyle(style) },
                            content = { Text(label, fontSize = 12.sp) },
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                var liveRadius by remember(ui.cornerRadius) { mutableIntStateOf(ui.cornerRadius) }
                Text("圆角大小：$liveRadius dp", fontSize = 14.sp, color = MaterialTheme.colors.onSurface)
                GlassSlider(
                    value = liveRadius.toFloat(),
                    valueRange = 6f..32f,
                    steps = 25,
                    onValueChange = { liveRadius = it.roundToInt().coerceIn(6, 32) },
                    onValueChangeFinished = { vm.setCornerRadius(liveRadius) },
                )
            }
        }

        item {
            BentoCard {
                SectionTitle("字体", "全局字号缩放与字体族")
                Spacer(Modifier.height(12.dp))
                var liveFontScale by remember(ui.fontScale) { mutableFloatStateOf(ui.fontScale) }
                Text("字号缩放：${(liveFontScale * 100).roundToInt()}%", fontSize = 14.sp, color = MaterialTheme.colors.onSurface)
                GlassSlider(
                    value = liveFontScale,
                    valueRange = 0.85f..1.25f,
                    steps = 39,
                    onValueChange = { liveFontScale = (it * 100).roundToInt() / 100f },
                    onValueChangeFinished = { vm.setFontScale(liveFontScale) },
                )
                Spacer(Modifier.height(10.dp))
                Text("字体族", fontSize = 13.sp, color = ext.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        FontChoice.SYSTEM to "系统默认",
                        FontChoice.SANS to "无衬线",
                        FontChoice.SERIF to "衬线",
                        FontChoice.MONO to "等宽",
                    ).forEach { (choice, label) ->
                        FilterChip(
                            selected = ui.fontChoice == choice,
                            onClick = { vm.setFontChoice(choice) },
                            content = { Text(label, fontSize = 12.sp) },
                        )
                    }
                }
            }
        }

        item {
            BentoCard {
                SectionTitle("帧率与动效", "当前设备最高支持 ${maxSupportedHz} Hz，实际刷新率取决于系统电源策略")
                Spacer(Modifier.height(10.dp))
                Text("屏幕刷新率偏好", fontSize = 13.sp, color = ext.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 60, 90, 120, 144).forEach { hz ->
                        FilterChip(
                            selected = ui.refreshRate == hz,
                            onClick = { vm.setRefreshRate(hz) },
                            content = { Text(if (hz == 0) "跟随系统" else "${hz}Hz", fontSize = 12.sp) },
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("动效速度", fontSize = 13.sp, color = ext.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        0.75f to "柔和",
                        1f to "标准",
                        1.5f to "轻快",
                        2f to "极速",
                    ).forEach { (speed, label) ->
                        FilterChip(
                            selected = ui.animationSpeed == speed,
                            onClick = { vm.setAnimationSpeed(speed) },
                            content = { Text(label, fontSize = 12.sp) },
                        )
                    }
                }
            }
        }

        item {
            BentoCard {
                SectionTitle("液态玻璃性能", "影响滑动时的 GPU 采样开销")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        GlassQuality.FULL to "完整折射",
                        GlassQuality.LITE to "轻量模糊",
                        GlassQuality.OFF to "关闭（最高帧率）",
                    ).forEach { (quality, label) ->
                        FilterChip(
                            selected = ui.glassQuality == quality,
                            onClick = { vm.setGlassQuality(quality) },
                            content = { Text(label, fontSize = 12.sp) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    when (ui.glassQuality) {
                        GlassQuality.FULL -> "完整 SDF 折射 + 边缘色散 + 背景模糊，观感最强，低帧率设备滑动可能掉帧。"
                        GlassQuality.LITE -> "保留背景模糊与增饱和，关闭每帧 SDF 折射采样，兼顾液态玻璃观感与高刷流畅度（推荐）。"
                        GlassQuality.OFF -> "不创建背景采样层，仅半透明胶囊，滑动最丝滑。"
                    },
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = ext.onSurfaceVariant,
                )
            }
        }

        item {
            Button(
                onClick = vm::resetUiDesign,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("恢复界面设计默认设置")
            }
        }
    }
}
