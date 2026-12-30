package com.makise.flowexhls.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 页面标题与跳转地址提取 */
class PageTitleExtractorTest {

    @Test
    fun readsTitleTag() {
        val html = "<!DOCTYPE html><html><head><title>我的世界</title></head><body></body></html>"
        assertEquals("我的世界", PageTitleExtractor.fromHtml(html))
    }

    @Test
    fun readsTitleWithEntitiesAndWhitespace() {
        val html = "<title>\n  我的世界 &amp; 生存模式\n</title>"
        assertEquals("我的世界 & 生存模式", PageTitleExtractor.fromHtml(html))
    }

    @Test
    fun fallsBackToOgTitle() {
        val html = "<head><meta property=\"og:title\" content=\"我的世界 整合包\"></head>"
        assertEquals("我的世界 整合包", PageTitleExtractor.fromHtml(html))
    }

    @Test
    fun decodesNumericEntities() {
        assertEquals("我的世界", PageTitleExtractor.decodeEntities("&#25105;&#30340;&#19990;&#30028;"))
        assertEquals("我的世界", PageTitleExtractor.decodeEntities("&#x6211;&#x7684;&#x4E16;&#x754C;"))
    }

    @Test
    fun readsTitleFromQueryParameter() {
        assertEquals("我的世界", PageTitleExtractor.fromUrl("https://hls.example.com/m3m/a.m3u8?title=%E6%88%91%E7%9A%84%E4%B8%96%E7%95%8C"))
        assertNull(PageTitleExtractor.fromUrl("https://hls.example.com/m3m/a.m3u8?token=abc"))
    }

    @Test
    fun findsAbsoluteAndEscapedPlaylistUrls() {
        val html = "var a = \"https://cdn.example.com/v/1.m3u8?tk=1\"; var b = \"https:\\/\\/cdn.example.com\\/v\\/2.m3u8\";"
        val urls = PageTitleExtractor.findPlaylistUrls(html, "https://hls.example.com/m3m/x")
        assertTrue(urls.contains("https://cdn.example.com/v/1.m3u8?tk=1"))
        assertTrue(urls.contains("https://cdn.example.com/v/2.m3u8"))
    }

    @Test
    fun resolvesRelativePlaylistUrlAgainstBase() {
        val html = "<script>var src = \"play/real.m3u8?token=abc\";</script>"
        val urls = PageTitleExtractor.findPlaylistUrls(html, "https://hls.example.com/m3m/jump")
        assertEquals(listOf("https://hls.example.com/m3m/play/real.m3u8?token=abc"), urls)
    }

    @Test
    fun findsMetaRefreshTarget() {
        val html = "<meta http-equiv=\"refresh\" content=\"0; url=/m3m/real.m3u8\">"
        assertEquals(
            "https://hls.example.com/m3m/real.m3u8",
            PageTitleExtractor.findRedirectUrl(html, "https://hls.example.com/m3m/jump"),
        )
    }

    @Test
    fun findsScriptLocationTarget() {
        assertEquals(
            "https://hls.example.com/m3m/real.m3u8",
            PageTitleExtractor.findRedirectUrl("window.location.href = \"/m3m/real.m3u8\";", "https://hls.example.com/m3m/jump"),
        )
        assertEquals(
            "https://hls.example.com/m3m/real.m3u8",
            PageTitleExtractor.findRedirectUrl("location.replace(\"/m3m/real.m3u8\")", "https://hls.example.com/m3m/jump"),
        )
    }

    @Test
    fun detectsPlaylistAndHtml() {
        assertTrue(PageTitleExtractor.looksLikePlaylist("#EXTM3U\n#EXT-X-TARGETDURATION:6"))
        assertTrue(PageTitleExtractor.looksLikeHtml("<!DOCTYPE html><html>", "text/html"))
        assertTrue(PageTitleExtractor.looksLikeHtml("  <html><body>x</body></html>", null))
        assertTrue(!PageTitleExtractor.looksLikePlaylist("<html><title>x</title></html>"))
    }

    @Test
    fun cleanRejectsNonTitles() {
        assertNull(PageTitleExtractor.clean(null))
        assertNull(PageTitleExtractor.clean("   "))
        assertNull(PageTitleExtractor.clean("https://example.com/a.m3u8"))
        assertNull(PageTitleExtractor.clean("index.m3u8"))
        assertEquals("我的世界", PageTitleExtractor.clean("  我的世界 \n"))
    }
}
