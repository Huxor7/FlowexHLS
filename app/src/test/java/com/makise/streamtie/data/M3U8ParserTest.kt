package com.makise.streamtie.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3U8ParserTest {

    @Test
    fun parseMasterWithAudioRenditions() {
        val raw = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aac",NAME="中文",DEFAULT=YES,URI="audio/cn.m3u8"
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aac",NAME="原声",DEFAULT=NO,URI="audio/orig.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1920x1080,CODECS="avc1.640028,mp4a.40.2",AUDIO="aac"
            1080p/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=1280x720
            720p/index.m3u8
        """.trimIndent()
        val p = M3U8Parser.parse(raw, "https://example.com/live/master.m3u8")
        assertTrue(p is Playlist.Master)
        val master = p as Playlist.Master
        assertEquals(2, master.variants.size)
        assertEquals("https://example.com/live/1080p/index.m3u8", master.variants[0].uri)
        assertEquals("1920x1080", master.variants[0].resolution)
        assertEquals(2, master.audios.size)
        assertEquals("https://example.com/live/audio/cn.m3u8", master.audios[0].uri)
        assertTrue(master.audios[0].isDefault)
        assertEquals("中文", master.audios[0].label)
    }

    @Test
    fun parseMediaWithKeyMapAndByteRange() {
        val raw = """
            #EXTM3U
            #EXT-X-VERSION:7
            #EXT-X-TARGETDURATION:6
            #EXT-X-MEDIA-SEQUENCE:12
            #EXT-X-KEY:METHOD=AES-128,URI="keys/k1.bin",IV=0x1234567890ABCDEF
            #EXT-X-MAP:URI="init.mp4"
            #EXTINF:5.5,
            seg0.m4s
            #EXTINF:5.0,
            #EXT-X-BYTERANGE:1024@2048
            seg1.m4s
            #EXT-X-DISCONTINUITY
            #EXT-X-KEY:METHOD=NONE
            #EXTINF:4.0,
            https://cdn.other.com/seg2.ts
            #EXT-X-ENDLIST
        """.trimIndent()
        val p = M3U8Parser.parse(raw, "https://example.com/v/playlist.m3u8")
        assertTrue(p is Playlist.Media)
        val m = p as Playlist.Media
        assertEquals(12, m.mediaSequence)
        assertEquals(3, m.segments.size)
        assertEquals("https://example.com/v/seg0.m4s", m.segments[0].uri)
        assertEquals("AES-128", m.segments[0].key?.method)
        assertEquals("https://example.com/v/keys/k1.bin", m.segments[0].key?.uri)
        assertEquals("0x1234567890ABCDEF", m.segments[0].key?.iv)
        assertEquals("https://example.com/v/init.mp4", m.initMap?.uri)
        assertEquals(ByteRange(1024, 2048), m.segments[1].byteRange)
        assertTrue(m.segments[2].discontinuity)
        assertNull(m.segments[2].key)
        assertEquals("https://cdn.other.com/seg2.ts", m.segments[2].uri)
        assertTrue(m.isEndList)
    }

    @Test
    fun parseAttributesWithQuotedComma() {
        val map = M3U8Parser.parseAttributes(
            "CODECS=\"avc1.640028,mp4a.40.2\",NAME=\"a,b\\\"c\",BANDWIDTH=1500000"
        )
        assertEquals("avc1.640028,mp4a.40.2", map["CODECS"])
        assertEquals("a,b\"c", map["NAME"])
        assertEquals("1500000", map["BANDWIDTH"])
    }

    @Test
    fun resolveRelativeUrls() {
        val base = "https://example.com/a/b/index.m3u8"
        assertEquals("https://example.com/a/b/seg.ts", M3U8Parser.resolveUrl(base, "seg.ts"))
        assertEquals("https://example.com/a/seg.ts", M3U8Parser.resolveUrl(base, "../seg.ts"))
        assertEquals("https://cdn.example.com/seg.ts", M3U8Parser.resolveUrl(base, "//cdn.example.com/seg.ts"))
        assertFalse(M3U8Parser.resolveUrl(base, "http://x.com/s.ts").startsWith("https://example.com"))
    }

    @Test
    fun parseWithoutExtm3uHeaderButWithExtinf() {
        val raw = """
            #EXTINF:5.0,
            https://cdn.example.com/seg0.ts
            #EXTINF:5.0,
            https://cdn.example.com/seg1.ts
            #EXT-X-ENDLIST
        """.trimIndent()
        val p = M3U8Parser.parse(raw, "https://example.com/index.m3u8")
        assertTrue(p is Playlist.Media)
        assertEquals(2, (p as Playlist.Media).segments.size)
    }

    @Test
    fun htmlPageGivesFriendlyError() {
        val res = runCatching { M3U8Parser.parse("<!DOCTYPE html><html><body>404</body></html>", "https://e.com/a.m3u8") }
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()!!.message!!.contains("网页"))
    }

    @Test
    fun parseMapWithByteRangeAttributeAndEncodedRelativeUrl() {
        val raw = """
            #EXTM3U
            #EXT-X-MAP:URI="init.mp4",BYTERANGE="1024@0"
            #EXTINF:4.0,
            my seg 片段.ts
            #EXT-X-ENDLIST
        """.trimIndent()
        val m = M3U8Parser.parse(raw, "https://example.com/v/index.m3u8") as Playlist.Media
        assertEquals(ByteRange(1024, 0), m.initMap?.byteRange)
        assertTrue(m.segments[0].uri.startsWith("https://example.com/v/"))
        assertFalse(m.segments[0].uri.contains(" "))
    }
}
