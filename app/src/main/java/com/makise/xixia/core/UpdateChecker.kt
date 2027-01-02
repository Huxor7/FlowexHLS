package com.makise.xixia.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.FileProvider
import com.makise.xixia.data.SharedHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val LATEST_RELEASE_API = "https://api.github.com/repos/Huxor7/m3u8-parser-downloader/releases/latest"

data class LatestRelease(
    val version: String,
    val tag: String,
    val name: String,
    val htmlUrl: String,
    val apkUrl: String?,
    val notes: String,
)

/**
 * GitHub Releases 检查更新与 APK 下载安装。
 * 仅访问公开 Releases API，不上传任何设备信息。
 */
object UpdateChecker {

    /** 复用全局共享连接池，只覆盖检查更新与下载 APK 的超时 */
    private val client = SharedHttpClient.client.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /** 拉取最新 Release 信息；优先匹配 XixiaM3U8-<version>.apk 资产（页面 label 显示为 析下M3U8-<version>.apk） */
    suspend fun fetchLatest(): LatestRelease = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(LATEST_RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "XixiaM3U8-Updater")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("检查更新失败（HTTP ${response.code}）")
            val body = response.body?.string().orEmpty()
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").trim()
            val version = tag.removePrefix("v").removePrefix("V")
            if (version.isEmpty()) throw IOException("未获取到最新版本号")
            val assets = json.optJSONArray("assets")
            var apkUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (!name.endsWith(".apk", ignoreCase = true)) continue
                    val url = asset.optString("browser_download_url", "")
                    if (url.isBlank()) continue
                    if (name.contains(version, ignoreCase = true)) {
                        apkUrl = url
                        break
                    }
                    if (apkUrl == null) apkUrl = url
                }
            }
            LatestRelease(
                version = version,
                tag = tag,
                name = json.optString("name", tag),
                htmlUrl = json.optString("html_url", "https://github.com/Huxor7/m3u8-parser-downloader/releases/latest"),
                apkUrl = apkUrl,
                notes = json.optString("body", "").lineSequence()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("---") }
                    .take(5)
                    .joinToString("\n"),
            )
        }
    }

    /** 语义化版本号比较：latest 大于 current 时返回 true */
    fun isNewer(latest: String, current: String): Boolean {
        fun parts(v: String): List<Int> = v.removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .split('.')
            .mapNotNull { it.toIntOrNull() }
        val a = parts(latest)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** 下载最新 APK 到应用外部私有目录，实时回调进度与速度 */
    suspend fun downloadApk(
        context: Context,
        url: String,
        version: String,
        onProgress: (downloaded: Long, total: Long, speedBps: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: context.filesDir
        if (!dir.exists()) dir.mkdirs()
        val target = File(dir, "析下M3U8-$version.apk")
        val tmp = File(dir, "析下M3U8-$version.apk.part")
        if (target.exists()) target.delete()
        if (tmp.exists()) tmp.delete()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "XixiaM3U8-Updater")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("下载失败（HTTP ${response.code}）")
            val body = response.body ?: throw IOException("下载响应为空")
            val total = body.contentLength()
            var downloaded = 0L
            var lastTime = System.currentTimeMillis()
            var lastBytes = 0L
            var smoothed = 0L
            val buffer = ByteArray(64 * 1024)
            body.byteStream().use { input ->
                tmp.outputStream().use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        val elapsed = now - lastTime
                        if (elapsed >= 250L) {
                            val instant = ((downloaded - lastBytes) * 1000L) / elapsed
                            smoothed = if (smoothed <= 0L) instant else (smoothed * 0.6f + instant * 0.4f).toLong()
                            lastTime = now
                            lastBytes = downloaded
                            onProgress(downloaded, total, smoothed)
                        }
                    }
                }
            }
            onProgress(downloaded, if (total > 0) total else downloaded, 0L)
        }
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        target
    }

    /** 调起系统安装界面；返回 false 表示需先引导用户开启「安装未知应用」权限 */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun installApk(context: Context, file: File) {
        if (!canInstall(context)) {
            runCatching {
                context.startActivity(
                    Intent(
                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return
        }
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } else {
            Uri.fromFile(file)
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
