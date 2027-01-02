package com.makise.xixia.data

import androidx.media3.common.C
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.ceil

/** 解析后的可选源信息，供界面展示清晰度与音轨 */
data class ResolvedSource(
    val title: String,
    val variants: List<Variant>,
    val audios: List<AudioRendition>,
    val defaultVariantIndex: Int,
    val defaultAudioIndex: Int?,
    /** 若原始地址本身就是媒体播放列表，variants 为空，singlePlaylist 非空 */
    val singlePlaylist: Playlist.Media? = null,
    /** 重定向后的最终地址，用于预览与后续相对路径解析；本地导入时为空 */
    val sourceUrl: String = "",
    /** 目标是 mp4/m4v/mov/webm 等直接媒体文件，而非 m3u8 播放列表 */
    val isDirectVideo: Boolean = false,
    /** 直播或未结束的播放列表：只能保存当前可见片段 */
    val isLive: Boolean = false,
    /** 服务器报告的文件总字节数（未知时为 0） */
    val contentLength: Long = 0L,
    /** 内容类型（Content-Type） */
    val mediaType: String? = null,
    /** 直接媒体文件的扩展名 */
    val directMediaExt: String? = null,
)

/** 下载内容类型：音视频、仅视频、仅音频 */
enum class DownloadMode { BOTH, VIDEO_ONLY, AUDIO_ONLY }

data class DownloadRequest(
    val url: String,
    val title: String,
    val variantIndex: Int = 0,
    val audioIndex: Int? = null,
    val autoMerge: Boolean = true,
    val mode: DownloadMode = DownloadMode.BOTH,
    /** 单任务下载线程数（分片并发数），1–64 */
    val concurrency: Int = 4,
    val outputDir: File,
    val cleanupSegments: Boolean = true,
    /** 非空时表示使用本地导入的 m3u8 文本作为根播放列表 */
    val sourceText: String? = null,
    /** 导入文本中相对路径的解析基准 */
    val baseUrl: String = "",
    /** 直接指定已解析的视频/音轨地址，避免下载阶段重新解析主列表产生偏差 */
    val variantUrl: String? = null,
    val audioUrl: String? = null,
    /** 自动合并时的临时工作目录（建议放应用私有 filesDir），避免分片与中间文件出现在用户可见的输出目录 */
    val tempDir: File? = null,
    /** 目标为直接视频文件（mp4 / m4v / mov / webm 等），走单文件流式下载与 Range 续传 */
    val directMedia: Boolean = false,
    /** 直接媒体文件的扩展名 */
    val directMediaExt: String = "mp4",
    /** 直播 / 未结束的播放列表，仅在任务说明中标注「直播片段」 */
    val liveStream: Boolean = false,
    /** 运行期任务标识：由 DownloadRepository 注入，用于按任务精确取消网络请求；不随历史持久化 */
    val taskId: String = "",
)

/**
 * OkHttp 请求上的任务标记：
 * - ownerId 标识发起请求的 DownloadEngine 实例（共享 Dispatcher 下 cancelAll 只取消本实例请求）；
 * - taskId 用于按下载任务精确取消（解析请求为 null）。
 */
internal data class DownloadTaskTag(val ownerId: String, val taskId: String? = null)

/** 进度计数单位：分片数或字节数（直接视频文件下载按字节计） */
enum class ProgressMeasure { SEGMENTS, BYTES }

data class Progress(
    val stage: Stage,
    val completed: Int = 0,
    val total: Int = 0,
    val message: String = "",
    /** 已下载字节数 */
    val bytesDownloaded: Long = 0L,
    /** 预估总字节数（下载中根据已完成分片平均值估算） */
    val totalBytes: Long = 0L,
    /** 当前下载速度（字节/秒） */
    val speedBps: Long = 0L,
    val measure: ProgressMeasure = ProgressMeasure.SEGMENTS,
) {
    val ratio: Float get() = if (total > 0) completed.toFloat() / total else 0f

    enum class Stage { QUEUED, PARSING, DOWNLOADING, MERGING, DONE, FAILED, CANCELLED }
}

data class DownloadOutcome(
    val outputFile: File,
    val isMp4: Boolean,
)

class DownloadEngine(
    private val client: OkHttpClient = defaultClient(),
) {

    /** 当前引擎实例标识：共享 Dispatcher 时用于隔离各个引擎的「取消全部」范围 */
    private val ownerId: String = java.util.UUID.randomUUID().toString()

    private data class Fetched(
        val text: String,
        val finalUrl: String,
        val contentType: String?,
        val contentLength: Long = -1L,
        val isBinaryMedia: Boolean = false,
        val extension: String? = null,
    )

    companion object {
        /** 本地导入 m3u8 的占位基准域名，用于识别未解析为绝对地址的相对分片 */
        const val LOCAL_IMPORT_BASE = "https://local.import/"

        /** 播放列表请求的整体超时（含 DNS、连接与读取），避免解析按钮长时间空转 */
        const val PLAYLIST_CALL_TIMEOUT_SECONDS = 25L

        /** 跳转页穿透的最大层数（输入地址 → 中转页 → 真实 m3u8） */
        const val MAX_RESOLVE_DEPTH = 3

        /** 每一层最多尝试的候选地址数，避免网页里塞满链接时反复请求 */
        const val MAX_CANDIDATES_PER_DEPTH = 4

        /** 判断直播时最多检查的清晰度子列表数量（覆盖多 variant，避免只看首个而误判） */
        const val MAX_LIVE_CHECK_VARIANTS = 4

        const val BROWSER_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        /** 共享全局 OkHttpClient（统一线程池与连接池，128 并发） */
        fun defaultClient(): OkHttpClient = SharedHttpClient.client

        fun sanitizeFileName(raw: String): String {
            val cleaned = raw.trim()
                .replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]"), "_")
                .replace(Regex("\\s+"), " ")
                .trim('.', ' ')
            return cleaned.ifEmpty { "stream_${System.currentTimeMillis()}" }.take(80)
        }
    }

    /** 已请求取消的任务 ID，用于让失败重试与异常映射识别为取消而非网络错误 */
    private val cancelledTaskIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /**
     * 取消当前引擎实例发出的全部网络请求（用于「取消解析」或「全部取消」立即中断卡住的连接）。
     * 所有引擎共享同一个全局 Dispatcher 时，只取消请求 Tag 中 ownerId 属于本实例的连接，
     * 避免取消解析时误伤正在后台下载的任务。
     */
    fun cancelAll() {
        runCatching {
            val dispatcher = client.dispatcher
            (dispatcher.runningCalls() + dispatcher.queuedCalls()).forEach { call ->
                val tag = call.request().tag(DownloadTaskTag::class.java) ?: return@forEach
                if (tag.ownerId != ownerId) return@forEach
                // 记录被取消任务的 ID，避免已取消任务的重试逻辑重新发起请求
                tag.taskId?.let { cancelledTaskIds.add(it) }
                call.cancel()
            }
        }
    }

    /** 只取消指定任务的网络请求，不影响其他并行任务；配合 taskId 标记精准中断阻塞读取 */
    fun cancelTask(taskId: String) {
        if (taskId.isBlank()) return
        cancelledTaskIds.add(taskId)
        val dispatcher = client.dispatcher
        runCatching {
            (dispatcher.runningCalls() + dispatcher.queuedCalls()).forEach { call ->
                if (call.request().tag(DownloadTaskTag::class.java)?.taskId == taskId) call.cancel()
            }
        }
    }

    private fun isTaskCancelled(taskId: String?): Boolean = taskId != null && taskId in cancelledTaskIds

    /**
     * 解析网络 m3u8 地址。
     *
     * @param hintTitle 外部应用跳转时带来的页面标题（例如浏览器标签页标题），优先级最高
     * @param referrer 来源页面地址；标题缺失时尝试读取该页面的 `<title>`
     *
     * 若目标地址返回的是网页（跳转页 / 播放页），会自动提取其中的 m3u8 地址继续解析，
     * 并把该网页的 `<title>` 作为解析标题。
     */
    suspend fun resolve(url: String, hintTitle: String? = null, referrer: String? = null): ResolvedSource {
        var pageTitle: String? = PageTitleExtractor.clean(hintTitle)
        var pending = listOf(url.trim())
        var lastHtml: String? = null
        var lastError: Exception? = null
        var depth = 0

        while (pending.isNotEmpty() && depth < MAX_RESOLVE_DEPTH) {
            depth++
            val next = LinkedHashSet<String>()
            for (candidate in pending.take(MAX_CANDIDATES_PER_DEPTH)) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                // 直链视频（mp4/m4v/mov/webm）用 Range 0-0 探测，绝不把视频流读进内存
                if (DirectMediaDetector.looksLikeDirectMediaUrl(candidate)) {
                    val direct = try {
                        DirectMediaDetector.probe(client, candidate, ::requestBuilder)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastError = e
                        null
                    }
                    if (direct?.isDirectMedia == true) {
                        val title = pageTitle
                            ?: PageTitleExtractor.fromUrl(direct.finalUrl)
                            ?: suggestTitleFromReferrer(referrer)
                            ?: DirectMediaDetector.titleFromUrl(direct.finalUrl)
                        return directSource(direct, title)
                    }
                }
                val fetched = try {
                    fetchText(candidate)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    continue
                }
                // 无扩展名但 Content-Type 为 video/* 或 audio/* 的直链，fetchText 只读取响应头不读正文
                if (fetched.isBinaryMedia) {
                    val title = pageTitle
                        ?: PageTitleExtractor.fromUrl(fetched.finalUrl)
                        ?: suggestTitleFromReferrer(referrer)
                        ?: DirectMediaDetector.titleFromUrl(fetched.finalUrl)
                    return directSource(
                        DirectMediaDetector.ProbeResult(
                            finalUrl = fetched.finalUrl,
                            contentType = fetched.contentType,
                            contentLength = fetched.contentLength,
                            acceptRanges = false,
                            isDirectMedia = true,
                            extension = fetched.extension,
                        ),
                        title,
                    )
                }
                if (PageTitleExtractor.looksLikePlaylist(fetched.text)) {
                    val title = pageTitle
                        ?: PageTitleExtractor.fromUrl(fetched.finalUrl)
                        ?: suggestTitleFromReferrer(referrer)
                        ?: suggestedTitle(fetched.finalUrl)
                    return resolveText(fetched.text, fetched.finalUrl, title, fetched.finalUrl)
                }
                if (!PageTitleExtractor.looksLikeHtml(fetched.text, fetched.contentType)) {
                    // 既不是播放列表也不是网页：交给解析器给出原有错误提示
                    val title = pageTitle
                        ?: PageTitleExtractor.fromUrl(fetched.finalUrl)
                        ?: suggestTitleFromReferrer(referrer)
                        ?: suggestedTitle(fetched.finalUrl)
                    return resolveText(fetched.text, fetched.finalUrl, title, fetched.finalUrl)
                }
                lastHtml = fetched.text
                if (pageTitle == null) pageTitle = PageTitleExtractor.fromHtml(fetched.text)
                next += PageTitleExtractor.findPlaylistUrls(fetched.text, fetched.finalUrl)
                PageTitleExtractor.findRedirectUrl(fetched.text, fetched.finalUrl)?.let { next += it }
            }
            pending = next.toList()
        }

        if (lastHtml != null) {
            val title = pageTitle ?: suggestTitleFromReferrer(referrer)
            throw IOException(
                "该地址是网页而不是 m3u8 播放列表" +
                    (title?.let { "（页面标题：$it）" } ?: "") +
                    "，已尝试自动提取其中的播放列表但未找到可用的 m3u8 链接",
            )
        }
        throw lastError ?: IOException("解析失败，请检查地址或网络")
    }

    /** 将探测到的直接媒体封装为解析结果 */
    private fun directSource(probe: DirectMediaDetector.ProbeResult, title: String): ResolvedSource = ResolvedSource(
        title = title,
        variants = emptyList(),
        audios = emptyList(),
        defaultVariantIndex = -1,
        defaultAudioIndex = null,
        sourceUrl = probe.finalUrl,
        isDirectVideo = true,
        isLive = false,
        contentLength = probe.contentLength.coerceAtLeast(0L),
        mediaType = probe.contentType,
        directMediaExt = probe.extension ?: "mp4",
    )

    /**
     * 判断播放列表是否直播 / 未结束（缺少 #EXT-X-ENDLIST）。
     * Master 列表并发检查前 [MAX_LIVE_CHECK_VARIANTS] 个清晰度子列表：
     * 任意一个未结束即视为直播，全部已结束或请求失败则不是，避免多清晰度混合时只看首个而误判。
     */
    private suspend fun detectLive(playlist: Playlist, depth: Int = 0): Boolean {
        if (depth >= MAX_RESOLVE_DEPTH) return false
        if (playlist is Playlist.Media) return !playlist.isEndList
        val variants = (playlist as? Playlist.Master)?.variants.orEmpty()
            .take(MAX_LIVE_CHECK_VARIANTS)
        if (variants.isEmpty()) return false
        val results = coroutineScope {
            variants.map { variant ->
                async {
                    try {
                        val fetched = fetchText(variant.uri)
                        when (val nested = M3U8Parser.parse(fetched.text, fetched.finalUrl)) {
                            is Playlist.Media -> !nested.isEndList
                            is Playlist.Master -> detectLive(nested, depth + 1)
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        false
                    }
                }
            }.awaitAll()
        }
        return results.any { it }
    }

    /** 读取来源页面的 `<title>`，失败时静默忽略 */
    private fun suggestTitleFromReferrer(referrer: String?): String? {
        val target = referrer?.trim().orEmpty()
        if (!target.startsWith("http://", true) && !target.startsWith("https://", true)) return null
        return try {
            val fetched = fetchText(target)
            if (PageTitleExtractor.looksLikePlaylist(fetched.text)) null
            else PageTitleExtractor.fromHtml(fetched.text)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 从已获取的播放列表文本解析源信息。
     * @param baseUrl 用于解析相对路径的基准地址（网络源为重定向后的最终 URL，导入源为占位基准）
     * @param sourceUrl 原始网络地址，本地导入时传空串
     */
    suspend fun resolveText(
        text: String,
        baseUrl: String,
        title: String,
        sourceUrl: String = "",
    ): ResolvedSource {
        val playlist = M3U8Parser.parse(text, baseUrl)
        val live = detectLive(playlist)
        if (playlist is Playlist.Master) {
            val first = playlist.variants.first()
            if (first.uri == baseUrl) error("播放列表自引用，无法解析")
            val master = expandNestedMaster(playlist)
            require(master.variants.isNotEmpty()) { "主播放列表中没有可用的视频流" }
            val defaultAudio = master.audios.indexOfFirst { it.isDefault }
                .takeIf { it >= 0 && master.audios[it].uri != null }
            return ResolvedSource(
                title = title,
                variants = master.variants,
                audios = master.audios.filter { it.uri != null },
                defaultVariantIndex = 0,
                defaultAudioIndex = defaultAudio,
                sourceUrl = sourceUrl,
                isLive = live,
            )
        }
        return ResolvedSource(
            title = title,
            variants = emptyList(),
            audios = emptyList(),
            defaultVariantIndex = -1,
            defaultAudioIndex = null,
            singlePlaylist = playlist as Playlist.Media,
            sourceUrl = sourceUrl,
            isLive = live,
        )
    }

    suspend fun download(
        request: DownloadRequest,
        onProgress: (Progress) -> Unit,
    ): DownloadOutcome = coroutineScope {
        val taskId = request.taskId.takeIf { it.isNotBlank() }
        // 复用同一任务 ID 重新下载（继续下载）时，清掉上一轮遗留的取消标记
        if (taskId != null) cancelledTaskIds.remove(taskId)
        try {
        if (request.directMedia) return@coroutineScope downloadDirectFile(request, onProgress)
        val safeName = sanitizeFileName(request.title)
        // 自动合并模式下，分片与中间文件全部放在临时工作目录（默认应用缓存），
        // 只把最终 MP4 写入输出目录，避免输出目录出现 video/audio 分片文件夹
        val workRoot = if (request.autoMerge && request.tempDir != null) request.tempDir else request.outputDir
        val taskDir = File(workRoot, safeName)
        val videoDir = File(taskDir, "video")
        val audioDir = File(taskDir, "audio")
        taskDir.mkdirs()
        videoDir.mkdirs()

        try {
            onProgress(Progress(Progress.Stage.PARSING, message = "解析播放列表"))

            val rootText: String
            val rootBase: String
            if (request.sourceText != null) {
                rootText = request.sourceText
                rootBase = request.baseUrl.ifBlank { LOCAL_IMPORT_BASE }
            } else {
                val fetched = fetchText(request.url, taskId)
                rootText = fetched.text
                rootBase = fetched.finalUrl
            }
            val root = M3U8Parser.parse(rootText, rootBase)

            val mode = request.mode
            var videoMedia: Playlist.Media? = null
            var audioMedia: Playlist.Media? = null
            var audioLabel: String? = null

            // 优先使用界面解析阶段已确定的直链，避免下载时重新解析主列表造成清晰度/音轨错位
            val explicitVideo = request.variantUrl
            val explicitAudio = request.audioUrl
            if (mode == DownloadMode.AUDIO_ONLY && explicitAudio != null) {
                // 仅音频且已确定独立音轨：只解析音轨，不请求视频流，避免视频流失效导致音频也下载失败
                if (isLocalPlaceholder(explicitAudio)) {
                    error("导入的 m3u8 音轨使用相对路径，无法直接下载；请改用原始网络地址解析")
                }
                audioMedia = parseMedia(explicitAudio, taskId)
                audioLabel = (root as? Playlist.Master)?.audios
                    ?.firstOrNull { it.uri == explicitAudio }?.label
            } else if (explicitVideo != null) {
                if (isLocalPlaceholder(explicitVideo)) {
                    error("导入的 m3u8 使用相对路径指向子列表，无法直接下载；请改用原始网络地址解析")
                }
                videoMedia = parseMedia(explicitVideo, taskId)
                if (explicitAudio != null) {
                    if (isLocalPlaceholder(explicitAudio)) {
                        error("导入的 m3u8 音轨使用相对路径，无法直接下载；请改用原始网络地址解析")
                    }
                    audioMedia = parseMedia(explicitAudio, taskId)
                    audioLabel = (root as? Playlist.Master)?.audios
                        ?.firstOrNull { it.uri == explicitAudio }?.label
                }
            } else if (root is Playlist.Master) {
                val expanded = expandNestedMaster(root, taskId)
                val variant = expanded.variants.getOrNull(request.variantIndex) ?: expanded.variants.first()
                val videoUrl = variant.uri
                if (isLocalPlaceholder(videoUrl)) {
                    error("导入的 m3u8 使用相对路径指向子列表，无法直接下载；请改用原始网络地址解析")
                }
                videoMedia = parseMedia(videoUrl, taskId)
                val audio = request.audioIndex?.let { expanded.audios.getOrNull(it) }
                if (audio?.uri != null) {
                    if (isLocalPlaceholder(audio.uri)) {
                        error("导入的 m3u8 音轨使用相对路径，无法直接下载；请改用原始网络地址解析")
                    }
                    audioMedia = parseMedia(audio.uri, taskId)
                    audioLabel = audio.label
                }
            } else {
                val media = root as Playlist.Media
                if (media.segments.any { isLocalPlaceholder(it.uri) }) {
                    error("导入的 m3u8 使用相对分片路径，无法直接下载；请改用原始网络地址解析")
                }
                videoMedia = media
            }

            val needVideo = videoMedia != null && (mode != DownloadMode.AUDIO_ONLY || audioMedia == null)
            val downloadedAudio = audioMedia != null && mode != DownloadMode.VIDEO_ONLY
            val jobs = mutableListOf<Pair<Playlist.Media, File>>()
            if (needVideo) {
                val video = videoMedia ?: error("缺少可下载的视频流")
                jobs += video to videoDir
            }
            if (downloadedAudio) audioMedia?.let { jobs += it to audioDir.apply { mkdirs() } }
            if (jobs.isEmpty()) error("没有可下载的音视频流")

            val totalUnits = jobs.sumOf { (m, _) ->
                m.segments.size + (if (m.initMap != null) 1 else 0) +
                    m.segments.mapNotNull { it.key?.uri }.distinct().size
            }
            if (totalUnits == 0) error("播放列表中没有可下载的分片")

            val done = AtomicInteger(0)
            val bytes = AtomicLong(0L)
            val meterLock = Any()
            var lastEmitNs = 0L
            var lastSpeedBytes = 0L
            var lastSpeedNs = System.nanoTime()
            var speedBps = 0L

            fun emitDownloading(force: Boolean) {
                val now = System.nanoTime()
                synchronized(meterLock) {
                    if (!force && now - lastEmitNs < 120_000_000L) return
                    val totalB = bytes.get()
                    val deltaNs = now - lastSpeedNs
                    if (deltaNs >= 300_000_000L) {
                        val instant = (totalB - lastSpeedBytes) * 1_000_000_000L / deltaNs
                        speedBps = if (speedBps == 0L) instant else (speedBps * 0.4 + instant * 0.6).toLong()
                        lastSpeedBytes = totalB
                        lastSpeedNs = now
                    }
                    val completed = done.get()
                    val estimatedTotal = if (completed > 0) {
                        (totalB * totalUnits / completed).coerceAtLeast(totalB)
                    } else 0L
                    lastEmitNs = now
                    onProgress(
                        Progress(
                            Progress.Stage.DOWNLOADING,
                            completed,
                            totalUnits,
                            "下载分片",
                            totalB,
                            estimatedTotal,
                            speedBps,
                        )
                    )
                }
            }

            val sem = Semaphore(request.concurrency.coerceIn(1, 64))
            coroutineScope {
                jobs.map { (media, dir) ->
                    async(Dispatchers.IO) {
                        downloadStream(
                            media = media,
                            dir = dir,
                            semaphore = sem,
                            onItemDone = {
                                done.incrementAndGet()
                                emitDownloading(force = true)
                            },
                            onBytes = { delta ->
                                bytes.addAndGet(delta)
                                emitDownloading(force = false)
                            },
                            taskId = taskId,
                        )
                    }
                }.awaitAll()
            }

            val isAudioOnly = mode == DownloadMode.AUDIO_ONLY
            val outFile = File(request.outputDir, "$safeName.${if (isAudioOnly) "m4a" else "mp4"}")

            if (request.autoMerge) {
                onProgress(
                    Progress(
                        Progress.Stage.MERGING,
                        totalUnits,
                        totalUnits,
                        if (isAudioOnly) "正在导出音频" else "正在封装 MP4",
                        bytes.get(),
                        bytes.get(),
                        0L,
                    )
                )
                val videoConcat = videoMedia?.let { vm ->
                    File(taskDir, "remux_video.${if (vm.initMap != null) "mp4" else "ts"}")
                }
                val sources = mutableListOf<TrackSource>()
                fun probe(file: File, type: Int, container: ContainerFormat): TrackSource? {
                    val candidate = TrackSource(file, type, container)
                    return if (candidate.peek() != null) candidate else {
                        candidate.close()
                        null
                    }
                }
                try {
                    if (downloadedAudio) {
                        val audio = audioMedia!!
                        val audioConcat = File(taskDir, "remux_audio.${if (audio.initMap != null) "mp4" else "ts"}")
                        HlsSegmentAssembler.assemble(audio, audioDir, audioConcat)
                        val audioContainer = if (audio.initMap != null) ContainerFormat.FMP4 else ContainerFormat.TS
                        if (needVideo) {
                            val video = videoMedia ?: error("缺少可下载的视频流")
                            val concat = videoConcat ?: error("缺少视频中间文件")
                            HlsSegmentAssembler.assemble(video, videoDir, concat)
                            val videoContainer =
                                if (video.initMap != null) ContainerFormat.FMP4 else ContainerFormat.TS
                            if (mode != DownloadMode.AUDIO_ONLY) {
                                probe(concat, C.TRACK_TYPE_VIDEO, videoContainer)?.let { sources += it }
                            }
                        }
                        probe(audioConcat, C.TRACK_TYPE_AUDIO, audioContainer)?.let { sources += it }
                    } else {
                        // 单路混流（或仅需要其中一种轨）：从同一份分片里探测并提取所需轨道
                        val video = videoMedia ?: error("缺少可下载的视频流")
                        val concat = videoConcat ?: error("缺少视频中间文件")
                        HlsSegmentAssembler.assemble(video, videoDir, concat)
                        val container = if (video.initMap != null) ContainerFormat.FMP4 else ContainerFormat.TS
                        if (mode != DownloadMode.AUDIO_ONLY) {
                            probe(concat, C.TRACK_TYPE_VIDEO, container)?.let { sources += it }
                        }
                        if (mode != DownloadMode.VIDEO_ONLY) {
                            probe(concat, C.TRACK_TYPE_AUDIO, container)?.let { sources += it }
                        }
                    }
                    if (sources.isEmpty()) {
                        throw RemuxException(
                            when (mode) {
                                DownloadMode.AUDIO_ONLY -> "分片中没有可用的音频轨，请确认该流音频编码为 AAC"
                                DownloadMode.VIDEO_ONLY -> "分片中没有可用的视频轨，请确认该流视频编码为 H.264 / H.265"
                                DownloadMode.BOTH -> "分片中没有可用的音视频轨，请确认该流编码为 H.264 / AAC"
                            }
                        )
                    }
                    Mp4Remuxer.merge(outFile, sources) { mb ->
                        if (mb >= 0f) {
                            onProgress(
                                Progress(
                                    Progress.Stage.MERGING,
                                    totalUnits,
                                    totalUnits,
                                    "正在封装${if (isAudioOnly) "音频" else " MP4"} · 已写入 ${mb.toInt()} MB",
                                    bytes.get(),
                                    bytes.get(),
                                    0L,
                                )
                            )
                        }
                    }
                } finally {
                    sources.forEach { runCatching { it.close() } }
                }
                // 尊重「下载完成后清理缓存」开关：关闭时保留临时分片供复用，不再因 tempDir 非空强制删除
                if (request.cleanupSegments) {
                    taskDir.deleteRecursively()
                }
                onProgress(
                    Progress(
                        Progress.Stage.DONE,
                        totalUnits,
                        totalUnits,
                        outFile.name,
                        bytes.get(),
                        bytes.get(),
                        0L,
                    )
                )
                return@coroutineScope DownloadOutcome(outFile, true)
            }

            // 不自动合并：仅生成本地主列表，保留分片供其他播放器直接播放
            val masterFile = File(request.outputDir, "$safeName.m3u8")
            val videoForMaster = videoMedia
            if (videoForMaster != null) {
                masterFile.writeText(buildLocalMaster(videoForMaster, audioMedia, audioLabel, "$safeName/"))
            } else {
                masterFile.writeText(buildAudioOnlyPlaylist(File(audioDir, "playlist.m3u8"), safeName))
            }
            onProgress(Progress(Progress.Stage.DONE, totalUnits, totalUnits, masterFile.name))
            DownloadOutcome(masterFile, false)
        } catch (e: Exception) {
            // 保留已下载分片与断点供「继续下载」复用；只清理本次拼接产生的中间文件，避免占用双倍空间
            if (request.autoMerge) {
                taskDir.listFiles()?.forEach { f ->
                    if (f.isFile && f.name.startsWith("remux_")) runCatching { f.delete() }
                }
            }
            if (e is kotlinx.coroutines.CancellationException || isTaskCancelled(taskId)) {
                onProgress(Progress(Progress.Stage.CANCELLED, message = "已取消"))
                if (e is kotlinx.coroutines.CancellationException) throw e
                throw kotlinx.coroutines.CancellationException("已取消", e)
            }
            onProgress(Progress(Progress.Stage.FAILED, message = e.message ?: "下载失败"))
            throw e
        }
        } finally {
            if (taskId != null) cancelledTaskIds.remove(taskId)
        }
    }

    /**
     * 直接视频文件下载：单条流式写入 + Range 断点续传 + 实时字节进度/速度。
     * 断点文件与成品放在同一输出目录，完成后 rename 不再跨分区复制；
     * 失败或取消时保留 .part（清理缓存 / 删除任务会跳过活跃任务并正确回收），任务卡片「继续下载」可从断点恢复。
     */
    private suspend fun downloadDirectFile(
        request: DownloadRequest,
        onProgress: (Progress) -> Unit,
    ): DownloadOutcome {
        val safeName = sanitizeFileName(request.title)
        val ext = request.directMediaExt.lowercase()
            .takeIf { it in DirectMediaDetector.MEDIA_EXTENSIONS } ?: "mp4"
        request.outputDir.mkdirs()
        val target = File(request.outputDir, "$safeName.$ext")
        val part = File(request.outputDir, "direct_${safeName}.$ext.part")
        val legacyPart = request.tempDir
            ?.takeIf { it.absolutePath != request.outputDir.absolutePath }
            ?.let { File(it, part.name) }
        val liveTag = if (request.liveStream) " · 直播片段" else ""
        val taskId = request.taskId.takeIf { it.isNotBlank() }

        try {
            onProgress(Progress(Progress.Stage.PARSING, message = "检查文件信息$liveTag"))
            val probe = DirectMediaDetector.probe(client, request.url) { requestBuilder(it, taskId) }
            if (!probe.isDirectMedia) {
                throw IOException("地址已不是可下载的视频文件（可能已失效或需要登录），请重新解析")
            }
            // 兼容旧版本保存在工作目录的断点：迁移到输出目录后继续续传
            migrateLegacyPart(legacyPart, part)
            val allowResume = probe.acceptRanges
            var start = if (allowResume && part.exists()) part.length() else 0L
            val probeTotal = probe.contentLength
            if (probeTotal > 0L && start >= probeTotal) {
                start = 0L
                part.delete()
            }

            val builder = requestBuilder(probe.finalUrl, taskId)
                .header("Accept", "video/*,audio/*,*/*")
            if (start > 0L || allowResume) builder.header("Range", "bytes=$start-")

            client.newCall(builder.build()).execute().use { response ->
                val alreadyComplete = response.code == 416 && start > 0L
                if (!alreadyComplete && !response.isSuccessful) {
                    throw httpError(probe.finalUrl, response.code)
                }
                if (alreadyComplete) {
                    // 断点恰好等于文件长度：保留 .part，直接进入完成逻辑
                    return@use
                }
                val append = response.code == 206 && start > 0L
                if (!append) start = 0L
                val contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L
                val rangeTotal = response.header("Content-Range")
                    ?.substringAfter('/', "")?.toLongOrNull() ?: -1L
                val totalBytes = maxOf(
                    rangeTotal,
                    probeTotal,
                    if (contentLength > 0L) start + contentLength else 0L,
                    start,
                )

                val out = FileOutputStream(part, append)
                val buffer = ByteArray(64 * 1024)
                var written = 0L
                var lastEmitNs = 0L
                var lastSpeedBytes = start
                var lastSpeedNs = System.nanoTime()
                var speedBps = 0L

                fun emit(force: Boolean) {
                    val now = System.nanoTime()
                    if (!force && now - lastEmitNs < 120_000_000L) return
                    val doneBytes = start + written
                    val deltaNs = now - lastSpeedNs
                    if (deltaNs >= 300_000_000L) {
                        val instant = (doneBytes - lastSpeedBytes) * 1_000_000_000L / deltaNs
                        speedBps = if (speedBps == 0L) instant else (speedBps * 0.4 + instant * 0.6).toLong()
                        lastSpeedBytes = doneBytes
                        lastSpeedNs = now
                    }
                    val completedKb = (doneBytes / 1024L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                    val totalKb = if (totalBytes > 0L) {
                        (totalBytes / 1024L).coerceAtLeast(completedKb.toLong())
                            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                    } else 0
                    lastEmitNs = now
                    onProgress(
                        Progress(
                            Progress.Stage.DOWNLOADING,
                            completedKb,
                            totalKb,
                            "下载文件$liveTag",
                            doneBytes,
                            totalBytes,
                            speedBps,
                            ProgressMeasure.BYTES,
                        )
                    )
                }

                out.use { fileOut ->
                    response.body.byteStream().use { input ->
                        emit(force = true)
                        while (true) {
                            kotlinx.coroutines.currentCoroutineContext().ensureActive()
                            if (Thread.currentThread().isInterrupted || isTaskCancelled(taskId)) {
                                throw kotlinx.coroutines.CancellationException("已取消")
                            }
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (read == 0) continue
                            fileOut.write(buffer, 0, read)
                            written += read
                            emit(force = false)
                        }
                        fileOut.flush()
                    }
                }
                emit(force = true)
            }

            if (part.length() == 0L) throw IOException("文件内容为空")
            if (target.exists() && !target.delete()) throw IOException("无法覆盖已存在的文件: $target")
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            onProgress(
                Progress(
                    Progress.Stage.DONE,
                    1,
                    1,
                    target.name + liveTag,
                    target.length(),
                    target.length(),
                    0L,
                    ProgressMeasure.BYTES,
                )
            )
            return DownloadOutcome(target, ext in DirectMediaDetector.VIDEO_EXTENSIONS)
        } catch (e: Exception) {
            // 保留断点文件，用户可在任务卡片点「继续下载」
            if (e is kotlinx.coroutines.CancellationException || isTaskCancelled(taskId)) {
                onProgress(Progress(Progress.Stage.CANCELLED, message = "已取消", measure = ProgressMeasure.BYTES))
                if (e is kotlinx.coroutines.CancellationException) throw e
                throw kotlinx.coroutines.CancellationException("已取消", e)
            }
            onProgress(
                Progress(
                    Progress.Stage.FAILED,
                    message = e.message ?: "下载失败",
                    measure = ProgressMeasure.BYTES,
                )
            )
            throw e
        }
    }

    /** 把旧版本保存在 tempDir 的直链断点迁移到输出目录（同分区）；两处都有断点时保留输出目录的 */
    private fun migrateLegacyPart(legacy: File?, target: File) {
        if (legacy == null || legacy.absolutePath == target.absolutePath) return
        if (!legacy.isFile || legacy.length() <= 0L) return
        runCatching {
            target.parentFile?.mkdirs()
            if (target.exists()) {
                legacy.delete()
            } else if (!legacy.renameTo(target)) {
                legacy.copyTo(target, overwrite = true)
                legacy.delete()
            }
        }
    }

    private fun isLocalPlaceholder(uri: String): Boolean =
        uri.startsWith(LOCAL_IMPORT_BASE, ignoreCase = true)

    /** 部分站点主列表的 video 流仍指向另一层主列表：尽量跟随一层，失败不阻断解析 */
    private suspend fun expandNestedMaster(master: Playlist.Master, taskId: String? = null): Playlist.Master {
        val first = master.variants.firstOrNull() ?: return master
        return runCatching {
            val fetched = fetchText(first.uri, taskId)
            val nested = M3U8Parser.parse(fetched.text, fetched.finalUrl)
            if (nested is Playlist.Master) {
                Playlist.Master(
                    variants = nested.variants + master.variants.drop(1),
                    audios = nested.audios + master.audios,
                )
            } else master
        }.getOrDefault(master)
    }

    private suspend fun parseMedia(url: String, taskId: String? = null): Playlist.Media {
        val fetched = fetchText(url, taskId)
        val parsed = M3U8Parser.parse(fetched.text, fetched.finalUrl)
        val media = parsed as? Playlist.Media ?: error("该地址不是媒体分片列表: $url")
        require(media.segments.isNotEmpty()) { "媒体播放列表中没有分片: $url" }
        return media
    }

    /**
     * 下载一路媒体流：下载去重后的原始资源（含 AES key、init segment），
     * 处理 EXT-X-BYTERANGE 切片，并重建相对路径的本地 media playlist。
     */
    private suspend fun downloadStream(
        media: Playlist.Media,
        dir: File,
        semaphore: Semaphore,
        onItemDone: () -> Unit,
        onBytes: (Long) -> Unit = {},
        taskId: String? = null,
    ) = coroutineScope {
        val assetsDir = File(dir, "assets").apply { mkdirs() }
        val segments = media.segments
        val keyMap = LinkedHashMap<String, String>() // 原始 key URI -> 本地文件名

        media.segments.forEach { seg ->
            seg.key?.uri?.let { uri ->
                if (!keyMap.containsKey(uri)) keyMap[uri] = "key_${keyMap.size}.bin"
            }
        }

        // 需要下载的原始资源：分片目标文件 / key 文件 / init map
        data class Asset(val uri: String, val target: File, val range: ByteRange?, val countProgress: Boolean)
        val assets = mutableListOf<Asset>()

        segments.forEachIndexed { index, seg ->
            val name = "seg_%04d.%s".format(index, extensionOf(seg.uri))
            val target = if (seg.byteRange != null) {
                File(assetsDir, "src_${seg.uri.hashCode()}.bin")
            } else {
                File(dir, name)
            }
            assets += Asset(seg.uri, target, seg.byteRange, seg.byteRange == null)
        }

        media.initMap?.let { map ->
            val target = if (map.byteRange != null) {
                File(assetsDir, "src_${map.uri.hashCode()}.bin")
            } else {
                File(dir, "init_${extensionOf(map.uri)}")
            }
            assets += Asset(map.uri, target, map.byteRange, map.byteRange == null)
        }

        keyMap.forEach { (uri, name) ->
            assets += Asset(uri, File(dir, name), null, true)
        }

        // 去重下载外部资源
        val unique = assets.distinctBy { it.uri to it.target.absolutePath }
        coroutineScope {
            unique.map { asset ->
                async(Dispatchers.IO) {
                    semaphore.acquire()
                    try {
                        ensureActive()
                        if (!asset.target.exists() || asset.target.length() == 0L) {
                            downloadWithRetry(asset.uri, asset.target, onBytes, taskId)
                        }
                        if (asset.countProgress) onItemDone()
                    } finally {
                        semaphore.release()
                    }
                }
            }.awaitAll()
        }

        // 处理 EXT-X-BYTERANGE：从已下载完整资源中切出独立分片文件
        segments.forEachIndexed { index, seg ->
            val range = seg.byteRange ?: return@forEachIndexed
            val source = File(assetsDir, "src_${seg.uri.hashCode()}.bin")
            val out = File(dir, "seg_%04d.%s".format(index, extensionOf(seg.uri)))
            if (!out.exists() || out.length() != range.length) {
                sliceFile(source, out, range)
            }
            onItemDone()
        }
        val initMap = media.initMap
        if (initMap?.byteRange != null) {
            val source = File(assetsDir, "src_${initMap.uri.hashCode()}.bin")
            val out = File(dir, "init_${extensionOf(initMap.uri)}")
            sliceFile(source, out, initMap.byteRange)
            onItemDone()
        }

        File(dir, "playlist.m3u8").writeText(
            buildLocalMediaPlaylist(media, keyMap, segments)
        )
    }

    private fun buildLocalMediaPlaylist(
        media: Playlist.Media,
        keyMap: Map<String, String>,
        segments: List<Segment>,
    ): String = buildString {
        appendLine("#EXTM3U")
        appendLine("#EXT-X-VERSION:3")
        appendLine("#EXT-X-TARGETDURATION:${ceil(media.targetDuration.toDouble()).toInt().coerceAtLeast(1)}")
        appendLine("#EXT-X-MEDIA-SEQUENCE:${media.mediaSequence}")
        if (media.isEndList) appendLine("#EXT-X-PLAYLIST-TYPE:VOD")

        var lastKeyUri: String? = null
        segments.firstOrNull()?.key?.takeIf { it.isSupported }?.let { first ->
            appendLine("#EXT-X-KEY:METHOD=AES-128,URI=\"${keyMap[first.uri]}\"${first.iv?.let { ",IV=$it" } ?: ""}")
            lastKeyUri = first.uri
        }
        media.initMap?.let { appendLine("#EXT-X-MAP:URI=\"init_${extensionOf(it.uri)}\"") }

        segments.forEachIndexed { index, seg ->
            val key = seg.key
            val keyUri = key?.uri
            if (keyUri != null && key.isSupported && keyUri != lastKeyUri) {
                val iv = key.iv?.let { ",IV=$it" } ?: ""
                appendLine("#EXT-X-KEY:METHOD=AES-128,URI=\"${keyMap[keyUri]}\"$iv")
                lastKeyUri = keyUri
            } else if (key == null && lastKeyUri != null) {
                appendLine("#EXT-X-KEY:METHOD=NONE")
                lastKeyUri = null
            }
            if (seg.discontinuity) appendLine("#EXT-X-DISCONTINUITY")
            appendLine("#EXTINF:${seg.duration},")
            appendLine("seg_%04d.%s".format(index, extensionOf(seg.uri)))
        }
        if (media.isEndList) appendLine("#EXT-X-ENDLIST")
    }

    private fun buildLocalMaster(
        video: Playlist.Media,
        audio: Playlist.Media?,
        audioLabel: String?,
        dirPrefix: String = "",
    ): String = buildString {
        appendLine("#EXTM3U")
        appendLine("#EXT-X-VERSION:3")
        if (audio != null) {
            val label = (audioLabel ?: "Audio").replace("\"", "'")
            appendLine(
                "#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"audio\",NAME=\"$label\"," +
                    "DEFAULT=YES,AUTOSELECT=YES,URI=\"${dirPrefix}audio/playlist.m3u8\""
            )
        }
        appendLine(
            "#EXT-X-STREAM-INF:BANDWIDTH=2000000" + (if (audio != null) ",AUDIO=\"audio\"" else "")
        )
        appendLine("${dirPrefix}video/playlist.m3u8")
    }

    /**
     * 仅音频且不自动合并时，输出目录里的 `<name>.m3u8` 需要指向 `<name>/audio/` 下的分片列表，
     * 这里把本地音频播放列表里的相对引用补上目录前缀后写到输出目录根。
     */
    private fun buildAudioOnlyPlaylist(source: File, dirName: String): String {
        if (!source.exists()) return "#EXTM3U\n#EXT-X-ENDLIST\n"
        val prefix = "$dirName/audio/"
        return source.readLines().joinToString("\n") { raw ->
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-MAP:") || line.startsWith("#EXT-X-KEY:") ->
                    line.replace(Regex("URI=\"([^\"]+)\"")) { m -> "URI=\"$prefix${m.groupValues[1]}\"" }
                line.isNotEmpty() && !line.startsWith("#") -> "$prefix$line"
                else -> raw
            }
        } + "\n"
    }

    internal fun requestBuilder(rawUrl: String): Request.Builder = requestBuilder(rawUrl, null)

    internal fun requestBuilder(rawUrl: String, taskId: String?): Request.Builder {
        val url = rawUrl.trim().trim('\uFEFF', '"', '\'', '<', '>')
        val baseUrl = url.toHttpUrlOrNull()
            ?: throw IOException("地址格式不正确，请确认是完整的 http(s) 链接")
        val builder = Request.Builder()
            .url(baseUrl)
            .header("User-Agent", BROWSER_UA)
            .header("Accept", "*/*")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
        builder.tag(
            DownloadTaskTag::class.java,
            DownloadTaskTag(ownerId, taskId?.takeIf { it.isNotBlank() }),
        )
        com.makise.xixia.core.ActiveRequestHeaders.apply(builder, baseUrl)
        return builder
    }

    private inline fun <T> mapNetwork(block: () -> T): T = try {
        block()
    } catch (e: UnknownHostException) {
        throw IOException("无法连接服务器，请检查网络或确认地址域名正确")
    } catch (e: SocketTimeoutException) {
        throw IOException("连接超时，请检查网络后重试")
    } catch (e: javax.net.ssl.SSLException) {
        throw IOException("安全连接失败：${e.message ?: "证书校验不通过"}")
    } catch (e: java.io.InterruptedIOException) {
        throw IOException("连接超时，请检查网络后重试")
    }

    private fun fetchText(rawUrl: String, taskId: String? = null): Fetched = mapNetwork {
        val builder = requestBuilder(rawUrl, taskId)
            .header("Accept", "application/vnd.apple.mpegurl,application/x-mpegURL,text/plain,*/*")
        val call = client.newCall(builder.build())
        call.timeout().timeout(PLAYLIST_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        call.execute().use { response ->
            if (!response.isSuccessful) throw httpError(rawUrl, response.code)
            val finalUrl = response.request.url.toString()
            val contentType = response.header("Content-Type")
            // 直接视频 / 音频响应：绝不读取正文，只把响应头交给 DirectMediaDetector
            if (DirectMediaDetector.isDirectMediaContentType(contentType)) {
                return@use Fetched(
                    text = "",
                    finalUrl = finalUrl,
                    contentType = contentType,
                    contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L,
                    isBinaryMedia = true,
                    extension = DirectMediaDetector.extensionOf(finalUrl)
                        ?: DirectMediaDetector.extensionOfContentType(contentType),
                )
            }
            val bytes = response.body.bytes()
            if (bytes.isEmpty()) throw IOException("服务器返回了空内容")
            var text = String(bytes, Charsets.UTF_8)
            if (text.count { it == '\uFFFD' } > 2) {
                val gbk = runCatching { String(bytes, charset("GBK")) }.getOrNull()
                if (gbk != null && gbk.count { it == '\uFFFD' } < text.count { it == '\uFFFD' }) {
                    text = gbk
                }
            }
            Fetched(text, finalUrl, contentType)
        }
    }

    private fun downloadWithRetry(
        url: String,
        target: File,
        onBytes: (Long) -> Unit = {},
        taskId: String? = null,
    ) {
        var last: Exception? = null
        repeat(3) { attempt ->
            if (isTaskCancelled(taskId)) throw kotlinx.coroutines.CancellationException("已取消")
            try {
                downloadToFile(url, target, onBytes, taskId)
                return
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException || isTaskCancelled(taskId)) {
                    throw kotlinx.coroutines.CancellationException("已取消", e)
                }
                last = e
                if (attempt < 2) {
                    try {
                        Thread.sleep(300L * (attempt + 1))
                    } catch (ie: InterruptedException) {
                        Thread.currentThread().interrupt()
                        throw kotlinx.coroutines.CancellationException("已取消", ie)
                    }
                    if (isTaskCancelled(taskId)) throw kotlinx.coroutines.CancellationException("已取消")
                }
            }
        }
        throw IOException("资源下载失败（已重试 3 次）：${last?.message ?: "未知错误"}", last)
    }

    private fun downloadToFile(
        rawUrl: String,
        target: File,
        onBytes: (Long) -> Unit = {},
        taskId: String? = null,
    ) = mapNetwork {
        val request = requestBuilder(rawUrl, taskId).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw httpError(rawUrl, response.code)
            val tmp = File(target.parentFile, "${target.name}.part")
            val buffer = ByteArray(64 * 1024)
            FileOutputStream(tmp).use { out ->
                response.body.byteStream().use { input ->
                    while (true) {
                        if (Thread.currentThread().isInterrupted || isTaskCancelled(taskId)) {
                            throw kotlinx.coroutines.CancellationException("已取消")
                        }
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read == 0) continue
                        out.write(buffer, 0, read)
                        onBytes(read.toLong())
                    }
                }
            }
            if (tmp.length() == 0L) {
                tmp.delete()
                throw IOException("分片内容为空")
            }
            if (!target.delete() && target.exists()) throw IOException("无法覆盖旧文件: $target")
            if (!tmp.renameTo(target)) throw IOException("无法保存文件: $target")
        }
    }

    private fun httpError(url: String, code: Int): IOException = when (code) {
        401, 403 -> IOException("服务器拒绝访问（HTTP $code），可能需要登录或存在防盗链")
        404 -> IOException("资源不存在（HTTP 404）")
        410 -> IOException("资源已失效（HTTP 410）")
        in 500..599 -> IOException("服务器暂时出错（HTTP $code）")
        else -> IOException("请求失败（HTTP $code）")
    }

    private fun sliceFile(source: File, out: File, range: ByteRange) {
        FileInputStream(source).use { input ->
            val skipped = input.skip((range.offset ?: 0L))
            if (skipped != (range.offset ?: 0L)) throw IOException("字节范围超出资源长度")
            FileOutputStream(out).use { output ->
                val buffer = ByteArray(64 * 1024)
                var remaining = range.length
                while (remaining > 0) {
                    val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    if (read < 0) throw IOException("字节范围超出资源长度")
                    output.write(buffer, 0, read)
                    remaining -= read
                }
            }
        }
    }

    private fun extensionOf(uri: String): String {
        val path = try { URI.create(uri).path } catch (_: Exception) { uri }
        val ext = path.substringAfterLast('.', "").lowercase()
        return if (ext.length in 2..5 && ext.all { it.isLetterOrDigit() }) ext else "ts"
    }

    private fun suggestedTitle(url: String): String {
        val path = try { URI.create(url).path } catch (_: Exception) { url }
        val name = path.substringAfterLast('/').substringBefore('?')
        return name.removeSuffix(".m3u8").removeSuffix(".M3U8")
            .ifBlank { try { URI.create(url).host ?: "video" } catch (_: Exception) { "video" } }
    }
}
