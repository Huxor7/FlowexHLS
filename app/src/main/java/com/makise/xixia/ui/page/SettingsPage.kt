package com.makise.xixia.ui.page
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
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
import androidx.compose.runtime.rememberCoroutineScope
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
import java.util.Locale
import com.makise.xixia.BuildConfig
import com.makise.xixia.core.DiagnosticLog
import com.makise.xixia.core.ExternalEntryMode
import com.makise.xixia.core.CustomHeaders
import com.makise.xixia.core.MainViewModel
import com.makise.xixia.core.SettingsBackup
import com.makise.xixia.core.ThemeMode
import com.makise.xixia.ui.components.AnimatedButton
import com.makise.xixia.ui.components.BottomSelectDialog
import com.makise.xixia.ui.components.RequestHeadersDialog
import com.makise.xixia.ui.components.UpdateDialog
import com.makise.xixia.ui.components.SettingItemRow
import com.makise.xixia.ui.components.SettingSectionTitle
import com.makise.xixia.ui.components.SettingSliderRow
import com.makise.xixia.ui.components.staggeredEntrance
import com.makise.xixia.ui.theme.Dimens
import com.makise.xixia.ui.theme.LocalXixiaColors
import com.makise.xixia.ui.theme.PaletteStyles
import com.makise.xixia.ui.theme.SeedColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class ColorSource { WALLPAPER, CUSTOM }

private enum class FeedbackAction { COPY, ISSUE, CLEAR }

private data class SeedOption(val name: String, val color: Color)

private val SeedOptions = SeedColors.map { (name, color) -> SeedOption(name, color) }

@Composable
fun SettingsPage(
    vm: MainViewModel,
    onOpenInterfaceDesign: () -> Unit,
    onOpenAbout: () -> Unit = {},
) {
    val s by vm.settings.collectAsState()
    val outputDirPath by vm.outputDirPath.collectAsState()
    val colors = LocalXixiaColors.current
    val context = LocalContext.current

    // 权限查询涉及系统 Binder 调用，仅在界面恢复时刷新，避免滑动重组卡顿
    var hasAllFiles by remember { mutableStateOf(vm.repository.hasAllFilesAccess()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasAllFiles = vm.repository.hasAllFilesAccess()
    }
    var showUpdate by remember { mutableStateOf(false) }

    // 底部单选弹窗状态：所有枚举项不在主页面铺开
    var themeDialog by remember { mutableStateOf(false) }
    var colorSourceDialog by remember { mutableStateOf(false) }
    var seedDialog by remember { mutableStateOf(false) }
    var paletteDialog by remember { mutableStateOf(false) }
    var concurrentDialog by remember { mutableStateOf(false) }
    var entryDialog by remember { mutableStateOf(false) }
    var headersDialog by remember { mutableStateOf(false) }
    var feedbackDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = runCatching { vm.restoreSettings(uri) }.getOrDefault(false)
            Toast.makeText(
                context,
                if (ok) "设置已恢复并生效" else "无法读取该备份文件，请选择本应用导出的 JSON",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val cacheFreed by vm.cacheClearedEvent.collectAsState()
    LaunchedEffect(cacheFreed) {
        cacheFreed?.let { freed ->
            val mb = freed / (1024.0 * 1024.0)
            val text = if (freed > 0) String.format(Locale.getDefault(), "已清理缓存 %.2f MB，已合并的文件保留", mb) else "缓存已是空的"
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            vm.consumeCacheClearedEvent()
        }
    }

    if (showUpdate) {
        UpdateDialog(onDismiss = { showUpdate = false })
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
    val entryLabels = mapOf(
        ExternalEntryMode.MEDIA_ONLY to "仅视频与 m3u8（推荐）",
        ExternalEntryMode.ALL to "全部链接",
        ExternalEntryMode.OFF to "关闭",
    )
    if (entryDialog) {
        BottomSelectDialog(
            title = "外部跳转范围",
            options = ExternalEntryMode.entries.toList(),
            selected = s.externalEntryMode,
            onSelect = vm::setExternalEntryMode,
            onDismiss = { entryDialog = false },
            optionLabel = { entryLabels[it] ?: it.name },
            optionSubtitle = {
                when (it) {
                    ExternalEntryMode.MEDIA_ONLY -> "仅在视频 / 音频 / m3u8 与文本分享时出现「预览下载」"
                    ExternalEntryMode.ALL -> "任意网页链接也会出现「预览下载」，适合抓取嗅探不到的中转链"
                    ExternalEntryMode.OFF -> "不在任何系统「打开方式」中显示本应用"
                }
            },
        )
    }
    if (headersDialog) {
        RequestHeadersDialog(
            current = s.customHeaders,
            onSave = vm::setCustomHeaders,
            onDismiss = { headersDialog = false },
        )
    }
    if (feedbackDialog) {
        BottomSelectDialog(
            title = "反馈问题",
            options = FeedbackAction.entries.toList(),
            selected = FeedbackAction.COPY,
            onSelect = { action ->
                when (action) {
                    FeedbackAction.COPY -> {
                        val text = vm.diagnosticSnapshot()
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("析下 M3U8诊断信息", text))
                        Toast.makeText(context, "已复制脱敏诊断信息，可粘贴到 Issue 中", Toast.LENGTH_SHORT).show()
                    }
                    FeedbackAction.ISSUE -> runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://github.com/Huxor7/m3u8-parser-downloader/issues/new?template=bug_report.yml"),
                            ),
                        )
                    }.onFailure {
                        Toast.makeText(context, "无法打开浏览器", Toast.LENGTH_SHORT).show()
                    }
                    FeedbackAction.CLEAR -> {
                        DiagnosticLog.clear()
                        Toast.makeText(context, "已清空本地诊断日志", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { feedbackDialog = false },
            optionLabel = {
                when (it) {
                    FeedbackAction.COPY -> "复制脱敏诊断信息"
                    FeedbackAction.ISSUE -> "前往 GitHub 提交 Issue"
                    FeedbackAction.CLEAR -> "清空本地诊断日志"
                }
            },
            optionSubtitle = {
                when (it) {
                    FeedbackAction.COPY -> "包含版本、设备型号与最近日志，已隐藏链接鉴权参数"
                    FeedbackAction.ISSUE -> "打开项目的 Bug 反馈模板"
                    FeedbackAction.CLEAR -> "清除内存日志与本地崩溃记录，不影响下载记录"
                }
            },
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
                    subtitle = "仅删除临时分片与封装中间产物，保留 MP4 / M4A；关闭后分片保留在应用私有工作目录",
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
                    subtitle = "同时进行的下载任务数量（1–5），超出后自动排队；与下方的单任务下载线程数不同",
                    currentValue = "${s.maxConcurrentTasks} 个",
                    onClick = { concurrentDialog = true },
                )
                var liveConcurrency by remember(s.concurrency) { mutableIntStateOf(s.concurrency) }
                SettingSliderRow(
                    icon = Icons.Rounded.Speed,
                    title = "下载线程数",
                    subtitle = "单个任务同时下载的分片线程数，1–64；线程越多，单任务分片下载越快",
                    value = liveConcurrency.toFloat(),
                    valueRange = 1f..64f,
                    steps = 63,
                    valueText = "$liveConcurrency 线程",
                    onValueChange = { liveConcurrency = it.roundToInt().coerceIn(1, 64) },
                    onValueChangeFinished = { vm.setConcurrency(liveConcurrency) },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.SettingRowHorizontal, vertical = Dimens.Space10),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "当前输出：$outputDirPath",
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
                    icon = Icons.Rounded.Link,
                    title = "外部跳转范围",
                    subtitle = "控制系统「打开方式」中是否出现「预览下载」，避免普通网页链接误弹本应用",
                    currentValue = entryLabels[s.externalEntryMode],
                    onClick = { entryDialog = true },
                )
                SettingItemRow(
                    icon = Icons.Rounded.Key,
                    title = "自定义请求头",
                    subtitle = "为需要鉴权或防盗链的源站设置 Referer、Cookie、适用域名与请求头；仅本机保存，不随设置备份导出",
                    currentValue = if (s.customHeaders.isEmpty) "未设置" else "已启用",
                    onClick = { headersDialog = true },
                )
                SettingItemRow(
                    title = "后台下载保活",
                    subtitle = "下载运行在前台服务（dataSync）中，持有 WakeLock 并在通知栏显示汇总进度与逐任务取消；切到后台、锁屏时不会被系统暂停。",
                    showDivider = false,
                )
            }
        }

        item(key = "settings-maintenance") {
            Column(Modifier.staggeredEntrance(4)) {
                SettingSectionTitle("备份与排障")
                SettingItemRow(
                    icon = Icons.Rounded.FolderOpen,
                    title = "备份设置",
                    subtitle = "导出主题、缩放、底栏、并发与目录偏好为 JSON 文件（Cookie 与自定义请求头不含在内）",
                    onClick = {
                        val file = vm.exportSettings(context)
                        if (file != null) SettingsBackup.share(context, file)
                        else Toast.makeText(context, "备份失败", Toast.LENGTH_SHORT).show()
                    },
                )
                SettingItemRow(
                    icon = Icons.Rounded.Download,
                    title = "恢复设置",
                    subtitle = "从之前导出的 JSON 备份一键还原全部设置",
                    onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                )
                SettingItemRow(
                    icon = Icons.Rounded.BugReport,
                    title = "反馈问题",
                    subtitle = "复制脱敏诊断信息或前往 GitHub 提交 Issue",
                    onClick = { feedbackDialog = true },
                    showDivider = false,
                )
            }
        }

        item(key = "settings-about") {
            Column(Modifier.staggeredEntrance(4)) {
                SettingSectionTitle("关于")
                SettingItemRow(
                    icon = Icons.Rounded.SystemUpdate,
                    title = "检查更新",
                    subtitle = "对比 GitHub 最新版本，支持直接下载并安装",
                    currentValue = "v${BuildConfig.VERSION_NAME}",
                    onClick = { showUpdate = true },
                )
                SettingItemRow(
                    icon = Icons.Rounded.Info,
                    title = "关于 析下 M3U8",
                    subtitle = "版本、GitHub 项目主页、Issue 反馈与许可证",
                    onClick = onOpenAbout,
                    showDivider = false,
                )
            }
        }
        item { Spacer(Modifier.height(4.dp)) }
    }
}
