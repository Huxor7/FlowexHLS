package com.makise.flowexhls.data

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress

/**
 * 端到端验证下载 → 分片拼接 → Media3 封装 MP4 的完整链路（Media3 需要 Robolectric 提供 Android 运行时）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DownloadMergeFlowTest {

    private lateinit var server: HttpServer
    private var port = 0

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
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private fun runDownload(
        title: String,
        mode: DownloadMode,
        baseName: String,
    ): File {
        val base = File(System.getProperty("java.io.tmpdir"), "flowexhls_mode_${System.currentTimeMillis()}_$title")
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
    fun downloadSeparateTracksAutoMergesToMp4() = runBlocking {
        val base = File(System.getProperty("java.io.tmpdir"), "flowexhls_merge_${System.currentTimeMillis()}")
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
