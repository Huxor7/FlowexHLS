package com.makise.xixia.core

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.makise.xixia.App
import com.makise.xixia.data.DownloadEngine
import com.makise.xixia.data.DownloadMode
import com.makise.xixia.data.DownloadRequest
import com.makise.xixia.data.DownloadTask
import com.makise.xixia.data.MergeState
import com.makise.xixia.data.Progress
import com.makise.xixia.data.ResolvedSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 视频预览弹窗状态 */
data class PreviewState(
    val url: String,
    val title: String,
    val isLocalPlaylist: Boolean = false,
    val isDirectVideo: Boolean = false,
    /** 预览时选中的清晰度 / 音轨地址，用于「下载此视频」返回后自动恢复选择 */
    val variantUri: String? = null,
    val audioUri: String? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val appContext = app.applicationContext
    private val settingsStore = (app as App).settingsStore
    private val historyStore = (app as App).parseHistoryStore
    val repository = (app as App).repository
    private val engine = DownloadEngine()

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    /** 历史解析地址：下载完成后自动同步「已下载」标记 */
    val parseHistory: StateFlow<List<ParseHistoryEntry>> = historyStore.history
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val tasks = repository.tasks
    val mergeState = repository.mergeState

    /** 当前输出目录路径（界面直接展示）；仅在设置变化时于 IO 线程解析一次，避免重组中反复扫描目录 */
    val outputDirPath = MutableStateFlow("")

    /** 预览页「下载此视频」返回时带回的清晰度 / 音轨地址，下一次解析成功后优先恢复选择 */
    private var pendingVariantUri: String? = null
    private var pendingAudioUri: String? = null

    /** 当前解析任务，用于「取消解析」立即中断卡住的网络请求 */
    private var parseJob: Job? = null
    private var parseCancelled = false

    init {
        viewModelScope.launch {
            repository.tasks.collect { list ->
                list.filter { it.progress.stage == Progress.Stage.DONE && it.url.isNotBlank() }
                    .forEach { historyStore.markDownloaded(it.url) }
            }
        }
        // 同时下载数随设置实时生效，并同步诊断摘要
        viewModelScope.launch {
            settingsStore.settings.collect {
                repository.setMaxConcurrentTasks(it.maxConcurrentTasks)
                DiagnosticLog.updateSettingsSummary(
                    "theme=${it.themeMode}, scale=${it.ui.uiScale}, dockSplit=${it.ui.dockSplitIcons}, entry=${it.externalEntryMode}, customHeaders=${!it.customHeaders.isEmpty}",
                )
            }
        }
        // 启动时按当前设置恢复下载历史（含公共下载目录）
        viewModelScope.launch {
            repository.refreshHistory(settingsStore.settings.first().usePublicDir)
        }
        // 仅当输出目录类型变化时解析一次目录路径（IO 线程），界面直接读取 StateFlow
        viewModelScope.launch {
            settingsStore.settings
                .map { it.usePublicDir }
                .distinctUntilChanged()
                .collect { usePublic ->
                    val path = withContext(Dispatchers.IO) {
                        runCatching { repository.resolveOutputDir(usePublic).absolutePath }.getOrDefault("")
                    }
                    outputDirPath.value = path
                }
        }
    }

    val url = MutableStateFlow("")
    val source = MutableStateFlow<ResolvedSource?>(null)
    val parsing = MutableStateFlow(false)
    val parseError = MutableStateFlow<String?>(null)
    val selectedVariant = MutableStateFlow(0)
    val selectedAudio = MutableStateFlow<Int?>(null)
    /** 下载文件名（解析成功后默认与解析标题完全一致，仅用户手动重命名才覆盖） */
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
        pendingVariantUri = null
        pendingAudioUri = null
        // 地址一旦变化，立即失效旧解析结果，避免预览或下载仍使用上一个视频
        source.value = null
        sourceIsImported.value = false
        importedName.value = null
        importedText = null
        fileName.value = null
        previewRequest.value = null
    }

    /**
     * 解析网络 m3u8 地址（网络请求放到 IO 线程，避免主线程网络异常）
     *
     * @param hintTitle 外部应用跳转时带来的页面标题，优先作为解析标题
     * @param referrer 来源页面地址，标题缺失时尝试读取其 `<title>`
     */
    fun resolve(hintTitle: String? = null, referrer: String? = null) {
        val target = url.value.trim()
        if (target.isEmpty()) {
            parseError.value = "请输入网页、m3u8 或视频直链"
            return
        }
        parseJob?.cancel()
        parseCancelled = false
        parseJob = viewModelScope.launch {
            parsing.value = true
            parseError.value = null
            source.value = null
            sourceIsImported.value = false
            importedName.value = null
            importedText = null
            try {
                val resolved = withContext(Dispatchers.IO) { engine.resolve(target, hintTitle, referrer) }
                if (parseCancelled) return@launch
                DiagnosticLog.info(
                    "resolve",
                    "ok direct=${resolved.isDirectVideo} live=${resolved.isLive} variants=${resolved.variants.size} title=${resolved.title}",
                )
                source.value = resolved
                // 解析成功后默认文件名强制取解析标题内容
                fileName.value = resolved.title
                selectedVariant.value = resolved.defaultVariantIndex.coerceAtLeast(0)
                selectedAudio.value = resolved.defaultAudioIndex
                applyPendingSelection(resolved)
                historyStore.record(target, resolved.title)
                if (previewAfterResolve) {
                    previewAfterResolve = false
                    openPreview(resolved)
                }
            } catch (e: CancellationException) {
                if (!parseCancelled) parseError.value = "解析已取消"
            } catch (e: Exception) {
                previewAfterResolve = false
                DiagnosticLog.error("resolve", e.message ?: "解析失败")
                parseError.value = if (parseCancelled) "已取消解析" else (e.message ?: "解析失败，请检查地址或网络")
            } finally {
                parsing.value = false
            }
        }
    }

    /** 取消解析：立即中断进行中的网络请求，不再让按钮空转等待超时 */
    fun cancelResolve() {
        if (!parsing.value) return
        parseCancelled = true
        previewAfterResolve = false
        parseJob?.cancel()
        engine.cancelAll()
        parsing.value = false
        parseError.value = "已取消解析"
    }

    /** 导入本地 m3u8 文件并解析 */
    fun importPlaylist(uri: Uri) {
        parseJob?.cancel()
        parseCancelled = false
        parseJob = viewModelScope.launch {
            parsing.value = true
            parseError.value = null
            source.value = null
            sourceIsImported.value = true
            importedName.value = displayNameOf(uri) ?: "导入的播放列表"
            try {
                val text = withContext(Dispatchers.IO) { runCatching { readText(uri) }.getOrNull() }
                if (parseCancelled) return@launch
                if (text.isNullOrBlank()) {
                    sourceIsImported.value = false
                    parseError.value = "无法读取所选 m3u8 文件，请确认文件有效"
                    return@launch
                }
                importedText = text
                val name = (importedName.value ?: "imported").removeSuffix(".m3u8").removeSuffix(".M3U8")
                val resolved = withContext(Dispatchers.IO) {
                    engine.resolveText(text, DownloadEngine.LOCAL_IMPORT_BASE, name)
                }
                if (parseCancelled) return@launch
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
                    if (previewAfterResolve) {
                        previewAfterResolve = false
                        openPreview(resolved)
                    }
                }
            } catch (e: CancellationException) {
                previewAfterResolve = false
                if (!parseCancelled) parseError.value = "解析已取消"
            } catch (e: Exception) {
                previewAfterResolve = false
                sourceIsImported.value = false
                parseError.value = if (parseCancelled) "已取消解析" else (e.message ?: "导入的 m3u8 解析失败")
            } finally {
                parsing.value = false
            }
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
        val mode = downloadMode.value
        // 仅音频且存在独立音轨时，不需要也不应再解析视频子列表
        val audioOnlyWithTrack = mode == DownloadMode.AUDIO_ONLY && current.audios.isNotEmpty()
        val variantUrl = if (current.variants.isNotEmpty() && !audioOnlyWithTrack) {
            current.variants[selectedVariant.value.coerceIn(0, current.variants.lastIndex)].uri
        } else null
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
                tempDir = File(repository.workDir(), "download_work"),
                directMedia = current.isDirectVideo,
                directMediaExt = current.directMediaExt ?: "mp4",
                liveStream = current.isLive,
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
            parseError.value = "请先输入网页、m3u8 或视频直链，或导入本地 m3u8"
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
        val selectedVariantUri = resolved.variants
            .takeIf { it.isNotEmpty() }
            ?.let { list -> list[selectedVariant.value.coerceIn(0, list.lastIndex)].uri }
        val selectedAudioUri = selectedAudio.value?.let { idx -> resolved.audios.getOrNull(idx)?.uri }
        previewRequest.value = PreviewState(
            url = target,
            title = resolved.title,
            isDirectVideo = resolved.isDirectVideo,
            variantUri = selectedVariantUri,
            audioUri = selectedAudioUri,
        )
    }

    /** 应用预览页回传的清晰度 / 音轨选择；匹配不到时保持解析默认值 */
    private fun applyPendingSelection(resolved: ResolvedSource) {
        PreviewSelection.variantIndex(resolved.variants, pendingVariantUri)?.let { selectedVariant.value = it }
        PreviewSelection.audioIndex(resolved.audios, pendingAudioUri)?.let { selectedAudio.value = it }
        pendingVariantUri = null
        pendingAudioUri = null
    }

    fun consumePreviewRequest() {
        previewRequest.value = null
    }

    /**
     * 外部应用（浏览器嗅探等）跳转进来：填入地址、解析并直接进入预览播放。
     *
     * @param hintTitle 外部带来的页面标题（浏览器标签页标题等）
     * @param referrer 来源页面地址，用于在标题缺失时读取原网站当前页面的标题
     */
    fun openExternalUrl(
        target: String,
        hintTitle: String? = null,
        referrer: String? = null,
        autoPreview: Boolean = true,
        variantUri: String? = null,
        audioUri: String? = null,
    ) {
        setUrl(target)
        pendingVariantUri = variantUri
        pendingAudioUri = audioUri
        previewAfterResolve = autoPreview
        resolve(hintTitle, referrer)
    }

    /** 外部应用以本地 m3u8 文件跳转进来：解析并直接进入预览播放 */
    fun openExternalFile(uri: Uri) {
        url.value = ""
        previewAfterResolve = true
        importPlaylist(uri)
    }

    /** 点击历史记录：填入地址并重新解析，回到下载页后可直接继续操作 */
    fun loadHistoryEntry(entry: ParseHistoryEntry) {
        url.value = entry.url
        parseError.value = null
        resolve()
    }

    fun deleteHistoryEntry(url: String) = viewModelScope.launch { historyStore.delete(url) }
    fun deleteHistoryEntries(urls: Set<String>) = viewModelScope.launch { historyStore.delete(urls) }
    fun clearHistory() = viewModelScope.launch { historyStore.clear() }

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
    fun setMaxConcurrentTasks(value: Int) = viewModelScope.launch {
        settingsStore.setMaxConcurrentTasks(value)
        repository.setMaxConcurrentTasks(value)
    }
    fun setUsePublicDir(enabled: Boolean) = viewModelScope.launch {
        settingsStore.setUsePublicDir(enabled)
        repository.refreshHistory(enabled)
    }
    fun setExternalEntryMode(mode: ExternalEntryMode) = viewModelScope.launch {
        settingsStore.setExternalEntryMode(mode)
        ExternalEntryController.apply(appContext, mode)
    }
    fun setCustomHeaders(headers: CustomHeaders) = viewModelScope.launch {
        settingsStore.setCustomHeaders(headers)
    }

    fun setFontScale(scale: Float) = viewModelScope.launch { settingsStore.setFontScale(scale) }
    fun setFontChoice(choice: FontChoice) = viewModelScope.launch { settingsStore.setFontChoice(choice) }
    fun setRefreshRate(hz: Int) = viewModelScope.launch { settingsStore.setRefreshRate(hz) }
    fun setAnimationSpeed(speed: Float) = viewModelScope.launch { settingsStore.setAnimationSpeed(speed) }
    fun setDockBackgroundAlpha(alpha: Float) = viewModelScope.launch { settingsStore.setDockBackgroundAlpha(alpha) }
    fun setDockSplitIcons(enabled: Boolean) = viewModelScope.launch { settingsStore.setDockSplitIcons(enabled) }
    fun setDockSplitIconSize(size: Float) = viewModelScope.launch { settingsStore.setDockSplitIconSize(size) }
    fun setDockSplitIconGap(gap: Float) = viewModelScope.launch { settingsStore.setDockSplitIconGap(gap) }
    fun setUiScale(scale: Float) = viewModelScope.launch { settingsStore.setUiScale(scale) }
    fun resetUiDesign() = viewModelScope.launch { settingsStore.resetUiDesign() }

    fun mergeLocal(video: Uri, audio: Uri, name: String) =
        repository.mergeLocal(video, audio, name, currentOutputDir())

    fun resetMerge() = repository.resetMerge()
    fun cancelTask(id: String) = repository.cancel(id)
    fun resumeTask(id: String) { repository.resume(id) }
    /** 「全部取消」即时反馈状态：按下后立即显示「正在取消」，收尾完成后自动复位 */
    val cancellingAll = MutableStateFlow(false)

    fun cancelAllTasks() {
        if (cancellingAll.value) return
        cancellingAll.value = true
        repository.cancelAllActive()
        viewModelScope.launch {
            var waited = 0
            while (waited < 2000 && repository.tasks.value.any { it.job?.isActive == true }) {
                delay(80)
                waited += 80
            }
            delay(120)
            cancellingAll.value = false
        }
    }
    fun clearFinishedTasks() = repository.clearFinishedTasks()
    fun removeTask(id: String) = repository.remove(id)
    fun deleteTask(id: String, deleteFile: Boolean) = repository.deleteTask(id, deleteFile)
    fun hasTemporaryFiles(task: DownloadTask): Boolean = repository.hasTemporaryFiles(task)

    /** 导出当前设置到备份文件 */
    fun exportSettings(context: Context): File? =
        SettingsBackup.exportToFile(context, settings.value).also {
            DiagnosticLog.info("settings", if (it != null) "exported ${it.name}" else "export failed")
        }

    /** 从用户选择的 JSON 备份恢复全部设置 */
    suspend fun restoreSettings(uri: Uri): Boolean {
        val raw = SettingsBackup.readUri(appContext, uri) ?: return false
        val parsed = SettingsBackup.deserialize(raw) ?: return false
        settingsStore.replaceAll(parsed)
        ExternalEntryController.apply(appContext, parsed.externalEntryMode)
        // 恢复后立即同步运行期状态：同时下载数、公共输出目录（否则开关显示与实际写入目录不一致）
        repository.setMaxConcurrentTasks(parsed.maxConcurrentTasks)
        repository.refreshHistory(parsed.usePublicDir)
        DiagnosticLog.info("settings", "restored from backup")
        return true
    }

    /** 脱敏诊断信息，供「反馈问题」复制 */
    fun diagnosticSnapshot(): String = DiagnosticLog.snapshot(appContext, settings.value)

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
