package com.makise.flowexhls.ui.page
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.makise.flowexhls.BuildConfig
import com.makise.flowexhls.core.MainViewModel
import com.makise.flowexhls.core.ThemeMode
import com.makise.flowexhls.ui.components.AnimatedButton
import com.makise.flowexhls.ui.components.BottomSelectDialog
import com.makise.flowexhls.ui.components.ChangelogDialog
import com.makise.flowexhls.ui.components.OpenSourceDialog
import com.makise.flowexhls.ui.components.SettingItemRow
import com.makise.flowexhls.ui.components.SettingSectionTitle
import com.makise.flowexhls.ui.components.SettingSliderRow
import com.makise.flowexhls.ui.components.staggeredEntrance
import com.makise.flowexhls.ui.theme.Dimens
import com.makise.flowexhls.ui.theme.LocalFlowexColors
import com.makise.flowexhls.ui.theme.PaletteStyles
import com.makise.flowexhls.ui.theme.SeedColors
import kotlin.math.roundToInt

private enum class ColorSource { WALLPAPER, CUSTOM }

private data class SeedOption(val name: String, val color: Color)

private val SeedOptions = SeedColors.map { (name, color) -> SeedOption(name, color) }

@Composable
fun SettingsPage(
    vm: MainViewModel,
    onOpenInterfaceDesign: () -> Unit,
    onOpenAbout: () -> Unit = {},
) {
    val s by vm.settings.collectAsState()
    val colors = LocalFlowexColors.current
    val context = LocalContext.current

    // 权限查询涉及系统 Binder 调用，仅在界面恢复时刷新，避免滑动重组卡顿
    var hasAllFiles by remember { mutableStateOf(vm.repository.hasAllFilesAccess()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasAllFiles = vm.repository.hasAllFilesAccess()
    }
    var showChangelog by remember { mutableStateOf(false) }
    var showOpenSource by remember { mutableStateOf(false) }

    // 底部单选弹窗状态：所有枚举项不在主页面铺开
    var themeDialog by remember { mutableStateOf(false) }
    var colorSourceDialog by remember { mutableStateOf(false) }
    var seedDialog by remember { mutableStateOf(false) }
    var paletteDialog by remember { mutableStateOf(false) }
    var concurrentDialog by remember { mutableStateOf(false) }

    val cacheFreed by vm.cacheClearedEvent.collectAsState()
    LaunchedEffect(cacheFreed) {
        cacheFreed?.let { freed ->
            val mb = freed / (1024.0 * 1024.0)
            val text = if (freed > 0) String.format("已清理缓存 %.2f MB，已合并的文件保留", mb) else "缓存已是空的"
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            vm.consumeCacheClearedEvent()
        }
    }

    if (showChangelog) {
        ChangelogDialog(
            currentVersion = BuildConfig.VERSION_NAME,
            currentCode = BuildConfig.VERSION_CODE,
            onDismiss = { showChangelog = false },
        )
    }
    if (showOpenSource) {
        OpenSourceDialog(onDismiss = { showOpenSource = false })
    }

    val themeLabels = mapOf(
        ThemeMode.SYSTEM to "跟随系统",
        ThemeMode.LIGHT to "浅色",
        ThemeMode.DARK to "深色",
        ThemeMode.AMOLED to "AMOLED 纯黑",
    )
    if (themeDialog) {
        BottomSelectDialog(
            title = "主题模式",
            options = ThemeMode.entries.toList(),
            selected = s.themeMode,
            onSelect = vm::setThemeMode,
            onDismiss = { themeDialog = false },
            optionLabel = { themeLabels[it] ?: it.name },
        )
    }
    if (colorSourceDialog) {
        BottomSelectDialog(
            title = "主题颜色来源",
            options = ColorSource.entries.toList(),
            selected = if (s.dynamicColor) ColorSource.WALLPAPER else ColorSource.CUSTOM,
            onSelect = { vm.setDynamicColor(it == ColorSource.WALLPAPER) },
            onDismiss = { colorSourceDialog = false },
            optionLabel = {
                when (it) {
                    ColorSource.WALLPAPER -> "跟随系统壁纸"
                    ColorSource.CUSTOM -> "自定义种子配色"
                }
            },
            optionSubtitle = {
                when (it) {
                    ColorSource.WALLPAPER -> "Android 12+ 直接使用系统 Material You 动态配色"
                    ColorSource.CUSTOM -> "从下方 14 套预置种子色生成 HCT 调色板"
                }
            },
        )
    }
    if (seedDialog) {
        BottomSelectDialog(
            title = "种子配色",
            options = SeedOptions,
            selected = SeedOptions.firstOrNull { it.color.toArgb() == s.seedColor } ?: SeedOptions.first(),
            onSelect = { vm.setSeedColor(it.color.toArgb()) },
            onDismiss = { seedDialog = false },
            optionLabel = { it.name },
            leading = { option ->
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(option.color),
                )
            },
        )
    }
    if (concurrentDialog) {
        BottomSelectDialog(
            title = "同时下载数",
            options = (1..5).toList(),
            selected = s.maxConcurrentTasks,
            onSelect = vm::setMaxConcurrentTasks,
            onDismiss = { concurrentDialog = false },
            optionLabel = { "$it 个任务" },
            optionSubtitle = {
                when (it) {
                    1 -> "逐个下载，最省流量与电量"
                    5 -> "最多 5 个任务同时进行，适合批量下载"
                    else -> "超出上限的任务自动排队等待"
                }
            },
        )
    }
    if (paletteDialog) {
        BottomSelectDialog(
            title = "配色风格",
            options = PaletteStyles,
            selected = PaletteStyles.firstOrNull { it.first == s.paletteStyle } ?: PaletteStyles.first(),
            onSelect = { vm.setPaletteStyle(it.first) },
            onDismiss = { paletteDialog = false },
            optionLabel = { it.second },
            optionSubtitle = { it.first },
        )
    }

    val m3SwitchColors = SwitchDefaults.colors(
        checkedThumbColor = colors.onAccent,
        checkedTrackColor = colors.accent,
    )

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = Dimens.PageHorizontal,
            end = Dimens.PageHorizontal,
            bottom = Dimens.BottomContentInset,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.ListSpacing),
    ) {
        item(key = "settings-header") {
            Column(Modifier.padding(top = 12.dp).staggeredEntrance(0)) {
                Text(
                    "设置",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onCard,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Material 3 · 动态取色 · v${BuildConfig.VERSION_NAME}",
                    fontSize = 13.sp,
                    color = colors.onCardSecondary,
                )
            }
        }

        item(key = "settings-nav") {
            Column(Modifier.staggeredEntrance(1)) {
                SettingSectionTitle("外观与界面")
                SettingItemRow(
                    icon = Icons.Rounded.Palette,
                    title = "界面设计",
                    subtitle = "字体、屏幕刷新率与动效速度",
                    onClick = onOpenInterfaceDesign,
                )
                SettingItemRow(
                    icon = Icons.Rounded.ColorLens,
                    title = "主题模式",
                    subtitle = "选择浅色、深色或 AMOLED 纯黑",
                    currentValue = themeLabels[s.themeMode],
                    onClick = { themeDialog = true },
                )
                SettingItemRow(
                    icon = Icons.Rounded.Tune,
                    title = "主题颜色来源",
                    subtitle = "跟随系统壁纸配色，或基于自定义种子色生成",
                    currentValue = if (s.dynamicColor) "跟随系统壁纸" else "自定义种子配色",
                    onClick = { colorSourceDialog = true },
                )
                if (!s.dynamicColor) {
                    SettingItemRow(
                        icon = Icons.Rounded.ColorLens,
                        title = "种子配色",
                        subtitle = "14 套预置色 · Material You HCT 调色板",
                        currentValue = SeedOptions.firstOrNull { it.color.toArgb() == s.seedColor }?.name,
                        onClick = { seedDialog = true },
                    )
                    SettingItemRow(
                        icon = Icons.Rounded.Palette,
                        title = "配色风格",
                        subtitle = "色调焦点、中性、鲜明、高对比等风格",
                        currentValue = PaletteStyles.firstOrNull { it.first == s.paletteStyle }?.second,
                        onClick = { paletteDialog = true },
                        showDivider = false,
                    )
                } else {
                    SettingItemRow(
                        title = "种子配色与风格",
                        subtitle = "已开启系统动态取色，由系统壁纸决定配色",
                        showDivider = false,
                    )
                }
            }
        }

        item(key = "settings-download") {
            Column(Modifier.staggeredEntrance(2)) {
                SettingSectionTitle("下载与存储")
                SettingItemRow(
                    icon = Icons.Rounded.Download,
                    title = "自动合并为 MP4",
                    subtitle = "下载完成后自动将分片封装为 MP4（无需 FFmpeg）",
                    trailing = {
                        Switch(
                            checked = s.autoMerge,
                            onCheckedChange = vm::setAutoMerge,
                            colors = m3SwitchColors,
                        )
                    },
                )
                SettingItemRow(
                    icon = Icons.Rounded.DeleteSweep,
                    title = "下载完成后清理缓存",
                    subtitle = "仅删除临时分片与中间产物，保留已合并的 MP4 / M4A",
                    trailing = {
                        Switch(
                            checked = s.cleanupSegments,
                            onCheckedChange = vm::setCleanup,
                            colors = m3SwitchColors,
                        )
                    },
                )
                SettingItemRow(
                    icon = Icons.Rounded.FolderOpen,
                    title = "保存到公共下载目录",
                    subtitle = if (hasAllFiles) "其他播放器与文件管理器可直接读取" else "需先开启全部文件访问权限，否则使用应用私有目录",
                    trailing = {
                        Switch(
                            checked = s.usePublicDir && hasAllFiles,
                            onCheckedChange = { enabled ->
                                if (enabled && !hasAllFiles) {
                                    runCatching {
                                        context.startActivity(
                                            android.content.Intent(
                                                android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                                android.net.Uri.parse("package:${context.packageName}"),
                                            ),
                                        )
                                    }.onFailure {
                                        context.startActivity(
                                            android.content.Intent(
                                                android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION,
                                            ),
                                        )
                                    }
                                } else {
                                    vm.setUsePublicDir(enabled)
                                }
                            },
                            colors = m3SwitchColors,
                        )
                    },
                )
                SettingItemRow(
                    icon = Icons.Rounded.Layers,
                    title = "同时下载数",
                    subtitle = "同时进行的下载任务数量，最多 5 个，超出后自动排队",
                    currentValue = "${s.maxConcurrentTasks} 个",
                    onClick = { concurrentDialog = true },
                )
                var liveConcurrency by remember(s.concurrency) { mutableIntStateOf(s.concurrency) }
                SettingSliderRow(
                    icon = Icons.Rounded.Speed,
                    title = "并发分片数",
                    subtitle = "同时下载的分片数量，上限 32",
                    value = liveConcurrency.toFloat(),
                    valueRange = 1f..32f,
                    steps = 31,
                    valueText = "$liveConcurrency",
                    onValueChange = { liveConcurrency = it.roundToInt().coerceIn(1, 32) },
                    onValueChangeFinished = { vm.setConcurrency(liveConcurrency) },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.SettingRowHorizontal, vertical = Dimens.Space10),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "当前输出：${vm.currentOutputDir().absolutePath}",
                        fontSize = 11.sp,
                        lineHeight = 17.sp,
                        color = colors.onCardSecondary,
                        modifier = Modifier.weight(1f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.size(Dimens.Space12))
                    AnimatedButton(
                        onClick = { vm.clearDownloadCache() },
                        modifier = Modifier
                            .height(Dimens.ButtonHeight)
                            .widthIn(min = Dimens.ButtonMinWidth, max = Dimens.ButtonMaxWidth),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Text(
                            "立即清理缓存",
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        item(key = "settings-system") {
            Column(Modifier.staggeredEntrance(3)) {
                SettingSectionTitle("后台与权限")
                SettingItemRow(
                    icon = Icons.Rounded.BatterySaver,
                    title = "电池优化设置",
                    subtitle = "关闭对本应用的电池优化，避免厂商省电策略中断后台下载",
                    onClick = {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                                ),
                            )
                        }
                    },
                )
                SettingItemRow(
                    title = "后台下载保活",
                    subtitle = "下载运行在前台服务（dataSync）中，持有 WakeLock 并在通知栏显示实时进度与取消按钮；切到后台、锁屏时不会被系统暂停。",
                    showDivider = false,
                )
            }
        }

        item(key = "settings-about") {
            Column(Modifier.staggeredEntrance(4)) {
                SettingSectionTitle("关于")
                SettingItemRow(
                    icon = Icons.AutoMirrored.Rounded.Article,
                    title = "更新日志",
                    subtitle = "查看从 v1.0.0 起的全部版本更新记录",
                    onClick = { showChangelog = true },
                )
                SettingItemRow(
                    icon = Icons.Rounded.Description,
                    title = "开源项目利用说明",
                    subtitle = "依赖库、参考来源、许可证与项目主页",
                    onClick = { showOpenSource = true },
                )
                SettingItemRow(
                    icon = Icons.Rounded.Info,
                    title = "关于 流源析取",
                    subtitle = "版本、GitHub 项目主页、Issue 反馈、许可证与 AI 创作声明",
                    onClick = onOpenAbout,
                    showDivider = false,
                )
            }
        }
        item { Spacer(Modifier.height(4.dp)) }
    }
}
