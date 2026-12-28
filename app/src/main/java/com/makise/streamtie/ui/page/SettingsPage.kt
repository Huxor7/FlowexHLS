@file:OptIn(androidx.compose.material.ExperimentalMaterialApi::class)

package com.makise.streamtie.ui.page

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Button
import androidx.compose.material.FilterChip
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import com.makise.streamtie.BuildConfig
import com.makise.streamtie.core.MainViewModel
import com.makise.streamtie.core.ThemeMode
import com.makise.streamtie.ui.components.BentoCard
import com.makise.streamtie.ui.components.ChangelogDialog
import com.makise.streamtie.ui.components.GlassSlider
import com.makise.streamtie.ui.components.OpenSourceDialog
import com.makise.streamtie.ui.components.SectionTitle
import com.makise.streamtie.ui.components.SettingsNavigationEntries
import com.makise.streamtie.ui.components.SwitchRow
import com.makise.streamtie.ui.theme.LocalExtendedColors
import com.makise.streamtie.ui.theme.PaletteStyles
import com.makise.streamtie.ui.theme.SeedColors
import kotlin.math.roundToInt

@Composable
fun SettingsPage(vm: MainViewModel, onOpenInterfaceDesign: () -> Unit) {
    val s by vm.settings.collectAsState()
    val ext = LocalExtendedColors.current
    val context = LocalContext.current
    // 权限查询涉及系统 Binder 调用，仅在界面恢复与设置变化时刷新，避免滑动重组卡顿
    var hasAllFiles by remember { mutableStateOf(vm.repository.hasAllFilesAccess()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasAllFiles = vm.repository.hasAllFilesAccess()
    }
    var showChangelog by remember { mutableStateOf(false) }
    var showOpenSource by remember { mutableStateOf(false) }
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

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(Modifier.padding(top = 8.dp)) {
                Text("外观与设置", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colors.onBackground)
                Spacer(Modifier.height(4.dp))
                Text("Material × Liquid Glass · 界面设计可自定义圆角、字体、帧率", fontSize = 13.sp, color = ext.onSurfaceVariant)
            }
        }

        item {
            SettingsNavigationEntries(
                onOpenInterfaceDesign = onOpenInterfaceDesign,
                onOpenChangelog = { showChangelog = true },
                onOpenOpenSource = { showOpenSource = true },
            )
        }

        item {
            BentoCard {
                SectionTitle("明暗模式")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ThemeMode.SYSTEM to "跟随系统",
                        ThemeMode.LIGHT to "浅色",
                        ThemeMode.DARK to "深色",
                        ThemeMode.AMOLED to "AMOLED 纯黑",
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = s.themeMode == mode,
                            onClick = { vm.setThemeMode(mode) },
                            content = { Text(label, fontSize = 12.sp) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                SwitchRow(
                    title = "系统壁纸动态取色",
                    subtitle = "Android 12+ 从壁纸主色生成 Material You 配色",
                    checked = s.dynamicColor,
                    onCheckedChange = vm::setDynamicColor,
                )
            }
        }

        item {
            BentoCard {
                SectionTitle("种子配色", "14 套预置色 · HCT 动态调色板")
                Spacer(Modifier.height(12.dp))
                for (row in SeedColors.chunked(7)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        row.forEach { (name, color) ->
                            val selected = s.seedColor == color.toArgb()
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable { vm.setSeedColor(color.toArgb()) }
                                    .padding(4.dp),
                            ) {
                                Spacer(
                                    Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colors.onSurface else ext.outline,
                                            shape = CircleShape,
                                        )
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(name, fontSize = 10.sp, color = ext.onSurfaceVariant)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text("配色风格", fontSize = 13.sp, color = ext.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                for (row in PaletteStyles.chunked(3)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (key, label) ->
                            FilterChip(
                                selected = s.paletteStyle == key,
                                onClick = { vm.setPaletteStyle(key) },
                                content = { Text(label, fontSize = 12.sp) },
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }

        item {
            BentoCard {
                SectionTitle("下载与合并")
                Spacer(Modifier.height(10.dp))
                SwitchRow(
                    title = "自动合并为 MP4",
                    subtitle = "下载后自动将分片封装为 MP4（兼容 TS / fMP4，无需 FFmpeg）",
                    checked = s.autoMerge,
                    onCheckedChange = vm::setAutoMerge,
                )
                Spacer(Modifier.height(8.dp))
                SwitchRow(
                    title = "下载完成后清理缓存（仅保留合并后内容）",
                    subtitle = "自动删除临时分片与中间文件，只保留最终 MP4；开启后可随时手动清理",
                    checked = s.cleanupSegments,
                    onCheckedChange = vm::setCleanup,
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { vm.clearDownloadCache() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("立即清理下载缓存（保留已合并文件）")
                }
                Spacer(Modifier.height(8.dp))
                SwitchRow(
                    title = "保存到公共「下载 / StreamTie」",
                    subtitle = if (hasAllFiles) "其他播放器与文件管理器可直接读取" else "需先开启「全部文件访问权限」，否则使用应用私有目录",
                    checked = s.usePublicDir && hasAllFiles,
                    onCheckedChange = { enabled ->
                        if (enabled && !hasAllFiles) {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(
                                        android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                        android.net.Uri.parse("package:${context.packageName}"),
                                    )
                                )
                            }.onFailure {
                                context.startActivity(
                                    android.content.Intent(
                                        android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION,
                                    )
                                )
                            }
                        } else {
                            vm.setUsePublicDir(enabled)
                        }
                    },
                )
                Spacer(Modifier.height(6.dp))
                Text("当前输出：${vm.currentOutputDir().absolutePath}", fontSize = 11.sp, color = ext.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                var liveConcurrency by remember(s.concurrency) { mutableIntStateOf(s.concurrency) }
                Text("并发分片数：$liveConcurrency", fontSize = 14.sp, color = MaterialTheme.colors.onSurface)
                GlassSlider(
                    value = liveConcurrency.toFloat(),
                    valueRange = 1f..32f,
                    steps = 31,
                    onValueChange = { liveConcurrency = it.roundToInt().coerceIn(1, 32) },
                    onValueChangeFinished = { vm.setConcurrency(liveConcurrency) },
                )
            }
        }

        item {
            BentoCard {
                SectionTitle("后台下载保活")
                Spacer(Modifier.height(6.dp))
                Text(
                    "下载运行在前台服务（dataSync）中，持有 WakeLock 并在通知栏实时显示进度与取消按钮；" +
                        "切到后台、锁屏或长时间运行时不会被系统暂停。部分厂商的激进省电策略仍可能限制后台网络，建议关闭对本应用的电池优化。",
                    fontSize = 12.sp,
                    lineHeight = 20.sp,
                    color = ext.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        )
                    }
                }) {
                    Text("电池优化设置")
                }
            }
        }

        item {
            BentoCard {
                SectionTitle("关于 StreamTie", "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Kotlin · Jetpack Compose (Material 2 组件基座) · MaterialKolor 动态配色 · " +
                        "Media3 ExoPlayer 预览 / Muxer 封装 · SDF 液态玻璃 Dock · OkHttp",
                    fontSize = 12.sp,
                    lineHeight = 20.sp,
                    color = ext.onSurfaceVariant,
                )
            }
        }
    }
}
