package com.makise.flowexhls.core

import android.content.Context
import java.io.File

/**
 * 旧版（StreamTie）数据迁移：更名后内部存储文件名与输出目录都换成了 FlowexHLS，
 * 这里在首次启动时把旧数据无缝搬到新名称下，保证设置、解析历史与已下载文件都不丢失。
 */
object LegacyMigration {

    /** 当前设置存储名 */
    const val SETTINGS_STORE = "flowexhls_settings"

    /** 当前解析历史存储名 */
    const val HISTORY_STORE = "flowexhls_parse_history"

    /** 当前任务历史存储名 */
    const val TASK_STORE = "flowexhls_task_history"

    /** 当前输出目录名 */
    const val OUTPUT_DIR_NAME = "FlowexHLS"

    /** 旧版输出目录名 */
    const val LEGACY_OUTPUT_DIR_NAME = "StreamTie"

    /** 下载临时工作目录名（2.4.0 起从 cacheDir 移到 filesDir，防止系统清缓存丢失续传进度） */
    const val WORK_DIR_NAME = "download"

    private val LEGACY_STORES = listOf(
        "streamtie_settings" to SETTINGS_STORE,
        "streamtie_parse_history" to HISTORY_STORE,
    )

    /** 在任何 DataStore 实例创建之前调用（Application.onCreate）。 */
    fun migrateDataStores(context: Context) {
        LEGACY_STORES.forEach { (legacy, target) -> copyStore(context, legacy, target) }
    }

    private fun copyStore(context: Context, legacy: String, target: String) {
        runCatching {
            val dir = File(context.filesDir, "datastore")
            val from = File(dir, "$legacy.preferences_pb")
            val to = File(dir, "$target.preferences_pb")
            if (from.exists() && !to.exists()) {
                dir.mkdirs()
                from.copyTo(to)
            }
        }
    }

    /**
     * 把旧版输出目录（同级 StreamTie）中的文件迁移到新目录，保留下载历史。
     * 仅移动新目录中尚不存在的同名文件，迁移完成后删除空的旧目录。
     */
    fun migrateOutputDir(parent: File) {
        runCatching {
            val legacy = File(parent, LEGACY_OUTPUT_DIR_NAME)
            if (!legacy.isDirectory) return
            val target = File(parent, OUTPUT_DIR_NAME)
            target.mkdirs()
            legacy.listFiles()?.forEach { file ->
                val dest = File(target, file.name)
                if (!dest.exists()) runCatching { file.renameTo(dest) }
            }
            if (legacy.listFiles()?.isEmpty() == true) legacy.delete()
        }
    }

    /** 把旧版位于 cacheDir/download 的未完成分片与断点文件迁移到 filesDir/download。 */
    fun migrateWorkDir(context: Context): File {
        val target = File(context.filesDir, WORK_DIR_NAME)
        val legacy = File(context.cacheDir, WORK_DIR_NAME)
        runCatching {
            if (legacy.isDirectory) {
                target.mkdirs()
                legacy.listFiles()?.forEach { file ->
                    val dest = File(target, file.name)
                    if (!dest.exists()) runCatching { file.renameTo(dest) }
                }
                if (legacy.listFiles()?.isEmpty() == true) legacy.delete()
            } else {
                target.mkdirs()
            }
        }
        return target
    }
}
