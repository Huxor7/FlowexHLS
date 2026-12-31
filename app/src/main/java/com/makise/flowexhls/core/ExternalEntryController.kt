package com.makise.flowexhls.core

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * 外部跳转入口动态开关：通过 activity-alias 的启用状态控制「打开方式」里是否出现「预览下载」。
 *
 * - MEDIA_ONLY（默认）：只注册带 MIME 的视频 / m3u8 与文本分享，普通网页链接不会弹出本应用；
 * - ALL：额外注册无 MIME 的 http(s) 全量入口，可捕获浏览器嗅探不到的中转链；
 * - OFF：两个 alias 全部禁用。
 */
object ExternalEntryController {

    private const val ALIAS_MEDIA = ".PreviewDownloadActivity"
    private const val ALIAS_ALL = ".PreviewDownloadAllActivity"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var started = false

    /** 在 Application.onCreate 中启动，随设置实时同步组件启用状态 */
    fun start(context: Context, settingsStore: SettingsStore) {
        if (started) return
        started = true
        scope.launch {
            settingsStore.settings.collect { apply(context.applicationContext, it.externalEntryMode) }
        }
    }

    fun apply(context: Context, mode: ExternalEntryMode) {
        val pm = context.packageManager
        val media = ComponentName(context.packageName, context.packageName + ALIAS_MEDIA)
        val all = ComponentName(context.packageName, context.packageName + ALIAS_ALL)
        val mediaState = if (mode == ExternalEntryMode.OFF) {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        } else PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        val allState = if (mode == ExternalEntryMode.ALL) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        runCatching {
            if (pm.getComponentEnabledSetting(media) != mediaState) {
                pm.setComponentEnabledSetting(media, mediaState, PackageManager.DONT_KILL_APP)
            }
            if (pm.getComponentEnabledSetting(all) != allState) {
                pm.setComponentEnabledSetting(all, allState, PackageManager.DONT_KILL_APP)
            }
        }
    }
}
