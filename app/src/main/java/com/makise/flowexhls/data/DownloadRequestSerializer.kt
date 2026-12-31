package com.makise.flowexhls.data

import org.json.JSONObject
import java.io.File

/**
 * 下载请求的 JSON 序列化：随任务历史一并持久化，
 * 应用重启后据此还原「继续下载」所需的完整参数（含直链、直播标记、清晰度与音轨选择）。
 */
object DownloadRequestSerializer {

    fun toJson(request: DownloadRequest): String = JSONObject().apply {
        put("url", request.url)
        put("title", request.title)
        put("variantIndex", request.variantIndex)
        put("audioIndex", request.audioIndex ?: JSONObject.NULL)
        put("autoMerge", request.autoMerge)
        put("mode", request.mode.name)
        put("concurrency", request.concurrency)
        put("outputDir", request.outputDir.absolutePath)
        put("cleanupSegments", request.cleanupSegments)
        put("sourceText", request.sourceText ?: JSONObject.NULL)
        put("baseUrl", request.baseUrl)
        put("variantUrl", request.variantUrl ?: JSONObject.NULL)
        put("audioUrl", request.audioUrl ?: JSONObject.NULL)
        put("tempDir", request.tempDir?.absolutePath ?: JSONObject.NULL)
        put("directMedia", request.directMedia)
        put("directMediaExt", request.directMediaExt)
        put("liveStream", request.liveStream)
    }.toString()

    fun fromJson(raw: String?): DownloadRequest? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val audioIndex = obj.opt("audioIndex")?.takeIf { it != JSONObject.NULL }?.let { obj.optInt("audioIndex") }
            DownloadRequest(
                url = obj.optString("url"),
                title = obj.optString("title"),
                variantIndex = obj.optInt("variantIndex", 0),
                audioIndex = audioIndex,
                autoMerge = obj.optBoolean("autoMerge", true),
                mode = runCatching { DownloadMode.valueOf(obj.optString("mode", "BOTH")) }
                    .getOrDefault(DownloadMode.BOTH),
                concurrency = obj.optInt("concurrency", 4).coerceIn(1, 32),
                outputDir = File(obj.optString("outputDir").ifBlank { "." }),
                cleanupSegments = obj.optBoolean("cleanupSegments", true),
                sourceText = obj.opt("sourceText")?.takeIf { it != JSONObject.NULL }?.toString(),
                baseUrl = obj.optString("baseUrl"),
                variantUrl = obj.opt("variantUrl")?.takeIf { it != JSONObject.NULL }?.toString(),
                audioUrl = obj.opt("audioUrl")?.takeIf { it != JSONObject.NULL }?.toString(),
                tempDir = obj.opt("tempDir")?.takeIf { it != JSONObject.NULL }?.toString()?.let(::File),
                directMedia = obj.optBoolean("directMedia", false),
                directMediaExt = obj.optString("directMediaExt", "mp4").ifBlank { "mp4" },
                liveStream = obj.optBoolean("liveStream", false),
            )
        }.getOrNull()
    }
}
