package com.makise.flowexhls

import android.app.Application
import com.makise.flowexhls.core.DiagnosticLog
import com.makise.flowexhls.core.ExternalEntryController
import com.makise.flowexhls.core.LegacyMigration
import com.makise.flowexhls.core.ParseHistoryStore
import com.makise.flowexhls.core.SettingsStore
import com.makise.flowexhls.data.DownloadRepository

class App : Application() {
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }
    val parseHistoryStore: ParseHistoryStore by lazy { ParseHistoryStore(this) }
    val repository: DownloadRepository by lazy { DownloadRepository(this) }

    override fun onCreate() {
        super.onCreate()
        // 更名后首次启动：把旧版 StreamTie 的设置与解析历史搬到新存储名下
        LegacyMigration.migrateDataStores(this)
        // 按用户设置动态控制「预览下载」外部跳转入口
        ExternalEntryController.start(this, settingsStore)
        DiagnosticLog.install(this)
    }
}
