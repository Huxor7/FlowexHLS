package com.makise.xixia.core

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.json.JSONObject

/**
 * 用户自定义请求头：用于需要登录态、鉴权 token 或严格防盗链的 m3u8 / 直链资源。
 * 仅保存在本机 DataStore，不随设置备份导出，诊断信息会自动脱敏。
 */
data class CustomHeaders(
    val referer: String = "",
    val cookie: String = "",
    val extra: Map<String, String> = emptyMap(),
    /**
     * 适用域名白名单（逗号 / 空格 / 换行分隔，支持子域，例如 example.com 会匹配 cdn.example.com）。
     * 留空时对所有请求生效以兼容旧配置；建议填写以缩小登录凭证的暴露范围。
     */
    val hosts: String = "",
) {
    val isEmpty: Boolean
        get() = referer.isBlank() && cookie.isBlank() && extra.isEmpty() && hosts.isBlank()

    private fun hostPatterns(): List<String> = hosts
        .split(',', '\n', ' ', ';')
        .map { it.trim().lowercase().removePrefix("*.").removePrefix(".") }
        .filter { it.isNotEmpty() }

    /** 目标请求域名是否在白名单内；未填写白名单时不限制（兼容旧配置） */
    fun allowsHost(host: String?): Boolean {
        val patterns = hostPatterns()
        if (patterns.isEmpty()) return true
        val target = host?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
        return patterns.any { target == it || target.endsWith(".$it") }
    }

    fun toJson(): String = JSONObject().apply {
        put("referer", referer)
        put("cookie", cookie)
        put("hosts", hosts)
        put("extra", JSONObject().apply { extra.forEach { (k, v) -> put(k, v) } })
    }.toString()

    fun toMap(): Map<String, String> = buildMap {
        if (referer.isNotBlank()) put("Referer", referer.trim())
        if (cookie.isNotBlank()) put("Cookie", cookie.trim())
        extra.forEach { (k, v) ->
            if (k.isValidHeaderName() && !FORBIDDEN.contains(k.lowercase())) put(k, v.trim())
        }
    }

    companion object {
        private val HEADER_NAME = Regex("^[A-Za-z0-9-]+$")
        private val FORBIDDEN = setOf(
            "host", "content-length", "transfer-encoding", "connection", "upgrade",
            "referer", "cookie",
        )

        fun fromJson(raw: String?): CustomHeaders = runCatching {
            if (raw.isNullOrBlank()) return CustomHeaders()
            val o = JSONObject(raw)
            val ex = o.optJSONObject("extra")
            val map = buildMap<String, String> {
                if (ex != null) {
                    val it = ex.keys()
                    while (it.hasNext()) {
                        val k = it.next()
                        if (k.isValidHeaderName() && !FORBIDDEN.contains(k.lowercase())) {
                            put(k, ex.optString(k, ""))
                        }
                    }
                }
            }
            CustomHeaders(
                referer = o.optString("referer", ""),
                cookie = o.optString("cookie", ""),
                extra = map,
                hosts = o.optString("hosts", ""),
            )
        }.getOrDefault(CustomHeaders())

        /** 解析「Name: Value」多行文本，忽略注释与空行，过滤非法 / 禁用的头名 */
        fun parseLines(text: String): Map<String, String> = buildMap {
            text.lineSequence().forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) return@forEach
                val idx = trimmed.indexOf(':')
                if (idx <= 0) return@forEach
                val key = trimmed.substring(0, idx).trim()
                val value = trimmed.substring(idx + 1).trim()
                if (key.isValidHeaderName() && !FORBIDDEN.contains(key.lowercase()) && value.isNotEmpty()) {
                    put(key, value)
                }
            }
        }

        fun formatLines(map: Map<String, String>): String =
            map.entries.joinToString("\n") { "${it.key}: ${it.value}" }

        /** 自动 Referer：与历史行为一致，取源地址 origin（本地导入占位域名除外） */
        fun autoReferer(url: HttpUrl?): String? {
            if (url == null || url.host.isEmpty() || url.host.equals("local.import", true)) return null
            val port = if (url.port == 443 || url.port == 80) "" else ":${url.port}"
            return "${url.scheme}://${url.host}$port/"
        }
    }
}

private val HEADER_NAME = Regex("^[A-Za-z0-9-]+$")

internal fun String.isValidHeaderName(): Boolean = isNotEmpty() && HEADER_NAME.matches(this)

/** 进程内当前生效的请求头，由设置流同步；供下载、探测与预览播放器共用 */
object ActiveRequestHeaders {

    @Volatile
    private var current: CustomHeaders = CustomHeaders()

    fun update(value: CustomHeaders) {
        current = value
    }

    fun current(): CustomHeaders = current

    /** 在调用方设置默认 UA 后叠加用户自定义头；自定义 Referer 优先于自动 Referer */
    fun apply(builder: Request.Builder, url: HttpUrl? = null) {
        val custom = current
        val referer = custom.referer.trim().ifBlank { CustomHeaders.autoReferer(url) }
        if (!referer.isNullOrBlank()) builder.header("Referer", referer)
        // User-Agent 不是登录凭证，始终按用户配置覆盖
        custom.extra.entries.firstOrNull { it.key.equals("User-Agent", true) }?.let { (k, v) ->
            if (k.isValidHeaderName()) builder.header(k, v.trim())
        }
        // Cookie 与其余自定义请求头只在白名单域名内发送（白名单为空时保持原有全局行为）
        if (custom.allowsHost(url?.host)) {
            if (custom.cookie.isNotBlank()) builder.header("Cookie", custom.cookie.trim())
            custom.extra.forEach { (k, v) ->
                if (k.isValidHeaderName() &&
                    !k.equals("Referer", true) &&
                    !k.equals("Cookie", true) &&
                    !k.equals("User-Agent", true) &&
                    !k.equals("Host", true) &&
                    !k.equals("Content-Length", true) &&
                    !k.equals("Transfer-Encoding", true) &&
                    !k.equals("Connection", true)
                ) {
                    builder.header(k, v.trim())
                }
            }
        }
    }

    /** Media3 DefaultHttpDataSource 使用的请求属性（UA 由调用方单独设置） */
    fun media3Properties(url: String): Map<String, String> {
        val custom = current
        val parsed = url.toHttpUrlOrNull()
        val referer = custom.referer.trim().ifBlank { CustomHeaders.autoReferer(parsed) }
        return buildMap {
            if (!referer.isNullOrBlank()) put("Referer", referer)
            if (custom.allowsHost(parsed?.host)) {
                if (custom.cookie.isNotBlank()) put("Cookie", custom.cookie.trim())
                custom.extra.forEach { (k, v) ->
                    if (k.isValidHeaderName() &&
                        !k.equals("Referer", true) &&
                        !k.equals("Cookie", true) &&
                        !k.equals("User-Agent", true) &&
                        !k.equals("Host", true) &&
                        !k.equals("Content-Length", true) &&
                        !k.equals("Connection", true)
                    ) put(k, v.trim())
                }
            }
        }
    }

    /** 预览播放器使用的 UA；允许 extra 中的 User-Agent 覆盖默认浏览器 UA */
    fun userAgent(): String {
        val custom = current.extra.entries.firstOrNull { it.key.equals("User-Agent", true) }
        return custom?.value?.trim()?.takeIf { it.isNotEmpty() } ?: com.makise.xixia.data.DownloadEngine.BROWSER_UA
    }
}
