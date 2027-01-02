package com.makise.xixia.data

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

/** 直接视频探测、Range 断点续传与直播流标记测试 */
class DirectMediaAndResumeTest {

    private lateinit var server: HttpServer
    private var port = 0
    private val requestCount = AtomicInteger(0)
    private val requestedRanges = java.util.concurrent.CopyOnWriteArrayList<String>()
    private val videoBytes = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ".toByteArray()

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        port = server.address.port
        server.createContext("/video/movie.mp4") { ex -> handleRange(ex, videoBytes, "video/mp4") }
        server.createContext("/video/named.mp4") { ex -> handleRange(ex, videoBytes, "video/mp4") }
        server.createContext("/live/index.m3u8") { ex ->
            val body = """
                #EXTM3U
                #EXT-X-TARGETDURATION:6
                #EXTINF:5.0,
                seg0.ts
            """.trimIndent().toByteArray()
            ex.responseHeaders.add("Content-Type", "application/vnd.apple.mpegurl")
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }
        registerMasterContexts()
        server.start()
    }

    private fun respond(ex: HttpExchange, body: ByteArray, type: String) {
        ex.responseHeaders.add("Content-Type", type)
        ex.sendResponseHeaders(200, body.size.toLong())
        ex.responseBody.use { it.write(body) }
    }

    private fun registerMasterContexts() {
        server.createContext("/master/playlist.m3u8") { ex ->
            respond(
                ex,
                """
                #EXTM3U
                #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360
                360p.m3u8
                #EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1280x720
                720p.m3u8
                """.trimIndent().toByteArray(),
                "application/vnd.apple.mpegurl",
            )
        }
        server.createContext("/master/360p.m3u8") { ex ->
            respond(
                ex,
                """
                #EXTM3U
                #EXT-X-TARGETDURATION:4
                #EXTINF:4.0,
                seg.ts
                #EXT-X-ENDLIST
                """.trimIndent().toByteArray(),
                "application/vnd.apple.mpegurl",
            )
        }
        server.createContext("/master/720p.m3u8") { ex ->
            respond(
                ex,
                """
                #EXTM3U
                #EXT-X-TARGETDURATION:4
                #EXTINF:4.0,
                seg.ts
                """.trimIndent().toByteArray(),
                "application/vnd.apple.mpegurl",
            )
        }
    }

    private fun handleRange(ex: HttpExchange, bytes: ByteArray, type: String) {
        requestCount.incrementAndGet()
        ex.requestHeaders.getFirst("Range")?.let { requestedRanges += it }
        ex.responseHeaders.add("Content-Type", type)
        ex.responseHeaders.add("Accept-Ranges", "bytes")
        val range = ex.requestHeaders.getFirst("Range")
        if (range != null && range.startsWith("bytes=")) {
            val start = range.substringAfter('=').substringBefore('-').toIntOrNull() ?: 0
            val from = start.coerceIn(0, bytes.size)
            val chunk = bytes.copyOfRange(from, bytes.size)
            ex.responseHeaders.add("Content-Range", "bytes $from-${bytes.size - 1}/${bytes.size}")
            ex.sendResponseHeaders(206, chunk.size.toLong())
            ex.responseBody.use { it.write(chunk) }
        } else {
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
    }

    @After
    fun tearDown() = server.stop(0)

    @Test
    fun detectorClassifiesExtensionsAndContentTypes() {
        assertEquals("mp4", DirectMediaDetector.extensionOf("https://a.com/x/trailer.MP4?token=1"))
        assertEquals("webm", DirectMediaDetector.extensionOf("https://a.com/clip.webm"))
        assertEquals(null, DirectMediaDetector.extensionOf("https://a.com/index.m3u8"))
        assertTrue(DirectMediaDetector.isDirectMediaContentType("video/mp4; charset=binary"))
        assertTrue(DirectMediaDetector.isDirectMediaContentType("video/webm"))
        assertFalse(DirectMediaDetector.isDirectMediaContentType("application/vnd.apple.mpegurl"))
        assertFalse(DirectMediaDetector.isDirectMediaContentType("text/html"))
        assertEquals("mp4", DirectMediaDetector.extensionOfContentType("video/mp4"))
        assertEquals("webm", DirectMediaDetector.extensionOfContentType("video/webm"))
        assertEquals("mov", DirectMediaDetector.extensionOfContentType("video/quicktime"))
    }

    @Test
    fun detectorExtractsTitleFromUrl() {
        assertEquals("我的世界", DirectMediaDetector.titleFromUrl("https://a.com/v.mp4?title=%E6%88%91%E7%9A%84%E4%B8%96%E7%95%8C"))
        assertEquals("trailer", DirectMediaDetector.titleFromUrl("https://a.com/path/trailer.mp4?sign=abc"))
    }

    @Test
    fun resolveRecognizesDirectVideoAndUsesExternalTitle() = runBlocking {
        val resolved = DownloadEngine().resolve("http://127.0.0.1:$port/video/movie.mp4", hintTitle = "浏览器标题")
        assertTrue(resolved.isDirectVideo)
        assertFalse(resolved.isLive)
        assertEquals("浏览器标题", resolved.title)
        assertEquals(videoBytes.size.toLong(), resolved.contentLength)
        assertEquals("mp4", resolved.directMediaExt)
        assertEquals("video/mp4", resolved.mediaType)
        // Range 0-0 探测只应发生一次，不应把整段视频读进内存
        assertEquals(1, requestCount.get())
    }

    @Test
    fun resolveDirectVideoFallsBackToQueryTitle() = runBlocking {
        val resolved = DownloadEngine().resolve("http://127.0.0.1:$port/video/named.mp4?title=沙盒录像")
        assertTrue(resolved.isDirectVideo)
        assertEquals("沙盒录像", resolved.title)
    }

    @Test
    fun downloadDirectFileResumesFromPartialFile() {
        runBlocking {
        val root = File(System.getProperty("java.io.tmpdir"), "flowex_direct_test_${System.nanoTime()}")
        val outDir = File(root, "out")
        val workDir = File(root, "work")
        outDir.mkdirs()
        workDir.mkdirs()
        val prefix = videoBytes.copyOfRange(0, 10)
        File(workDir, "direct_resume.mp4.part").writeBytes(prefix)

        val seen = mutableListOf<Progress>()
        val outcome = DownloadEngine().download(
            DownloadRequest(
                url = "http://127.0.0.1:$port/video/movie.mp4",
                title = "resume",
                outputDir = outDir,
                tempDir = workDir,
                directMedia = true,
                directMediaExt = "mp4",
            ),
            onProgress = { seen += it },
        )

        assertEquals("resume.mp4", outcome.outputFile.name)
        assertTrue(outcome.isMp4)
        assertEquals(videoBytes.toList(), outcome.outputFile.readBytes().toList())
        assertFalse(File(workDir, "direct_resume.mp4.part").exists())
        assertTrue(seen.any { it.stage == Progress.Stage.DOWNLOADING && it.measure == ProgressMeasure.BYTES })
        assertTrue(seen.any { it.stage == Progress.Stage.DONE })
        root.deleteRecursively()
        }
    }

    @Test
    fun livePlaylistWithoutEndListIsFlagged() = runBlocking {
        val resolved = DownloadEngine().resolve("http://127.0.0.1:$port/live/index.m3u8")
        assertTrue(resolved.isLive)
        assertFalse(resolved.isDirectVideo)
        val vod = DownloadEngine().resolveText(
            """
            #EXTM3U
            #EXT-X-TARGETDURATION:6
            #EXTINF:5.0,
            seg0.ts
            #EXT-X-ENDLIST
            """.trimIndent(),
            "http://127.0.0.1:$port/live/index.m3u8",
            "点播",
        )
        assertFalse(vod.isLive)
    }

    @Test
    fun liveDetectionChecksAllVariants() = runBlocking {
        val resolved = DownloadEngine().resolve("http://127.0.0.1:$port/master/playlist.m3u8")
        assertEquals(2, resolved.variants.size)
        assertTrue("首个清晰度为点播、后续清晰度为直播时也应判定为直播", resolved.isLive)
    }

    @Test
    fun directPartIsStoredInOutputDirAndResumesFromThere() = runBlocking {
        val root = File(System.getProperty("java.io.tmpdir"), "flowex_direct_part_${System.nanoTime()}")
        val outDir = File(root, "out").apply { mkdirs() }
        val workDir = File(root, "work").apply { mkdirs() }
        val prefix = videoBytes.copyOfRange(0, 10)
        val part = File(outDir, "direct_resume_out.mp4.part").apply { writeBytes(prefix) }
        requestedRanges.clear()

        val outcome = DownloadEngine().download(
            DownloadRequest(
                url = "http://127.0.0.1:$port/video/movie.mp4",
                title = "resume_out",
                outputDir = outDir,
                tempDir = workDir,
                directMedia = true,
                directMediaExt = "mp4",
            ),
        ) { }

        assertEquals("resume_out.mp4", outcome.outputFile.name)
        assertEquals(videoBytes.toList(), outcome.outputFile.readBytes().toList())
        assertTrue(
            "应从输出目录中的 .part 断点续传（Range 从 10 开始），实际请求区间：$requestedRanges",
            requestedRanges.contains("bytes=10-"),
        )
        assertFalse("完成后应删除输出目录中的 .part", part.exists())
        assertTrue("工作目录不应再创建直链断点", workDir.listFiles().orEmpty().isEmpty())
        root.deleteRecursively()
        Unit
    }
}
