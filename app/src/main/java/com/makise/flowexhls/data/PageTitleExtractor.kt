package com.makise.flowexhls.data

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * 页面标题与跳转地址提取工具。
 *
 * 用于「解析成功后默认名称 = 原网站当前页面标题」：
 * 1. 外部应用（浏览器等）跳转时可能直接带上标题；
 * 2. 目标地址本身若是网页（HTML 跳转页 / 播放页），直接读取其 `<title>`；
 * 3. 网页内嵌的 m3u8 地址、meta refresh 与脚本跳转地址会被提取出来继续解析，
 *    从而支持「看起来是跳转播放器」的中转链接。
 */
object PageTitleExtractor {

    /** 常见携带标题的查询参数名（大小写不敏感匹配） */
    private val TITLE_QUERY_KEYS = setOf(
        "title", "name", "videoname", "video_title", "videotitle", "vname",
        "filename", "file_name", "label", "subject", "caption", "text", "t",
    )

    private val TITLE_TAG = Regex("<title[^>]*>([\\s\\S]{0,400}?)</title>", RegexOption.IGNORE_CASE)
    private val META_TAG = Regex("<meta[^>]*>", RegexOption.IGNORE_CASE)
    private val META_NAME_ATTR = Regex("(?:property|name)\\s*=\\s*[\"']?([^\"'\\s>]+)", RegexOption.IGNORE_CASE)
    private val CONTENT_ATTR = Regex("content\\s*=\\s*[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE)
    private val HTTP_EQUIV_REFRESH = Regex("http-equiv\\s*=\\s*[\"']?refresh", RegexOption.IGNORE_CASE)
    private val REFRESH_URL = Regex("url\\s*=\\s*[\"']?([^\\s\"';>]+)", RegexOption.IGNORE_CASE)
    private val M3U8_URL = Regex("https?://[^\\s\"'<>\\\\()]+?\\.m3u8[^\\s\"'<>\\\\()]*", RegexOption.IGNORE_CASE)
    private val RELATIVE_M3U8 = Regex("[\"']([^\\s\"'<>\\\\()]+?\\.m3u8[^\"']*)[\"']", RegexOption.IGNORE_CASE)
    private val LOCATION_JUMP = Regex(
        "(?:window\\s*\\.\\s*)?location\\s*(?:\\.\\s*(?:href|replace|assign))?\\s*(?:=\\s*|\\(\\s*)[\"']([^\"']+)[\"']",
        RegexOption.IGNORE_CASE,
    )

    /** 从 HTML 中读取页面标题（浏览器标签页显示的那一行） */
    fun fromHtml(html: String): String? {
        val head = html.take(200_000)
        TITLE_TAG.find(head)?.groupValues?.getOrNull(1)?.let { raw ->
            clean(decodeEntities(raw))?.let { return it }
        }
        // 兜底：og:title / twitter:title / <meta name="title">
        META_TAG.findAll(head).forEach { tag ->
            val name = META_NAME_ATTR.find(tag.value)?.groupValues?.getOrNull(1)?.lowercase()
            if (name == "og:title" || name == "twitter:title" || name == "title") {
                val content = CONTENT_ATTR.find(tag.value)?.groupValues?.getOrNull(1)
                clean(decodeEntities(content.orEmpty()))?.let { return it }
            }
        }
        return null
    }

    /** 从地址的查询参数里读取标题（部分中转站会把标题放进参数） */
    fun fromUrl(url: String): String? {
        val httpUrl = url.trim().toHttpUrlOrNull() ?: return null
        httpUrl.queryParameterNames.forEach { key ->
            if (TITLE_QUERY_KEYS.contains(key.lowercase())) {
                val value = httpUrl.queryParameter(key)
                clean(value.orEmpty())?.let { return it }
            }
        }
        return null
    }

    /** 提取网页中出现的 m3u8 地址（含被转义的 \/ 与相对路径），按出现顺序去重 */
    fun findPlaylistUrls(html: String, baseUrl: String): List<String> {
        val normalized = html.replace("\\/", "/").replace("&amp;", "&")
        val result = LinkedHashSet<String>()
        M3U8_URL.findAll(normalized).forEach { match ->
            result += match.value.trimEnd('.', ',', ';', '\'', '"')
        }
        RELATIVE_M3U8.findAll(normalized).forEach { match ->
            val ref = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (ref.isEmpty() || ref.startsWith("data:")) return@forEach
            if (ref.startsWith("http://", true) || ref.startsWith("https://", true)) {
                result += ref
            } else {
                val absolute = M3U8Parser.resolveUrl(baseUrl, ref)
                if (absolute.startsWith("http", true)) result += absolute
            }
        }
        return result.toList()
    }

    /** 提取 meta refresh 或脚本跳转的目标地址（用于穿透跳转页） */
    fun findRedirectUrl(html: String, baseUrl: String): String? {
        val normalized = html.replace("\\/", "/")
        val meta = META_TAG.findAll(normalized).firstOrNull { tag ->
            META_NAME_ATTR.find(tag.value)?.groupValues?.getOrNull(1)?.lowercase() == "refresh" ||
                HTTP_EQUIV_REFRESH.containsMatchIn(tag.value)
        }
        if (meta != null) {
            val content = CONTENT_ATTR.find(meta.value)?.groupValues?.getOrNull(1).orEmpty()
            val target = REFRESH_URL.find(content)?.groupValues?.getOrNull(1).orEmpty()
                .trim().trim('"', '\'')
            if (target.isNotEmpty() && !target.startsWith("data:", true)) {
                return M3U8Parser.resolveUrl(baseUrl, target)
            }
        }
        val jump = LOCATION_JUMP.find(normalized)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (jump.isNotEmpty() && !jump.startsWith("javascript:", true) && !jump.startsWith("data:")) {
            return M3U8Parser.resolveUrl(baseUrl, jump)
        }
        return null
    }

    /** 判断内容是否为 m3u8 播放列表 */
    fun looksLikePlaylist(text: String): Boolean {
        val head = text.take(4096)
        return head.contains("#EXTM3U") || head.contains("#EXT-X-") || head.contains("#EXTINF")
    }

    /** 判断内容是否为网页 */
    fun looksLikeHtml(text: String, contentType: String?): Boolean {
        if (contentType?.contains("html", ignoreCase = true) == true) return true
        val head = text.trimStart('\uFEFF', ' ', '\t', '\r', '\n').take(512)
        return head.startsWith("<")
    }

    /** 规范化标题：折叠空白、去掉明显不是标题的内容 */
    fun clean(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val value = raw.replace(Regex("\\s+"), " ").trim()
        if (value.isEmpty()) return null
        if (value.length > 160) return null
        if (value.startsWith("http://", true) || value.startsWith("https://", true)) return null
        if (value.startsWith("//")) return null
        // 纯文件名或纯扩展名不算标题
        if (Regex("^[\\w\\-.]+\\.(m3u8|ts|mp4|m4s|html?|php|jsp)$", RegexOption.IGNORE_CASE).matches(value)) return null
        return value
    }

    /** 解码常见 HTML 实体（含数字实体） */
    fun decodeEntities(raw: String): String {
        var text = raw
        if (!text.contains('&')) return text
        text = text
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
        text = Regex("&#(\\d{1,7});").replace(text) { m ->
            m.groupValues[1].toIntOrNull()?.let { codePointToString(it) } ?: m.value
        }
        text = Regex("&#[xX]([0-9a-fA-F]{1,6});").replace(text) { m ->
            m.groupValues[1].toIntOrNull(16)?.let { codePointToString(it) } ?: m.value
        }
        return text
    }

    private fun codePointToString(code: Int): String =
        if (code in 1..0x10FFFF) String(Character.toChars(code)) else ""
}
