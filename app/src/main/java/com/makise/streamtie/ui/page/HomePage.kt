@file:OptIn(androidx.compose.material.ExperimentalMaterialApi::class)

package com.makise.streamtie.ui.page

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.AlertDialog
import androidx.compose.material.Button
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.FilterChip
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.TextFieldColors
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makise.streamtie.PreviewActivity
import com.makise.streamtie.core.MainViewModel
import com.makise.streamtie.data.DownloadMode
import com.makise.streamtie.ui.components.BentoCard
import com.makise.streamtie.ui.components.PermissionCards
import com.makise.streamtie.ui.components.SectionTitle
import com.makise.streamtie.ui.components.SwitchRow
import com.makise.streamtie.ui.theme.LocalExtendedColors

@Composable
private fun appTextFieldColors(): TextFieldColors {
    val ext = LocalExtendedColors.current
    return TextFieldDefaults.outlinedTextFieldColors(
        textColor = MaterialTheme.colors.onSurface,
        cursorColor = MaterialTheme.colors.primary,
        focusedBorderColor = MaterialTheme.colors.primary,
        unfocusedBorderColor = ext.outline,
        placeholderColor = ext.onSurfaceVariant,
        leadingIconColor = ext.onSurfaceVariant,
        trailingIconColor = ext.onSurfaceVariant,
        focusedLabelColor = MaterialTheme.colors.primary,
        unfocusedLabelColor = ext.onSurfaceVariant,
    )
}

@Composable
fun HomePage(
    vm: MainViewModel,
    onGoTasks: () -> Unit,
    notificationGranted: Boolean = true,
    onRequestNotification: () -> Unit = {},
) {
    val url by vm.url.collectAsState()
    val source by vm.source.collectAsState()
    val parsing by vm.parsing.collectAsState()
    val error by vm.parseError.collectAsState()
    val settings by vm.settings.collectAsState()
    val variant by vm.selectedVariant.collectAsState()
    val audio by vm.selectedAudio.collectAsState()
    val importedName by vm.importedName.collectAsState()
    val previewState by vm.previewRequest.collectAsState()
    val fileName by vm.fileName.collectAsState()
    val mode by vm.downloadMode.collectAsState()
    val ext = LocalExtendedColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val pickM3u8 = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importPlaylist(uri)
    }
    var showRename by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }

    LaunchedEffect(previewState) {
        previewState?.let { pv ->
            PreviewActivity.start(context, pv.url, pv.title, pv.isLocalPlaylist)
            vm.consumePreviewRequest()
        }
    }

    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("重命名文件", color = MaterialTheme.colors.onSurface) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("文件名（无需扩展名）") },
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setFileName(renameText)
                    showRename = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) { Text("取消") }
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(Modifier.padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = MaterialTheme.colors.primary,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "StreamTie",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colors.onBackground,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "为流畅而生 · m3u8 下载与音视频合并",
                    fontSize = 13.sp,
                    color = ext.onSurfaceVariant,
                )
            }
        }

        item {
            BentoCard {
                SectionTitle("播放列表地址", "支持 Master / Media 列表、AES-128、fMP4 与独立音轨")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = vm::setUrl,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("https://example.com/video/index.m3u8") },
                    leadingIcon = { Icon(Icons.Rounded.Link, null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        IconButton(onClick = {
                            val pasted = clipboard.getText()?.text?.trim().orEmpty()
                            if (pasted.isNotBlank()) vm.setUrl(pasted)
                        }) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = "粘贴", modifier = Modifier.size(20.dp))
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    shape = MaterialTheme.shapes.medium,
                    colors = appTextFieldColors(),
                )
                if (importedName != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "已导入文件：$importedName",
                        fontSize = 12.sp,
                        color = MaterialTheme.colors.primary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                // 四个操作按钮统一尺寸：两行两列，等宽等高
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = vm::resolve,
                        enabled = !parsing && url.isNotBlank(),
                        modifier = Modifier.weight(1f).height(46.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        if (parsing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colors.onPrimary,
                            )
                        } else {
                            Icon(Icons.Rounded.Link, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("解析地址", fontSize = 13.sp, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = vm::requestPreview,
                        enabled = !parsing && (url.isNotBlank() || source != null),
                        modifier = Modifier.weight(1f).height(46.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("预览", fontSize = 13.sp, maxLines = 1)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { pickM3u8.launch(arrayOf("*/*")) },
                        enabled = !parsing,
                        modifier = Modifier.weight(1f).height(46.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("导入 m3u8", fontSize = 13.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onGoTasks,
                        modifier = Modifier.weight(1f).height(46.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ListAlt, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("查看任务", fontSize = 13.sp, maxLines = 1)
                    }
                }
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error!!, color = MaterialTheme.colors.error, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        }

        if (source != null) {
            val s = source!!
            item {
                BentoCard {
                    SectionTitle(s.title, "已解析 ${s.variants.size} 路视频 · ${s.audios.size} 路独立音轨")
                    Spacer(Modifier.height(12.dp))

                    val displayName = fileName?.takeIf { it.isNotBlank() } ?: s.title
                    val extName = if (mode == DownloadMode.AUDIO_ONLY) "m4a" else "mp4"
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("输出文件名", fontSize = 12.sp, color = ext.onSurfaceVariant)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "$displayName.$extName",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colors.onSurface,
                                maxLines = 2,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                renameText = displayName
                                showRename = true
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("重命名", fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    if (s.variants.isNotEmpty() && mode != DownloadMode.AUDIO_ONLY) {
                        Text("清晰度", fontSize = 13.sp, color = ext.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            s.variants.forEachIndexed { index, v ->
                                FilterChip(
                                    selected = variant == index,
                                    onClick = { vm.setVariant(index) },
                                    content = { Text(v.label, fontSize = 12.sp) },
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    if (s.audios.isNotEmpty() && mode != DownloadMode.VIDEO_ONLY) {
                        Text("音频音轨", fontSize = 13.sp, color = ext.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = audio == null,
                                onClick = { vm.setAudio(null) },
                                content = { Text("内嵌音轨", fontSize = 12.sp) },
                            )
                            s.audios.forEachIndexed { index, a ->
                                FilterChip(
                                    selected = audio == index,
                                    onClick = { vm.setAudio(index) },
                                    content = { Text(a.label, fontSize = 12.sp) },
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    Text("下载内容", fontSize = 13.sp, color = ext.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = mode == DownloadMode.BOTH,
                            onClick = { vm.setDownloadMode(DownloadMode.BOTH) },
                            content = { Text("视频 + 音频", fontSize = 12.sp) },
                        )
                        FilterChip(
                            selected = mode == DownloadMode.VIDEO_ONLY,
                            onClick = { vm.setDownloadMode(DownloadMode.VIDEO_ONLY) },
                            content = { Text("仅视频", fontSize = 12.sp) },
                        )
                        FilterChip(
                            selected = mode == DownloadMode.AUDIO_ONLY,
                            onClick = { vm.setDownloadMode(DownloadMode.AUDIO_ONLY) },
                            content = { Text("仅音频", fontSize = 12.sp) },
                        )
                    }
                    Spacer(Modifier.height(12.dp))

                    SwitchRow(
                        title = "自动合并为 MP4",
                        subtitle = "下载完成后自动封装为 MP4，无需手动操作",
                        checked = settings.autoMerge,
                        onCheckedChange = vm::setAutoMerge,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = vm::previewCurrent,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("预览视频")
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            vm.startDownload()
                            onGoTasks()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            when (mode) {
                                DownloadMode.BOTH -> if (settings.autoMerge) "开始下载并合并 MP4" else "开始下载分片"
                                DownloadMode.VIDEO_ONLY -> if (settings.autoMerge) "仅下载视频（MP4）" else "仅下载视频分片"
                                DownloadMode.AUDIO_ONLY -> if (settings.autoMerge) "仅下载音频（M4A）" else "仅下载音频分片"
                            }
                        )
                    }
                }
            }
        }

        item {
            PermissionCards(vm, notificationGranted, onRequestNotification)
        }

        item {
            BentoCard {
                SectionTitle("支持能力")
                Spacer(Modifier.height(6.dp))
                Text(
                    "• 多码率清晰度与独立音轨选择\n" +
                        "• AES-128 加密与 EXT-X-BYTERANGE 分片\n" +
                        "• fMP4 (EXT-X-MAP) 与断点续传\n" +
                        "• 视频 + 音频无损合并为 MP4，支持仅视频 / 仅音频\n" +
                        "• 支持导入本地 m3u8 文件与在线预览",
                    fontSize = 12.sp,
                    lineHeight = 20.sp,
                    color = ext.onSurfaceVariant,
                )
            }
        }
    }
}
