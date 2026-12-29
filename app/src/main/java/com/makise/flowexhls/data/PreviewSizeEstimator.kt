package com.makise.flowexhls.data

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * 预览播放器的文件大小预估。
 * 优先累加分片 BYTERANGE 长度；否则用 Range 请求首个分片读取总长度后乘以分片数；
 * 都不可用时按码率 × 时长估算。失败返回 null，界面显示「未知」。
 */
object PreviewSizeEstimator {

    fun estimate(playlistUrl: String, bandwidthBps: Long = 0L): Long? = runCatching {
        val client = DownloadEngine.defaultClient().newBuilder()
            .callTimeout(12, TimeUnit.SECONDS)
            .build()
        var currentUrl = playlistUrl
        repeat(3) {
            val text = fetchText(client, currentUrl) ?: return null
            val playlist = M3U8Parser.parse(text, currentUrl)
            when (playlist) {
                is Playlist.Media -> return estimateMedia(client, text, currentUrl, bandwidthBps)
                is Playlist.Master -> {
                    val variant = playlist.variants.maxByOrNull { it.bandwidth ?: 0L }
                        ?: playlist.variants.firstOrNull()
                        ?: return null
                    currentUrl = resolve(currentUrl, variant.uri)
                }
            }
        }
        null
    }.getOrNull()

    private fun estimateMedia(
        client: okhttp3.OkHttpClient,
        text: String,
        baseUrl: String,
        bandwidthBps: Long,
    ): Long? {
        val media = M3U8Parser.parse(text, baseUrl) as? Playlist.Media ?: return null
        val segments = media.segments
        if (segments.isEmpty()) return null
        val initLength = media.initMap?.byteRange?.length ?: 0L
        val ranges = segments.mapNotNull { it.byteRange?.length }
        if (ranges.size == segments.size) return ranges.sum() + initLength

        // 探测首个分片的完整长度（支持 Content-Range 与普通 Content-Length）
        val probeUrl = resolve(baseUrl, segments.first().uri)
        val request = Request.Builder()
            .url(probeUrl)
            .header("User-Agent", DownloadEngine.BROWSER_UA)
            .header("Range", "bytes=0-0")
            .apply {
                runCatching {
                    val uri = probeUrl.toHttpUrlOrNull()
                    if (uri != null) header("Referer", "${uri.scheme}://${uri.host}${if (uri.port > 0) ":${uri.port}" else ""}/")
                }
            }
            .build()
        client.newCall(request).execute().use { response ->
            val total = response.header("Content-Range")
                ?.substringAfterLast('/')
                ?.toLongOrNull()
                ?: response.header("Content-Length")?.toLongOrNull()
            if (total != null && total > 0L) return total * segments.size + initLength
        }

        val duration = segments.sumOf { it.duration.toDouble() }
        return if (bandwidthBps > 0L && duration > 0) (duration * bandwidthBps / 8.0).toLong() else null
    }

    private fun fetchText(client: okhttp3.OkHttpClient, url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", DownloadEngine.BROWSER_UA)
            .apply {
                runCatching {
                    val uri = url.toHttpUrlOrNull()
                    if (uri != null) header("Referer", "${uri.scheme}://${uri.host}${if (uri.port > 0) ":${uri.port}" else ""}/")
                }
            }
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            return response.body?.string()
        }
    }

    private fun resolve(base: String, ref: String): String =
        runCatching { base.toHttpUrlOrNull()?.newBuilder(ref)?.build()?.toString() }.getOrNull() ?: ref
}
