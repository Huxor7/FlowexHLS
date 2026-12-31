package com.makise.flowexhls.data

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 直接视频文件（mp4 / m4v / mov / webm 等）识别与元信息探测。
 *
 * 2.3.0 放宽外部跳转的 MIME 匹配后，浏览器点开普通视频文件也会出现「预览下载」，
 * 但解析引擎只认 m3u8，会直接报错。这里通过扩展名与响应 Content-Type 识别直接媒体，
 * 并用 Range 0-0 探测（避免 HEAD 不被支持，也避免把整段视频读进内存）。
 */
object DirectMediaDetector {

    /** 支持直接下载/预览的文件扩展名 */
    val VIDEO_EXTENSIONS = setOf("mp4", "m4v", "mov", "webm")
    val AUDIO_EXTENSIONS = setOf("m4a", "mp3", "aac", "ogg", "wav", "flac")
    val MEDIA_EXTENSIONS = VIDEO_EXTENSIONS + AUDIO_EXTENSIONS

    /** 明确属于 HLS 播放列表的类型，不能当作直接媒体 */
    private val PLAYLIST_TYPES = listOf(
        "application/vnd.apple.mpegurl",
        "application/x-mpegurl",
        "audio/mpegurl",
        "audio/x-mpegurl",
        "audio/x-scpls",
        "application/vnd.apple.mpegurl.audio",
    )

    data class ProbeResult(
        val finalUrl: String,
        val contentType: String?,
        val contentLength: Long,
        val acceptRanges: Boolean,
        val isDirectMedia: Boolean,
        val extension: String? = null,
    )

    /** 从地址路径中提取扩展名（忽略查询参数） */
    fun extensionOf(rawUrl: String): String? {
        val path = runCatching {
            java.net.URI.create(rawUrl.trim()).path
        }.getOrNull() ?: rawUrl.substringBefore('?').substringBefore('#')
        val ext = path.substringAfterLast('.', "").lowercase()
        return ext.takeIf { it in MEDIA_EXTENSIONS }
    }

    /** 仅凭地址形态判断是否是直接媒体（无扩展名但带视频参数时返回 false，需靠响应头判定） */
    fun looksLikeDirectMediaUrl(rawUrl: String): Boolean = extensionOf(rawUrl) != null

    /** 依据 Content-Type 判断是否是直接媒体（排除播放列表与网页） */
    fun isDirectMediaContentType(contentType: String?): Boolean {
        val type = contentType?.substringBefore(';')?.trim()?.lowercase() ?: return false
        if (type.isEmpty() || type == "application/octet-stream") return false
        if (PLAYLIST_TYPES.any { type == it }) return false
        return type.startsWith("video/") || type.startsWith("audio/")
    }

    /** 依据 Content-Type 推导文件扩展名 */
    fun extensionOfContentType(contentType: String?): String? {
        val type = contentType?.substringBefore(';')?.trim()?.lowercase() ?: return null
        return when {
            type.contains("mp4") || type.contains("m4v") -> "mp4"
            type.contains("webm") -> "webm"
            type.contains("quicktime") -> "mov"
            type.contains("mpegurl") -> null
            type.contains("aac") || type.contains("mp4a") -> "m4a"
            type.contains("mpeg") -> "mp3"
            type.contains("ogg") -> "ogg"
            type.contains("wav") -> "wav"
            type.contains("flac") -> "flac"
            type.startsWith("video/") -> "mp4"
            type.startsWith("audio/") -> "m4a"
            else -> null
        }
    }

    /** 生成用于展示的默认标题：优先地址查询参数中的标题，其次文件名 */
    fun titleFromUrl(rawUrl: String): String {
        val uri = runCatching { java.net.URI.create(rawUrl.trim()) }.getOrNull()
        val query = uri?.query.orEmpty()
        val fromQuery = parseQueryParam(query, "title")
            ?: parseQueryParam(query, "name")
            ?: parseQueryParam(query, "filename")
        if (!fromQuery.isNullOrBlank()) return fromQuery
        val path = uri?.path ?: rawUrl.substringBefore('?')
        val name = path.substringAfterLast('/')
        return if (name.isNotBlank()) {
            name.substringBeforeLast('.').takeIf { it.isNotBlank() } ?: name
        } else {
            uri?.host ?: "video"
        }
    }

    private fun parseQueryParam(query: String, key: String): String? {
        if (query.isBlank()) return null
        val marker = "$key="
        for (part in query.split('&')) {
            if (!part.startsWith(marker, ignoreCase = true)) continue
            val value = part.substring(marker.length)
            val decoded = runCatching { java.net.URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
            if (decoded.isNotBlank()) return decoded
        }
        return null
    }

    /**
     * 以 Range 0-0 探测目标：既兼容不支持 HEAD 的服务器，又只读取 1 字节，
     * 同时拿到 Content-Type、总长度与是否支持 Range 续传。
     */
    fun probe(
        client: OkHttpClient,
        rawUrl: String,
        requestBuilder: (String) -> Request.Builder,
    ): ProbeResult = try {
        val request = requestBuilder(rawUrl)
            .header("Range", "bytes=0-0")
            .header("Accept", "video/*,audio/*,application/vnd.apple.mpegurl,*/*")
            .build()
        client.newCall(request).execute().use { response ->
            val finalUrl = response.request.url.toString()
            val contentType = response.header("Content-Type")
            val acceptRanges = response.header("Accept-Ranges")
                ?.equals("bytes", ignoreCase = true) == true || response.code == 206
            val isPartial = response.code == 206
            val contentRange = response.header("Content-Range")
            val totalFromRange = contentRange?.substringAfter('/', "")?.toLongOrNull() ?: -1L
            val contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L
            val total = if (totalFromRange > 0) {
                totalFromRange
            } else if (isPartial && contentLength >= 0) {
                // Content-Length 此时只是区间长度，无法推断总量
                -1L
            } else {
                contentLength
            }
            val byType = isDirectMediaContentType(contentType)
            val byExt = extensionOf(finalUrl) != null || extensionOf(rawUrl) != null
            val isMedia = response.isSuccessful && (byType || (byExt && contentType.isNullOrBlank()))
            ProbeResult(
                finalUrl = finalUrl,
                contentType = contentType,
                contentLength = total,
                acceptRanges = acceptRanges,
                isDirectMedia = isMedia,
                extension = extensionOf(finalUrl) ?: extensionOf(rawUrl) ?: extensionOfContentType(contentType),
            )
        }
    } catch (e: IOException) {
        throw e
    }

    /** 播放列表请求超时常量由 DownloadEngine 提供，这里仅用于探测超时控制 */
    fun callTimeout(): Long = TimeUnit.SECONDS.toMillis(20L)
}
