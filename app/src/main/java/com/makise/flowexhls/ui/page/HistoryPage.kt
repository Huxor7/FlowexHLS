package com.makise.flowexhls.ui.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makise.flowexhls.core.MainViewModel
import com.makise.flowexhls.core.ParseHistoryEntry
import com.makise.flowexhls.data.DownloadTask
import com.makise.flowexhls.data.Progress
import com.makise.flowexhls.ui.components.AnimatedIconButton
import com.makise.flowexhls.ui.components.pressScale
import com.makise.flowexhls.ui.components.staggeredEntrance
import com.makise.flowexhls.ui.theme.Dimens
import com.makise.flowexhls.ui.theme.LocalFlowexColors
import com.makise.flowexhls.ui.theme.LocalUiDesign
import com.makise.flowexhls.ui.theme.cardShape
import com.makise.flowexhls.ui.theme.flowexTextFieldColors
import java.text.SimpleDateFormat
import java.util.Locale

/** 首页「历史」入口：展示以往解析过的地址，每行右侧标注「已下载」或「未下载」。 */
@Composable
fun HistoryPage(
    vm: MainViewModel,
    onBack: () -> Unit,
    onEntrySelected: () -> Unit,
) {
    val colors = LocalFlowexColors.current
    val entries by vm.parseHistory.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val formatter = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
    var query by remember { mutableStateOf("") }
    val keyword = query.trim()
    val filtered = if (keyword.isEmpty()) entries else entries.filter { entry ->
        entry.title.contains(keyword, true) || entry.url.contains(keyword, true)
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
        item(key = "history-header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).staggeredEntrance(0),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedIconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回下载页", tint = colors.onCard)
                }
                Spacer(Modifier.size(4.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "解析历史",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onCard,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (keyword.isEmpty()) "共 ${entries.size} 条记录 · 点击可重新解析"
                        else "匹配 ${filtered.size} / ${entries.size} 条记录",
                        fontSize = 12.sp,
                        color = colors.onCardSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (entries.isNotEmpty()) {
                item(key = "history-search") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("按标题或域名搜索") },
                        singleLine = true,
                        shape = LocalUiDesign.current.cardShape(),
                        colors = flowexTextFieldColors(),
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = "搜索",
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                androidx.compose.material3.IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "清空搜索")
                                }
                            }
                        },
                    )
                }
        }

        if (entries.isEmpty() || filtered.isEmpty()) {
            item(key = "history-empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 64.dp, horizontal = 24.dp)
                        .staggeredEntrance(1),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.Rounded.History,
                        contentDescription = null,
                        tint = colors.onCardSecondary,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (entries.isEmpty()) "还没有解析记录" else "没有匹配的记录",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onCard,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (entries.isEmpty()) "在首页解析 m3u8 或视频地址后，会自动记录在这里"
                        else "试试更换关键词，按标题或域名搜索",
                        fontSize = 13.sp,
                        color = colors.onCardSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            itemsIndexed(filtered, key = { _, e -> e.url }) { index, entry ->
                val downloaded = isEntryDownloaded(entry, tasks)
                val interaction = remember { MutableInteractionSource() }
                Column(Modifier.staggeredEntrance((index + 1).coerceAtMost(7))) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.SettingRowMinHeight)
                            .pressScale(interaction, 0.985f)
                            .clickable(interactionSource = interaction) {
                                vm.loadHistoryEntry(entry)
                                onEntrySelected()
                            }
                            .padding(
                                horizontal = Dimens.SettingRowHorizontal,
                                vertical = Dimens.SettingRowVertical,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.History,
                                contentDescription = null,
                                tint = colors.onCardSecondary,
                                modifier = Modifier.size(Dimens.IconSizeLarge),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = entry.title.ifBlank { entry.url },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onCard,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = entry.url,
                                fontSize = 12.sp,
                                color = colors.onCardSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (entry.time > 0) formatter.format(entry.time) else "",
                                fontSize = 11.sp,
                                color = colors.onCardSecondary,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (downloaded) "已下载" else "未下载",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (downloaded) MaterialTheme.colorScheme.primary else colors.onCardSecondary,
                            modifier = Modifier
                                .background(
                                    if (downloaded) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.shapes.small,
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.onCardSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = Dimens.SettingRowHorizontal),
                        thickness = 0.75.dp,
                        color = colors.divider,
                    )
                }
            }
        }
    }
}

private fun isEntryDownloaded(
    entry: ParseHistoryEntry,
    tasks: List<DownloadTask>,
): Boolean = entry.downloaded || tasks.any { task ->
    task.url == entry.url && (task.progress.stage == Progress.Stage.DONE || task.output != null)
}
