package com.makise.flowexhls.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallDesktop
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.makise.flowexhls.BuildConfig
import com.makise.flowexhls.core.LatestRelease
import com.makise.flowexhls.core.UpdateChecker
import com.makise.flowexhls.ui.theme.Dimens
import com.makise.flowexhls.ui.theme.LocalFlowexColors
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private sealed interface UpdateState {
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Error(val message: String) : UpdateState
    data class Available(val release: LatestRelease) : UpdateState
    data class Downloading(val percent: Int, val speedBps: Long) : UpdateState
    data class Downloaded(val file: File, val version: String, val htmlUrl: String) : UpdateState
}

/**
 * 检查更新窗口：居中不铺满屏幕，周边全透明，底层设置页依旧可见。
 * 自动对比当前版本与 GitHub 最新 Release；有新版本时标红提示并支持直接下载与安装。
 */
@Composable
fun UpdateDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalFlowexColors.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Checking) }

    fun check() {
        state = UpdateState.Checking
        scope.launch {
            state = runCatching { UpdateChecker.fetchLatest() }
                .fold(
                    onSuccess = { latest ->
                        if (UpdateChecker.isNewer(latest.version, BuildConfig.VERSION_NAME)) {
                            UpdateState.Available(latest)
                        } else {
                            UpdateState.UpToDate
                        }
                    },
                    onFailure = { UpdateState.Error(it.message ?: "网络异常，请稍后重试") },
                )
        }
    }

    fun startDownload(release: LatestRelease) {
        val apkUrl = release.apkUrl
        if (apkUrl == null) {
            openBrowser(context, release.htmlUrl)
            return
        }
        state = UpdateState.Downloading(0, 0L)
        scope.launch {
            state = runCatching {
                UpdateChecker.downloadApk(context, apkUrl, release.version) { downloaded, total, speed ->
                    val percent = if (total > 0) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                    state = UpdateState.Downloading(percent, speed)
                }
            }.fold(
                onSuccess = { UpdateState.Downloaded(it, release.version, release.htmlUrl) },
                onFailure = { UpdateState.Error(it.message ?: "下载失败，请重试") },
            )
        }
    }

    LaunchedEffect(Unit) { check() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = state !is UpdateState.Downloading,
            dismissOnClickOutside = state !is UpdateState.Downloading,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(30.dp),
            color = colors.sheet,
            shadowElevation = 10.dp,
        ) {
            Column(Modifier.padding(Dimens.Space20)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        "检查更新",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onCard,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, "关闭", tint = colors.onCardSecondary, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "当前版本 v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    fontSize = 12.sp,
                    color = colors.onCardSecondary,
                    maxLines = 1,
                )
                Spacer(Modifier.height(16.dp))

                when (val current = state) {
                    UpdateState.Checking -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(30.dp),
                                strokeWidth = 3.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(12.dp))
                            Text("正在检查最新版本…", fontSize = 13.sp, color = colors.onCardSecondary)
                        }
                    }

                    UpdateState.UpToDate -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "当前为最新版",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "v${BuildConfig.VERSION_NAME} 已是 GitHub 上的最新版本",
                                fontSize = 12.sp,
                                color = colors.onCardSecondary,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        AnimatedButton(
                            onClick = { check() },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            outlined = true,
                        ) { Text("重新检查") }
                    }

                    is UpdateState.Error -> {
                        Text(
                            current.message,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(16.dp))
                        AnimatedButton(
                            onClick = { check() },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                        ) { Text("重试") }
                    }

                    is UpdateState.Available -> {
                        Text(
                            "发现新版本 v${current.release.version}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            current.release.name,
                            fontSize = 13.sp,
                            color = colors.onCard,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (current.release.notes.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                current.release.notes,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = colors.onCardSecondary,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { openBrowser(context, current.release.htmlUrl) }) {
                            Text("打开 GitHub 最新版本页", fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        AnimatedButton(
                            onClick = { startDownload(current.release) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("更新", fontSize = 15.sp)
                        }
                    }

                    is UpdateState.Downloading -> {
                        Text(
                            "正在下载最新更新包…",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.onCard,
                        )
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { current.percent / 100f },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = colors.progressTrack,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth()) {
                            Text("${current.percent}%", fontSize = 12.sp, color = colors.onCardSecondary)
                            Spacer(Modifier.weight(1f))
                            Text(
                                formatSpeed(current.speedBps),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        AnimatedButton(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            outlined = true,
                        ) { Text("取消") }
                    }

                    is UpdateState.Downloaded -> {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "v${current.version} 下载完成",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onCard,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "安装包已保存，点击下方按钮即可进入系统安装界面",
                            fontSize = 12.sp,
                            color = colors.onCardSecondary,
                        )
                        Spacer(Modifier.height(16.dp))
                        AnimatedButton(
                            onClick = { UpdateChecker.installApk(context, current.file) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Rounded.InstallDesktop, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("安装", fontSize = 15.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = { openBrowser(context, current.htmlUrl) }) {
                            Text("查看更新说明", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun openBrowser(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

private fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return "0 KB/s"
    val units = arrayOf("B/s", "KB/s", "MB/s", "GB/s")
    var value = bytesPerSec.toDouble()
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return String.format(Locale.US, "%.1f %s", value, units[index])
}
