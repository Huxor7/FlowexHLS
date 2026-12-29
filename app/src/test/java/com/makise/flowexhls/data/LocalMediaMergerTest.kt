package com.makise.flowexhls.data

import androidx.media3.common.C
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalMediaMergerTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun fixture(name: String): File =
        File(requireNotNull(javaClass.classLoader?.getResource("fixtures/$name")) { "缺少测试素材 $name" }.toURI())

    @Test
    fun detectsContainersByMagicBytes() {
        assertEquals(ContainerFormat.TS, TrackSource.detect(fixture("video.ts")))
        assertEquals(ContainerFormat.MP4, TrackSource.detect(fixture("local_video.mp4")))
        assertEquals(ContainerFormat.MP4, TrackSource.detect(fixture("audio.m4a")))
        assertEquals(ContainerFormat.MP3, TrackSource.detect(fixture("audio.mp3")))
    }

    @Test
    fun mp3TrackIsExposedAsMpegAudio() {
        val source = TrackSource(fixture("audio.mp3"), C.TRACK_TYPE_AUDIO, ContainerFormat.MP3)
        assertNotNull("应能读出 MP3 音频样本", source.peek())
        assertEquals("audio/mpeg", source.format?.sampleMimeType)
        source.close()
    }

    @Test
    fun mergeLocalVideoWithAacAudioCopiesTracks() = runBlocking {
        val out = File(temp.root, "merged.mp4")
        val cache = temp.newFolder("cache")
        val result = LocalMediaMerger.merge(
            context = RuntimeEnvironment.getApplication(),
            videoFile = fixture("local_video.mp4"),
            audioFile = fixture("audio.m4a"),
            output = out,
            cacheDir = cache,
        )
        assertTrue(result.exists())
        assertTrue("输出文件过小", result.length() > 10_000)
        val latin = String(result.readBytes(), Charsets.ISO_8859_1)
        assertTrue(latin.substring(4, 8) == "ftyp")
        assertTrue(latin.contains("avc1"))
        assertTrue(latin.contains("mp4a"))
    }
}
