package com.makise.xixia.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(LegacyMigration.SETTINGS_STORE)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val seedColor: Int = 0xFF5B8FE6.toInt(),
    val paletteStyle: String = "TonalSpot",
    val dynamicColor: Boolean = false,
    val autoMerge: Boolean = true,
    val cleanupSegments: Boolean = true,
    /** 单个下载任务的线程数（分片并发数，1–64） */
    val concurrency: Int = 4,
    /** 同时进行的下载任务数（1–5），超出后排队等待 */
    val maxConcurrentTasks: Int = 2,
    val usePublicDir: Boolean = false,
    val externalEntryMode: ExternalEntryMode = ExternalEntryMode.MEDIA_ONLY,
    /** 自定义请求头 / Cookie / Referer：仅存本机，不随设置备份导出 */
    val customHeaders: CustomHeaders = CustomHeaders(),
    val ui: UiDesign = UiDesign.DEFAULT,
)

enum class ThemeMode { LIGHT, DARK, SYSTEM, AMOLED }

/** 外部应用跳转进「预览下载」的匹配范围；默认仅匹配视频与 m3u8，避免普通网页链接也弹出本应用 */
enum class ExternalEntryMode { ALL, MEDIA_ONLY, OFF }

class SettingsStore(private val context: Context) {

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            themeMode = runCatching { ThemeMode.valueOf(p[THEME_MODE] ?: "SYSTEM") }
                .getOrDefault(ThemeMode.SYSTEM),
            seedColor = p[SEED_COLOR] ?: 0xFF5B8FE6.toInt(),
            paletteStyle = p[PALETTE_STYLE] ?: "TonalSpot",
            dynamicColor = p[DYNAMIC_COLOR] ?: false,
            autoMerge = p[AUTO_MERGE] ?: true,
            cleanupSegments = p[CLEANUP] ?: true,
            concurrency = (p[CONCURRENCY] ?: 4).coerceIn(1, 64),
            maxConcurrentTasks = (p[MAX_CONCURRENT_TASKS] ?: 2).coerceIn(1, 5),
            usePublicDir = p[USE_PUBLIC_DIR] ?: false,
            externalEntryMode = runCatching {
                ExternalEntryMode.valueOf(p[EXTERNAL_ENTRY_MODE] ?: "MEDIA_ONLY")
            }.getOrDefault(ExternalEntryMode.MEDIA_ONLY),
            customHeaders = CustomHeaders.fromJson(p[CUSTOM_HEADERS]),
            ui = UiDesign(
                fontScale = p[FONT_SCALE] ?: 1f,
                fontChoice = runCatching { FontChoice.valueOf(p[FONT_CHOICE] ?: "SYSTEM") }
                    .getOrDefault(FontChoice.SYSTEM),
                refreshRate = p[REFRESH_RATE] ?: 0,
                animationSpeed = p[ANIMATION_SPEED] ?: 1f,
                dockBackgroundAlpha = (p[DOCK_BG_ALPHA] ?: 1f).coerceIn(0f, 1f),
                dockSplitIcons = p[DOCK_SPLIT_ICONS] ?: false,
                dockSplitIconSize = (p[DOCK_SPLIT_ICON_SIZE] ?: 52f).coerceIn(40f, 72f),
                dockSplitIconGap = (p[DOCK_SPLIT_ICON_GAP] ?: 14f).coerceIn(4f, 32f),
                uiScale = (p[UI_SCALE] ?: 1f).coerceIn(0.8f, 1.3f),
            ),
        )
    }

    suspend fun setUsePublicDir(enabled: Boolean) = edit(USE_PUBLIC_DIR, enabled)
    suspend fun setThemeMode(mode: ThemeMode) = edit(THEME_MODE, mode.name)
    suspend fun setSeedColor(color: Int) = edit(SEED_COLOR, color)
    suspend fun setPaletteStyle(style: String) = edit(PALETTE_STYLE, style)
    suspend fun setDynamicColor(enabled: Boolean) = edit(DYNAMIC_COLOR, enabled)
    suspend fun setAutoMerge(enabled: Boolean) = edit(AUTO_MERGE, enabled)
    suspend fun setCleanup(enabled: Boolean) = edit(CLEANUP, enabled)
    suspend fun setConcurrency(value: Int) = edit(CONCURRENCY, value.coerceIn(1, 64))
    suspend fun setMaxConcurrentTasks(value: Int) = edit(MAX_CONCURRENT_TASKS, value.coerceIn(1, 5))
    suspend fun setExternalEntryMode(mode: ExternalEntryMode) = edit(EXTERNAL_ENTRY_MODE, mode.name)
    suspend fun setCustomHeaders(headers: CustomHeaders) = edit(CUSTOM_HEADERS, headers.toJson())

    suspend fun setFontScale(scale: Float) = edit(FONT_SCALE, (scale.coerceIn(0.85f, 1.25f) * 100).toInt() / 100f)
    suspend fun setFontChoice(choice: FontChoice) = edit(FONT_CHOICE, choice.name)
    suspend fun setRefreshRate(hz: Int) = edit(REFRESH_RATE, hz)
    suspend fun setAnimationSpeed(speed: Float) = edit(ANIMATION_SPEED, speed.coerceIn(0.5f, 2.5f))
    suspend fun setDockBackgroundAlpha(alpha: Float) =
        edit(DOCK_BG_ALPHA, (alpha.coerceIn(0f, 1f) * 100).toInt() / 100f)
    suspend fun setDockSplitIcons(enabled: Boolean) = edit(DOCK_SPLIT_ICONS, enabled)
    suspend fun setDockSplitIconSize(size: Float) =
        edit(DOCK_SPLIT_ICON_SIZE, size.coerceIn(40f, 72f))
    suspend fun setDockSplitIconGap(gap: Float) =
        edit(DOCK_SPLIT_ICON_GAP, gap.coerceIn(4f, 32f))
    suspend fun setUiScale(scale: Float) =
        edit(UI_SCALE, (scale.coerceIn(0.8f, 1.3f) * 100).toInt() / 100f)
    suspend fun resetUiDesign() {
        context.dataStore.edit { p ->
            p.remove(FONT_SCALE)
            p.remove(FONT_CHOICE)
            p.remove(REFRESH_RATE)
            p.remove(ANIMATION_SPEED)
            p.remove(DOCK_BG_ALPHA)
            p.remove(DOCK_SPLIT_ICONS)
            p.remove(DOCK_SPLIT_ICON_SIZE)
            p.remove(DOCK_SPLIT_ICON_GAP)
            p.remove(UI_SCALE)
        }
    }

    /** 从备份恢复全部设置（单次 DataStore 事务，避免中途失败导致半套配置） */
    suspend fun replaceAll(s: AppSettings) {
        context.dataStore.edit { p ->
            // 设置备份不含鉴权信息，恢复备份时保留本机已有的自定义请求头
            val existingHeaders = p[CUSTOM_HEADERS]
            p.clear()
            if (existingHeaders != null) p[CUSTOM_HEADERS] = existingHeaders
            p[THEME_MODE] = s.themeMode.name
            p[SEED_COLOR] = s.seedColor
            p[PALETTE_STYLE] = s.paletteStyle
            p[DYNAMIC_COLOR] = s.dynamicColor
            p[AUTO_MERGE] = s.autoMerge
            p[CLEANUP] = s.cleanupSegments
            p[CONCURRENCY] = s.concurrency.coerceIn(1, 64)
            p[MAX_CONCURRENT_TASKS] = s.maxConcurrentTasks.coerceIn(1, 5)
            p[USE_PUBLIC_DIR] = s.usePublicDir
            p[EXTERNAL_ENTRY_MODE] = s.externalEntryMode.name
            p[FONT_SCALE] = s.ui.fontScale.coerceIn(0.85f, 1.25f)
            p[FONT_CHOICE] = s.ui.fontChoice.name
            p[REFRESH_RATE] = s.ui.refreshRate
            p[ANIMATION_SPEED] = s.ui.animationSpeed.coerceIn(0.5f, 2.5f)
            p[DOCK_BG_ALPHA] = s.ui.dockBackgroundAlpha.coerceIn(0f, 1f)
            p[DOCK_SPLIT_ICONS] = s.ui.dockSplitIcons
            p[DOCK_SPLIT_ICON_SIZE] = s.ui.dockSplitIconSize.coerceIn(40f, 72f)
            p[DOCK_SPLIT_ICON_GAP] = s.ui.dockSplitIconGap.coerceIn(4f, 32f)
            p[UI_SCALE] = s.ui.uiScale.coerceIn(0.8f, 1.3f)
        }
    }

    private suspend fun <T> edit(key: androidx.datastore.preferences.core.Preferences.Key<T>, value: T) {
        context.dataStore.edit { it[key] = value }
    }

    companion object {
        private val THEME_MODE = stringPreferencesKey("theme_mode")
        private val SEED_COLOR = intPreferencesKey("seed_color")
        private val PALETTE_STYLE = stringPreferencesKey("palette_style")
        private val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        private val AUTO_MERGE = booleanPreferencesKey("auto_merge")
        private val CLEANUP = booleanPreferencesKey("cleanup_segments")
        private val CONCURRENCY = intPreferencesKey("concurrency")
        private val MAX_CONCURRENT_TASKS = intPreferencesKey("max_concurrent_tasks")
        private val USE_PUBLIC_DIR = booleanPreferencesKey("use_public_dir")
        internal val EXTERNAL_ENTRY_MODE = stringPreferencesKey("external_entry_mode")
        val CUSTOM_HEADERS = stringPreferencesKey("custom_headers_json")

        private val FONT_SCALE = floatPreferencesKey("font_scale")
        private val FONT_CHOICE = stringPreferencesKey("font_choice")
        private val REFRESH_RATE = intPreferencesKey("refresh_rate")
        private val ANIMATION_SPEED = floatPreferencesKey("animation_speed")
        private val DOCK_BG_ALPHA = floatPreferencesKey("dock_background_alpha")
        private val DOCK_SPLIT_ICONS = booleanPreferencesKey("dock_split_icons")
        private val DOCK_SPLIT_ICON_SIZE = floatPreferencesKey("dock_split_icon_size")
        private val DOCK_SPLIT_ICON_GAP = floatPreferencesKey("dock_split_icon_gap")
        private val UI_SCALE = floatPreferencesKey("ui_scale")
    }
}
