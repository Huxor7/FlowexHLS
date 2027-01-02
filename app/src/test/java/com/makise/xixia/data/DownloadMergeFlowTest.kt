package com.makise.xixia.data

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * 端到端验证下载 → 分片拼接 → Media3 封装 MP4 的完整链路（Media3 需要 Robolectric 提供 Android 运行时）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DownloadMergeFlowTest {

    private lateinit var server: HttpServer
    private var port = 0
    private val executor = Executors.newCachedThreadPool()

    @Volatile
    private var failSecondSegment = true
    private val videoPlaylistHits = AtomicInteger(0)

    private fun fixture(name: String): File =
        File(requireNotNull(javaClass.classLoader?.getResource("fixtures/$name")) { "缺少测试素材 $name" }.toURI())

    private fun HttpExchange.respond(text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        responseHeaders.add("Content-Type", "application/vnd.apple.mpegurl")
        sendResponseHeaders(200, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
    }

    private fun HttpExchange.respondBytes(bytes: ByteArray) {
        sendResponseHeaders(200, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
    }

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = executor
        port = server.address.port

        val videoBytes = fixture("video.ts").readBytes()
        // 按 188 字节 TS 包边界切成两段
        val splitAt = ((videoBytes.size / 2) / 188) * 188
        val audioBytes = fixture("audio.ts").readBytes()

        server.createContext("/hls/master.m3u8") { ex ->
            ex.respond(
                """
                #EXTM3U
                #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",NAME="Master",DEFAULT=YES,AUTOSELECT=YES,URI="audio/index.m3u8"
                #EXT-X-STREAM-INF:BANDWIDTH=500000,RESOLUTION=160x120,AUDIO="aud"
                video/index.m3u8
                """.trimIndent()
            )
        }
        server.createContext("/hls/video/index.m3u8") { ex ->
            ex.respond(
                """
                #EXTM3U
                #EXT-X-VERSION:3
                #EXT-X-TARGETDURATION:2
                #EXTINF:1.0,
                seg0.ts
                #EXTINF:1.0,
                seg1.ts
                #EXT-X-ENDLIST
                """.trimIndent()
            )
        }
        server.createContext("/hls/video/seg0.ts") { ex -> ex.respondBytes(videoBytes.copyOfRange(0, splitAt)) }
        server.createContext("/hls/video/seg1.ts") { ex -> ex.respondBytes(videoBytes.copyOfRange(splitAt, videoBytes.size)) }
        server.createContext("/hls/audio/index.m3u8") { ex ->
            ex.respond(
                """
                #EXTM3U
                #EXT-X-VERSION:3
                #EXT-X-TARGETDURATION:2
                #EXTINF:2.0,
                seg0.ts
                #EXT-X-ENDLIST
                """.trimIndent()
            )
        }
        server.createContext("/hls/audio/seg0.ts") { ex -> ex.respondBytes(audioBytes) }
        val sampleBytes = fixture("sample_seg.ts").readBytes()
        server.createContext("/mixed/index.m3u8") { ex ->
            ex.respond(
                """
                #EXTM3U
                #EXT-X-VERSION:3
                #EXT-X-TARGETDURATION:5
                #EXTINF:5.0,
                seg.ts
                #EXT-X-ENDLIST
                """.trimIndent()
            )
        }
        server.createContext("/mixed/seg.ts") { ex -> ex.respondBytes(sampleBytes) }
        // 两段式播放列表：seg1 先失败后成功，用于验证失败后保留断点、恢复后只补下缺失分片
        server.createContext("/retry/index.m3u8") { ex ->
            ex.respond(
                """
                #EXTM3U
                #EXT-X-VERSION:3
                #EXT-X-TARGETDURATION:5
                #EXTINF:5.0,
                seg0.ts
                #EXTINF:5.0,
                seg1.ts
                #EXT-X-ENDLIST
                """.trimIndent()
            )
        }
        server.createContext("/retry/seg0.ts") { ex -> ex.respondBytes(sampleBytes) }
        server.createContext("/retry/seg1.ts") { ex ->
            if (failSecondSegment) {
                ex.sendResponseHeaders(404, -1)
                ex.close()
            } else {
                ex.respondBytes(sampleBytes)
            }
        }
        // 慢响应分片：用于验证按任务取消能立即中断阻塞中的网络请求
        server.createContext("/slow/index.m3u8") { ex ->
            ex.respond(
                """
                #EXTM3U
                #EXT-X-VERSION:3
                #EXT-X-TARGETDURATION:5
                #EXTINF:5.0,
                seg0.ts
                #EXT-X-ENDLIST
                """.trimIndent()
            )
        }
        server.createContext("/slow/seg0.ts") { ex ->
            try {
                Thread.sleep(6000)
                ex.respondBytes(sampleBytes)
            } catch (_: InterruptedException) {
                ex.close()
            }
        }
        // 慢响应媒体列表：用于验证共享 Dispatcher 时不同引擎的取消互不影响
        server.createContext("/slow/playlist.m3u8") { ex ->
            try {
                Thread.sleep(2500)
                ex.respond(
                    """
                    #EXTM3U
                    #EXT-X-VERSION:3
                    #EXT-X-TARGETDURATION:5
                    #EXTINF:5.0,
                    seg0.ts
                    #EXT-X-ENDLIST
                    """.trimIndent()
                )
            } catch (_: InterruptedException) {
                ex.close()
            }
        }
        // 主列表的视频子列表 404：用于验证「仅音频 + 独立音轨」不会请求视频流
        videoPlaylistHits.set(0)
        server.createContext("/audioonly/master.m3u8") { ex ->
            ex.respond(
                """
                #EXTM3U
                #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",NAME="Only",DEFAULT=YES,AUTOSELECT=YES,URI="audio/index.m3u8"
                #EXT-X-STREAM-INF:BANDWIDTH=500000,AUDIO="aud"
                video/missing.m3u8
                """.trimIndent()
            )
        }
        server.createContext("/audioonly/video/missing.m3u8") { ex ->
            videoPlaylistHits.incrementAndGet()
            ex.sendResponseHeaders(404, -1)
            ex.close()
        }
        server.createContext("/audioonly/audio/index.m3u8") { ex ->
            ex.respond(
                """
                #EXTM3U
                #EXT-X-VERSION:3
                #EXT-X-TARGETDURATION:2
                #EXTINF:2.0,
                seg0.ts
                #EXT-X-ENDLIST
                """.trimIndent()
            )
        }
        server.createContext("/audioonly/audio/seg0.ts") { ex -> ex.respondBytes(audioBytes) }
        server.start()
    }

    @After
    fun tearDown() {
        executor.shutdownNow()
        server.stop(0)
    }

    private fun runDownload(
        title: String,
        mode: DownloadMode,
        baseName: String,
    ): File {
        val base = File(System.getProperty("java.io.tmpdir"), "xixia_mode_${System.currentTimeMillis()}_$title")
        val outDir = File(base, "out").apply { mkdirs() }
        val workDir = File(base, "work").apply { mkdirs() }
        return try {
            val engine = DownloadEngine()
            val outcome = kotlinx.coroutines.runBlocking {
                engine.download(
                    DownloadRequest(
                        url = "http://127.0.0.1:$port/mixed/index.m3u8",
                        title = title,
                        autoMerge = true,
                        mode = mode,
                        concurrency = 2,
                        outputDir = outDir,
                        tempDir = workDir,
                    )
                ) {}
            }
            assertTrue("应生成 $baseName", outcome.outputFile.name == "$baseName")
            assertFalse("输出目录不应残留中间文件", outDir.listFiles().orEmpty().any { it.name != "$baseName" })
            assertFalse("临时目录应清理", File(workDir, title).exists())
            val copy = File(System.getProperty("java.io.tmpdir"), "result_${System.nanoTime()}_$baseName")
            outcome.outputFile.copyTo(copy, overwrite = true)
            base.deleteRecursively()
            copy
        } catch (e: Throwable) {
            base.deleteRecursively()
            throw e
        }
    }

    @Test
    fun singleMixedPlaylistKeepsBothVideoAndAudio() {
        val out = runDownload("mixed_both", DownloadMode.BOTH, "mixed_both.mp4")
        val latin = String(out.readBytes(), Charsets.ISO_8859_1)
        assertTrue("混流单文件应包含视频轨", latin.contains("avc1"))
        assertTrue("混流单文件应包含音频轨", latin.contains("mp4a"))
        out.delete()
    }

    @Test
    fun audioOnlyModeProducesM4aWithoutVideo() {
        val out = runDownload("mixed_audio", DownloadMode.AUDIO_ONLY, "mixed_audio.m4a")
        val latin = String(out.readBytes(), Charsets.ISO_8859_1)
        assertTrue("仅音频应包含音频轨", latin.contains("mp4a"))
        assertFalse("仅音频不应包含视频轨", latin.contains("avc1"))
        out.delete()
    }

    @Test
    fun videoOnlyModeProducesMp4WithoutAudio() {
        val out = runDownload("mixed_video", DownloadMode.VIDEO_ONLY, "mixed_video.mp4")
        val latin = String(out.readBytes(), Charsets.ISO_8859_1)
        assertTrue("仅视频应包含视频轨", latin.contains("avc1"))
        assertFalse("仅视频不应包含音频轨", latin.contains("mp4a"))
        out.delete()
    }

    @Test
    fun failedDownloadKeepsSegmentsForResumeAndResumes() = runBlocking {
        failSecondSegment = true
        val base = File(System.getProperty("java.io.tmpdir"), "xixia_resume_${System.currentTimeMillis()}")
        val outDir = File(base, "out").apply { mkdirs() }
        val workDir = File(base, "work").apply { mkdirs() }
        val engine = DownloadEngine()
        val request = DownloadRequest(
            url = "http://127.0.0.1:$port/retry/index.m3u8",
            title = "resume_demo",
            autoMerge = true,
            concurrency = 2,
            outputDir = outDir,
            tempDir = workDir,
        )

        val failed = runCatching { engine.download(request) {} }
        assertTrue("首次下载应因 seg1 404 失败", failed.isFailure)
        val taskDir = File(workDir, "resume_demo")
        assertTrue("失败后应保留分片目录供继续下载", taskDir.exists())
        assertTrue("已下载的 seg0 应保留", File(taskDir, "video/seg_0000.ts").exists())
        assertFalse("失败后不应生成成品 MP4", File(outDir, "resume_demo.mp4").exists())

        failSecondSegment = false
        val outcome = engine.download(request) {}
        assertTrue("恢复后应成功生成 MP4", outcome.outputFile.exists())
        assertFalse("成功后按默认开关清理分片目录", taskDir.exists())
        base.deleteRecursively()
        Unit
    }

    @Test
    fun cancelTaskInterruptsBlockingRequestImmediately() = runBlocking {
        val base = File(System.getProperty("java.io.tmpdir"), "xixia_cancel_${System.currentTimeMillis()}")
        val outDir = File(base, "out").apply { mkdirs() }
        val workDir = File(base, "work").apply { mkdirs() }
        val engine = DownloadEngine()
        val taskId = "cancel-${System.nanoTime()}"
        val request = DownloadRequest(
            url = "http://127.0.0.1:$port/slow/index.m3u8",
            title = "slow_demo",
            autoMerge = true,
            concurrency = 2,
            outputDir = outDir,
            tempDir = workDir,
            taskId = taskId,
        )

        val job = async(Dispatchers.IO) { runCatching { engine.download(request) {} } }
        delay(400)
        val cancelAt = System.currentTimeMillis()
        engine.cancelTask(taskId)
        val result = withTimeout(3000) { job.await() }
        val elapsed = System.currentTimeMillis() - cancelAt

        assertTrue("取消应立即生效，实际等待 ${elapsed}ms", elapsed < 1500)
        assertTrue("应识别为取消而非普通失败", result.exceptionOrNull() is CancellationException)
        base.deleteRecursively()
        Unit
    }

    @Test
    fun cancelAllOnlyAffectsOwnEngineRequests() = runBlocking {
        val url = "http://127.0.0.1:$port/slow/playlist.m3u8"
        val engineA = DownloadEngine()
        val engineB = DownloadEngine()
        val jobA = async(Dispatchers.IO) { runCatching { engineA.resolve(url, "A") } }
        val jobB = async(Dispatchers.IO) { runCatching { engineB.resolve(url, "B") } }
        delay(500)
        val cancelAt = System.currentTimeMillis()
        engineA.cancelAll()
        val resultA = withTimeout(3000) { jobA.await() }
        val elapsed = System.currentTimeMillis() - cancelAt
        val resultB = withTimeout(8000) { jobB.await() }

        assertTrue("引擎 A 的请求应被取消", resultA.isFailure)
        assertTrue("取消应立即生效，实际等待 ${elapsed}ms", elapsed < 1500)
        assertTrue(
            "引擎 B 的请求不应被共享 Dispatcher 的取消误伤：${resultB.exceptionOrNull()}",
            resultB.isSuccess,
        )
        Unit
    }

    @Test
    fun audioOnlyWithAudioTrackSkipsVideoPlaylistRequest() = runBlocking {
        val base = File(System.getProperty("java.io.tmpdir"), "xixia_aonly_${System.currentTimeMillis()}")
        val outDir = File(base, "out").apply { mkdirs() }
        val workDir = File(base, "work").apply { mkdirs() }
        val engine = DownloadEngine()
        val outcome = engine.download(
            DownloadRequest(
                url = "http://127.0.0.1:$port/audioonly/master.m3u8",
                title = "audio_only_demo",
                autoMerge = true,
                mode = DownloadMode.AUDIO_ONLY,
                concurrency = 2,
                outputDir = outDir,
                tempDir = workDir,
                audioUrl = "http://127.0.0.1:$port/audioonly/audio/index.m3u8",
                variantUrl = null,
            )
        ) {}

        assertEquals("仅音频不应请求视频子列表", 0, videoPlaylistHits.get())
        assertEquals("audio_only_demo.m4a", outcome.outputFile.name)
        val latin = String(outcome.outputFile.readBytes(), Charsets.ISO_8859_1)
        assertTrue("仅音频应包含音频轨", latin.contains("mp4a"))
        assertFalse("仅音频不应包含视频轨", latin.contains("avc1"))
        base.deleteRecursively()
        Unit
    }

    @Test
    fun noMergeLocalPlaylistPointsToExistingMediaPlaylist() = runBlocking {
        val base = File(System.getProperty("java.io.tmpdir"), "xixia_nomerge_${System.currentTimeMillis()}")
        val outDir = File(base, "out").apply { mkdirs() }
        val workDir = File(base, "work").apply { mkdirs() }
        val engine = DownloadEngine()
        val outcome = engine.download(
            DownloadRequest(
                url = "http://127.0.0.1:$port/mixed/index.m3u8",
                title = "no_merge",
                autoMerge = false,
                concurrency = 2,
                outputDir = outDir,
                tempDir = workDir,
                cleanupSegments = false,
            )
        ) {}

        assertEquals("no_merge.m3u8", outcome.outputFile.name)
        val mediaLine = outcome.outputFile.readLines()
            .map { it.trim() }
            .first { it.isNotEmpty() && !it.startsWith("#") }
        assertEquals("no_merge/video/playlist.m3u8", mediaLine)
        assertTrue("m3u8 引用的媒体播放列表应真实存在", File(outDir, mediaLine).exists())
        base.deleteRecursively()
        Unit
    }

    @Test
    fun downloadSeparateTracksAutoMergesToMp4() = runBlocking {
        val base = File(System.getProperty("java.io.tmpdir"), "xixia_merge_${System.currentTimeMillis()}")
        val outDir = File(base, "out").apply { mkdirs() }
        val workDir = File(base, "work").apply { mkdirs() }
        val engine = DownloadEngine()
        val master = "http://127.0.0.1:$port/hls/master.m3u8"
        val resolved = engine.resolve(master)
        assertTrue(resolved.variants.isNotEmpty())
        assertTrue(resolved.audios.isNotEmpty())

        val outcome = engine.download(
            DownloadRequest(
                url = master,
                title = "e2e_demo",
                variantIndex = 0,
                audioIndex = 0,
                autoMerge = true,
                concurrency = 2,
                outputDir = outDir,
                cleanupSegments = true,
                variantUrl = resolved.variants[0].uri,
                audioUrl = resolved.audios[0].uri,
                tempDir = workDir,
            )
        ) {}

        assertTrue(outcome.isMp4)
        assertTrue(outcome.outputFile.exists())
        assertTrue("输出 MP4 过小：${outcome.outputFile.length()}", outcome.outputFile.length() > 10_000)
        val bytes = outcome.outputFile.readBytes()
        val latin = String(bytes, Charsets.ISO_8859_1)
        assertTrue("缺少 ftyp", latin.startsWith("\u0000\u0000\u0000", 0) && latin.substring(4, 8) == "ftyp")
        assertTrue("缺少 moov", latin.contains("moov"))
        assertTrue("缺少 mdat", latin.contains("mdat"))
        assertTrue("缺少 H.264 轨", latin.contains("avc1"))
        assertTrue("缺少 AAC 轨", latin.contains("mp4a"))
        val leftovers = outDir.listFiles().orEmpty().filterNot { it.name == "e2e_demo.mp4" }.map { it.name }
        assertTrue("输出目录不应出现分片或音视频中间产物：$leftovers", leftovers.isEmpty())
        assertFalse("临时工作目录应被清理", File(workDir, "e2e_demo").exists())
        base.deleteRecursively()
        Unit
    }
}
