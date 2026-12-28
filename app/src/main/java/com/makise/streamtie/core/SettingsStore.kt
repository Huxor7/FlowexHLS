package com.makise.streamtie.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("streamtie_settings")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val seedColor: Int = 0xFF5B8FE6.toInt(),
    val paletteStyle: String = "TonalSpot",
    val dynamicColor: Boolean = false,
    val autoMerge: Boolean = true,
    val cleanupSegments: Boolean = true,
    val concurrency: Int = 4,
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
            usePublicDir = p[USE_PUBLIC_DIR] ?: false,
            ui = UiDesign(
                cornerStyle = runCatching { CornerStyle.valueOf(p[CORNER_STYLE] ?: "SQUIRCLE") }
                    .getOrDefault(CornerStyle.SQUIRCLE),
                cornerRadius = p[CORNER_RADIUS] ?: 20,
                fontScale = p[FONT_SCALE] ?: 1f,
                fontChoice = runCatching { FontChoice.valueOf(p[FONT_CHOICE] ?: "SYSTEM") }
                    .getOrDefault(FontChoice.SYSTEM),
                refreshRate = p[REFRESH_RATE] ?: 0,
                animationSpeed = p[ANIMATION_SPEED] ?: 1f,
                glassQuality = runCatching { GlassQuality.valueOf(p[GLASS_QUALITY] ?: "LITE") }
                    .getOrDefault(GlassQuality.LITE),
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

    suspend fun setCornerStyle(style: CornerStyle) = edit(CORNER_STYLE, style.name)
    suspend fun setCornerRadius(radius: Int) = edit(CORNER_RADIUS, radius.coerceIn(6, 32))
    suspend fun setFontScale(scale: Float) = edit(FONT_SCALE, (scale.coerceIn(0.85f, 1.25f) * 100).toInt() / 100f)
    suspend fun setFontChoice(choice: FontChoice) = edit(FONT_CHOICE, choice.name)
    suspend fun setRefreshRate(hz: Int) = edit(REFRESH_RATE, hz)
    suspend fun setAnimationSpeed(speed: Float) = edit(ANIMATION_SPEED, speed.coerceIn(0.5f, 2.5f))
    suspend fun setGlassQuality(quality: GlassQuality) = edit(GLASS_QUALITY, quality.name)
    suspend fun resetUiDesign() {
        context.dataStore.edit { p ->
            p.remove(CORNER_STYLE)
            p.remove(CORNER_RADIUS)
            p.remove(FONT_SCALE)
            p.remove(FONT_CHOICE)
            p.remove(REFRESH_RATE)
            p.remove(ANIMATION_SPEED)
            p.remove(GLASS_QUALITY)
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
        private val USE_PUBLIC_DIR = booleanPreferencesKey("use_public_dir")

        private val CORNER_STYLE = stringPreferencesKey("corner_style")
        private val CORNER_RADIUS = intPreferencesKey("corner_radius")
        private val FONT_SCALE = floatPreferencesKey("font_scale")
        private val FONT_CHOICE = stringPreferencesKey("font_choice")
        private val REFRESH_RATE = intPreferencesKey("refresh_rate")
        private val ANIMATION_SPEED = floatPreferencesKey("animation_speed")
        private val GLASS_QUALITY = stringPreferencesKey("glass_quality")
    }
}
