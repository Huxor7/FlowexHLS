package com.makise.streamtie

import android.app.Application
import com.makise.streamtie.core.SettingsStore
import com.makise.streamtie.data.DownloadRepository

class App : Application() {
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }
    val repository: DownloadRepository by lazy { DownloadRepository(this) }
}
