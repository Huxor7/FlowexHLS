package com.makise.xixia.core

import android.content.Context
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import com.makise.xixia.data.DownloadEngine
import com.makise.xixia.data.DownloadForegroundService
import com.makise.xixia.data.DownloadMode
import com.makise.xixia.data.DownloadRequest
import com.makise.xixia.data.DownloadRequestSerializer
import com.makise.xixia.data.DownloadTask
import com.makise.xixia.data.Progress
import com.makise.xixia.data.ProgressMeasure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CoreSerializationAndDiagnosticsTest {

    @Test
    fun downloadRequestSerializerRoundTripsAllFields() {
        val request = DownloadRequest(
            url = "https://example.com/video.mp4?sign=secret",
            title = "测试视频",
            variantIndex = 2,
            audioIndex = 1,
            autoMerge = false,
            mode = DownloadMode.VIDEO_ONLY,
            concurrency = 8,
            outputDir = File("/tmp/out"),
            cleanupSegments = false,
            sourceText = "#EXTM3U",
            baseUrl = "https://example.com/",
            variantUrl = "https://example.com/v.m3u8",
            audioUrl = "https://example.com/a.m3u8",
            tempDir = File("/tmp/work"),
            directMedia = true,
            directMediaExt = "webm",
            liveStream = true,
        )
        val restored = DownloadRequestSerializer.fromJson(DownloadRequestSerializer.toJson(request))!!
        assertEquals(request.url, restored.url)
        assertEquals(request.title, restored.title)
        assertEquals(request.variantIndex, restored.variantIndex)
        assertEquals(request.audioIndex, restored.audioIndex)
        assertEquals(request.autoMerge, restored.autoMerge)
        assertEquals(request.mode, restored.mode)
        assertEquals(request.concurrency, restored.concurrency)
        assertEquals(request.outputDir, restored.outputDir)
        assertEquals(request.cleanupSegments, restored.cleanupSegments)
        assertEquals(request.sourceText, restored.sourceText)
        assertEquals(request.baseUrl, restored.baseUrl)
        assertEquals(request.variantUrl, restored.variantUrl)
        assertEquals(request.audioUrl, restored.audioUrl)
        assertEquals(request.tempDir, restored.tempDir)
        assertTrue(restored.directMedia)
        assertEquals("webm", restored.directMediaExt)
        assertTrue(restored.liveStream)
        assertNull(DownloadRequestSerializer.fromJson(null))
    }

    @Test
    fun settingsBackupRoundTripsAndRejectsForeignFile() {
        val settings = AppSettings(
            themeMode = ThemeMode.AMOLED,
            maxConcurrentTasks = 5,
            concurrency = 12,
            externalEntryMode = ExternalEntryMode.ALL,
            usePublicDir = true,
            ui = UiDesign.DEFAULT.copy(uiScale = 1.15f, dockSplitIcons = true, dockSplitIconSize = 64f),
        )
        val restored = SettingsBackup.deserialize(SettingsBackup.serialize(settings))!!
        assertEquals(ThemeMode.AMOLED, restored.themeMode)
        assertEquals(5, restored.maxConcurrentTasks)
        assertEquals(12, restored.concurrency)
        assertEquals(ExternalEntryMode.ALL, restored.externalEntryMode)
        assertTrue(restored.usePublicDir)
        assertEquals(1.15f, restored.ui.uiScale)
        assertTrue(restored.ui.dockSplitIcons)
        assertEquals(64f, restored.ui.dockSplitIconSize)

        assertNull(SettingsBackup.deserialize("""{"app":"OtherApp","schema":1}"""))
        assertNull(SettingsBackup.deserialize("""{"app":"XixiaM3U8","schema":99}"""))
        assertNull(SettingsBackup.deserialize("not json"))
    }

    @Test
    fun diagnosticLogRedactsSecretsAndUserPaths() {
        val input = "https://a.com/v.m3u8?token=abcdef123&sign=xyz&title=Movie " +
            "Bearer eyJhbGciOiJIUzI1NiJ9 /Users/alice/Movies/video.mp4 /home/bob/out.mp4"
        val out = DiagnosticLog.redact(input)
        assertFalse(out.contains("abcdef123"))
        assertFalse(out.contains("xyz"))
        assertFalse(out.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertFalse(out.contains("alice"))
        assertFalse(out.contains("bob"))
        assertTrue(out.contains("title=Movie"))
        assertTrue(out.contains("[已隐藏]"))
    }

    @Test
    fun notificationTextHandlesMultiTaskAndByteProgress() {
        val a = DownloadTask(
            id = "a", title = "A", url = "",
            progress = Progress(Progress.Stage.DOWNLOADING, 512, 1024, "下载文件", 512L, 1024L, 2_000_000L, ProgressMeasure.BYTES),
        )
        val b = DownloadTask(
            id = "b", title = "B", url = "",
            progress = Progress(Progress.Stage.DOWNLOADING, 25, 100, "下载分片", 25, 100, 1_000_000L),
        )
        assertTrue(DownloadForegroundService.taskText(a).contains("512 B"))
        assertTrue(DownloadForegroundService.taskText(a).contains("1.9 MB/s"))
        assertTrue(DownloadForegroundService.taskText(b).contains("25/100 分片"))
        val summary = DownloadForegroundService.summaryText(listOf(a, b))
        assertTrue(summary.contains("2 个下载中"))
        assertTrue(summary.contains("2.9 MB/s"))
    }

    @Test
    fun crashLogPersistsLocallyRedactedAndCapsRecords() {
        val context: Context = RuntimeEnvironment.getApplication()
        DiagnosticLog.install(context)
        DiagnosticLog.clear()
        repeat(5) { i ->
            DiagnosticLog.persistCrash(
                "main: crash-$i at https://a.com/v.m3u8?token=secret$i\njava.lang.RuntimeException: boom$i",
            )
        }
        val file = File(context.filesDir, "crashes.log")
        assertTrue(file.exists())
        val text = file.readText()
        assertFalse(text.contains("secret"))
        assertFalse(text.contains("crash-0"))
        assertTrue(text.contains("crash-4"))
        assertEquals(3, text.split("=== ").filter { it.isNotBlank() }.size)
        assertTrue(DiagnosticLog.snapshot(context, AppSettings()).contains("最近崩溃"))
        DiagnosticLog.clear()
        assertFalse(file.exists())
    }

    @Test
    fun settingsBackupPreserves64Threads() {
        val original = AppSettings(concurrency = 64, maxConcurrentTasks = 5, cleanupSegments = false)
        val restored = SettingsBackup.deserialize(SettingsBackup.serialize(original))
        assertEquals(64, restored?.concurrency)
        assertEquals(5, restored?.maxConcurrentTasks)
        assertFalse(restored!!.cleanupSegments)

        val overflow = original.copy(concurrency = 999)
        assertEquals(64, SettingsBackup.deserialize(SettingsBackup.serialize(overflow))?.concurrency)
    }

    @Test
    fun downloadRequestSerializerSupports64Threads() {
        val req = DownloadRequest(
            url = "https://example.com/index.m3u8",
            title = "64 线程",
            concurrency = 64,
            outputDir = File("/tmp/out"),
        )
        assertEquals(64, DownloadRequestSerializer.fromJson(DownloadRequestSerializer.toJson(req))?.concurrency)
        val overflow = req.copy(concurrency = 999)
        assertEquals(64, DownloadRequestSerializer.fromJson(DownloadRequestSerializer.toJson(overflow))?.concurrency)
    }

    @Test
    fun defaultClientAllows64ConcurrentRequestsPerHost() {
        val dispatcher = DownloadEngine.defaultClient().dispatcher
        assertTrue(dispatcher.maxRequests >= 64)
        assertTrue(dispatcher.maxRequestsPerHost >= 64)
    }

    @Test
    fun parseHistoryStoreDeletesSingleEntry() = runBlocking {
        val store = ParseHistoryStore(RuntimeEnvironment.getApplication())
        store.clear()
        store.record("https://a.example/1.m3u8", "A")
        store.record("https://b.example/2.m3u8", "B")
        store.record("https://c.example/3.m3u8", "C")

        store.delete("https://b.example/2.m3u8")
        val remaining = store.history.first()
        assertEquals(listOf("https://c.example/3.m3u8", "https://a.example/1.m3u8"), remaining.map { it.url })
    }

    @Test
    fun parseHistoryStoreDeletesSelectedEntries() = runBlocking {
        val store = ParseHistoryStore(RuntimeEnvironment.getApplication())
        store.clear()
        store.record("https://a.example/1.m3u8", "A")
        store.record("https://b.example/2.m3u8", "B")
        store.record("https://c.example/3.m3u8", "C")

        store.delete(setOf("https://c.example/3.m3u8", "https://a.example/1.m3u8"))
        assertEquals(listOf("https://b.example/2.m3u8"), store.history.first().map { it.url })

        store.delete(emptySet())
        assertEquals(1, store.history.first().size)
    }

    @Test
    fun parseHistoryStoreClearsAllEntries() = runBlocking {
        val store = ParseHistoryStore(RuntimeEnvironment.getApplication())
        store.record("https://a.example/1.m3u8", "A")
        store.record("https://b.example/2.m3u8", "B")
        assertTrue(store.history.first().isNotEmpty())

        store.clear()
        assertTrue(store.history.first().isEmpty())
    }
}
