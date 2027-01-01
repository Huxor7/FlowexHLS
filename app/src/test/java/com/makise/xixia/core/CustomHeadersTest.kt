package com.makise.xixia.core

import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CustomHeadersTest {

    @After
    fun reset() = ActiveRequestHeaders.update(CustomHeaders())

    @Test
    fun parseLinesFiltersInvalidAndForbiddenHeaders() {
        val map = CustomHeaders.parseLines(
            """
            # 注释行
            Authorization: Bearer abc123
            X-Device-Id: 42
            Host: evil.example
            Content-Length: 999
            Referer: https://ignored.example/
            Cookie: session=secret
            Bad Header: value
            NoColonLine
            EmptyValue:
            """.trimIndent(),
        )
        assertEquals(2, map.size)
        assertEquals("Bearer abc123", map["Authorization"])
        assertEquals("42", map["X-Device-Id"])
    }

    @Test
    fun jsonRoundTripPreservesFieldsAndDropsForbiddenOnes() {
        val headers = CustomHeaders(
            referer = "https://site.example/watch/",
            cookie = "uid=7; sid=abc",
            extra = mapOf("Authorization" to "Bearer xyz", "Host" to "bad", "X-Flag" to "1"),
            hosts = "site.example, cdn.site.example",
        )
        val restored = CustomHeaders.fromJson(headers.toJson())
        assertEquals("https://site.example/watch/", restored.referer)
        assertEquals("uid=7; sid=abc", restored.cookie)
        assertEquals("site.example, cdn.site.example", restored.hosts)
        assertEquals("Bearer xyz", restored.extra["Authorization"])
        assertEquals("1", restored.extra["X-Flag"])
        assertFalse(restored.extra.containsKey("Host"))
        assertTrue(CustomHeaders.fromJson(null).isEmpty)
        assertEquals("X-Flag: 1", CustomHeaders.formatLines(restored.extra.filterKeys { it == "X-Flag" }))
    }

    @Test
    fun activeHeadersApplyOverridesAutoRefererAndAddsCookie() {
        ActiveRequestHeaders.update(
            CustomHeaders(
                referer = "https://custom.example/player",
                cookie = "token=secret",
                extra = mapOf("Authorization" to "Bearer abc", "User-Agent" to "CustomUA/1.0"),
            ),
        )
        val request = Request.Builder()
            .url("https://cdn.example.com/live/index.m3u8")
            .header("User-Agent", CustomHeadersTest::class.java.simpleName)
            .let {
                ActiveRequestHeaders.apply(it, it.build().url)
                it.build()
            }
        assertEquals("https://custom.example/player", request.header("Referer"))
        assertEquals("token=secret", request.header("Cookie"))
        assertEquals("Bearer abc", request.header("Authorization"))
        assertEquals("CustomUA/1.0", request.header("User-Agent"))
        assertEquals("CustomUA/1.0", ActiveRequestHeaders.userAgent())

        val props = ActiveRequestHeaders.media3Properties("https://cdn.example.com/live/index.m3u8")
        assertEquals("https://custom.example/player", props["Referer"])
        assertEquals("token=secret", props["Cookie"])
        assertEquals("Bearer abc", props["Authorization"])
        assertFalse(props.containsKey("User-Agent"))
    }

    @Test
    fun autoRefererUsedWhenNoCustomReferer() {
        ActiveRequestHeaders.update(CustomHeaders(cookie = "sid=1"))
        val request = Request.Builder()
            .url("https://cdn.example.com:8443/live/index.m3u8")
            .let {
                ActiveRequestHeaders.apply(it, it.build().url)
                it.build()
            }
        assertEquals("https://cdn.example.com:8443/", request.header("Referer"))
        assertEquals("sid=1", request.header("Cookie"))
        assertNull(request.header("Authorization"))
    }

    @Test
    fun hostAllowListRestrictsCookieAndExtraHeadersButNotRefererOrUserAgent() {
        ActiveRequestHeaders.update(
            CustomHeaders(
                referer = "https://site.example/watch",
                cookie = "sid=secret",
                extra = mapOf("Authorization" to "Bearer abc", "User-Agent" to "CustomUA/1.0"),
                hosts = "site.example, cdn.example.com",
            ),
        )
        fun build(url: String): Request = Request.Builder().url(url).let {
            ActiveRequestHeaders.apply(it, it.build().url)
            it.build()
        }

        val allowed = build("https://cdn.example.com/seg0.ts")
        assertEquals("sid=secret", allowed.header("Cookie"))
        assertEquals("Bearer abc", allowed.header("Authorization"))
        assertEquals("https://site.example/watch", allowed.header("Referer"))
        assertEquals("CustomUA/1.0", allowed.header("User-Agent"))

        val blocked = build("https://tracker.evil.test/seg0.ts")
        assertNull("非白名单域名不应收到 Cookie", blocked.header("Cookie"))
        assertNull("非白名单域名不应收到 Authorization", blocked.header("Authorization"))
        assertEquals("Referer 仍按配置发送", "https://site.example/watch", blocked.header("Referer"))
        assertEquals("User-Agent 不是凭证，始终生效", "CustomUA/1.0", blocked.header("User-Agent"))

        val props = ActiveRequestHeaders.media3Properties("https://tracker.evil.test/seg0.ts")
        assertNull("播放器请求也不应带 Cookie", props["Cookie"])
        assertNull(props["Authorization"])
        assertEquals("https://site.example/watch", props["Referer"])
        assertEquals("sid=secret", ActiveRequestHeaders.media3Properties("https://cdn.example.com/a.m3u8")["Cookie"])
        assertFalse(CustomHeaders(hosts = "site.example").allowsHost("notsite.example"))
        assertTrue(CustomHeaders(hosts = "site.example").allowsHost("a.site.example"))
        assertTrue("白名单为空时保持兼容", CustomHeaders().allowsHost("anything.test"))
    }

    @Test
    fun diagnosticLogRedactsCookieAndCustomAuthHeaders() {
        val input = "Cookie: session=abcdef123; uid=7 X-Token: tok_98765 Authorization: Bearer eyJhbGciOi"
        val out = DiagnosticLog.redact(input)
        assertFalse(out.contains("abcdef123"))
        assertFalse(out.contains("tok_98765"))
        assertFalse(out.contains("eyJhbGciOi"))
        assertTrue(out.contains("[已隐藏]"))
    }
}
