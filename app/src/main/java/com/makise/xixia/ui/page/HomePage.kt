package com.makise.xixia.ui.page

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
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
import com.makise.xixia.PreviewActivity
import com.makise.xixia.core.MainViewModel
import com.makise.xixia.data.DownloadMode
import com.makise.xixia.ui.components.AnimatedButton
import com.makise.xixia.ui.components.AnimatedIconButton
import com.makise.xixia.ui.components.AnimatedListItem
import com.makise.xixia.ui.components.BentoCard
import com.makise.xixia.ui.components.CapsuleLoadingBar
import com.makise.xixia.ui.components.PermissionCards
import com.makise.xixia.ui.components.SectionTitle
import com.makise.xixia.ui.components.SwitchRow
import com.makise.xixia.ui.components.staggeredEntrance
import com.makise.xixia.ui.theme.Dimens
import com.makise.xixia.ui.theme.LocalXixiaColors
import com.makise.xixia.ui.theme.flowexTextFieldColors

@Composable
fun HomePage(
    vm: MainViewModel,
    onGoTasks: () -> Unit,
    onOpenHistory: () -> Unit = {},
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
    val colors = LocalXixiaColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val pickM3u8 = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importPlaylist(uri)
    }
    var showRename by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }

    LaunchedEffect(previewState) {
        val pv = previewState ?: return@LaunchedEffect
        // 先消费一次性请求，避免启动失败或重组时重复拉起预览页
        vm.consumePreviewRequest()
        runCatching {
            PreviewActivity.start(
                context = context,
                url = pv.url,
                title = pv.title,
                isLocal = pv.isLocalPlaylist,
                isDirectVideo = pv.isDirectVideo,
                variantUri = pv.variantUri,
                audioUri = pv.audioUri,
            )
        }.onFailure {
            com.makise.xixia.core.DiagnosticLog.error("preview", "start failed: ${it.message}")
        }
    }

    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("重命名文件", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("文件名（无需扩展名）") },
                    colors = flowexTextFieldColors(),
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
        contentPadding = PaddingValues(
            start = Dimens.PageHorizontal,
            end = Dimens.PageHorizontal,
            bottom = Dimens.BottomContentInset,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.SectionSpacing),
    ) {
        item(key = "home-header") {
            Column(Modifier.padding(top = 8.dp).staggeredEntrance(0)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "析下 M3U8",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onCard,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "为流畅而生 · m3u8 下载与音视频合并",
                    fontSize = 13.sp,
                    color = colors.onCardSecondary,
                )
            }
        }

        item(key = "home-url") {
            AnimatedListItem(index = 1) {
            BentoCard {
                SectionTitle(
                    "网页或视频地址",
                    "粘贴网站播放页会自动穿透提取 m3u8；也支持 m3u8 列表与 mp4 / m4v / mov / webm 直链",
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = vm::setUrl,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("粘贴网页链接、m3u8 地址或视频直链") },
                    leadingIcon = { Icon(Icons.Rounded.Link, null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        AnimatedIconButton(onClick = {
                            val pasted = clipboard.getText()?.text?.trim().orEmpty()
                            if (pasted.isNotBlank()) vm.setUrl(pasted)
                        }) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = "粘贴", modifier = Modifier.size(20.dp))
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    shape = MaterialTheme.shapes.medium,
                    colors = flowexTextFieldColors(),
                )
                if (importedName != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "已导入文件：$importedName",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                // 四个操作按钮统一尺寸：两行两列，等宽等高
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnimatedButton(
                        onClick = { if (parsing) vm.cancelResolve() else vm.resolve() },
                        enabled = parsing || url.isNotBlank(),
                        modifier = Modifier.weight(1f).height(46.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        if (parsing) {
                            Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("取消解析", fontSize = 13.sp, maxLines = 1)
                        } else {
                            Icon(Icons.Rounded.Link, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("解析地址", fontSize = 13.sp, maxLines = 1)
                        }
                    }
                    AnimatedButton(
                        outlined = true,
                        onClick = onOpenHistory,
                        modifier = Modifier.weight(1f).height(46.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Icon(Icons.Rounded.History, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("历史", fontSize = 13.sp, maxLines = 1)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnimatedButton(
                        outlined = true,
                        onClick = { pickM3u8.launch(arrayOf("*/*")) },
                        enabled = !parsing,
                        modifier = Modifier.weight(1f).height(46.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("导入 m3u8", fontSize = 13.sp, maxLines = 1)
                    }
                    AnimatedButton(
                        outlined = true,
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
                    Text(error!!, color = colors.error, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
            }
        }

        if (parsing) {
            item(key = "home-loading") {
                CapsuleLoadingBar(modifier = Modifier.padding(vertical = 2.dp))
            }
        }

        if (source != null) {
            val s = source!!
            item(key = "home-source") {
                AnimatedListItem(index = 2) {
                BentoCard {
                    SectionTitle(
                        s.title,
                        if (s.isDirectVideo) {
                            "直接视频文件 · ${s.directMediaExt?.uppercase() ?: "MP4"} · 支持 Range 断点续传"
                        } else "已解析 ${s.variants.size} 路视频 · ${s.audios.size} 路独立音轨",
                    )
                    if (s.isLive) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "直播或未结束的播放列表：只能保存当前可见片段，后续新增内容不会写入文件。",
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = colors.error,
                        )
                    }
                    Spacer(Modifier.height(12.dp))

                    val displayName = fileName?.takeIf { it.isNotBlank() } ?: s.title
                    val extName = if (s.isDirectVideo) {
                        s.directMediaExt ?: "mp4"
                    } else if (mode == DownloadMode.AUDIO_ONLY) "m4a" else "mp4"
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("输出文件名", fontSize = 12.sp, color = colors.onCardSecondary)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "$displayName.$extName",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                            )
                        }
                        AnimatedButton(
                            outlined = true,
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
                        Text("清晰度", fontSize = 13.sp, color = colors.onCardSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            s.variants.forEachIndexed { index, v ->
                                FilterChip(
                                    selected = variant == index,
                                    onClick = { vm.setVariant(index) },
                                    label = { Text(v.label, fontSize = 12.sp) },
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    if (s.audios.isNotEmpty() && mode != DownloadMode.VIDEO_ONLY) {
                        Text("音频音轨", fontSize = 13.sp, color = colors.onCardSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = audio == null,
                                onClick = { vm.setAudio(null) },
                                label = { Text("内嵌音轨", fontSize = 12.sp) },
                            )
                            s.audios.forEachIndexed { index, a ->
                                FilterChip(
                                    selected = audio == index,
                                    onClick = { vm.setAudio(index) },
                                    label = { Text(a.label, fontSize = 12.sp) },
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    if (!s.isDirectVideo) {
                    Text("下载内容", fontSize = 13.sp, color = colors.onCardSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = mode == DownloadMode.BOTH,
                            onClick = { vm.setDownloadMode(DownloadMode.BOTH) },
                            label = { Text("视频 + 音频", fontSize = 12.sp) },
                        )
                        FilterChip(
                            selected = mode == DownloadMode.VIDEO_ONLY,
                            onClick = { vm.setDownloadMode(DownloadMode.VIDEO_ONLY) },
                            label = { Text("仅视频", fontSize = 12.sp) },
                        )
                        FilterChip(
                            selected = mode == DownloadMode.AUDIO_ONLY,
                            onClick = { vm.setDownloadMode(DownloadMode.AUDIO_ONLY) },
                            label = { Text("仅音频", fontSize = 12.sp) },
                        )
                    }
                    Spacer(Modifier.height(12.dp))

                    SwitchRow(
                        title = "自动合并为 MP4",
                        subtitle = "下载完成后自动封装为 MP4，无需手动操作",
                        checked = settings.autoMerge,
                        onCheckedChange = vm::setAutoMerge,
                    )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AnimatedButton(
                            outlined = true,
                            onClick = vm::previewCurrent,
                            modifier = Modifier.weight(1f).height(46.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("预览", fontSize = 13.sp, maxLines = 1)
                        }
                        AnimatedButton(
                            onClick = {
                                vm.startDownload()
                                onGoTasks()
                            },
                            modifier = Modifier.weight(1f).height(46.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (s.isDirectVideo) "下载文件" else when (mode) {
                                    DownloadMode.BOTH -> "下载并合并"
                                    DownloadMode.VIDEO_ONLY -> "下载视频"
                                    DownloadMode.AUDIO_ONLY -> "下载音频"
                                },
                                fontSize = 13.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
                }
            }
        }

        item(key = "home-permissions") {
            AnimatedListItem(index = 3) {
                PermissionCards(vm, notificationGranted, onRequestNotification)
            }
        }

        item(key = "home-support") {
            AnimatedListItem(index = 4) {
            BentoCard {
                SectionTitle("支持能力")
                Spacer(Modifier.height(6.dp))
                Text(
                    "• 粘贴网站播放页自动穿透提取 m3u8 / 视频直链，并读取原网页标题\n" +
                        "• Master / Media 列表、多码率清晰度与独立音轨自由选择\n" +
                        "• AES-128 解密、fMP4 (EXT-X-MAP)、EXT-X-BYTERANGE 与直播可见片段提示\n" +
                        "• 直接下载 mp4 / m4v / mov / webm 视频文件，支持 Range 断点续传\n" +
                        "• 单任务最高 64 线程分片并发、1–5 个任务排队与多任务通知\n" +
                        "• MP4 / M4A 本地封装或保留原始分片，另支持本地音视频手动合并\n" +
                        "• 自定义 Referer / Cookie / 请求头，适配登录态与防盗链源站\n" +
                        "• 在线预览（画中画、倍速、后台音频）与边下边播后台缓存\n" +
                        "• Material You 动态取色、AMOLED、界面缩放与悬浮底栏自定义\n" +
                        "• 设置备份恢复、脱敏诊断与崩溃记录；解析下载全部在本地完成",
                    fontSize = 12.sp,
                    lineHeight = 20.sp,
                    color = colors.onCardSecondary,
                )
            }
            }
        }
    }
}
