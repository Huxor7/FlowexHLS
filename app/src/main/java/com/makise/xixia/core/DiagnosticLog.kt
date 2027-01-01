package com.makise.xixia.core

import android.content.Context
import android.os.Build
import com.makise.xixia.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * 本地诊断日志：常规日志只保存在内存中（最多 300 行）；未捕获崩溃额外脱敏落盘
 * （最多保留最近 3 次，应用私有目录），避免进程退出后丢失崩溃堆栈。
 * 全部内容不联网、不上传，用户可在「设置 → 反馈问题」中复制脱敏摘要用于 Issue 排障。
 */
object DiagnosticLog {

    private const val MAX_LINES = 300
    private const val CRASH_FILE = "crashes.log"
    private const val MAX_CRASH_RECORDS = 3
    private val lines = ConcurrentLinkedQueue<String>()
    private var installed = false
    private var appContext: Context? = null

    @Volatile
    private var lastSettingsSummary = ""

    fun install(context: Context) {
        appContext = context.applicationContext
        if (installed) return
        installed = true
        val original = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            val stack = "${thread.name}: ${error.message}\n${error.stackTraceToString().take(3000)}"
            error("crash", stack)
            persistCrash(stack)
            original?.uncaughtException(thread, error)
        }
        log("app", "started ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) on ${Build.VERSION.RELEASE}")
    }

    private fun crashFile(): File? = appContext?.let { File(it.filesDir, CRASH_FILE) }

    /** 脱敏后写入本地崩溃文件，仅保留最近 MAX_CRASH_RECORDS 次 */
    internal fun persistCrash(stack: String) {
        runCatching {
            val file = crashFile() ?: return
            val block = "=== ${timestamp()} ===\n${redact(stack).trim()}\n"
            val existing = if (file.exists()) file.readText() else ""
            val blocks = (block + "\n" + existing)
                .split(Regex("(?=^=== )", RegexOption.MULTILINE))
                .filter { it.isNotBlank() }
            file.writeText(blocks.take(MAX_CRASH_RECORDS).joinToString("\n"))
        }
    }

    fun updateSettingsSummary(summary: String) {
        lastSettingsSummary = summary
    }

    fun log(tag: String, message: String) {
        val entry = "[${timestamp()}] [$tag] ${redact(message)}"
        lines.add(entry)
        while (lines.size > MAX_LINES) lines.poll()
    }

    /** 每次按当前系统语言格式化时间，避免静态 SimpleDateFormat 在切换语言后仍用旧 Locale */
    private fun timestamp(): String = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

    fun info(tag: String, message: String) = log(tag, message)
    fun error(tag: String, message: String) = log(tag, message)

    fun snapshot(context: Context, settings: AppSettings? = null): String = buildString {
        appendLine("析下 M3U8 诊断信息（已脱敏）")
        appendLine("版本: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("设备: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("外部跳转范围: ${settings?.externalEntryMode ?: "未知"}")
        appendLine("主题: ${settings?.themeMode ?: "未知"} · 界面缩放: ${settings?.ui?.uiScale ?: 1f}")
        appendLine("同时下载数: ${settings?.maxConcurrentTasks ?: 2} · 下载线程: ${settings?.concurrency ?: 4}")
        appendLine("输出目录类型: ${if (settings?.usePublicDir == true) "公共下载目录" else "应用私有目录"}")
        if (lastSettingsSummary.isNotBlank()) appendLine("设置摘要: $lastSettingsSummary")
        val crashes = runCatching { crashFile()?.takeIf { it.exists() }?.readText() }.getOrNull()
        if (!crashes.isNullOrBlank()) {
            appendLine("--- 最近崩溃（本地记录，最多 3 次）---")
            appendLine(redact(crashes).trim())
        }
        appendLine("--- 最近日志（最多 120 行）---")
        lines.toList().takeLast(120).forEach(::appendLine)
    }

    fun clear() {
        lines.clear()
        runCatching { crashFile()?.delete() }
    }

    /**
     * 脱敏：移除 URL 中常见的鉴权参数、Bearer Token 与本机用户目录名。
     * 纯函数，便于单元测试。
     */
    fun redact(raw: String): String {
        var out = raw
        // URL 查询参数中的鉴权字段
        out = Regex("([?&](?:token|sign|signature|key|secret|password|auth|access_token|api_key|Authorization)=)[^&\\s\"']+", RegexOption.IGNORE_CASE)
            .replace(out, "$1[已隐藏]")
        // Bearer / Basic 认证头
        out = Regex("(?i)(Bearer|Basic)\\s+[A-Za-z0-9._~+/=-]+").replace(out, "$1 [已隐藏]")
        // Cookie 可能包含多组 name=value，整段隐藏到下一个请求头/行尾，避免第二组泄漏
        out = Regex("(?i)(Cookie\\s*[:=]\\s*)[^\\r\\n]*?(?=\\s+[A-Za-z][A-Za-z0-9-]*\\s*:|$)")
            .replace(out, "$1[已隐藏]")
        // 自定义鉴权请求头
        out = Regex("(?i)((?:Authorization|X-[A-Za-z0-9-]*(?:Token|Auth|Key|Secret))\\s*[:=]\\s*)[^\\s,;\"']+")
            .replace(out, "$1[已隐藏]")
        // 本机用户目录（/storage/emulated/0/... 保留，/Users/<name>/ 归一化）
        out = Regex("/Users/[^/\\s]+/").replace(out, "/Users/[用户]/")
        out = Regex("/home/[^/\\s]+/").replace(out, "/home/[用户]/")
        return out
    }
}
