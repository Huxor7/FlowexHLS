package com.makise.xixia.ui.page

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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.sp
import com.makise.xixia.core.MainViewModel
import com.makise.xixia.core.ParseHistoryEntry
import com.makise.xixia.data.DownloadTask
import com.makise.xixia.data.Progress
import com.makise.xixia.ui.components.AnimatedButton
import com.makise.xixia.ui.components.AnimatedIconButton
import com.makise.xixia.ui.components.pressScale
import com.makise.xixia.ui.components.staggeredEntrance
import com.makise.xixia.ui.theme.Dimens
import com.makise.xixia.ui.theme.LocalXixiaColors
import com.makise.xixia.ui.theme.LocalUiDesign
import com.makise.xixia.ui.theme.cardShape
import com.makise.xixia.ui.theme.flowexTextFieldColors
import java.text.SimpleDateFormat
import java.util.Locale

private sealed interface PendingCleanup {
    data class Selected(val urls: Set<String>) : PendingCleanup
    object All : PendingCleanup
}

/** 首页「历史」入口：展示以往解析过的地址，支持单条、勾选批量与全部清理。 */
@Composable
fun HistoryPage(
    vm: MainViewModel,
    onBack: () -> Unit,
    onEntrySelected: () -> Unit,
) {
    val colors = LocalXixiaColors.current
    val design = LocalUiDesign.current
    val entries by vm.parseHistory.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { SimpleDateFormat("MM-dd HH:mm", locale) }
    var query by remember { mutableStateOf("") }
    var cleanupMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var pendingCleanup by remember { mutableStateOf<PendingCleanup?>(null) }
    val keyword = query.trim()
    val filtered = if (keyword.isEmpty()) entries else entries.filter { entry ->
        entry.title.contains(keyword, true) || entry.url.contains(keyword, true)
    }
    val entryUrls = remember(entries) { entries.map { it.url }.toSet() }
    val selectedCount = selected.count { it in entryUrls }
    val allFilteredSelected = filtered.isNotEmpty() && filtered.all { it.url in selected }

    fun exitCleanupMode() {
        cleanupMode = false
        selected = emptySet()
    }

    fun deleteSingle(entry: ParseHistoryEntry) {
        vm.deleteHistoryEntry(entry.url)
        selected = selected - entry.url
    }

    pendingCleanup?.let { pending ->
        val count = when (pending) {
            is PendingCleanup.Selected -> pending.urls.size
            PendingCleanup.All -> entries.size
        }
        val title = when (pending) {
            is PendingCleanup.Selected -> "清理所选历史"
            PendingCleanup.All -> "全部清理"
        }
        Dialog(onDismissRequest = { pendingCleanup = null }) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = design.cardShape(),
                color = colors.cardElevated,
                shadowElevation = 8.dp,
            ) {
                Column(Modifier.padding(Dimens.Space20)) {
                    Text(
                        title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onCard,
                    )
                    Spacer(Modifier.height(Dimens.Space8))
                    Text(
                        "确定删除 $count 条解析历史？仅清除历史记录，不会删除已下载的文件。",
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = colors.onCardSecondary,
                    )
                    Spacer(Modifier.height(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.Space8)) {
                        Button(
                            onClick = {
                                when (pending) {
                                    is PendingCleanup.Selected -> vm.deleteHistoryEntries(pending.urls)
                                    PendingCleanup.All -> vm.clearHistory()
                                }
                                pendingCleanup = null
                                exitCleanupMode()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.error,
                                contentColor = colors.onError,
                            ),
                        ) { Text("确认清理") }
                        AnimatedButton(
                            onClick = { pendingCleanup = null },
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
            bottom = 40.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.ListSpacing),
    ) {
        item(key = "history-header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).staggeredEntrance(0),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedIconButton(onClick = if (cleanupMode) ::exitCleanupMode else onBack) {
                    Icon(
                        if (cleanupMode) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                        if (cleanupMode) "退出清理" else "返回下载页",
                        tint = colors.onCard,
                    )
                }
                Spacer(Modifier.size(4.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (cleanupMode) "清理历史" else "解析历史",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onCard,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        when {
                            cleanupMode -> "已选 $selectedCount / ${entries.size} 条 · 不删除已下载文件"
                            keyword.isEmpty() -> "共 ${entries.size} 条记录 · 点击可重新解析"
                            else -> "匹配 ${filtered.size} / ${entries.size} 条记录"
                        },
                        fontSize = 12.sp,
                        color = colors.onCardSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!cleanupMode && entries.isNotEmpty()) {
                    Spacer(Modifier.size(8.dp))
                    AnimatedButton(
                        onClick = { cleanupMode = true },
                        outlined = true,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(4.dp))
                        Text("清理", fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
        }

        if (cleanupMode && entries.isNotEmpty()) {
            item(key = "history-cleanup-bar") {
                Column(
                    modifier = Modifier.fillMaxWidth().staggeredEntrance(1),
                    verticalArrangement = Arrangement.spacedBy(Dimens.Space8),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Space8)) {
                        AnimatedButton(
                            onClick = {
                                val ids = filtered.map { it.url }.toSet()
                                selected = if (allFilteredSelected) selected - ids else selected + ids
                            },
                            modifier = Modifier.weight(1f),
                            outlined = true,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Text(
                                if (allFilteredSelected) "取消全选" else "全选",
                                fontSize = 13.sp,
                                maxLines = 1,
                            )
                        }
                        AnimatedButton(
                            onClick = { pendingCleanup = PendingCleanup.All },
                            modifier = Modifier.weight(1f),
                            outlined = true,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                Icons.Rounded.DeleteSweep,
                                null,
                                modifier = Modifier.size(16.dp),
                                tint = colors.error,
                            )
                            Spacer(Modifier.size(4.dp))
                            Text("全部清理", fontSize = 13.sp, color = colors.error, maxLines = 1)
                        }
                    }
                    AnimatedButton(
                        onClick = { pendingCleanup = PendingCleanup.Selected(selected.intersect(entryUrls)) },
                        enabled = selectedCount > 0,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text(
                            if (selectedCount > 0) "删除所选 ($selectedCount)" else "删除所选",
                            fontSize = 13.sp,
                            maxLines = 1,
                        )
                    }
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
                        .staggeredEntrance(2),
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
                val isChecked = entry.url in selected
                val interaction = remember { MutableInteractionSource() }
                Column(Modifier.staggeredEntrance((index + 1).coerceAtMost(7))) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.SettingRowMinHeight)
                            .background(if (cleanupMode && isChecked) colors.accentSoft.copy(alpha = 0.35f) else Color.Transparent)
                            .pressScale(interaction, 0.985f)
                            .clickable(interactionSource = interaction) {
                                if (cleanupMode) {
                                    selected = if (isChecked) selected - entry.url else selected + entry.url
                                } else {
                                    vm.loadHistoryEntry(entry)
                                    onEntrySelected()
                                }
                            }
                            .padding(
                                horizontal = Dimens.SettingRowHorizontal,
                                vertical = Dimens.SettingRowVertical,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(if (cleanupMode) 48.dp else 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (cleanupMode) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = colors.onCardSecondary,
                                    modifier = Modifier.size(Dimens.IconSizeLarge),
                                )
                            }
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
                        if (!cleanupMode) {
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
                        }
                        Spacer(Modifier.width(2.dp))
                        AnimatedIconButton(onClick = { deleteSingle(entry) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "删除此条历史",
                                tint = colors.error,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        if (!cleanupMode) {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.onCardSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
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
