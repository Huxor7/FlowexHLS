package com.makise.flowexhls.ui.page

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.makise.flowexhls.BuildConfig
import com.makise.flowexhls.ui.components.AnimatedIconButton
import com.makise.flowexhls.ui.components.ChangelogDialog
import com.makise.flowexhls.ui.components.OpenSourceDialog
import com.makise.flowexhls.ui.components.BentoCard
import com.makise.flowexhls.ui.components.SettingItemRow
import com.makise.flowexhls.ui.components.SettingSectionTitle
import com.makise.flowexhls.ui.components.staggeredEntrance
import com.makise.flowexhls.ui.theme.Dimens
import com.makise.flowexhls.ui.theme.LocalFlowexColors

private const val PROJECT_URL = "https://github.com/Huxor7/FlowexHLS"
private const val ISSUES_URL = "https://github.com/Huxor7/FlowexHLS/issues"

/** 设置 → 关于 FlowexHLS：项目信息、GitHub 跳转、Issue 反馈、许可与 AI 创作声明。 */
@Composable
fun AboutPage(
    onBack: () -> Unit,
) {
    val colors = LocalFlowexColors.current
    val context = LocalContext.current
    var showChangelog by remember { mutableStateOf(false) }
    var showOpenSource by remember { mutableStateOf(false) }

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

    fun openUrl(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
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
        item(key = "about-header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).staggeredEntrance(0),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedIconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回设置", tint = colors.onCard)
                }
                Spacer(Modifier.size(4.dp))
                Text(
                    "关于 流源析取",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onCard,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        item(key = "about-app") {
            BentoCard(modifier = Modifier.staggeredEntrance(1)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.shapes.medium,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "流源析取",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onCard,
                            maxLines = 1,
                        )
                        Text(
                            "FlowexHLS · 为流畅而生 · m3u8 下载与音视频合并",
                            fontSize = 13.sp,
                            color = colors.onCardSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "版本 v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · " +
                        "Android 8.0+（API 26+）· 已适配 Android 17（API 37）",
                    fontSize = 12.sp,
                    color = colors.onCardSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        item(key = "about-links") {
            Column(Modifier.staggeredEntrance(2)) {
                SettingSectionTitle("项目与反馈")
                SettingItemRow(
                    icon = Icons.Rounded.Link,
                    title = "GitHub 项目主页",
                    subtitle = PROJECT_URL,
                    onClick = { openUrl(PROJECT_URL) },
                )
                SettingItemRow(
                    icon = Icons.Rounded.BugReport,
                    title = "提交 Issue / 反馈问题",
                    subtitle = "发现 Bug 或希望优化功能，欢迎在 GitHub 提交 Issue",
                    trailing = {
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "打开 Issue 页面",
                            tint = colors.onCardSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    onClick = { openUrl("$ISSUES_URL/new/choose") },
                )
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
                    showDivider = false,
                )
            }
        }

        item(key = "about-info") {
            Column(Modifier.staggeredEntrance(3)) {
                SettingSectionTitle("许可与声明")
                SettingItemRow(
                    icon = Icons.Rounded.Info,
                    title = "开源许可证",
                    subtitle = "MIT License · Copyright (c) 2026 Huxor7，第三方库版权详见 NOTICE",
                )
                SettingItemRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "AI 创作声明",
                    subtitle = "个人 AI 练习作品，主要由 DeepSeek V4.1 Flash 与 HY 4.1 Flash 辅助创作；软件 UI 与动画效果由 MiniMax-M4 模型重构；仅用于下载你有权保存的内容，请遵守当地法律法规。",
                    showDivider = false,
                )
            }
        }
    }
}
