package com.makise.flowexhls.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.makise.flowexhls.core.CHANGELOG
import com.makise.flowexhls.core.OPEN_SOURCE_DISCLAIMER
import com.makise.flowexhls.core.OPEN_SOURCE_LIBRARIES
import com.makise.flowexhls.core.OPEN_SOURCE_REFERENCES
import com.makise.flowexhls.core.OpenSourceItem
import com.makise.flowexhls.ui.theme.Dimens
import com.makise.flowexhls.ui.theme.LocalFlowexColors

/** Material 3 信息弹窗容器：圆角柔和、文字防溢出。 */
@Composable
private fun InfoDialogShell(
    title: String,
    onDismiss: () -> Unit,
    body: @Composable () -> Unit,
) {
    val colors = LocalFlowexColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = colors.sheet,
            shadowElevation = 8.dp,
        ) {
            Column(Modifier.padding(Dimens.Space20)) {
                Text(
                    title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onCard,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(Dimens.Space12))
                body()
                Spacer(Modifier.height(Dimens.Space8))
                HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }
            }
        }
    }
}

/** 完整更新日志（含 v1.0.0 初始版本）。 */
@Composable
fun ChangelogDialog(
    currentVersion: String,
    currentCode: Int,
    onDismiss: () -> Unit,
) {
    val colors = LocalFlowexColors.current
    InfoDialogShell(title = "更新日志", onDismiss = onDismiss) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(CHANGELOG, key = { it.code }) { rel ->
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "v${rel.version}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            "${rel.date} · build ${rel.code}",
                            fontSize = 11.sp,
                            color = colors.onCardSecondary,
                            maxLines = 1,
                        )
                        if (rel.code == currentCode) {
                            Spacer(Modifier.size(8.dp))
                            Text(
                                "当前版本",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .background(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        RoundedCornerShape(6.dp),
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        rel.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onCard,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(5.dp))
                    rel.notes.forEach { note ->
                        Text(
                            "• $note",
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = colors.onCardSecondary,
                        )
                        Spacer(Modifier.height(2.dp))
                    }
                }
            }
            item {
                Text(
                    "共 ${CHANGELOG.size} 个版本 · 当前安装 v$currentVersion ($currentCode)",
                    fontSize = 11.sp,
                    color = colors.onCardSecondary,
                )
            }
        }
    }
}

/** 开源项目利用说明：依赖库、参考来源与许可证。 */
@Composable
fun OpenSourceDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    InfoDialogShell(title = "开源项目利用说明", onDismiss = onDismiss) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    OPEN_SOURCE_DISCLAIMER,
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = LocalFlowexColors.current.onCardSecondary,
                )
            }
            item { SettingSectionTitle("直接依赖的开源库") }
            items(OPEN_SOURCE_LIBRARIES, key = { it.name }) { OpenSourceRow(it, context) }
            item { SettingSectionTitle("设计 / 代码参考") }
            items(OPEN_SOURCE_REFERENCES, key = { it.name }) { OpenSourceRow(it, context) }
        }
    }
}

@Composable
private fun OpenSourceRow(item: OpenSourceItem, context: Context) {
    val colors = LocalFlowexColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp))
            .clickable {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url))) }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                item.name + if (item.artifact != null) " ${item.artifact}" else "",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onCard,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(8.dp))
            Text(
                item.license,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(4.dp))
            Icon(
                Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "打开项目主页",
                modifier = Modifier.size(16.dp),
                tint = colors.onCardSecondary,
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            item.usage,
            fontSize = 11.sp,
            lineHeight = 17.sp,
            color = colors.onCardSecondary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            item.url,
            fontSize = 10.sp,
            color = colors.onCardSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
