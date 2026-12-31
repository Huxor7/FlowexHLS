package com.makise.flowexhls.core

import android.content.Context
import android.os.Build
import com.makise.flowexhls.BuildConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * 本地诊断日志：只保存在内存中（最多 300 行），不落盘、不联网、不含个人信息。
 * 用户可在「设置 → 反馈问题」中复制脱敏后的诊断摘要，用于 Issue 排障。
 */
object DiagnosticLog {

    private const val MAX_LINES = 300
    private val lines = ConcurrentLinkedQueue<String>()
    private val timeFormat = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())
    private var installed = false

    @Volatile
    private var lastSettingsSummary = ""

    fun install(context: Context) {
        if (installed) return
        installed = true
        val original = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            error("crash", "${thread.name}: ${error.message}\n${error.stackTraceToString().take(3000)}")
            original?.uncaughtException(thread, error)
        }
        log("app", "started ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) on ${Build.VERSION.RELEASE}")
    }

    fun updateSettingsSummary(summary: String) {
        lastSettingsSummary = summary
    }

    fun log(tag: String, message: String) {
        val entry = "[${timeFormat.format(Date())}] [$tag] ${redact(message)}"
        lines.add(entry)
        while (lines.size > MAX_LINES) lines.poll()
    }

    fun info(tag: String, message: String) = log(tag, message)
    fun error(tag: String, message: String) = log(tag, message)

    fun snapshot(context: Context, settings: AppSettings? = null): String = buildString {
        appendLine("流源析取 诊断信息（已脱敏）")
        appendLine("版本: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("设备: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("外部跳转范围: ${settings?.externalEntryMode ?: "未知"}")
        appendLine("主题: ${settings?.themeMode ?: "未知"} · 界面缩放: ${settings?.ui?.uiScale ?: 1f}")
        appendLine("同时下载数: ${settings?.maxConcurrentTasks ?: 2} · 并发分片: ${settings?.concurrency ?: 4}")
        appendLine("输出目录类型: ${if (settings?.usePublicDir == true) "公共下载目录" else "应用私有目录"}")
        if (lastSettingsSummary.isNotBlank()) appendLine("设置摘要: $lastSettingsSummary")
        appendLine("--- 最近日志（最多 120 行）---")
        lines.toList().takeLast(120).forEach(::appendLine)
    }

    fun clear() = lines.clear()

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
        // 本机用户目录（/storage/emulated/0/... 保留，/Users/<name>/ 归一化）
        out = Regex("/Users/[^/\\s]+/").replace(out, "/Users/[用户]/")
        out = Regex("/home/[^/\\s]+/").replace(out, "/home/[用户]/")
        return out
    }
}
