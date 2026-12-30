package com.makise.flowexhls.core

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
    val concurrency: Int = 4,
    /** 同时进行的下载任务数（1–5），超出后排队等待 */
    val maxConcurrentTasks: Int = 2,
    val usePublicDir: Boolean = false,
    val ui: UiDesign = UiDesign.DEFAULT,
)

enum class ThemeMode { LIGHT, DARK, SYSTEM, AMOLED }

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
            concurrency = p[CONCURRENCY] ?: 4,
            maxConcurrentTasks = (p[MAX_CONCURRENT_TASKS] ?: 2).coerceIn(1, 5),
            usePublicDir = p[USE_PUBLIC_DIR] ?: false,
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
    suspend fun setConcurrency(value: Int) = edit(CONCURRENCY, value.coerceIn(1, 32))
    suspend fun setMaxConcurrentTasks(value: Int) = edit(MAX_CONCURRENT_TASKS, value.coerceIn(1, 5))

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
