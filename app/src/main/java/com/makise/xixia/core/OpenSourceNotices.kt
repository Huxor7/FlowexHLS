package com.makise.xixia.core

/** 开源项目利用条目：点击条目可打开对应项目主页。 */
data class OpenSourceItem(
    val name: String,
    val artifact: String? = null,
    val usage: String,
    val license: String,
    val url: String,
)

/** 直接依赖的开源库。 */
val OPEN_SOURCE_LIBRARIES: List<OpenSourceItem> = listOf(
    OpenSourceItem(
        name = "Kotlin",
        artifact = "2.3.21",
        usage = "应用主要开发语言与协程基础",
        license = "Apache-2.0",
        url = "https://github.com/JetBrains/kotlin",
    ),
    OpenSourceItem(
        name = "Jetpack Compose",
        artifact = "BOM 2026.05.01",
        usage = "声明式 UI 框架、Material 3 组件与图标",
        license = "Apache-2.0",
        url = "https://github.com/androidx/androidx",
    ),
    OpenSourceItem(
        name = "AndroidX",
        artifact = "Activity / Core / Lifecycle / DataStore",
        usage = "组件生命周期、权限与设置持久化",
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx",
    ),
    OpenSourceItem(
        name = "MaterialKolor",
        artifact = "5.0.1",
        usage = "Material You HCT 种子色、动态调色板与 9 种配色风格",
        license = "MIT",
        url = "https://github.com/jordond/materialkolor",
    ),
    OpenSourceItem(
        name = "OkHttp",
        artifact = "5.3.2",
        usage = "m3u8 列表与分片并发网络请求",
        license = "Apache-2.0",
        url = "https://github.com/square/okhttp",
    ),
    OpenSourceItem(
        name = "Kotlin Coroutines",
        artifact = "1.11.0",
        usage = "并发分片下载、前台服务与界面状态流",
        license = "Apache-2.0",
        url = "https://github.com/Kotlin/kotlinx.coroutines",
    ),
    OpenSourceItem(
        name = "Media3 ExoPlayer / Extractor / Muxer / Transformer",
        artifact = "1.11.2",
        usage = "应用内 m3u8 (HLS) 视频预览播放；TS / fMP4 分片解复用并封装为 MP4；本地音视频合并与音频 AAC 转码",
        license = "Apache-2.0",
        url = "https://github.com/androidx/media",
    ),
)

const val OPEN_SOURCE_DISCLAIMER =
    "析下 M3U8（XixiaM3U8）以 MIT 许可发布，免费开源，运行时使用上述开源库。" +
        "所有第三方版权归各自作者所有，使用时请遵守对应许可证。" +
        "点击任意条目可在浏览器中打开项目主页查看完整许可证文本。"
