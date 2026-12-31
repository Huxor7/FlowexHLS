package com.makise.xixia.core

import android.content.Context
import java.io.File

/**
 * 3.0.0 全新包名（com.makise.xixia）下的数据迁移：
 * - 公共输出目录中旧版「FlowexHLS」「StreamTie」的成品文件自动接管到「XixiaM3U8」目录；
 * - 同包名内部升级时，旧 DataStore 存储名自动迁移；
 * - 由于 Android 沙箱按包名隔离，2.x 旧包名的私有设置与解析/下载历史无法跨包自动读取，
 *   可通过 2.4.0 导出的设置 JSON 在 3.0.0 恢复。
 */
object LegacyMigration {

    /** 当前设置存储名 */
    const val SETTINGS_STORE = "xixia_settings"

    /** 当前解析历史存储名 */
    const val HISTORY_STORE = "xixia_parse_history"

    /** 当前任务历史存储名 */
    const val TASK_STORE = "xixia_task_history"

    /** 当前输出目录名 */
    const val OUTPUT_DIR_NAME = "XixiaM3U8"

    /** 旧版输出目录名（3.0.0 起依次接管） */
    val LEGACY_OUTPUT_DIRS = listOf("FlowexHLS", "StreamTie")

    /** 下载临时工作目录名（2.4.0 起从 cacheDir 移到 filesDir，防止系统清缓存丢失续传进度） */
    const val WORK_DIR_NAME = "download"

    private val LEGACY_STORES = listOf(
        "flowexhls_settings" to SETTINGS_STORE,
        "flowexhls_parse_history" to HISTORY_STORE,
        "flowexhls_task_history" to TASK_STORE,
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
     * 把旧版输出目录（FlowexHLS / StreamTie）中的成品文件移动到新目录，保留已下载文件。
     * 仅移动新目录中尚不存在的同名文件，迁移完成后删除空的旧目录。
     */
    fun migrateOutputDir(parent: File) {
        runCatching {
            val target = File(parent, OUTPUT_DIR_NAME)
            LEGACY_OUTPUT_DIRS.forEach { oldName ->
                val legacy = File(parent, oldName)
                if (!legacy.isDirectory || legacy.absolutePath == target.absolutePath) return@forEach
                target.mkdirs()
                legacy.listFiles()?.forEach { file ->
                    val dest = File(target, file.name)
                    if (!dest.exists()) runCatching { file.renameTo(dest) }
                }
                if (legacy.listFiles()?.isEmpty() == true) legacy.delete()
            }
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
