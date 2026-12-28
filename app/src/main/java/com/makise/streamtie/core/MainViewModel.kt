package com.makise.streamtie.core

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.makise.streamtie.App
import com.makise.streamtie.data.DownloadEngine
import com.makise.streamtie.data.DownloadMode
import com.makise.streamtie.data.DownloadRequest
import com.makise.streamtie.data.MergeState
import com.makise.streamtie.data.ResolvedSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 视频预览弹窗状态 */
data class PreviewState(
    val url: String,
    val title: String,
    val isLocalPlaylist: Boolean = false,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val appContext = app.applicationContext
    private val settingsStore = (app as App).settingsStore
    val repository = (app as App).repository
    private val engine = DownloadEngine()

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val tasks = repository.tasks
    val mergeState = repository.mergeState

    val url = MutableStateFlow("")
    val source = MutableStateFlow<ResolvedSource?>(null)
    val parsing = MutableStateFlow(false)
    val parseError = MutableStateFlow<String?>(null)
    val selectedVariant = MutableStateFlow(0)
    val selectedAudio = MutableStateFlow<Int?>(null)
    /** 下载文件名（解析后默认取网址给出的名称，可重命名） */
    val fileName = MutableStateFlow<String?>(null)
    /** 下载内容类型：音视频 / 仅视频 / 仅音频 */
    val downloadMode = MutableStateFlow(DownloadMode.BOTH)
    /** 清理缓存完成后的事件（释放的字节数） */
    val cacheClearedEvent = MutableStateFlow<Long?>(null)

    /** 当前解析结果是否来自本地导入的 m3u8 文件 */
    val sourceIsImported = MutableStateFlow(false)
    val importedName = MutableStateFlow<String?>(null)
    private var importedText: String? = null

    /** 一次性预览请求：由界面观察并启动独立 PreviewActivity 后立即消费 */
    val previewRequest = MutableStateFlow<PreviewState?>(null)
    private var previewAfterResolve = false

    fun currentOutputDir() = repository.resolveOutputDir(settings.value.usePublicDir)

    fun setUrl(value: String) {
        if (url.value == value) return
        url.value = value
        parseError.value = null
        // 地址一旦变化，立即失效旧解析结果，避免预览或下载仍使用上一个视频
        source.value = null
        sourceIsImported.value = false
        importedName.value = null
        importedText = null
        fileName.value = null
        previewRequest.value = null
    }

    /** 解析网络 m3u8 地址（网络请求放到 IO 线程，避免主线程网络异常） */
    fun resolve() {
        val target = url.value.trim()
        if (target.isEmpty()) {
            parseError.value = "请输入 m3u8 地址"
            return
        }
        viewModelScope.launch {
            parsing.value = true
            parseError.value = null
            source.value = null
            sourceIsImported.value = false
            importedName.value = null
            importedText = null
            runCatching { withContext(Dispatchers.IO) { engine.resolve(target) } }
                .onSuccess { resolved ->
                    source.value = resolved
                    fileName.value = resolved.title
                    selectedVariant.value = resolved.defaultVariantIndex.coerceAtLeast(0)
                    selectedAudio.value = resolved.defaultAudioIndex
                    if (previewAfterResolve) {
                        previewAfterResolve = false
                        openPreview(resolved)
                    }
                }
                .onFailure {
                    previewAfterResolve = false
                    parseError.value = it.message ?: "解析失败，请检查地址或网络"
                }
            parsing.value = false
        }
    }

    /** 导入本地 m3u8 文件并解析 */
    fun importPlaylist(uri: Uri) {
        viewModelScope.launch {
            parsing.value = true
            parseError.value = null
            source.value = null
            sourceIsImported.value = true
            importedName.value = displayNameOf(uri) ?: "导入的播放列表"
            val text = withContext(Dispatchers.IO) { runCatching { readText(uri) }.getOrNull() }
            if (text.isNullOrBlank()) {
                parsing.value = false
                sourceIsImported.value = false
                parseError.value = "无法读取所选 m3u8 文件，请确认文件有效"
                return@launch
            }
            importedText = text
            val name = (importedName.value ?: "imported").removeSuffix(".m3u8").removeSuffix(".M3U8")
            runCatching {
                withContext(Dispatchers.IO) {
                    engine.resolveText(text, DownloadEngine.LOCAL_IMPORT_BASE, name)
                }
            }.onSuccess { resolved ->
                val hasRelative = resolved.variants.any { it.uri.startsWith(DownloadEngine.LOCAL_IMPORT_BASE) } ||
                    resolved.singlePlaylist?.segments?.any { it.uri.startsWith(DownloadEngine.LOCAL_IMPORT_BASE) } == true
                if (hasRelative) {
                    sourceIsImported.value = false
                    parseError.value = "导入的 m3u8 使用相对分片路径，无法直接下载；请改用其原始网络地址在首页解析"
                } else {
                    source.value = resolved
                    fileName.value = resolved.title
                    selectedVariant.value = resolved.defaultVariantIndex.coerceAtLeast(0)
                    selectedAudio.value = resolved.defaultAudioIndex
                }
            }.onFailure {
                sourceIsImported.value = false
                parseError.value = it.message ?: "导入的 m3u8 解析失败"
            }
            parsing.value = false
        }
    }

    fun startDownload() {
        val current = source.value ?: return
        val s = settings.value
        val imported = sourceIsImported.value && importedText != null
        val defaultTitle = if (imported) {
            (importedName.value ?: current.title).removeSuffix(".m3u8").removeSuffix(".M3U8")
        } else current.title
        val title = fileName.value?.trim()?.takeIf { it.isNotBlank() } ?: defaultTitle
        val variantUrl = if (current.variants.isNotEmpty()) {
            current.variants[selectedVariant.value.coerceIn(0, current.variants.lastIndex)].uri
        } else null
        val mode = downloadMode.value
        val selectedAudioIndex = selectedAudio.value
        val audioUrl = when {
            mode == DownloadMode.VIDEO_ONLY -> null
            mode == DownloadMode.AUDIO_ONLY && current.audios.isNotEmpty() ->
                current.audios.getOrNull(selectedAudioIndex ?: current.defaultAudioIndex ?: 0)?.uri
            else -> selectedAudioIndex?.let { current.audios.getOrNull(it)?.uri }
        }
        val audioIndexForRequest = when {
            mode == DownloadMode.VIDEO_ONLY -> null
            mode == DownloadMode.AUDIO_ONLY && current.audios.isNotEmpty() ->
                selectedAudioIndex ?: current.defaultAudioIndex ?: 0
            else -> selectedAudioIndex
        }
        repository.start(
            DownloadRequest(
                url = if (imported) "" else current.sourceUrl.ifBlank { url.value.trim() },
                title = title,
                variantIndex = selectedVariant.value,
                audioIndex = audioIndexForRequest,
                autoMerge = s.autoMerge,
                mode = mode,
                concurrency = s.concurrency,
                outputDir = currentOutputDir(),
                cleanupSegments = s.cleanupSegments,
                sourceText = if (imported) importedText else null,
                baseUrl = if (imported) DownloadEngine.LOCAL_IMPORT_BASE else current.sourceUrl,
                variantUrl = variantUrl,
                audioUrl = audioUrl,
                tempDir = File(repository.cacheWorkDir(), "download_work"),
            )
        )
    }

    /** 点击预览：已有解析结果直接播放，否则先解析成功后自动打开预览 */
    fun requestPreview() {
        val existing = source.value
        if (existing != null) {
            openPreview(existing)
            return
        }
        val target = url.value.trim()
        if (target.isEmpty()) {
            parseError.value = "请先输入 m3u8 地址或导入 m3u8 文件"
            return
        }
        if (parsing.value) return
        previewAfterResolve = true
        resolve()
    }

    /** 直接预览当前已解析的源（用于解析完成后的预览按钮） */
    fun previewCurrent() {
        source.value?.let(::openPreview)
    }

    private fun openPreview(resolved: ResolvedSource) {
        val imported = sourceIsImported.value && importedText != null
        if (imported) {
            val file = File(appContext.cacheDir, "preview_import.m3u8")
            val ok = runCatching { file.writeText(importedText!!) }.isSuccess
            if (!ok) {
                parseError.value = "无法生成预览文件"
                return
            }
            previewRequest.value = PreviewState(
                url = Uri.fromFile(file).toString(),
                title = importedName.value ?: resolved.title,
                isLocalPlaylist = true,
            )
            return
        }
        val target = resolved.sourceUrl.ifBlank { url.value.trim() }
        if (target.isBlank()) {
            parseError.value = "没有可预览的地址"
            return
        }
        previewRequest.value = PreviewState(url = target, title = resolved.title)
    }

    fun consumePreviewRequest() {
        previewRequest.value = null
    }

    fun setVariant(index: Int) { selectedVariant.value = index }
    fun setAudio(index: Int?) { selectedAudio.value = index }
    fun setFileName(name: String) { fileName.value = name.trim().ifBlank { null } }
    fun setDownloadMode(mode: DownloadMode) { downloadMode.value = mode }

    fun clearDownloadCache() {
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) { runCatching { repository.clearDownloadCache() }.getOrDefault(0L) }
            cacheClearedEvent.value = freed
        }
    }

    fun consumeCacheClearedEvent() { cacheClearedEvent.value = null }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsStore.setThemeMode(mode) }
    fun setSeedColor(color: Int) = viewModelScope.launch { settingsStore.setSeedColor(color) }
    fun setPaletteStyle(style: String) = viewModelScope.launch { settingsStore.setPaletteStyle(style) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsStore.setDynamicColor(enabled) }
    fun setAutoMerge(enabled: Boolean) = viewModelScope.launch { settingsStore.setAutoMerge(enabled) }
    fun setCleanup(enabled: Boolean) = viewModelScope.launch { settingsStore.setCleanup(enabled) }
    fun setConcurrency(value: Int) = viewModelScope.launch { settingsStore.setConcurrency(value) }
    fun setUsePublicDir(enabled: Boolean) = viewModelScope.launch {
        settingsStore.setUsePublicDir(enabled)
        repository.refreshHistory(enabled)
    }

    fun setCornerStyle(style: CornerStyle) = viewModelScope.launch { settingsStore.setCornerStyle(style) }
    fun setCornerRadius(radius: Int) = viewModelScope.launch { settingsStore.setCornerRadius(radius) }
    fun setFontScale(scale: Float) = viewModelScope.launch { settingsStore.setFontScale(scale) }
    fun setFontChoice(choice: FontChoice) = viewModelScope.launch { settingsStore.setFontChoice(choice) }
    fun setRefreshRate(hz: Int) = viewModelScope.launch { settingsStore.setRefreshRate(hz) }
    fun setAnimationSpeed(speed: Float) = viewModelScope.launch { settingsStore.setAnimationSpeed(speed) }
    fun setGlassQuality(quality: GlassQuality) = viewModelScope.launch { settingsStore.setGlassQuality(quality) }
    fun resetUiDesign() = viewModelScope.launch { settingsStore.resetUiDesign() }

    fun mergeLocal(video: Uri, audio: Uri, name: String) =
        repository.mergeLocal(video, audio, name, currentOutputDir())

    fun resetMerge() = repository.resetMerge()
    fun cancelTask(id: String) = repository.cancel(id)
    fun removeTask(id: String) = repository.remove(id)
    fun deleteTask(id: String, deleteFile: Boolean) = repository.deleteTask(id, deleteFile)

    private fun displayNameOf(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()

    private fun readText(uri: Uri): String? {
        val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        var text = String(bytes, Charsets.UTF_8)
        if (text.count { it == '\uFFFD' } > 2) {
            val gbk = runCatching { String(bytes, charset("GBK")) }.getOrNull()
            if (gbk != null && gbk.count { it == '\uFFFD' } < text.count { it == '\uFFFD' }) text = gbk
        }
        return text
    }
}
