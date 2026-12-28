package com.makise.streamtie.ui.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.Button
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.makise.streamtie.core.MainViewModel
import com.makise.streamtie.data.DownloadTask
import com.makise.streamtie.data.Progress
import com.makise.streamtie.ui.components.BentoCard
import com.makise.streamtie.ui.components.SectionTitle
import com.makise.streamtie.ui.theme.LocalExtendedColors
import com.makise.streamtie.ui.theme.LocalUiDesign
import com.makise.streamtie.ui.theme.cardShape
import java.util.Locale

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return if (index == 0) "${bytes} B" else String.format(Locale.US, "%.1f %s", value, units[index])
}

private fun formatSpeed(bytesPerSec: Long): String =
    if (bytesPerSec <= 0L) "--" else "${formatBytes(bytesPerSec)}/s"

@Composable
fun TasksPage(vm: MainViewModel) {
    val tasks by vm.tasks.collectAsState()
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    val design = LocalUiDesign.current
    var pendingDelete by remember { mutableStateOf<DownloadTask?>(null) }

    pendingDelete?.let { task ->
        val hasFile = task.output?.exists() == true
        Dialog(onDismissRequest = { pendingDelete = null }) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = design.cardShape(),
                color = if (ext.isAmoled) ext.surfaceContainerLowest else ext.surfaceContainer,
                elevation = 8.dp,
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        "删除任务",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colors.onSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "「${task.title}」\n选择仅删除任务记录，还是同时删除已下载的文件。",
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = ext.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hasFile) {
                            Button(
                                onClick = {
                                    vm.deleteTask(task.id, deleteFile = true)
                                    pendingDelete = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = androidx.compose.material.ButtonDefaults.buttonColors(
                                    backgroundColor = MaterialTheme.colors.error,
                                    contentColor = MaterialTheme.colors.onError,
                                ),
                            ) { Text("删除文件与记录") }
                        }
                        OutlinedButton(
                            onClick = {
                                vm.deleteTask(task.id, deleteFile = false)
                                pendingDelete = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("仅删除记录") }
                        TextButton(
                            onClick = { pendingDelete = null },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("取消", color = ext.onSurfaceVariant) }
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.padding(top = 8.dp)) {
                Text("下载任务", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colors.onBackground)
                Spacer(Modifier.height(4.dp))
                Text("输出目录：${vm.currentOutputDir().absolutePath}", fontSize = 11.sp, color = ext.onSurfaceVariant)
            }
        }
        if (tasks.isEmpty()) {
            item {
                BentoCard {
                    SectionTitle("暂无任务", "在「下载」页粘贴 m3u8 地址开始")
                }
            }
        }
        items(tasks, key = { it.id }) { task ->
            val p = task.progress
            val active = p.stage in listOf(Progress.Stage.PARSING, Progress.Stage.DOWNLOADING, Progress.Stage.MERGING)
            val done = p.stage == Progress.Stage.DONE
            BentoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            task.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colors.onSurface,
                            maxLines = 2,
                        )
                        Spacer(Modifier.height(3.dp))
                        val stageText = when (p.stage) {
                            Progress.Stage.PARSING -> "解析中…"
                            Progress.Stage.DOWNLOADING ->
                                "下载中 ${(p.ratio * 100).toInt()}% · ${p.completed}/${p.total} 分片"
                            Progress.Stage.MERGING -> if (p.message.isNotBlank()) p.message else "正在封装 MP4"
                            Progress.Stage.DONE -> {
                                val file = task.output
                                if (file != null && file.exists()) {
                                    "完成 · ${file.name} · ${formatBytes(file.length())}"
                                } else "完成 · ${p.message}"
                            }
                            Progress.Stage.FAILED -> "失败 · ${p.message}"
                            Progress.Stage.CANCELLED -> "已取消"
                        }
                        Text(
                            stageText,
                            fontSize = 12.sp,
                            color = if (p.stage == Progress.Stage.FAILED) MaterialTheme.colors.error else ext.onSurfaceVariant,
                        )
                        if (p.stage == Progress.Stage.DOWNLOADING) {
                            Spacer(Modifier.height(3.dp))
                            val sizeText = if (p.bytesDownloaded > 0) {
                                "已下载 ${formatBytes(p.bytesDownloaded)}" +
                                    (if (p.totalBytes > 0) " / 预计 ${formatBytes(p.totalBytes)}" else "")
                            } else "正在准备分片…"
                            Text(
                                "$sizeText · 速度 ${formatSpeed(p.speedBps)}",
                                fontSize = 11.sp,
                                color = ext.onSurfaceVariant,
                            )
                        }
                    }
                    if (active) {
                        IconButton(onClick = { vm.cancelTask(task.id) }) {
                            Icon(Icons.Rounded.Close, "取消", tint = MaterialTheme.colors.onSurface)
                        }
                    }
                    if (done && task.output?.exists() == true) {
                        val file = task.output!!
                        if (file.extension.lowercase() in setOf("mp4", "m4a")) {
                            IconButton(onClick = { vm.repository.openFile(context, file) }) {
                                Icon(Icons.Rounded.PlayArrow, "播放", tint = MaterialTheme.colors.primary)
                            }
                        }
                        IconButton(onClick = { vm.repository.openFolder(context, file) }) {
                            Icon(Icons.Rounded.FolderOpen, "打开文件夹", tint = MaterialTheme.colors.primary, modifier = Modifier.size(22.dp))
                        }
                    }
                    IconButton(onClick = { pendingDelete = task }) {
                        Icon(Icons.Rounded.DeleteOutline, "删除", tint = ext.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                }
                val showProgress = active || done
                if (showProgress) {
                    Spacer(Modifier.height(10.dp))
                    if (active && (p.stage == Progress.Stage.PARSING || p.stage == Progress.Stage.MERGING)) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = MaterialTheme.colors.primary,
                            backgroundColor = ext.surfaceContainerHigh,
                        )
                    } else {
                        LinearProgressIndicator(
                            progress = if (done) 1f else p.ratio,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = MaterialTheme.colors.primary,
                            backgroundColor = ext.surfaceContainerHigh,
                        )
                    }
                }
                if (done && task.output?.exists() == true) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val file = task.output!!
                        if (file.extension.lowercase() in setOf("mp4", "m4a")) {
                            Button(
                                onClick = { vm.repository.openFile(context, file) },
                                modifier = Modifier.weight(1f).height(38.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("播放", fontSize = 12.sp)
                            }
                        }
                        OutlinedButton(
                            onClick = { vm.repository.openFolder(context, file) },
                            modifier = Modifier.weight(1f).height(38.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("文件夹", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(4.dp)) }
    }
}
