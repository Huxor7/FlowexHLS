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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

/** 完整更新日志：顶部版本按钮切换，点进对应版本才显示该版本的详细分组日志。 */
@Composable
fun ChangelogDialog(
    currentVersion: String,
    currentCode: Int,
    onDismiss: () -> Unit,
) {
    val colors = LocalFlowexColors.current
    var selectedCode by remember(currentCode) { mutableIntStateOf(CHANGELOG.first().code) }
    val selected = CHANGELOG.firstOrNull { it.code == selectedCode } ?: CHANGELOG.first()
    val primary = MaterialTheme.colorScheme.primary

    InfoDialogShell(title = "更新日志", onDismiss = onDismiss) {
        Column {
            Text(
                "选择版本查看详细说明",
                fontSize = 11.sp,
                color = colors.onCardSecondary,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                    CHANGELOG.forEach { rel ->
                        val active = rel.code == selected.code
                        Text(
                            text = "v${rel.version}" + if (rel.code == currentCode) " · 当前" else "",
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else colors.onCard,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    if (active) primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    RoundedCornerShape(20.dp),
                                )
                                .clickable { selectedCode = rel.code }
                                .padding(horizontal = 13.dp, vertical = 7.dp),
                            maxLines = 1,
                        )
                    }
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "header-${selected.code}") {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "v${selected.version}",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = primary,
                                maxLines = 1,
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                selected.tag,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = primary,
                                modifier = Modifier
                                    .background(primary.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                            if (selected.code == currentCode) {
                                Spacer(Modifier.size(6.dp))
                                Text(
                                    "当前版本",
                                    fontSize = 10.sp,
                                    color = colors.onCardSecondary,
                                )
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "${selected.date} · build ${selected.code}",
                            fontSize = 11.sp,
                            color = colors.onCardSecondary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            selected.title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.onCard,
                            lineHeight = 20.sp,
                        )
                    }
                }
                selected.sections.forEach { section ->
                    item(key = "${selected.code}-${section.title}") {
                        Column {
                            Text(
                                section.title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = primary,
                            )
                            Spacer(Modifier.height(4.dp))
                            section.items.forEach { line ->
                                Text(
                                    "• $line",
                                    fontSize = 12.sp,
                                    lineHeight = 19.sp,
                                    color = colors.onCardSecondary,
                                )
                                Spacer(Modifier.height(3.dp))
                            }
                        }
                    }
                }
                item(key = "footer-${selected.code}") {
                    Text(
                        "共 ${CHANGELOG.size} 个版本 · 当前安装 v$currentVersion ($currentCode)",
                        fontSize = 11.sp,
                        color = colors.onCardSecondary,
                    )
                }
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
