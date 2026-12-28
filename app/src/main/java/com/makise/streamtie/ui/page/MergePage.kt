package com.makise.streamtie.ui.page

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.Button
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Videocam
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
import com.makise.streamtie.core.MainViewModel
import com.makise.streamtie.ui.components.BentoCard
import com.makise.streamtie.ui.components.SectionTitle
import com.makise.streamtie.ui.theme.LocalExtendedColors

@Composable
fun MergePage(vm: MainViewModel) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    val merge by vm.mergeState.collectAsState()

    var videoName by remember { mutableStateOf<String?>(null) }
    var audioName by remember { mutableStateOf<String?>(null) }
    var outputName by remember { mutableStateOf("merged") }

    // 保存实际 Uri 以便合并时读取
    var videoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var audioUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        videoUri = uri
        if (uri != null) {
            videoName = uri.lastPathSegment ?: "已选择视频"
            if (outputName == "merged") outputName = (videoName ?: "merged").substringBeforeLast('.')
        }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        audioUri = uri
        if (uri != null) {
            audioName = uri.lastPathSegment ?: "已选择音频"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(Modifier.padding(top = 8.dp)) {
                Text("音视频合并", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colors.onBackground)
                Spacer(Modifier.height(4.dp))
                Text("将本地无声视频与音频合成为 MP4", fontSize = 13.sp, color = ext.onSurfaceVariant)
            }
        }

        item {
            BentoCard {
                SectionTitle("选择素材", "视频轨直接拷贝，音频自动转为 AAC 后封装")
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { videoPicker.launch(arrayOf("video/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    androidx.compose.material.Icon(Icons.Rounded.Videocam, null)
                    Text("  ${videoName ?: "选择视频文件"}")
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { audioPicker.launch(arrayOf("audio/*", "video/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    androidx.compose.material.Icon(Icons.Rounded.Audiotrack, null)
                    Text("  ${audioName ?: "选择音频文件"}")
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = outputName,
                    onValueChange = { outputName = it },
                    label = { Text("输出文件名（无需扩展名）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = TextFieldDefaults.outlinedTextFieldColors(
                        textColor = MaterialTheme.colors.onSurface,
                        cursorColor = MaterialTheme.colors.primary,
                        focusedBorderColor = MaterialTheme.colors.primary,
                        unfocusedBorderColor = ext.outline,
                        focusedLabelColor = MaterialTheme.colors.primary,
                        unfocusedLabelColor = ext.onSurfaceVariant,
                    ),
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        val v = videoUri
                        val a = audioUri
                        if (v != null && a != null) vm.mergeLocal(v, a, outputName)
                    },
                    enabled = !merge.running && videoUri != null && audioUri != null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (merge.running) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(18.dp).padding(end = 8.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colors.onPrimary,
                        )
                    }
                    Text(if (merge.running) "合并中…" else "合并为 MP4")
                }
                if (merge.error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(merge.error!!, color = MaterialTheme.colors.error, fontSize = 12.sp)
                }
                if (merge.output != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(merge.message, color = MaterialTheme.colors.primary, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { vm.repository.share(context, merge.output!!) }) {
                        Text("分享 ${merge.output!!.name}")
                    }
                }
            }
        }

        item {
            BentoCard {
                SectionTitle("提示")
                Spacer(Modifier.height(4.dp))
                Text(
                    "• 若 m3u8 为音视频分离流，下载时会自动合并\n" +
                        "• 此处可手动合并任意本地视频 + 音频文件\n" +
                        "• 输出保存在应用外部私有 Movies/StreamTie 目录",
                    fontSize = 12.sp,
                    lineHeight = 20.sp,
                    color = ext.onSurfaceVariant,
                )
            }
        }
    }
}
