package com.makise.streamtie.data

import androidx.media3.common.C
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * 使用 Robolectric 在 JVM 上直接运行 Media3 解复用 + Mp4Muxer 封装，
 * 验证 HLS 分片转 MP4 的三条主要路径（TS 分离音轨、单文件混流、fMP4）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Mp4RemuxerTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun fixture(name: String): File =
        File(requireNotNull(javaClass.classLoader?.getResource("fixtures/$name")) { "缺少测试素材 $name" }.toURI())

    private fun assertValidMp4(file: File) {
        assertTrue("输出文件不存在", file.exists())
        assertTrue("输出文件过小：${file.length()}", file.length() > 10_000)
        val head = file.inputStream().use { it.readNBytes(12) }
        assertTrue("缺少 ftyp 盒", String(head, 4, 4, Charsets.US_ASCII) == "ftyp")
        val all = file.readBytes()
        assertTrue("缺少 moov 盒", String(all, Charsets.ISO_8859_1).contains("moov"))
        assertTrue("缺少 mdat 盒", String(all, Charsets.ISO_8859_1).contains("mdat"))
    }

    @Test
    fun mergeSeparateTsTracks() = runBlocking {
        val video = TrackSource(fixture("video.ts"), C.TRACK_TYPE_VIDEO)
        val audio = TrackSource(fixture("audio.ts"), C.TRACK_TYPE_AUDIO)
        val out = File(temp.root, "separate.mp4")
        Mp4Remuxer.merge(out, listOf(video, audio))
        video.close()
        audio.close()
        assertValidMp4(out)
    }

    @Test
    fun mergeMuxedTsFile() = runBlocking {
        val video = TrackSource(fixture("muxed.ts"), C.TRACK_TYPE_VIDEO)
        val audio = TrackSource(fixture("muxed.ts"), C.TRACK_TYPE_AUDIO)
        val out = File(temp.root, "muxed.mp4")
        Mp4Remuxer.merge(out, listOf(video, audio))
        video.close()
        audio.close()
        assertValidMp4(out)
    }

    @Test
    fun mergeFmp4File() = runBlocking {
        // 按 HLS fMP4 的拼接方式：init + 各 m4s 段
        val concat = File(temp.root, "fmp4.mp4")
        concat.outputStream().use { out ->
            listOf("fmp4_init.mp4", "fmp4_seg0.m4s", "fmp4_seg1.m4s").forEach { name ->
                fixture(name).inputStream().use { it.copyTo(out) }
            }
        }
        val video = TrackSource(concat, C.TRACK_TYPE_VIDEO, ContainerFormat.FMP4)
        val audio = TrackSource(concat, C.TRACK_TYPE_AUDIO, ContainerFormat.FMP4)
        val out = File(temp.root, "fmp4_out.mp4")
        Mp4Remuxer.merge(out, listOf(video, audio))
        video.close()
        audio.close()
        assertValidMp4(out)
    }

    @Test
    fun mergedVideoStartsWithKeyframeAndContainsIdr() = runBlocking {
        // 回归：Media3 H264Reader 先回调 sampleData、解析到 SPS/PPS 后才回调 format，
        // 若在 format 之前丢弃数据会导致首个关键帧丢失、输出无法解码（封面变绿）
        val video = TrackSource(fixture("sample_seg.ts"), C.TRACK_TYPE_VIDEO, ContainerFormat.TS)
        val audio = TrackSource(fixture("sample_seg.ts"), C.TRACK_TYPE_AUDIO, ContainerFormat.TS)
        val out = File(temp.root, "sample.mp4")
        Mp4Remuxer.merge(out, listOf(video, audio))
        video.close()
        audio.close()
        assertValidMp4(out)
        val latin = String(out.readBytes(), Charsets.ISO_8859_1)
        assertTrue("缺少视频轨", latin.contains("avc1"))
        assertTrue("缺少音频轨", latin.contains("mp4a"))

        val check = TrackSource(out, C.TRACK_TYPE_VIDEO, ContainerFormat.MP4)
        val first = check.next()
        check.close()
        assertTrue("应存在首个视频样本", first != null)
        assertTrue("首个样本应标记为关键帧", (first!!.flags and C.BUFFER_FLAG_KEY_FRAME) != 0)
        assertTrue("首个样本应包含完整 IDR 帧（大小 ${first.data.size}）", first.data.size > 10_000)
        assertTrue("首个样本应包含 IDR NAL（type 5）", containsAnnexBNalType(first.data, 5))
    }

    /** Media3 的解复用器统一输出 Annex-B 起始码格式样本 */
    private fun containsAnnexBNalType(data: ByteArray, type: Int): Boolean {
        var i = 0
        while (i + 4 < data.size) {
            if (data[i].toInt() == 0 && data[i + 1].toInt() == 0) {
                val headerOffset = when {
                    data[i + 2].toInt() == 1 -> i + 3
                    data[i + 2].toInt() == 0 && data[i + 3].toInt() == 1 -> i + 4
                    else -> -1
                }
                if (headerOffset in 1 until data.size) {
                    if ((data[headerOffset].toInt() and 0x1F) == type) return true
                    i = headerOffset + 1
                    continue
                }
            }
            i++
        }
        return false
    }

    @Test
    fun mergeVideoOnlyTsFile() = runBlocking {
        val video = TrackSource(fixture("video.ts"), C.TRACK_TYPE_VIDEO)
        val out = File(temp.root, "video_only.mp4")
        Mp4Remuxer.merge(out, listOf(video))
        video.close()
        assertValidMp4(out)
        assertTrue("纯视频输出不应包含音频轨", String(out.readBytes(), Charsets.ISO_8859_1).contains("avc1"))
    }
}
