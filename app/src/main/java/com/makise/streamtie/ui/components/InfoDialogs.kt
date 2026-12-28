package com.makise.streamtie.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.makise.streamtie.core.CHANGELOG
import com.makise.streamtie.core.OPEN_SOURCE_DISCLAIMER
import com.makise.streamtie.core.OPEN_SOURCE_LIBRARIES
import com.makise.streamtie.core.OPEN_SOURCE_REFERENCES
import com.makise.streamtie.core.OpenSourceItem
import com.makise.streamtie.ui.theme.LocalExtendedColors
import com.makise.streamtie.ui.theme.LocalUiDesign
import com.makise.streamtie.ui.theme.cardShape
import com.makise.streamtie.ui.theme.iconShape
import com.makise.streamtie.ui.theme.smallShape

/** 设置页导航卡片：图标 + 标题 + 副标题 + 箭头，点击跳转到独立二级页或弹窗。 */
@Composable
fun SettingsEntryCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val ext = LocalExtendedColors.current
    val design = LocalUiDesign.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 70.dp)
            .background(
                if (ext.isAmoled) ext.surfaceContainerLowest else ext.surfaceContainer,
                design.cardShape(),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colors.primary.copy(alpha = 0.14f), design.iconShape()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colors.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colors.onSurface,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                fontSize = 12.sp,
                color = ext.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.size(8.dp))
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = ext.onSurfaceVariant,
        )
    }
}

/** 设置页三大入口：界面设计（独立二级页面）、更新日志、开源项目利用说明。 */
@Composable
fun SettingsNavigationEntries(
    onOpenInterfaceDesign: () -> Unit,
    onOpenChangelog: () -> Unit,
    onOpenOpenSource: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsEntryCard(
            icon = Icons.Rounded.Palette,
            title = "界面设计",
            subtitle = "圆角与图标 · 字体 · 刷新率 · 动效 · 液态玻璃性能",
            onClick = onOpenInterfaceDesign,
        )
        SettingsEntryCard(
            icon = Icons.AutoMirrored.Rounded.Article,
            title = "更新日志",
            subtitle = "查看从 v1.0.0 起的全部版本更新记录",
            onClick = onOpenChangelog,
        )
        SettingsEntryCard(
            icon = Icons.Rounded.Description,
            title = "开源项目利用说明",
            subtitle = "依赖库、参考与移植来源、许可证及项目主页",
            onClick = onOpenOpenSource,
        )
    }
}

/** 完整更新日志（含 v1.0.0 初始版本），不透明对话框 + 固定高度滚动容器。 */
@Composable
fun ChangelogDialog(
    currentVersion: String,
    currentCode: Int,
    onDismiss: () -> Unit,
) {
    val ext = LocalExtendedColors.current
    val design = LocalUiDesign.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = design.cardShape(),
            color = if (ext.isAmoled) ext.surfaceContainerLowest else ext.surfaceContainer,
            elevation = 8.dp,
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    "更新日志",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colors.onSurface,
                )
                Spacer(Modifier.height(12.dp))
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
                                    color = MaterialTheme.colors.primary,
                                )
                                Spacer(Modifier.size(8.dp))
                                Text("${rel.date} · build ${rel.code}", fontSize = 11.sp, color = ext.onSurfaceVariant)
                                if (rel.code == currentCode) {
                                    Spacer(Modifier.size(8.dp))
                                    Text(
                                        "当前版本",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colors.primary,
                                        modifier = Modifier
                                            .background(
                                                MaterialTheme.colors.primary.copy(alpha = 0.12f),
                                                design.smallShape(),
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(rel.title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colors.onSurface)
                            Spacer(Modifier.height(5.dp))
                            rel.notes.forEach { note ->
                                Text("• $note", fontSize = 12.sp, lineHeight = 19.sp, color = ext.onSurfaceVariant)
                                Spacer(Modifier.height(2.dp))
                            }
                        }
                    }
                    item {
                        Text(
                            "共 ${CHANGELOG.size} 个版本 · 当前安装 v$currentVersion ($currentCode)",
                            fontSize = 11.sp,
                            color = ext.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }
            }
        }
    }
}

/** 开源项目利用说明：依赖库、参考来源与许可证。 */
@Composable
fun OpenSourceDialog(onDismiss: () -> Unit) {
    val ext = LocalExtendedColors.current
    val design = LocalUiDesign.current
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = design.cardShape(),
            color = if (ext.isAmoled) ext.surfaceContainerLowest else ext.surfaceContainer,
            elevation = 8.dp,
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    "开源项目利用说明",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colors.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Text(OPEN_SOURCE_DISCLAIMER, fontSize = 12.sp, lineHeight = 19.sp, color = ext.onSurfaceVariant)
                    }
                    item { SectionTitle("直接依赖的开源库") }
                    items(OPEN_SOURCE_LIBRARIES, key = { it.name }) { OpenSourceRow(it, context) }
                    item { SectionTitle("设计 / 代码参考与移植") }
                    items(OPEN_SOURCE_REFERENCES, key = { it.name }) { OpenSourceRow(it, context) }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }
            }
        }
    }
}

@Composable
private fun OpenSourceRow(item: OpenSourceItem, context: Context) {
    val ext = LocalExtendedColors.current
    val design = LocalUiDesign.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colors.onSurface.copy(alpha = 0.05f), design.smallShape())
            .clickable {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url))) }
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                item.name + if (item.artifact != null) " ${item.artifact}" else "",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colors.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(8.dp))
            Text(item.license, fontSize = 10.sp, color = MaterialTheme.colors.primary, maxLines = 1)
            Spacer(Modifier.size(4.dp))
            Icon(
                Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "打开项目主页",
                modifier = Modifier.size(16.dp),
                tint = ext.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(item.usage, fontSize = 11.sp, lineHeight = 17.sp, color = ext.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Text(item.url, fontSize = 10.sp, color = ext.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
