package com.makise.xixia.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.core.content.FileProvider
import com.makise.xixia.core.LegacyMigration
import com.makise.xixia.core.PersistedTask
import com.makise.xixia.core.TaskHistoryStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class DownloadTask(
    val id: String,
    val title: String,
    val url: String,
    val progress: Progress = Progress(Progress.Stage.PARSING),
    val output: File? = null,
    val isMp4: Boolean = false,
    val error: String? = null,
    val job: Job? = null,
    /** 任务创建（或文件生成）时间，用于列表排序与历史恢复 */
    val createdAt: Long = System.currentTimeMillis(),
    /** 原始下载请求，供应用重启后「继续下载」 */
    val request: DownloadRequest? = null,
    /** 中断 / 失败 / 已取消任务是否可续传 */
    val canResume: Boolean = false,
)

data class MergeState(
    val running: Boolean = false,
    val message: String = "",
    val output: File? = null,
    val error: String? = null,
)

class DownloadRepository(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val engine = DownloadEngine()
    private val historyStore = TaskHistoryStore(appContext)

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private val _mergeState = MutableStateFlow(MergeState())
    val mergeState: StateFlow<MergeState> = _mergeState.asStateFlow()

    /** 当前使用的输出目录类型（是否公共下载目录），由设置同步 */
    private var usePublicDir = false

    /** 已持久化的任务记录缓存 */
    private var persisted: List<PersistedTask> = emptyList()

    /** 同时下载任务数上限（1–5），超出后排队等待 */
    @Volatile
    private var maxConcurrentTasks = 2
    private val slotMutex = Mutex()
    private val runningCount = MutableStateFlow(0)

    fun setMaxConcurrentTasks(value: Int) {
        maxConcurrentTasks = value.coerceIn(1, 5)
    }

    /** 下载临时工作目录：2.4.0 起放应用私有 filesDir，系统清理缓存不会丢失断点续传进度 */
    fun workDir(): File = LegacyMigration.migrateWorkDir(appContext)

    /** 兼容旧调用名 */
    fun cacheWorkDir(): File = workDir()

    /** 清理旧版本遗留在输出目录的中间产物（video/audio 分片文件夹、remux_*、未完成的 .part 等） */
    private val cleanedRoots = mutableSetOf<String>()
    private fun cleanupLegacyArtifacts(root: File) {
        if (!cleanedRoots.add(root.absolutePath)) return
        runCatching {
            val busy = busyWorkNames()
            val intermediateExt = setOf("ts", "m4s", "part", "tmp", "key", "bin", "aac", "mp4part")
            root.listFiles()?.forEach { f ->
                // 直链断点现在与成品同在输出目录：活跃任务的 .part 必须保留
                if (f.isFile && isBusyPart(f.name, busy)) return@forEach
                if (f.isDirectory) {
                    // 保留「不自动合并」模式下仍被同名 m3u8 引用的分片目录，其余均为失败/合并后的残留
                    if (!File(root, "${f.name}.m3u8").exists()) f.deleteRecursively()
                } else if (f.isFile) {
                    val ext = f.extension.lowercase()
                    if (ext in intermediateExt || f.name.startsWith("remux_")) {
                        f.delete()
                    }
                }
            }
        }
    }

    /** 是否拥有「所有文件访问权限」（Android 11+ 需用户到系统设置开启） */
    fun hasAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

    /** 输出目录：授权全部文件权限且开启后使用公共 Download/XixiaM3U8，否则用应用私有 Movies/XixiaM3U8 */
    @Suppress("DEPRECATION")
    fun resolveOutputDir(usePublicDir: Boolean): File {
        val parent = if (usePublicDir && hasAllFilesAccess()) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        } else {
            appContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: appContext.filesDir
        }
        // 更名后首次运行：把旧版 StreamTie 目录里的成品搬到新目录，保留下载历史
        LegacyMigration.migrateOutputDir(parent)
        val root = File(parent, LegacyMigration.OUTPUT_DIR_NAME)
        return root.apply {
            mkdirs()
            cleanupLegacyArtifacts(this)
        }
    }

    init {
        scope.launch {
            persisted = historyStore.load()
            applyHistory()
        }
    }

    /** 设置中的输出目录类型变化后重新扫描，并保留持久化的任务记录 */
    fun refreshHistory(usePublicDir: Boolean) {
        this.usePublicDir = usePublicDir
        scope.launch { applyHistory() }
    }

    /** 当前运行期使用的输出目录类型（供测试与诊断确认设置是否已生效） */
    internal fun usesPublicDir(): Boolean = usePublicDir

    /** 合并「持久化记录 + 输出目录中实际存在的文件 + 内存中尚未落盘的任务」 */
    private fun applyHistory() {
        val merged = LinkedHashMap<String, DownloadTask>()
        persisted.mapNotNull { it.toTask() }.forEach { merged[it.id] = it }
        scanOutputDir().forEach { scanned ->
            val path = scanned.output?.absolutePath
            val existing = merged.values.firstOrNull { it.output?.absolutePath == path }
            if (existing != null) {
                merged[existing.id] = existing.copy(
                    output = scanned.output,
                    isMp4 = scanned.isMp4,
                    progress = scanned.progress,
                    createdAt = scanned.createdAt,
                    request = existing.request,
                    canResume = existing.canResume,
                )
            } else {
                merged[scanned.id] = scanned
            }
        }
        // 保留内存中尚未落盘的任务（运行中，或刚结束但持久化尚未完成），避免刷新时丢失
        val knownPaths = merged.values.mapNotNull { it.output?.absolutePath }.toSet()
        val keep = _tasks.value.filter { task ->
            val path = task.output?.absolutePath
            task.job?.isActive == true ||
                (!merged.containsKey(task.id) && (path == null || path !in knownPaths))
        }
        _tasks.value = (merged.values.toList() + keep)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt }
    }

    /** 扫描输出目录中已完成的成品文件（MP4 / M4A / 本地 m3u8） */
    private fun scanOutputDir(): List<DownloadTask> {
        val dir = runCatching { resolveOutputDir(usePublicDir) }.getOrNull() ?: return emptyList()
        val files = dir.listFiles { f ->
            f.isFile && (
                f.extension.equals("mp4", true) ||
                    f.extension.equals("m4a", true) ||
                    f.extension.equals("m3u8", true) ||
                    f.extension.equals("webm", true) ||
                    f.extension.equals("mov", true) ||
                    f.extension.equals("m4v", true)
                )
        }.orEmpty()
        return files.map { file ->
            DownloadTask(
                id = "history_${file.name}",
                title = file.nameWithoutExtension,
                url = "",
                progress = Progress(Progress.Stage.DONE, 1, 1, file.name),
                output = file,
                isMp4 = file.extension.equals("mp4", true),
                createdAt = file.lastModified(),
            )
        }
    }

    /** 持久化记录还原为任务；已完成但文件已被删除的记录直接丢弃 */
    private fun PersistedTask.toTask(): DownloadTask? {
        val out = outputPath?.let { File(it) }
        val stage = runCatching { Progress.Stage.valueOf(this.stage) }
            .getOrDefault(Progress.Stage.CANCELLED)
        if (stage == Progress.Stage.DONE && (out == null || !out.exists())) return null
        val wasActive = stage == Progress.Stage.QUEUED ||
            stage == Progress.Stage.PARSING ||
            stage == Progress.Stage.DOWNLOADING ||
            stage == Progress.Stage.MERGING
        val restoredRequest = DownloadRequestSerializer.fromJson(requestJson)
        val resumable = restoredRequest != null || url.isNotBlank()
        // 应用重启后进行中的任务无法续跑，如实标记为中断；断点与原始请求已持久化，可点「继续下载」
        val finalStage = if (wasActive) Progress.Stage.FAILED else stage
        val finalMessage = if (wasActive) "应用已重启，下载中断，可点击「继续下载」" else message
        return DownloadTask(
            id = id,
            title = title,
            url = url,
            progress = Progress(finalStage, completed, total, finalMessage),
            output = out?.takeIf { it.exists() },
            isMp4 = isMp4,
            error = if (finalStage == Progress.Stage.FAILED) finalMessage else null,
            job = null,
            createdAt = createdAt,
            request = restoredRequest,
            canResume = resumable && finalStage in listOf(Progress.Stage.FAILED, Progress.Stage.CANCELLED),
        )
    }

    private val persistMutex = Mutex()

    /** 把当前任务列表整表写入持久化存储，保证重新打开应用后下载历史仍在 */
    private fun persist() {
        scope.launch {
            persistMutex.withLock {
                val snapshot = _tasks.value.map { t ->
                    PersistedTask(
                        id = t.id,
                        title = t.title,
                        url = t.url,
                        stage = t.progress.stage.name,
                        message = t.progress.message,
                        completed = t.progress.completed,
                        total = t.progress.total,
                        outputPath = t.output?.absolutePath,
                        isMp4 = t.isMp4,
                        createdAt = t.createdAt,
                        requestJson = t.request?.let(DownloadRequestSerializer::toJson),
                    )
                }
                persisted = snapshot
                historyStore.saveAll(snapshot)
            }
        }
    }

    private suspend fun acquireSlot() {
        slotMutex.withLock {
            runningCount.first { it < maxConcurrentTasks }
            runningCount.value = runningCount.value + 1
        }
    }

    private fun releaseSlot() {
        runningCount.update { (it - 1).coerceAtLeast(0) }
    }

    /** 启动下载并拉起前台服务，保证后台与锁屏时持续下载；超过同时下载数的任务排队等待 */
    fun start(request: DownloadRequest): String = startInternal(request, UUID.randomUUID().toString(), cleanWork = true)

    /** 从持久化的原始请求恢复中断 / 失败 / 已取消的任务，断点文件继续复用 */
    fun resume(id: String): String? {
        val task = _tasks.value.firstOrNull { it.id == id } ?: return null
        val base = task.request ?: fallbackRequest(task) ?: return null
        val effective = base.copy(
            outputDir = resolveOutputDir(usePublicDir),
            tempDir = if (base.autoMerge || base.directMedia) File(workDir(), "download_work") else null,
        )
        _tasks.update { list -> list.filterNot { it.id == id } }
        return startInternal(effective, id)
    }

    /** 2.3.1 及更早的中断任务没有持久化 request，按 URL 形态尽力重建 */
    private fun fallbackRequest(task: DownloadTask): DownloadRequest? {
        val url = task.url.takeIf { it.isNotBlank() } ?: return null
        val direct = DirectMediaDetector.looksLikeDirectMediaUrl(url)
        return DownloadRequest(
            url = url,
            title = task.title,
            outputDir = resolveOutputDir(usePublicDir),
            tempDir = File(workDir(), "download_work"),
            directMedia = direct,
            directMediaExt = DirectMediaDetector.extensionOf(url) ?: "mp4",
        )
    }

    private fun startInternal(request: DownloadRequest, id: String, cleanWork: Boolean = false): String {
        val queued = DownloadTask(
            id = id,
            title = request.title,
            url = request.url,
            progress = Progress(Progress.Stage.QUEUED, message = "排队中，等待前面的任务完成"),
            request = request,
        )
        _tasks.update { listOf(queued) + it.filterNot { t -> t.id == id } }
        syncNotification()
        DownloadForegroundService.start(appContext)
        persist()

        val job = scope.launch {
            var acquired = false
            try {
                acquireSlot()
                acquired = true
                // 下载引擎内部有阻塞网络请求，必须切换到 IO 线程，否则会触发 NetworkOnMainThreadException
                val outcome = withContext(Dispatchers.IO) {
                    // 新任务从干净的工作目录开始，避免复用同名旧任务遗留的分片；resume 时保留断点
                    if (cleanWork) cleanupStaleWork(request)
                    engine.download(request.copy(taskId = id)) { progress ->
                        _tasks.update { list ->
                            list.map { t ->
                                // 已立即置为「已取消」的任务不再被迟到的进度回调覆盖
                                if (t.id == id && t.progress.stage != Progress.Stage.CANCELLED) t.copy(
                                    progress = progress,
                                    canResume = progress.stage in listOf(
                                        Progress.Stage.FAILED,
                                        Progress.Stage.CANCELLED,
                                    ),
                                ) else t
                            }
                        }
                        syncNotification(force = false)
                    }
                }
                val liveTag = if (request.liveStream) " · 直播片段" else ""
                val done = Progress(Progress.Stage.DONE, 1, 1, outcome.outputFile.name + liveTag)
                _tasks.update { list ->
                    list.map { t ->
                        if (t.id == id) t.copy(
                            progress = done,
                            output = outcome.outputFile,
                            isMp4 = outcome.isMp4,
                            canResume = false,
                        ) else t
                    }
                }
                syncNotification()
            } catch (e: CancellationException) {
                val cancelled = Progress(Progress.Stage.CANCELLED, message = "已取消")
                _tasks.update { list ->
                    list.map { t -> if (t.id == id) t.copy(progress = cancelled, canResume = true) else t }
                }
                syncNotification()
            } catch (e: Exception) {
                val raw = e.message ?: "下载失败"
                val hint = if (raw.contains("HTTP 401") || raw.contains("HTTP 403") ||
                    raw.contains("HTTP 404") || raw.contains("HTTP 410")
                ) "$raw；若源地址已过期，请重新解析后再下载" else raw
                val failed = Progress(Progress.Stage.FAILED, message = hint)
                _tasks.update { list ->
                    list.map { t ->
                        if (t.id == id) t.copy(progress = failed, error = hint, canResume = true) else t
                    }
                }
                syncNotification()
            } finally {
                if (acquired) releaseSlot()
                persist()
                stopServiceIfIdle()
            }
        }
        _tasks.update { list -> list.map { if (it.id == id) it.copy(job = job) else it } }
        syncNotification()
        return id
    }

    @Volatile
    private var lastProgressNotifyAt = 0L

    /**
     * 把当前所有任务状态同步给前台服务，用于汇总通知与逐任务通知。
     * 进度回调频率约 120ms，通知栏会被系统限流，连续进度更新最多每 400ms 刷新一次；
     * 任务开始/完成/失败/取消等状态变化仍用 force=true 立即同步。
     */
    private fun syncNotification(force: Boolean = true) {
        val now = System.currentTimeMillis()
        if (!force && now - lastProgressNotifyAt < 400L) return
        lastProgressNotifyAt = now
        DownloadForegroundService.sync(appContext, _tasks.value)
    }

    private fun stopServiceIfIdle() {
        val active = _tasks.value.any { it.job?.isActive == true }
        if (!active) DownloadForegroundService.stop(appContext)
    }

    fun cancelActive() {
        cancelAllActive()
    }

    /** 立即把活跃任务标记为已取消并中断所有网络连接，UI 不必等待耗时的大量分片/文件清理 */
    fun cancelAllActive() {
        val activeStages = listOf(
            Progress.Stage.QUEUED,
            Progress.Stage.PARSING,
            Progress.Stage.DOWNLOADING,
            Progress.Stage.MERGING,
        )
        val active = _tasks.value.filter { it.job?.isActive == true || it.progress.stage in activeStages }
        if (active.isEmpty()) return
        val activeIds = active.map { it.id }.toSet()
        _tasks.update { list ->
            list.map { t ->
                if (t.id in activeIds) {
                    t.copy(progress = Progress(Progress.Stage.CANCELLED, message = "已取消"), canResume = true)
                } else t
            }
        }
        active.forEach { it.job?.cancel() }
        engine.cancelAll()
        syncNotification()
        persist()
    }

    /** 清理已完成 / 失败 / 已取消的任务记录，保留文件本体 */
    fun clearFinishedTasks() {
        val active = _tasks.value.filter { t ->
            t.progress.stage in listOf(
                Progress.Stage.QUEUED,
                Progress.Stage.PARSING,
                Progress.Stage.DOWNLOADING,
                Progress.Stage.MERGING,
            )
        }
        _tasks.update { active }
        persist()
        syncNotification()
    }

    fun cancel(id: String) {
        val task = _tasks.value.firstOrNull { it.id == id } ?: return
        // 先中断该任务正在阻塞的 OkHttp 请求（不影响其他并行任务），再取消协程
        engine.cancelTask(id)
        task.job?.cancel()
        _tasks.update { list ->
            list.map {
                if (it.id == id) it.copy(
                    progress = Progress(Progress.Stage.CANCELLED, message = "已取消"),
                    canResume = true,
                ) else it
            }
        }
        syncNotification()
        persist()
    }

    fun remove(id: String) {
        _tasks.update { it.filterNot { t -> t.id == id } }
        persist()
    }

    /**
     * 删除任务：取消进行中的任务；[deleteFile] 为 true 时同时删除已生成的文件与临时分片/断点。
     * 「仅删除记录」不动磁盘，临时文件可通过「清理下载缓存」回收。
     */
    fun deleteTask(id: String, deleteFile: Boolean) {
        val task = _tasks.value.firstOrNull { it.id == id } ?: return
        engine.cancelTask(id)
        task.job?.cancel()
        _tasks.update { list -> list.filterNot { it.id == id } }
        persist()
        if (deleteFile) {
            task.output?.let { file -> runCatching { if (file.exists()) file.delete() } }
            cleanupTaskWork(task)
        }
        syncNotification()
    }

    /** 任务名对应的临时工作目录或直链 .part 断点是否仍存在（含旧版工作目录与新输出目录位置） */
    fun hasTemporaryFiles(task: DownloadTask): Boolean = runCatching {
        val name = DownloadEngine.sanitizeFileName(task.request?.title ?: task.title)
        File(workRoot(), name).exists() || partFiles(name).isNotEmpty()
    }.getOrDefault(false)

    private fun workRoot(): File = File(workDir(), "download_work")

    private fun currentOutputDirOrNull(): File? = runCatching { resolveOutputDir(usePublicDir) }.getOrNull()

    private fun partFiles(root: File, name: String): List<File> = root.listFiles()
        ?.filter { it.isFile && it.name.startsWith("direct_$name.") && it.name.endsWith(".part") }
        .orEmpty()

    /** 某个任务的全部直链断点：输出目录（新位置）+ 工作目录（旧版本位置，兼容迁移前任务） */
    private fun partFiles(name: String): List<File> =
        partFiles(workRoot(), name) + currentOutputDirOrNull()?.let { partFiles(it, name) }.orEmpty()

    /** 判断是否为某个活跃任务的直链断点文件 */
    private fun isBusyPart(fileName: String, busy: Set<String>): Boolean =
        fileName.startsWith("direct_") && fileName.endsWith(".part") &&
            busy.any { fileName.startsWith("direct_$it.") }

    /** 当前有活跃下载任务占用的工作目录名，清理时需跳过 */
    private fun busyWorkNames(): Set<String> = _tasks.value
        .filter { it.job?.isActive == true }
        .mapNotNull { it.request?.title?.let(DownloadEngine::sanitizeFileName) }
        .toSet()

    /** 新任务启动前清理同名旧任务遗留的分片与断点，避免错误复用旧分片 */
    private fun cleanupStaleWork(request: DownloadRequest) {
        runCatching {
            val name = DownloadEngine.sanitizeFileName(request.title)
            val busy = busyWorkNames()
            if (name in busy) return@runCatching
            File(workRoot(), name).takeIf { it.exists() }?.deleteRecursively()
            partFiles(name).forEach { it.delete() }
        }
    }

    /** 删除指定任务的临时分片与直链断点；若仍有同名活跃任务则跳过 */
    private fun cleanupTaskWork(task: DownloadTask) {
        runCatching {
            val name = DownloadEngine.sanitizeFileName(task.request?.title ?: task.title)
            if (name in busyWorkNames()) return@runCatching
            File(workRoot(), name).takeIf { it.exists() }?.deleteRecursively()
            partFiles(name).forEach { it.delete() }
        }
    }

    /** 清理下载缓存（临时分片、封装中间文件与直链断点），保留进行中任务与已完成的输出文件 */
    fun clearDownloadCache(): Long {
        var freed = 0L
        val busy = busyWorkNames()
        val workRootDir = workRoot()
        runCatching {
            // 当前工作目录：仅清理非活跃任务的分片目录与 .part 断点
            workRootDir.listFiles()?.forEach { entry ->
                val isBusy = if (entry.name.startsWith("direct_")) {
                    busy.any { entry.name.startsWith("direct_$it.") }
                } else {
                    entry.name in busy
                }
                if (isBusy) return@forEach
                freed += entry.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
                entry.deleteRecursively()
            }
            // 输出目录中的直链断点（新位置）：只清理非活跃任务的 .part
            currentOutputDirOrNull()?.listFiles()?.forEach { f ->
                if (f.isFile && isBusyPart(f.name, busy)) return@forEach
                if (f.isFile && f.name.startsWith("direct_") && f.name.endsWith(".part")) {
                    freed += f.length()
                    f.delete()
                }
            }
            // 旧版遗留在工作根目录与 cacheDir/download 的条目
            listOf(workDir(), File(appContext.cacheDir, "download")).forEach { root ->
                if (!root.exists()) return@forEach
                root.listFiles()?.forEach { entry ->
                    if (entry.name == "download_work") return@forEach
                    freed += entry.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
                    entry.deleteRecursively()
                }
            }
            appContext.cacheDir.listFiles()?.forEach { f ->
                if (f.isFile && (f.name.startsWith("video_") || f.name.startsWith("audio_") || f.name.startsWith("preview_import"))) {
                    freed += f.length()
                    f.delete()
                }
            }
        }
        return freed
    }

    /** 使用系统播放器播放已下载文件 */
    fun openFile(context: Context, file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val mime = mimeOf(file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "没有可播放该文件的应用", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * 唤起系统「打开方式 / 分享」面板：高版本 Android 不允许应用直接跳转到任意文件夹，
     * 这里改为把文件交给用户自选的应用（系统文件管理、MT 管理器、第三方播放器等）。
     */
    fun shareFile(context: Context, file: File, chooserTitle: String = "打开方式") {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val mime = mimeOf(file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }.onFailure {
            Toast.makeText(context, "无法唤起打开方式，文件位置：${file.absolutePath}", Toast.LENGTH_LONG).show()
        }
    }

    /** 合并页完成后分享成品文件 */
    fun share(context: Context, file: File) = shareFile(context, file, "分享文件")

    /** 本地视频 + 本地音频合并为 MP4（视频轨直拷，音频非 AAC 时先转码为 AAC） */
    fun mergeLocal(videoUri: Uri, audioUri: Uri, outputName: String, outputDir: File) {
        if (_mergeState.value.running) return
        val name = DownloadEngine.sanitizeFileName(outputName.ifBlank { "merged" })
        val out = File(outputDir, "$name.mp4")
        _mergeState.value = MergeState(running = true, message = "准备音视频文件")
        scope.launch {
            try {
                val (video, audio) = withContext(Dispatchers.IO) {
                    copyToCache(videoUri, "video") to copyToCache(audioUri, "audio")
                }
                if (video == null || audio == null) {
                    _mergeState.value = MergeState(error = "无法读取所选文件，请重新选择")
                    return@launch
                }
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        LocalMediaMerger.merge(
                            context = appContext,
                            videoFile = video,
                            audioFile = audio,
                            output = out,
                            cacheDir = appContext.cacheDir,
                            onStage = { stage ->
                                _mergeState.value = MergeState(running = true, message = stage)
                            },
                        )
                    }
                }
                video.delete()
                audio.delete()
                _mergeState.value = result.fold(
                    onSuccess = { MergeState(output = it, message = "合并完成：${it.name}") },
                    onFailure = { MergeState(error = it.message ?: "合并失败") },
                )
            } catch (e: CancellationException) {
                _mergeState.value = MergeState(error = "已取消合并")
            } catch (e: Exception) {
                _mergeState.value = MergeState(error = e.message ?: "合并失败")
            }
        }
    }

    fun resetMerge() {
        _mergeState.value = MergeState()
    }

    private fun copyToCache(uri: Uri, prefix: String): File? = runCatching {
        val ext = queryExtension(uri) ?: "bin"
        val target = File(appContext.cacheDir, "${prefix}_${System.currentTimeMillis()}.$ext")
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { output -> input.copyTo(output, 64 * 1024) }
        } ?: return null
        target
    }.getOrNull()

    private fun mimeOf(file: File): String = when (file.extension.lowercase()) {
        "mp4", "m4v" -> "video/mp4"
        "mov" -> "video/quicktime"
        "webm" -> "video/webm"
        "m4a" -> "audio/mp4"
        "mp3" -> "audio/mpeg"
        "m3u8" -> "application/vnd.apple.mpegurl"
        else -> "*/*"
    }

    /** 可由系统播放器直接打开的文件扩展名 */
    fun isPlayableFile(file: File): Boolean =
        file.extension.lowercase() in setOf("mp4", "m4a", "m4v", "mov", "webm", "mp3")

    private fun queryExtension(uri: Uri): String? {
        val name = uri.lastPathSegment ?: return null
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext.takeIf { it.length in 2..5 && it.all { c -> c.isLetterOrDigit() } }
    }
}
