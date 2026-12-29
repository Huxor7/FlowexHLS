package com.makise.flowexhls.core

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

/** 设计、视觉或代码片段的参考与移植来源。 */
val OPEN_SOURCE_REFERENCES: List<OpenSourceItem> = listOf(
    OpenSourceItem(
        name = "FluxTie",
        usage = "设计语言、主题架构、悬浮 Dock 与项目结构参考（仅参考设计思路，未复制其源代码）",
        license = "GPL-3.0（仅参考设计，本项目未包含其代码）",
        url = "https://github.com/makise2060/FluxTie",
    ),
    OpenSourceItem(
        name = "fluxdo",
        usage = "UI 视觉风格参考",
        license = "详见项目主页",
        url = "https://github.com/Lingyan000/fluxdo",
    ),
    OpenSourceItem(
        name = "FrameGIF",
        usage = "UI 视觉风格与动效节奏参考（仅设计思路，未复制其源代码；Compose 动效组件为独立实现）",
        license = "GPL-3.0-only（仅参考设计，本项目未包含其代码）",
        url = "https://github.com/yuncold/FrameGIF",
    ),
    OpenSourceItem(
        name = "BiliPai",
        usage = "设置页列表条目、底部选择弹窗与悬浮导航栏交互风格参考（仅设计思路，未复制其源代码）",
        license = "GPL-3.0（仅参考设计，本项目未包含其代码）",
        url = "https://github.com/jay3-yy/BiliPai",
    ),
)

const val OPEN_SOURCE_DISCLAIMER =
    "FlowexHLS 为个人学习与技术实践作品（AI 练习项目），免费开源，不含任何商业用途。" +
        "本项目以 MIT 许可发布，使用了上述开源库。" +
        "FluxTie、FrameGIF 与 BiliPai 仅作为设计语言与交互参考，本项目未复制其 GPL-3.0 源代码。" +
        "所有第三方版权归各自作者所有，使用时请遵守对应许可证。" +
        "点击任意条目可在浏览器中打开项目主页查看完整许可证文本。"
