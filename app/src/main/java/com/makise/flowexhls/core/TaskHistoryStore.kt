package com.makise.flowexhls.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

private val Context.taskHistoryDataStore by preferencesDataStore(LegacyMigration.TASK_STORE)

/** 持久化的下载任务记录：应用重启后据此恢复任务列表，避免下载历史被清空。 */
data class PersistedTask(
    val id: String,
    val title: String,
    val url: String,
    val stage: String,
    val message: String,
    val completed: Int,
    val total: Int,
    val outputPath: String?,
    val isMp4: Boolean,
    val createdAt: Long,
    /** 原始下载请求 JSON，用于重启后「继续下载」 */
    val requestJson: String? = null,
)

/** 下载任务历史存储：每次任务状态变化后整表覆盖写入，最多保留 200 条。 */
class TaskHistoryStore(private val context: Context) {

    suspend fun load(): List<PersistedTask> {
        val raw = runCatching { context.taskHistoryDataStore.data.first()[ENTRIES] }.getOrNull() ?: return emptyList()
        return runCatching { parse(raw) }.getOrDefault(emptyList())
    }

    suspend fun saveAll(tasks: List<PersistedTask>) {
        val array = JSONArray()
        tasks.take(MAX_ENTRIES).forEach { task ->
            array.put(
                JSONObject()
                    .put("id", task.id)
                    .put("title", task.title)
                    .put("url", task.url)
                    .put("stage", task.stage)
                    .put("message", task.message)
                    .put("completed", task.completed)
                    .put("total", task.total)
                    .put("output", task.outputPath ?: "")
                    .put("isMp4", task.isMp4)
                    .put("createdAt", task.createdAt)
                    .put("request", task.requestJson ?: ""),
            )
        }
        runCatching { context.taskHistoryDataStore.edit { it[ENTRIES] = array.toString() } }
    }

    private fun parse(raw: String): List<PersistedTask> {
        val array = JSONArray(raw)
        val result = mutableListOf<PersistedTask>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            result += PersistedTask(
                id = id,
                title = obj.optString("title"),
                url = obj.optString("url"),
                stage = obj.optString("stage"),
                message = obj.optString("message"),
                completed = obj.optInt("completed", 0),
                total = obj.optInt("total", 0),
                outputPath = obj.optString("output").takeIf { it.isNotBlank() },
                isMp4 = obj.optBoolean("isMp4", false),
                createdAt = obj.optLong("createdAt", 0L),
                requestJson = obj.optString("request").takeIf { it.isNotBlank() },
            )
        }
        return result
    }

    companion object {
        private const val MAX_ENTRIES = 200
        private val ENTRIES = stringPreferencesKey("task_history_entries")
    }
}
