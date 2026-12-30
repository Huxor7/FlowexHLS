package com.makise.flowexhls.data

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress

/** 用本地 HTTP 服务验证解析容错：重定向基准、嵌套主列表失败不阻断、HTML 识别 */
class DownloadEngineTest {

    private lateinit var server: HttpServer
    private var port = 0

    private fun respond(ex: HttpExchange, body: String, type: String = "application/vnd.apple.mpegurl") {
        val bytes = body.toByteArray(Charsets.UTF_8)
        ex.responseHeaders.add("Content-Type", type)
        ex.sendResponseHeaders(200, bytes.size.toLong())
        ex.responseBody.use { it.write(bytes) }
    }

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        port = server.address.port

        server.createContext("/redirect.m3u8") { ex ->
            ex.responseHeaders.add("Location", "http://127.0.0.1:$port/cdn/master.m3u8")
            ex.sendResponseHeaders(302, -1)
            ex.close()
        }
        server.createContext("/cdn/master.m3u8") { ex ->
            respond(
                ex,
                """
                #EXTM3U
                #EXT-X-STREAM-INF:BANDWIDTH=1000000,RESOLUTION=1280x720
                v/720.m3u8
                """.trimIndent(),
            )
        }
        server.createContext("/cdn/v/720.m3u8") { ex ->
            respond(
                ex,
                """
                #EXTM3U
                #EXT-X-TARGETDURATION:6
                #EXTINF:5.0,
                seg0.ts
                #EXT-X-ENDLIST
                """.trimIndent(),
            )
        }
        server.createContext("/cdn/v/seg0.ts") { ex ->
            val bytes = "FAKE_TS_SEGMENT_CONTENT".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.createContext("/bad/master.m3u8") { ex ->
            respond(
                ex,
                """
                #EXTM3U
                #EXT-X-STREAM-INF:BANDWIDTH=1000000
                missing/index.m3u8
                #EXT-X-STREAM-INF:BANDWIDTH=500000
                ok/index.m3u8
                """.trimIndent(),
            )
        }
        server.createContext("/html") { ex ->
            respond(ex, "<!DOCTYPE html><html><body>not m3u8</body></html>", "text/html")
        }
        // 中转跳转页：只有页面标题与内嵌的 m3u8 地址
        server.createContext("/jump") { ex ->
            respond(
                ex,
                """
                <!DOCTYPE html><html><head><title>我的世界</title></head>
                <body><script>var src = "play/real.m3u8?token=abc";</script></body></html>
                """.trimIndent(),
                "text/html",
            )
        }
        server.createContext("/play/real.m3u8") { ex ->
            respond(
                ex,
                """
                #EXTM3U
                #EXT-X-TARGETDURATION:6
                #EXTINF:5.0,
                seg0.ts
                #EXT-X-ENDLIST
                """.trimIndent(),
            )
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun resolveFollowsRedirectAndUsesFinalUrlAsBase() = runBlocking {
        val resolved = DownloadEngine().resolve("http://127.0.0.1:$port/redirect.m3u8")
        assertEquals(1, resolved.variants.size)
        assertEquals("http://127.0.0.1:$port/cdn/v/720.m3u8", resolved.variants[0].uri)
        assertEquals("http://127.0.0.1:$port/cdn/master.m3u8", resolved.sourceUrl)
    }

    @Test
    fun resolveToleratesMissingNestedVariant() = runBlocking {
        val resolved = DownloadEngine().resolve("http://127.0.0.1:$port/bad/master.m3u8")
        assertEquals(2, resolved.variants.size)
        assertEquals("http://127.0.0.1:$port/bad/ok/index.m3u8", resolved.variants[1].uri)
    }

    @Test
    fun htmlResponseGivesReadableError() = runBlocking {
        val error = runCatching { DownloadEngine().resolve("http://127.0.0.1:$port/html") }.exceptionOrNull()
        assertTrue(error?.message?.contains("网页") == true)
    }

    /** 跳转页：自动穿透到内嵌 m3u8，并使用页面标题作为解析标题 */
    @Test
    fun resolvePenetratesJumpPageAndUsesPageTitle() = runBlocking {
        val resolved = DownloadEngine().resolve("http://127.0.0.1:$port/jump")
        assertEquals("我的世界", resolved.title)
        assertEquals("http://127.0.0.1:$port/play/real.m3u8?token=abc", resolved.sourceUrl)
        assertTrue(resolved.singlePlaylist?.segments?.isNotEmpty() == true)
    }

    /** 外部带来的标题优先于页面标题 */
    @Test
    fun hintTitleWinsOverPageTitle() = runBlocking {
        val resolved = DownloadEngine().resolve("http://127.0.0.1:$port/jump", hintTitle = "外部标题")
        assertEquals("外部标题", resolved.title)
    }

    @Test
    fun downloadMediaPlaylistAndSegments(): Unit = runBlocking {
        val out = File.createTempFile("flowexhls_test_", "").apply { delete(); mkdirs() }
        val request = DownloadRequest(
            url = "http://127.0.0.1:$port/cdn/v/720.m3u8",
            title = "test_video",
            outputDir = out,
            autoMerge = false,
            concurrency = 2,
        )
        val outcome = DownloadEngine().download(request) {}
        assertTrue(outcome.outputFile.exists())
        assertTrue(File(out, "test_video/video/playlist.m3u8").exists())
        assertEquals("FAKE_TS_SEGMENT_CONTENT", File(out, "test_video/video/seg_0000.ts").readText())
        out.deleteRecursively()
    }
}
