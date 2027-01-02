package com.makise.xixia.core

import com.makise.xixia.data.AudioRendition
import com.makise.xixia.data.Variant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreviewSelectionTest {

    private val variants = listOf(
        Variant("https://cdn.example/360.m3u8", 800_000, "640x360", null, null, null),
        Variant("https://cdn.example/720.m3u8", 2_000_000, "1280x720", null, null, null),
    )
    private val audios = listOf(
        AudioRendition("https://cdn.example/zh.m3u8", "audio", "中文", "zh", "2", true),
        AudioRendition("https://cdn.example/en.m3u8", "audio", "English", "en", "2", false),
    )

    @Test
    fun variantSelectionMatchesUriExactly() {
        assertEquals(1, PreviewSelection.variantIndex(variants, "https://cdn.example/720.m3u8"))
        assertNull(PreviewSelection.variantIndex(variants, "https://cdn.example/1080.m3u8"))
        assertNull(PreviewSelection.variantIndex(variants, null))
        assertNull(PreviewSelection.variantIndex(emptyList(), "https://cdn.example/720.m3u8"))
    }

    @Test
    fun audioSelectionMatchesUriExactly() {
        assertEquals(1, PreviewSelection.audioIndex(audios, "https://cdn.example/en.m3u8"))
        assertNull(PreviewSelection.audioIndex(audios, ""))
        assertNull(PreviewSelection.audioIndex(audios, "https://cdn.example/fr.m3u8"))
        assertNull(PreviewSelection.audioIndex(emptyList(), "https://cdn.example/en.m3u8"))
    }
}
