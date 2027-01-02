package com.makise.xixia.ui.page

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
import com.makise.xixia.core.MainViewModel
import com.makise.xixia.data.DownloadTask
import com.makise.xixia.data.Progress
import com.makise.xixia.data.ProgressMeasure
import com.makise.xixia.ui.components.AnimatedButton
import com.makise.xixia.ui.components.AnimatedIconButton
import com.makise.xixia.ui.components.AnimatedListItem
import com.makise.xixia.ui.components.AnimatedTaskCard
import com.makise.xixia.ui.components.BentoCard
import com.makise.xixia.ui.components.SectionTitle
import com.makise.xixia.ui.components.TaskCardState
import com.makise.xixia.ui.components.staggeredEntrance
import com.makise.xixia.ui.theme.Dimens
import com.makise.xixia.ui.theme.LocalXixiaColors
import com.makise.xixia.ui.theme.LocalUiDesign
import com.makise.xixia.ui.theme.cardShape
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
    val cancellingAll by vm.cancellingAll.collectAsState()
    val outputDirPath by vm.outputDirPath.collectAsState()
    val context = LocalContext.current
    val colors = LocalXixiaColors.current
    val design = LocalUiDesign.current
    var pendingDelete by remember { mutableStateOf<DownloadTask?>(null) }
    val activeCount = tasks.count { t ->
        t.progress.stage in listOf(
            Progress.Stage.QUEUED,
            Progress.Stage.PARSING,
            Progress.Stage.DOWNLOADING,
            Progress.Stage.MERGING,
        )
    }
    val totalSpeed = tasks.sumOf { it.progress.speedBps }
    val finishedCount = tasks.size - activeCount

    pendingDelete?.let { task ->
        val hasFile = task.output?.exists() == true
        val hasTemp = remember(task.id, task.progress.stage) { vm.hasTemporaryFiles(task) }
        Dialog(onDismissRequest = { pendingDelete = null }) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = design.cardShape(),
                color = colors.cardElevated,
                shadowElevation = 8.dp,
            ) {
                Column(Modifier.padding(Dimens.Space20)) {
                    Text(
                        "删除任务",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onCard,
                    )
                    Spacer(Modifier.height(Dimens.Space8))
                    Text(
                        "「${task.title}」\n选择仅删除任务记录，还是同时删除${if (hasFile) "已下载的文件" else "下载缓存文件"}。",
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = colors.onCardSecondary,
                    )
                    Spacer(Modifier.height(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.Space8)) {
                        if (hasFile) {
                            AnimatedButton(
                                onClick = {
                                    vm.deleteTask(task.id, deleteFile = true)
                                    pendingDelete = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("删除文件与记录") }
                        } else if (hasTemp) {
                            AnimatedButton(
                                onClick = {
                                    vm.deleteTask(task.id, deleteFile = true)
                                    pendingDelete = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("删除任务与缓存文件") }
                        }
                        AnimatedButton(
                            onClick = {
                                vm.deleteTask(task.id, deleteFile = false)
                                pendingDelete = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                            outlined = true,
                        ) { Text("仅删除记录") }
                        AnimatedButton(
                            onClick = { pendingDelete = null },
                            modifier = Modifier.fillMaxWidth(),
                            textOnly = true,
                        ) { Text("取消", color = colors.onCardSecondary) }
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = Dimens.PageHorizontal,
            end = Dimens.PageHorizontal,
            bottom = Dimens.BottomContentInset,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.ListSpacing),
    ) {
        item(key = "tasks-header") {
            Column(Modifier.padding(top = 8.dp).staggeredEntrance(0)) {
                Text(
                    "下载任务",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onCard,
                )
                Spacer(Modifier.height(Dimens.Space4))
                Text(
                    "输出目录：$outputDirPath",
                    fontSize = 11.sp,
                    color = colors.onCardSecondary,
                )
            }
        }
        if (tasks.isNotEmpty()) {
            item(key = "tasks-overview") {
                AnimatedListItem(index = 1) {
                    BentoCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "进行中 $activeCount 个 · 总速度 ${formatSpeed(totalSpeed)}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onCard,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "共 ${tasks.size} 条任务记录",
                                    fontSize = 11.sp,
                                    color = colors.onCardSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (activeCount > 0 || cancellingAll || finishedCount > 0) {
                            Spacer(Modifier.height(Dimens.Space10))
                            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Space8)) {
                                if (activeCount > 0 || cancellingAll) {
                                    AnimatedButton(
                                        onClick = vm::cancelAllTasks,
                                        enabled = !cancellingAll,
                                        modifier = Modifier.weight(1f).height(Dimens.CompactButtonHeight),
                                        outlined = true,
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                    ) {
                                        if (cancellingAll) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Spacer(Modifier.size(4.dp))
                                            Text("正在取消", fontSize = 12.sp)
                                        } else {
                                            Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text("全部取消", fontSize = 12.sp)
                                        }
                                    }
                                }
                                if (finishedCount > 0) {
                                    AnimatedButton(
                                        onClick = vm::clearFinishedTasks,
                                        modifier = Modifier.weight(1f).height(Dimens.CompactButtonHeight),
                                        outlined = true,
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                    ) {
                                        Icon(Icons.Rounded.DeleteSweep, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("清理已完成", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (tasks.isEmpty()) {
            item(key = "tasks-empty") {
                AnimatedListItem(index = 1) {
                    BentoCard {
                        SectionTitle("暂无任务", "在「下载」页粘贴网页、m3u8 或视频直链开始")
                    }
                }
            }
        }
        itemsIndexed(tasks, key = { _, task -> task.id }) { index, task ->
            val p = task.progress
            val active = p.stage in listOf(
                Progress.Stage.QUEUED,
                Progress.Stage.PARSING,
                Progress.Stage.DOWNLOADING,
                Progress.Stage.MERGING,
            )
            val done = p.stage == Progress.Stage.DONE
            val failed = p.stage == Progress.Stage.FAILED
            val cardState = when {
                active -> TaskCardState.ACTIVE
                done -> TaskCardState.DONE
                failed -> TaskCardState.FAILED
                else -> TaskCardState.CANCELLED
            }
            val stageText = when (p.stage) {
                Progress.Stage.QUEUED -> p.message.ifBlank { "排队中…" }
                Progress.Stage.PARSING -> "解析中…"
                Progress.Stage.DOWNLOADING -> if (p.measure == ProgressMeasure.BYTES) {
                    "下载中 ${(p.ratio * 100).toInt()}% · ${formatBytes(p.bytesDownloaded)} / ${formatBytes(p.totalBytes)}"
                } else {
                    "下载中 ${(p.ratio * 100).toInt()}% · ${p.completed}/${p.total} 分片"
                }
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
            // 三个指标各自独立成胶囊，放进单独一行；不使用 / 或 · 分隔，
            // 等宽 + 固定行高 + 单行省略，杜绝数字变化引起的文字上下跳动
            val metrics = if (p.stage == Progress.Stage.DOWNLOADING) {
                buildList {
                    if (p.bytesDownloaded > 0) {
                        add("已下载 ${formatBytes(p.bytesDownloaded)}")
                        if (p.totalBytes > 0) add("预计 ${formatBytes(p.totalBytes)}")
                    }
                    add("速度 ${formatSpeed(p.speedBps)}")
                }
            } else emptyList()
            // 排队中的任务还没有进度可言，不显示进度条
            val showProgress = (active && p.stage != Progress.Stage.QUEUED) || done
            val progress = when {
                !showProgress -> null
                done -> 1f
                p.stage == Progress.Stage.DOWNLOADING -> p.ratio
                else -> null
            }
            AnimatedTaskCard(
                title = task.title,
                state = cardState,
                statusText = stageText,
                metrics = metrics,
                progress = progress,
                showProgress = showProgress,
                index = index + 1,
                modifier = Modifier.animateItem(),
                headerActions = {
                    if (active) {
                        AnimatedIconButton(onClick = { vm.cancelTask(task.id) }) {
                            Icon(Icons.Rounded.Close, "取消", tint = colors.onCard)
                        }
                    }
                    if (done && task.output?.exists() == true) {
                        val file = task.output!!
                        if (vm.repository.isPlayableFile(file)) {
                            AnimatedIconButton(onClick = { vm.repository.openFile(context, file) }) {
                                Icon(Icons.Rounded.PlayArrow, "播放", tint = colors.accent)
                            }
                        }
                        AnimatedIconButton(onClick = { vm.repository.shareFile(context, file) }) {
                            Icon(
                                Icons.Rounded.Share,
                                "打开方式",
                                tint = colors.accent,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    AnimatedIconButton(onClick = { pendingDelete = task }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            "删除",
                            tint = colors.onCardSecondary,
                            modifier = Modifier.size(Dimens.IconSizeMedium),
                        )
                    }
                },
                footer = {
                    if (done && task.output?.exists() == true) {
                        val file = task.output!!
                        Spacer(Modifier.height(Dimens.Space10))
                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Space8)) {
                            if (vm.repository.isPlayableFile(file)) {
                                AnimatedButton(
                                    onClick = { vm.repository.openFile(context, file) },
                                    modifier = Modifier.weight(1f).height(Dimens.CompactButtonHeight),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("播放", fontSize = 12.sp)
                                }
                            }
                            AnimatedButton(
                                onClick = { vm.repository.shareFile(context, file) },
                                modifier = Modifier.weight(1f).height(Dimens.CompactButtonHeight),
                                outlined = true,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("打开方式", fontSize = 12.sp)
                            }
                        }
                    }
                    if ((failed || p.stage == Progress.Stage.CANCELLED) && task.canResume) {
                        Spacer(Modifier.height(Dimens.Space10))
                        AnimatedButton(
                            onClick = { vm.resumeTask(task.id) },
                            modifier = Modifier.fillMaxWidth().height(Dimens.CompactButtonHeight),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("继续下载", fontSize = 12.sp)
                        }
                    }
                },
            )
        }
        item { Spacer(Modifier.height(4.dp)) }
    }
}
