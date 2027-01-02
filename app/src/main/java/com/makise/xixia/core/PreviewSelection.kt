package com.makise.xixia.core

import com.makise.xixia.data.AudioRendition
import com.makise.xixia.data.Variant

/**
 * 预览页「下载此视频」返回时，按预览时选中的地址恢复清晰度 / 音轨选择。
 * 优先精确匹配 URI（同一次解析的地址一致），找不到返回 null 由调用方保持默认值。
 */
object PreviewSelection {

    fun variantIndex(variants: List<Variant>, preferredUri: String?): Int? {
        if (preferredUri.isNullOrBlank()) return null
        val index = variants.indexOfFirst { it.uri == preferredUri }
        return index.takeIf { it >= 0 }
    }

    fun audioIndex(audios: List<AudioRendition>, preferredUri: String?): Int? {
        if (preferredUri.isNullOrBlank()) return null
        val index = audios.indexOfFirst { it.uri == preferredUri }
        return index.takeIf { it >= 0 }
    }
}
