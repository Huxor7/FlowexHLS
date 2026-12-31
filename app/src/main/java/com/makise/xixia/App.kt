package com.makise.xixia

import android.app.Application
import com.makise.xixia.core.ActiveRequestHeaders
import com.makise.xixia.core.DiagnosticLog
import com.makise.xixia.core.ExternalEntryController
import com.makise.xixia.core.LegacyMigration
import com.makise.xixia.core.ParseHistoryStore
import com.makise.xixia.core.SettingsStore
import com.makise.xixia.data.DownloadRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class App : Application() {
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }
    val parseHistoryStore: ParseHistoryStore by lazy { ParseHistoryStore(this) }
    val repository: DownloadRepository by lazy { DownloadRepository(this) }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        // 更名后首次启动：把旧版 StreamTie 的设置与解析历史搬到新存储名下
        LegacyMigration.migrateDataStores(this)
        // 按用户设置动态控制「预览下载」外部跳转入口
        ExternalEntryController.start(this, settingsStore)
        // 任意入口（含外部跳转直启预览）均同步自定义请求头到进程内
        appScope.launch {
            settingsStore.settings.collect { ActiveRequestHeaders.update(it.customHeaders) }
        }
        DiagnosticLog.install(this)
    }
}
