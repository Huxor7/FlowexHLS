package com.makise.flowexhls.ui.page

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makise.flowexhls.core.FontChoice
import com.makise.flowexhls.core.MainViewModel
import com.makise.flowexhls.core.MotionTokens
import com.makise.flowexhls.ui.components.AnimatedButton
import com.makise.flowexhls.ui.components.AnimatedIconButton
import com.makise.flowexhls.ui.components.BottomSelectDialog
import com.makise.flowexhls.ui.components.SettingItemRow
import com.makise.flowexhls.ui.components.SettingSectionTitle
import com.makise.flowexhls.ui.components.SettingSliderRow
import com.makise.flowexhls.ui.components.staggeredEntrance
import com.makise.flowexhls.ui.theme.Dimens
import com.makise.flowexhls.ui.theme.LocalFlowexColors
import kotlin.math.roundToInt

/** 设置 → 界面设计：字体、刷新率与动效；圆角已在代码层锁定为半圆角 30dp，不再提供设置。 */
@Composable
fun InterfaceDesignPage(
    vm: MainViewModel,
    onBack: () -> Unit,
) {
    val s by vm.settings.collectAsState()
    val ui = s.ui
    val colors = LocalFlowexColors.current
    val context = LocalContext.current

    val maxSupportedHz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        @Suppress("DEPRECATION")
        runCatching { context.display.supportedModes.maxOfOrNull { it.refreshRate }?.toInt() }
            .getOrNull() ?: 60
    } else 60

    val fontOptions = listOf(
        FontChoice.SYSTEM to "系统默认",
        FontChoice.SANS to "无衬线",
        FontChoice.SERIF to "衬线",
        FontChoice.MONO to "等宽",
    )
    val refreshOptions = ui.supportedRefreshRates
    val speedOptions = MotionTokens.speedOptions

    var fontDialog by remember { mutableStateOf(false) }
    var refreshDialog by remember { mutableStateOf(false) }
    var speedDialog by remember { mutableStateOf(false) }

    if (fontDialog) {
        BottomSelectDialog(
            title = "字体族",
            options = fontOptions,
            selected = fontOptions.first { it.first == ui.fontChoice },
            onSelect = { vm.setFontChoice(it.first) },
            onDismiss = { fontDialog = false },
            optionLabel = { it.second },
        )
    }
    if (refreshDialog) {
        BottomSelectDialog(
            title = "屏幕刷新率",
            options = refreshOptions,
            selected = ui.refreshRate,
            onSelect = { vm.setRefreshRate(it) },
            onDismiss = { refreshDialog = false },
            optionLabel = { if (it == 0) "跟随系统" else "$it Hz" },
            optionSubtitle = { if (it == 0) "由系统动态刷新率策略决定" else "向窗口声明 ${it} Hz 刷新率偏好" },
        )
    }
    if (speedDialog) {
        BottomSelectDialog(
            title = "动效速度",
            options = speedOptions,
            selected = speedOptions.firstOrNull { it.first == ui.animationSpeed }
                ?: (MotionTokens.STANDARD_SPEED to "标准"),
            onSelect = { vm.setAnimationSpeed(it.first) },
            onDismiss = { speedDialog = false },
            optionLabel = { it.second },
            optionSubtitle = { MotionTokens.speedDescription(it.first) },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = Dimens.PageHorizontal,
            end = Dimens.PageHorizontal,
            bottom = 40.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.ListSpacing),
    ) {
        item(key = "design-header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).staggeredEntrance(0),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedIconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回设置", tint = colors.onCard)
                }
                Spacer(Modifier.size(4.dp))
                Column {
                    Text(
                        "界面设计",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onCard,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "Material 3 · 缩放 · 字体 · 刷新率 · 动效 · 底栏",
                        fontSize = 12.sp,
                        color = colors.onCardSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        item(key = "design-font") {
            Column(Modifier.staggeredEntrance(1)) {
                SettingSectionTitle("字体与显示")
                var liveFontScale by remember(ui.fontScale) { mutableFloatStateOf(ui.fontScale) }
                var liveUiScale by remember(ui.uiScale) { mutableFloatStateOf(ui.uiScale) }
                SettingSliderRow(
                    icon = Icons.Rounded.ZoomIn,
                    title = "软件界面缩放",
                    subtitle = "按 1% 步进等比缩放整个软件的图标、间距与文字",
                    value = liveUiScale,
                    valueRange = 0.8f..1.3f,
                    steps = 49,
                    valueText = "${(liveUiScale * 100).roundToInt()}%",
                    onValueChange = { liveUiScale = (it * 100).roundToInt() / 100f },
                    onValueChangeFinished = { vm.setUiScale(liveUiScale) },
                )
                SettingSliderRow(
                    icon = Icons.Rounded.TextFields,
                    title = "字体大小",
                    subtitle = "单独按 1% 步进调节全局字号",
                    value = liveFontScale,
                    valueRange = 0.85f..1.25f,
                    steps = 39,
                    valueText = "${(liveFontScale * 100).roundToInt()}%",
                    onValueChange = { liveFontScale = (it * 100).roundToInt() / 100f },
                    onValueChangeFinished = { vm.setFontScale(liveFontScale) },
                )
                SettingItemRow(
                    icon = Icons.Rounded.FontDownload,
                    title = "字体族",
                    subtitle = "系统默认、无衬线、衬线或等宽",
                    currentValue = fontOptions.firstOrNull { it.first == ui.fontChoice }?.second,
                    onClick = { fontDialog = true },
                    showDivider = false,
                )
            }
        }

        item(key = "design-motion") {
            Column(Modifier.staggeredEntrance(2)) {
                SettingSectionTitle("帧率与动效")
                SettingItemRow(
                    icon = Icons.Rounded.Speed,
                    title = "屏幕刷新率",
                    subtitle = "当前设备最高支持 ${maxSupportedHz} Hz，实际刷新率取决于系统电源策略",
                    currentValue = if (ui.refreshRate == 0) "跟随系统" else "${ui.refreshRate} Hz",
                    onClick = { refreshDialog = true },
                )
                SettingItemRow(
                    icon = Icons.Rounded.Animation,
                    title = "动效速度",
                    subtitle = "EaseOutCubic 缓动，同时遵循系统动画缩放设置",
                    currentValue = speedOptions.firstOrNull { it.first == ui.animationSpeed }?.second ?: "标准",
                    onClick = { speedDialog = true },
                    showDivider = false,
                )
            }
        }

        item(key = "design-dock") {
            Column(Modifier.staggeredEntrance(3)) {
                SettingSectionTitle("底部导航栏")
                var liveAlpha by remember(ui.dockBackgroundAlpha) {
                    mutableFloatStateOf(ui.dockBackgroundAlpha)
                }
                SettingSliderRow(
                    icon = Icons.Rounded.Layers,
                    title = "按钮背景透明度",
                    subtitle = "浮岛模式与图标分离模式均生效；0% 时仅显示图标，不显示任何圆形背景",
                    value = liveAlpha,
                    valueRange = 0f..1f,
                    steps = 19,
                    valueText = "${(liveAlpha * 100).roundToInt()}%",
                    onValueChange = { liveAlpha = (it * 100).roundToInt() / 100f },
                    onValueChangeFinished = { vm.setDockBackgroundAlpha(liveAlpha) },
                )
                SettingItemRow(
                    icon = Icons.Rounded.Animation,
                    title = "图标分离",
                    subtitle = "四个独立圆形图标带间隔，间隙透明；点击出现柔和扩散水波纹，按住底栏可左右滑动切页",
                    currentValue = if (ui.dockSplitIcons) "开启" else "关闭",
                    trailing = {
                        Switch(
                            checked = ui.dockSplitIcons,
                            onCheckedChange = vm::setDockSplitIcons,
                        )
                    },
                    showDivider = !ui.dockSplitIcons,
                )
                if (ui.dockSplitIcons) {
                    var liveSize by remember(ui.dockSplitIconSize) {
                        mutableFloatStateOf(ui.dockSplitIconSize)
                    }
                    var liveGap by remember(ui.dockSplitIconGap) {
                        mutableFloatStateOf(ui.dockSplitIconGap)
                    }
                    SettingSliderRow(
                        icon = Icons.Rounded.Circle,
                        title = "分离图标大小",
                        subtitle = "自定义每个圆形图标的直径，图标随尺寸等比缩放",
                        value = liveSize,
                        valueRange = 40f..72f,
                        steps = 16,
                        valueText = "${liveSize.roundToInt()} dp",
                        onValueChange = { liveSize = it.roundToInt().toFloat() },
                        onValueChangeFinished = { vm.setDockSplitIconSize(liveSize) },
                    )
                    SettingSliderRow(
                        icon = Icons.Rounded.ViewStream,
                        title = "分离图标间隔",
                        subtitle = "自定义相邻圆形图标之间的透明间距",
                        value = liveGap,
                        valueRange = 4f..32f,
                        steps = 14,
                        valueText = "${liveGap.roundToInt()} dp",
                        onValueChange = { liveGap = it.roundToInt().toFloat() },
                        onValueChangeFinished = { vm.setDockSplitIconGap(liveGap) },
                        showDivider = false,
                    )
                }
            }
        }

        item(key = "design-reset") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).staggeredEntrance(4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedButton(
                    onClick = vm::resetUiDesign,
                    modifier = Modifier
                        .height(Dimens.ButtonHeight)
                        .widthIn(min = Dimens.ButtonMinWidth, max = Dimens.ButtonMaxWidth),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                ) {
                    Text(
                        "恢复默认设置",
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
