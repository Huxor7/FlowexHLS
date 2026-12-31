package com.makise.flowexhls.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 设置备份与恢复：把主题、界面缩放、底栏、并发、目录偏好与外部跳转范围导出为 JSON，
 * 换机或重装后可一键导入，省去逐项重调。
 */
object SettingsBackup {

    private const val SCHEMA = 1
    private const val APP_TAG = "FlowexHLS"

    fun serialize(s: AppSettings, exportedAt: Long = System.currentTimeMillis()): String =
        JSONObject().apply {
            put("app", APP_TAG)
            put("schema", SCHEMA)
            put("exportedAt", exportedAt)
            put("settings", JSONObject().apply {
                put("themeMode", s.themeMode.name)
                put("seedColor", s.seedColor)
                put("paletteStyle", s.paletteStyle)
                put("dynamicColor", s.dynamicColor)
                put("autoMerge", s.autoMerge)
                put("cleanupSegments", s.cleanupSegments)
                put("concurrency", s.concurrency)
                put("maxConcurrentTasks", s.maxConcurrentTasks)
                put("usePublicDir", s.usePublicDir)
                put("externalEntryMode", s.externalEntryMode.name)
                put("ui", JSONObject().apply {
                    put("fontScale", s.ui.fontScale.toDouble())
                    put("fontChoice", s.ui.fontChoice.name)
                    put("refreshRate", s.ui.refreshRate)
                    put("animationSpeed", s.ui.animationSpeed.toDouble())
                    put("dockBackgroundAlpha", s.ui.dockBackgroundAlpha.toDouble())
                    put("dockSplitIcons", s.ui.dockSplitIcons)
                    put("dockSplitIconSize", s.ui.dockSplitIconSize.toDouble())
                    put("dockSplitIconGap", s.ui.dockSplitIconGap.toDouble())
                    put("uiScale", s.ui.uiScale.toDouble())
                })
            })
        }.toString(2)

    fun deserialize(raw: String): AppSettings? = runCatching {
        val root = JSONObject(raw)
        require(root.optString("app") == APP_TAG) { "不是流源析取的设置备份文件" }
        require(root.optInt("schema", -1) == SCHEMA) { "备份文件版本不受支持" }
        val o = root.getJSONObject("settings")
        val u = o.getJSONObject("ui")
        AppSettings(
            themeMode = enumOf<ThemeMode>(o.optString("themeMode"), ThemeMode.SYSTEM),
            seedColor = o.optInt("seedColor", 0xFF5B8FE6.toInt()),
            paletteStyle = o.optString("paletteStyle", "TonalSpot"),
            dynamicColor = o.optBoolean("dynamicColor", false),
            autoMerge = o.optBoolean("autoMerge", true),
            cleanupSegments = o.optBoolean("cleanupSegments", true),
            concurrency = o.optInt("concurrency", 4).coerceIn(1, 32),
            maxConcurrentTasks = o.optInt("maxConcurrentTasks", 2).coerceIn(1, 5),
            usePublicDir = o.optBoolean("usePublicDir", false),
            externalEntryMode = enumOf<ExternalEntryMode>(
                o.optString("externalEntryMode"),
                ExternalEntryMode.MEDIA_ONLY,
            ),
            ui = UiDesign(
                fontScale = u.optDouble("fontScale", 1.0).toFloat().coerceIn(0.85f, 1.25f),
                fontChoice = enumOf<FontChoice>(u.optString("fontChoice"), FontChoice.SYSTEM),
                refreshRate = u.optInt("refreshRate", 0),
                animationSpeed = u.optDouble("animationSpeed", 1.0).toFloat().coerceIn(0.5f, 2.5f),
                dockBackgroundAlpha = u.optDouble("dockBackgroundAlpha", 1.0).toFloat().coerceIn(0f, 1f),
                dockSplitIcons = u.optBoolean("dockSplitIcons", false),
                dockSplitIconSize = u.optDouble("dockSplitIconSize", 52.0).toFloat().coerceIn(40f, 72f),
                dockSplitIconGap = u.optDouble("dockSplitIconGap", 14.0).toFloat().coerceIn(4f, 32f),
                uiScale = u.optDouble("uiScale", 1.0).toFloat().coerceIn(0.8f, 1.3f),
            ),
        )
    }.getOrNull()

    private inline fun <reified T : Enum<T>> enumOf(raw: String, fallback: T): T =
        runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)

    /** 导出到应用私有 Download 目录，返回可供分享的文件 */
    fun exportToFile(context: Context, settings: AppSettings): File? = runCatching {
        val dir = File(context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir, "Backups")
        dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val file = File(dir, "FlowexHLS-settings-$stamp.json")
        file.writeText(serialize(settings))
        file
    }.getOrNull()

    fun share(context: Context, file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = android.content.ClipData.newRawUri(file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "分享设置备份").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun readUri(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes()?.toString(Charsets.UTF_8) }
    }.getOrNull()
}
