package com.makise.xixia.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.historyDataStore by preferencesDataStore(LegacyMigration.HISTORY_STORE)

data class ParseHistoryEntry(
    val url: String,
    val title: String,
    val time: Long,
    val downloaded: Boolean = false,
)

/** 已解析地址历史：仅保存网络 http(s) 地址，按最近解析排序，最多保留 60 条。 */
class ParseHistoryStore(private val context: Context) {

    val history: Flow<List<ParseHistoryEntry>> = context.historyDataStore.data.map { p ->
        val raw = p[ENTRIES] ?: return@map emptyList()
        runCatching {
            val array = JSONArray(raw)
            val result = mutableListOf<ParseHistoryEntry>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val url = obj.optString("url")
                if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                    result += ParseHistoryEntry(
                        url = url,
                        title = obj.optString("title"),
                        time = obj.optLong("time", 0L),
                        downloaded = obj.optBoolean("downloaded", false),
                    )
                }
            }
            result
        }.getOrDefault(emptyList())
    }

    suspend fun record(url: String, title: String) {
        if (!isHttpUrl(url)) return
        val now = System.currentTimeMillis()
        mutate { list ->
            val filtered = list.filterNot { it.url == url }
            (listOf(ParseHistoryEntry(url, title.ifBlank { url }, now, false)) + filtered).take(60)
        }
    }

    suspend fun markDownloaded(url: String) {
        if (!isHttpUrl(url)) return
        mutate { list ->
            var changed = false
            val updated = list.map { entry ->
                if (entry.url == url && !entry.downloaded) {
                    changed = true
                    entry.copy(downloaded = true)
                } else entry
            }
            if (changed) updated else list
        }
    }

    suspend fun delete(url: String) {
        mutate { list -> list.filterNot { it.url == url } }
    }

    suspend fun delete(urls: Collection<String>) {
        if (urls.isEmpty()) return
        mutate { list -> list.filterNot { it.url in urls } }
    }

    suspend fun clear() {
        context.historyDataStore.edit { it.remove(ENTRIES) }
    }

    private suspend fun mutate(transform: (List<ParseHistoryEntry>) -> List<ParseHistoryEntry>) {
        context.historyDataStore.edit { p ->
            val current = runCatching {
                val array = JSONArray(p[ENTRIES] ?: "[]")
                (0 until array.length()).mapNotNull { i ->
                    val obj = array.optJSONObject(i) ?: return@mapNotNull null
                    val url = obj.optString("url")
                    if (!isHttpUrl(url)) return@mapNotNull null
                    ParseHistoryEntry(
                        url = url,
                        title = obj.optString("title"),
                        time = obj.optLong("time", 0L),
                        downloaded = obj.optBoolean("downloaded", false),
                    )
                }
            }.getOrDefault(emptyList())
            val next = transform(current)
            val out = JSONArray()
            next.forEach { e ->
                out.put(
                    JSONObject()
                        .put("url", e.url)
                        .put("title", e.title)
                        .put("time", e.time)
                        .put("downloaded", e.downloaded),
                )
            }
            p[ENTRIES] = out.toString()
        }
    }

    private fun isHttpUrl(url: String): Boolean =
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

    companion object {
        private val ENTRIES = stringPreferencesKey("parse_history_entries")
    }
}
