package com.makise.flowexhls.data

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URI

/** 解析 HLS 播放列表得到的两种结果：多码率主列表 / 媒体分片列表 */
sealed class Playlist {
    data class Master(
        val variants: List<Variant>,
        val audios: List<AudioRendition>,
    ) : Playlist()

    data class Media(
        val targetDuration: Float,
        val segments: List<Segment>,
        val initMap: InitMap?,
        val key: KeyInfo?,
        val isEndList: Boolean,
        val mediaSequence: Int = 0,
    ) : Playlist()
}

data class Variant(
    val uri: String,
    val bandwidth: Long?,
    val resolution: String?,
    val codecs: String?,
    val audioGroup: String?,
    val name: String?,
) {
    val label: String
        get() = buildString {
            resolution?.let { append(it) }
            bandwidth?.let {
                if (isNotEmpty()) append(" · ")
                append("%.1f Mbps".format(it / 1_000_000.0))
            }
            if (isEmpty()) append(name ?: uri.substringAfterLast('/'))
        }
}

data class AudioRendition(
    val uri: String?,
    val groupId: String?,
    val name: String?,
    val language: String?,
    val channels: String?,
    val isDefault: Boolean,
) {
    val label: String get() = name ?: language ?: groupId ?: "默认音轨"
}

data class KeyInfo(
    val method: String,
    val uri: String?,
    val iv: String?,
) {
    val isSupported: Boolean get() = method.equals("AES-128", ignoreCase = true) && uri != null
}

data class InitMap(
    val uri: String,
    val byteRange: ByteRange?,
)

data class ByteRange(
    val length: Long,
    val offset: Long?,
)

data class Segment(
    val uri: String,
    val duration: Float,
    val key: KeyInfo? = null,
    val initMap: InitMap? = null,
    val byteRange: ByteRange? = null,
    val discontinuity: Boolean = false,
)

object M3U8Parser {

    fun parse(content: String, baseUrl: String): Playlist {
        val raw = content.removePrefix("\uFEFF").trim()
        if (raw.isEmpty()) error("播放列表内容为空")
        val lines = raw.lineSequence()
            .map { it.trim('\uFEFF', ' ', '\t', '\r', '\n') }
            .filter { it.isNotEmpty() }
            .toList()
        if (lines.isEmpty()) error("播放列表内容为空")

        val hasHeader = lines.first().startsWith("#EXTM3U")
        val hasStreamInf = lines.any { it.startsWith("#EXT-X-STREAM-INF:") }
        val hasExtInf = lines.any { it.startsWith("#EXTINF:") }
        if (!hasHeader && !hasStreamInf && !hasExtInf) {
            val head = raw.take(512).trimStart()
            if (head.startsWith("<")) {
                error("该地址返回的是网页（HTML）而不是 m3u8 播放列表，请确认使用的是真实 m3u8 链接")
            }
            if (!raw.contains("#EXTM3U")) error("不是有效的 m3u8 播放列表")
        }
        val hasMediaAudio = lines.any {
            it.startsWith("#EXT-X-MEDIA:") && parseAttributes(it.substringAfter(':'))["TYPE"] == "AUDIO"
        }

        return if ((hasStreamInf || hasMediaAudio) && !hasExtInf) {
            parseMaster(lines, baseUrl)
        } else {
            parseMedia(lines, baseUrl)
        }
    }

    private fun parseMaster(lines: List<String>, baseUrl: String): Playlist.Master {
        val variants = mutableListOf<Variant>()
        val audios = mutableListOf<AudioRendition>()
        var pendingAttributes: Map<String, String>? = null

        for (line in lines) {
            when {
                line.startsWith("#EXT-X-STREAM-INF:") -> {
                    pendingAttributes = parseAttributes(line.substringAfter(':'))
                }
                line.startsWith("#EXT-X-MEDIA:") -> {
                    val a = parseAttributes(line.substringAfter(':'))
                    if (a["TYPE"] == "AUDIO") {
                        audios += AudioRendition(
                            uri = a["URI"]?.let { resolveUrl(baseUrl, it) },
                            groupId = a["GROUP-ID"],
                            name = a["NAME"],
                            language = a["LANGUAGE"],
                            channels = a["CHANNELS"],
                            isDefault = a["DEFAULT"]?.equals("YES", ignoreCase = true) == true,
                        )
                    }
                }
                !line.startsWith("#") -> {
                    pendingAttributes?.let { a ->
                        variants += Variant(
                            uri = resolveUrl(baseUrl, line),
                            bandwidth = a["BANDWIDTH"]?.toLongOrNull(),
                            resolution = a["RESOLUTION"],
                            codecs = a["CODECS"],
                            audioGroup = a["AUDIO"],
                            name = a["NAME"],
                        )
                        pendingAttributes = null
                    }
                }
            }
        }
        require(variants.isNotEmpty()) { "主播放列表中没有可用的视频流" }
        return Playlist.Master(variants, audios)
    }

    private fun parseMedia(lines: List<String>, baseUrl: String): Playlist.Media {
        val segments = mutableListOf<Segment>()
        var targetDuration = 10f
        var currentKey: KeyInfo? = null
        var currentInitMap: InitMap? = null
        var pendingRange: ByteRange? = null
        var pendingDiscontinuity = false
        var pendingDuration: Float? = null
        var isEndList = false
        var mediaSequence = 0

        for (line in lines) {
            when {
                line.startsWith("#EXT-X-TARGETDURATION:") -> {
                    targetDuration = line.substringAfter(':').toFloatOrNull() ?: 10f
                }
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> {
                    mediaSequence = line.substringAfter(':').toIntOrNull() ?: 0
                }
                line.startsWith("#EXT-X-KEY:") -> {
                    val a = parseAttributes(line.substringAfter(':'))
                    val method = a["METHOD"] ?: "NONE"
                    currentKey = if (method.equals("NONE", ignoreCase = true)) {
                        null
                    } else {
                        KeyInfo(
                            method = method,
                            uri = a["URI"]?.let { resolveUrl(baseUrl, it) },
                            iv = a["IV"],
                        )
                    }
                }
                line.startsWith("#EXT-X-MAP:") -> {
                    val a = parseAttributes(line.substringAfter(':'))
                    val uri = a["URI"]?.let { resolveUrl(baseUrl, it) }
                    if (uri != null) {
                        val mapRange = a["BYTERANGE"]?.let { parseByteRange(it.trim('"')) } ?: pendingRange
                        currentInitMap = InitMap(uri, mapRange)
                        pendingRange = null
                    }
                }
                line.startsWith("#EXT-X-BYTERANGE:") -> {
                    pendingRange = parseByteRange(line.substringAfter(':'))
                }
                line.startsWith("#EXT-X-DISCONTINUITY") -> {
                    pendingDiscontinuity = true
                }
                line.startsWith("#EXT-X-ENDLIST") -> {
                    isEndList = true
                }
                line.startsWith("#EXTINF:") -> {
                    pendingDuration = line.substringAfter(':').substringBefore(',')
                        .toFloatOrNull() ?: 0f
                }
                !line.startsWith("#") && pendingDuration != null -> {
                    segments += Segment(
                        uri = resolveUrl(baseUrl, line),
                        duration = pendingDuration,
                        key = currentKey,
                        initMap = currentInitMap,
                        byteRange = pendingRange,
                        discontinuity = pendingDiscontinuity,
                    )
                    pendingDuration = null
                    pendingRange = null
                    pendingDiscontinuity = false
                }
            }
        }
        return Playlist.Media(
            targetDuration = targetDuration,
            segments = segments,
            initMap = currentInitMap,
            key = currentKey,
            isEndList = isEndList,
            mediaSequence = mediaSequence,
        )
    }

    /** 解析形如 KEY="VALUE,with,comma",KEY2=plain 的属性列表 */
    fun parseAttributes(input: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        var i = 0
        while (i < input.length) {
            while (i < input.length && (input[i] == ',' || input[i] == ' ')) i++
            val eq = input.indexOf('=', i)
            if (eq < 0) break
            val key = input.substring(i, eq).trim().uppercase()
            i = eq + 1
            val value = when {
                i < input.length && input[i] == '"' -> {
                    i++
                    val sb = StringBuilder()
                    while (i < input.length) {
                        val c = input[i++]
                        if (c == '"') break
                        if (c == '\\' && i < input.length) sb.append(input[i++]) else sb.append(c)
                    }
                    sb.toString()
                }
                else -> {
                    val start = i
                    while (i < input.length && input[i] != ',') i++
                    input.substring(start, i).trim()
                }
            }
            if (key.isNotEmpty()) result[key] = value
        }
        return result
    }

    fun parseByteRange(raw: String): ByteRange? {
        val parts = raw.trim().split('@', limit = 2)
        val length = parts.firstOrNull()?.toLongOrNull() ?: return null
        val offset = parts.getOrNull(1)?.toLongOrNull()
        return ByteRange(length, offset)
    }

    fun resolveUrl(baseUrl: String, ref: String): String {
        val r = ref.trim()
        if (r.isEmpty()) return baseUrl.trim()
        if (r.startsWith("http://", ignoreCase = true) || r.startsWith("https://", ignoreCase = true)) return r
        // OkHttp 的 HttpUrl 能正确处理 ..、协议相对 URL，并自动编码空格与中文
        baseUrl.trim().toHttpUrlOrNull()?.resolve(r)?.let { return it.toString() }
        return try {
            URI.create(baseUrl.trim()).resolve(r).toString()
        } catch (_: Exception) {
            val base = if (baseUrl.endsWith("/")) baseUrl else baseUrl.substringBeforeLast('/') + "/"
            base + r.removePrefix("./")
        }
    }
}
