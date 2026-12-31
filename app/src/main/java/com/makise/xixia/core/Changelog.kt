package com.makise.xixia.core

/**
 * 应用内更新日志（按版本从新到旧排列）。
 *
 * 版本规范（语义化 MAJOR.MINOR.PATCH）：
 * - MAJOR：不兼容 / 里程碑级改动（更名改包名、最低 SDK 变化、存储格式不兼容等）；
 * - MINOR：向后兼容的新功能或明显体验改进；
 * - PATCH：向后兼容的 Bug 修复与细节优化。
 * 每次发布递增 versionCode，并在本列表顶部追加一条详细 Release，保留全部历史版本。
 */
data class ReleaseSection(
    val title: String,
    val items: List<String>,
)

data class Release(
    val version: String,
    val code: Int,
    val date: String,
    val title: String,
    /** 版本性质标签，如「功能更新」「大更新」「问题修复」 */
    val tag: String,
    val sections: List<ReleaseSection>,
) {
    val itemCount: Int get() = sections.sumOf { it.items.size }
}

val CHANGELOG: List<Release> = listOf(
    Release(
        version = "3.1.0",
        code = 20,
        date = "2027-01-01",
        title = "正式发布签名、自定义请求头与本地崩溃记录",
        tag = "功能更新",
        sections = listOf(
            ReleaseSection("正式签名与升级", listOf(
                "release 构建切换为专用正式签名证书（CN=Xixia M3U8），不再沿用 Android 公开 debug 证书，避免被同签名包冒充更新",
                "因签名变更，3.1.0 无法直接覆盖安装 3.0.0 及更早版本：请先在原版「设置 → 备份设置」导出 JSON，再卸载旧版、安装 3.1.0 后导入恢复",
                "公共「下载 / XixiaM3U8」目录中的已下载成品文件不受卸载影响；应用私有解析历史与下载历史无法跨签名迁移",
            )),
            ReleaseSection("新功能", listOf(
                "「设置 → 自定义请求头」：可为需要登录态、鉴权 token 或防盗链的源站设置 Referer、Cookie 与任意请求头（每行「名称: 值」），解析、下载、断点续传与预览播放统一生效",
                "自定义 Referer 优先于自动生成的源站 Referer；留空时维持原有自动 Referer 行为；支持在额外请求头中覆盖 User-Agent",
                "自定义请求头仅保存在本机，不随设置备份导出；诊断信息自动脱敏 Cookie、Bearer 与鉴权头",
                "本地崩溃记录：未捕获异常脱敏后保存到应用私有目录（最多保留最近 3 次），重启后可在「反馈问题 → 复制脱敏诊断信息」中一并复制，不联网、不上传",
            )),
            ReleaseSection("工程", listOf(
                "新增 6 项单元测试（请求头解析与过滤、注入、脱敏、本地崩溃落盘与裁剪），累计 57 项全部通过",
                "CI 支持通过 Repository Secrets 配置正式签名，未配置时自动回退以便快速构建",
            )),
        ),
    ),
    Release(
        version = "3.0.0",
        code = 19,
        date = "2027-01-01",
        title = "全新品牌「析下 M3U8」：新包名、新仓库与旧文件自动接管",
        tag = "大更新",
        sections = listOf(
            ReleaseSection("品牌与仓库", listOf(
                "应用更名为「析下 M3U8」，全称「析下 M3U8 — M3U8 资源解析下载工具」；桌面显示名、关于页、检查更新、诊断信息与全部界面文案同步更新",
                "英文内部名改为 XixiaM3U8，包名更换为全新 com.makise.xixia（与 2.x 并存安装，互不覆盖）",
                "GitHub 仓库同步更名为 Huxor7/m3u8-parser-downloader；README、About 描述、Topics 与 Issue / Release 链接全部指向新仓库，并强化 m3u8 解析、m3u8 下载、视频解析下载等关键词",
                "清理 README、NOTICE 与应用内说明中的设计参考与借鉴声明，仅保留直接依赖库与许可证信息",
            )),
            ReleaseSection("数据与迁移", listOf(
                "公共输出目录中旧版「FlowexHLS」「StreamTie」的已下载文件自动接管到「XixiaM3U8」目录，不丢失成品",
                "2.4.0 导出的设置 JSON 可在 3.0.0 一键导入恢复；因 Android 按包名隔离，旧包名的私有设置与解析 / 下载历史无法跨包自动读取",
                "保留 DataStore 旧存储名迁移与 cacheDir/download → filesDir/download 工作目录迁移逻辑",
            )),
            ReleaseSection("工程与发布", listOf(
                "所有源码、测试与资源目录迁至 com.makise.xixia，ProGuard 保留规则与 CI 产物命名同步更新",
                "CI 发布资产改为 R8 瘦身且已签名的 app-release.apk（约 3 MB），与本地交付包一致",
                "延续 30dp 半圆角、悬浮底栏、Material You 动态配色与 2.4.0 全部核心能力；单元测试全部通过",
            )),
        ),
    ),
    Release(
        version = "2.4.0",
        code = 18,
        date = "2027-01-01",
        title = "全链路闭环重构：直接视频下载、断点续传、播放器增强与极致瘦身",
        tag = "功能更新",
        sections = listOf(
            ReleaseSection("新功能", listOf(
                "支持直接视频文件下载（mp4 / m4v / mov / webm）：Range 0-0 探测识别目标，单文件流式写入，支持断点续传、实时字节进度与网速、预览播放、自定义文件名并自动进入下载历史",
                "中断任务「继续下载」：持久化完整下载请求参数（含直链、清晰度、音轨与直播标记），应用重启或失败/取消的任务卡片新增「继续下载」按钮；若源地址过期会明确提示重新解析",
                "任务页总览条：顶部实时显示「进行中 N 个 · 总速度」与「全部取消」「清理已完成」批量操作",
                "预览播放器全面增强：支持画中画（PiP）、退到后台音频保活播放、全屏左半屏上下滑调亮度 / 右半屏上下滑调音量（与 ±75 秒水平快进共存）、0.5×–2× 六档播放速度；播放内核改为 DefaultMediaSourceFactory，HLS 与渐进式视频统一支持",
                "外部跳转范围三档开关：全部链接 / 仅视频、音频与 m3u8（默认）/ 关闭，通过 activity-alias 启用状态动态切换，避免普通网页链接误弹「预览下载」",
                "设置备份与恢复：一键导出/导入 JSON（主题、缩放、底栏、并发、目录偏好与外部跳转范围），换机无需逐项重调",
                "解析历史页搜索：按标题或域名实时过滤，并显示匹配数量",
                "本地诊断日志与「反馈问题」：设置页可复制脱敏诊断信息（自动隐藏链接鉴权参数与本机用户目录）或前往 GitHub 提交 Issue",
            )),
            ReleaseSection("优化", listOf(
                "多任务通知重构：前台汇总通知显示任务数、平均进度与总速度，多任务并发时另发逐任务通知，每条通知的「取消」精确绑定到具体任务，不再互相覆盖或误取消",
                "下载临时工作目录由 cacheDir 迁移至 filesDir（旧缓存自动迁移），系统清理缓存不再丢失断点分片与续传进度；输出目录只保留成品文件",
                "开启 R8 代码压缩与资源压缩，自动剔除 material-icons-extended 中 2000+ 未引用图标类，安装包体积由约 24 MB 降至约 3 MB",
                "新增 GitHub Actions：push / PR 自动运行单元测试与构建，Tag 自动验证 R8 并附上 APK 与源码包",
            )),
            ReleaseSection("修复", listOf(
                "直播 / 未结束的 m3u8 播放列表（缺少 #EXT-X-ENDLIST）在解析阶段识别并在解析卡片、任务结果中明确标注「仅能保存当前可见片段」，避免误把直播窗口当成完整视频",
                "修复浏览器以 video/* 打开无扩展名直链时无法识别为视频文件的问题（依据 Content-Type 判定，不读取视频正文到内存）",
                "修复多任务并发时通知进度相互覆盖、通知栏取消按钮错误调用 cancelActive() 的问题",
            )),
            ReleaseSection("核心改造", listOf(
                "Progress 新增 measure（分片 / 字节）以统一 m3u8 分片与直接文件进度展示；新增 DownloadRequestSerializer 与 SettingsBackup 负责请求与设置的可靠持久化",
                "新增 DirectMediaDetector、PreviewPlaybackService、ExternalEntryController、DiagnosticLog 等模块；保留 m3u8 解析、AES-128、并发下载、断点续传、Media3 MP4 封装等全部既有核心能力",
            )),
        ),
    ),
    Release(
        version = "2.3.1",
        code = 17,
        date = "2026-12-31",
        title = "封装进度条越界修复与任务指标胶囊化",
        tag = "问题修复",
        sections = listOf(
            ReleaseSection("修复", listOf(
                "修复下载完成后「正在封装 MP4」阶段不确定进度条的滑块溢出轨道：原滑块起点为负值且 Canvas 未做裁剪，会越过白色轨道左端甚至贴到卡片边缘；现改为在轨道内部往复滑动并启用 clipToBounds，进度条严格限制在轨道内",
            )),
            ReleaseSection("优化", listOf(
                "任务界面下载指标重新排版：「已下载」「预计」「速度」从同一行混合文本中拆出，改为独占一行的三枚等宽胶囊，去掉 / 与 · 分隔符；固定胶囊高度、单行显示与等宽分配，数字变化时不再换行或上下跳动",
            )),
        ),
    ),
    Release(
        version = "2.3.0",
        code = 16,
        date = "2026-12-31",
        title = "外部跳转全类型适配、跳转页穿透与原网页标题命名",
        tag = "功能更新",
        sections = listOf(
            ReleaseSection("新功能", listOf(
                "外部跳转入口补全 MIME 类型匹配：浏览器嗅探到视频或 m3u8 时通常会附带类型（如 video/*、application/vnd.apple.mpegurl），此前未声明类型导致「预览下载」不会出现在系统「打开方式」中，现已覆盖视频、HLS 播放列表等常见类型",
                "支持跳转页自动穿透：地址返回的是网页（中转页、播放页）时，自动提取其中的 m3u8 地址、meta refresh 与脚本跳转目标继续解析，最多穿透 3 层",
                "解析成功后的默认名称改为原网站当前页面的标题：优先使用外部应用带来的标题，其次读取跳转页 / 播放页的 `<title>`（含 og:title 兜底与 HTML 实体解码），再次读取地址参数中的标题，最后才回退到地址路径名",
                "来源页面标题回溯：外部跳转带有来源页面地址时，会读取该页面的标题作为解析名称",
                "新增文本分享入口：在其他应用分享「标题 + m3u8 链接」文本时，可直接选择「预览下载」",
            )),
            ReleaseSection("优化", listOf(
                "本地 m3u8 文件除 content 地址外，现已支持 file 地址直接打开",
                "外部跳转带来的标题会经过清洗：自动折叠空白、忽略链接与纯文件名等非标题内容",
                "网页地址解析失败时的提示更明确：会附带已读取到的页面标题，并说明已尝试自动提取播放列表",
            )),
        ),
    ),
    Release(
        version = "2.2.0",
        code = 15,
        date = "2026-12-31",
        title = "预览下载外部跳转、检查更新、全局缩放与底栏深度自定义",
        tag = "功能更新",
        sections = listOf(
            ReleaseSection("新功能", listOf(
                "支持其他应用跳转进来直接预览：浏览器嗅探到资源或文件管理器打开 m3u8 时，系统「打开方式」显示「预览下载」，点击后自动解析并进入预览播放器，同时保留地址与下载入口",
                "设置页新增「检查更新」：点击弹出居中透明背景小窗，自动对比当前版本与 GitHub 最新 Release；一致时提示「当前为最新版」，有新版本则标红提示，可一键下载安装包并实时显示进度与网速，完成后按钮变为「安装」直接调起系统安装界面",
                "设置 → 界面设计新增「软件界面缩放」（80%–130%，1% 步进）：等比缩放整个软件的图标、间距与文字，并保留独立的字体大小微调",
                "图标分离模式新增「分离图标大小」（40–72dp）与「分离图标间隔」（4–32dp）自定义，图标尺寸随按钮等比缩放",
            )),
            ReleaseSection("优化", listOf(
                "按钮背景透明度（0%–100%）现在对图标分离模式同样实时生效，0% 时仅显示图标、不显示任何圆形背景与边框；设置项说明同步明确",
                "解析成功后输出文件名强制与解析结果标题保持一致，仅用户手动重命名才会覆盖",
                "更换全新应用图标：蓝紫色半圆角主块搭配顶部双斜切口，提供自适应前景、背景与单色版本",
                "设置页精简：移除底部的「更新日志」与「开源项目利用说明」入口，两项功能统一保留在「关于 流源析取」页面内",
            )),
        ),
    ),
    Release(
        version = "2.1.0",
        code = 14,
        date = "2026-12-30",
        title = "任务进度条修复、详细版本日志、预览播放器大更新与底栏自定义",
        tag = "功能更新",
        sections = listOf(
            ReleaseSection("新功能", listOf(
                "预览播放器支持「边下边播」：观看网络 HLS 的同时在后台下载并封装本地 MP4，实时展示下载进度、速度，完成后可一键切换播放本地已缓存文件",
                "预览页新增「预估文件大小」与「实时网速」显示：自动探测播放列表分片体积估算文件大小，播放期间基于 Media3 带宽统计与后台下载速度实时刷新网速",
                "设置 → 界面设计新增「底部导航栏」自定义：按钮背景透明度 0%–100% 可调（0% 仅显示图标）、「图标分离」开关（四个圆形图标独立带间隔，间隙透明）、图标分离开启后点击图标的水波纹扩散特效",
                "底栏支持按住左右滑动切换页面：滑动过程中实时切换到对应标签页，并采用更短促的丝滑来回过渡动画",
                "更新日志改为版本按钮列表：点击顶部对应版本按钮才显示该版本的详细日志，避免多版本内容混排造成混乱",
            )),
            ReleaseSection("优化", listOf(
                "预览页全屏按钮从右上角下调至右下角，并适度增大触控区域，更符合单手操作习惯",
                "全屏左右滑动步进上限由 ±30 秒提升至 ±75 秒，长按长视频可快速定位",
                "更新日志从 v1.0.0 到 v2.1.0 全部重写并按「新功能 / 优化 / 修复」分组详细说明",
            )),
            ReleaseSection("修复", listOf(
                "修复任务界面进度条在任务状态变化时横向溢出卡片边界的问题：移除内容尺寸动画导致的宽度抖动并强化卡片裁剪，进度条始终约束在卡片内边距范围内",
            )),
        ),
    ),
    Release(
        version = "2.0.0",
        code = 13,
        date = "2026-12-30",
        title = "更名流源析取（FlowexHLS）、解析可取消、同时下载数与下载历史持久化",
        tag = "大更新",
        sections = listOf(
            ReleaseSection("更名与迁移", listOf(
                "应用显示名更名为「流源析取」，系统、代码、仓库、包名（com.makise.flowexhls）、主题、通知渠道与输出目录统一使用新英文名 FlowexHLS",
                "新增 LegacyMigration 首次启动迁移逻辑：自动把旧版设置、解析历史与旧 StreamTie 输出目录中的已下载文件迁移到新存储与目录，不丢失用户数据",
            )),
            ReleaseSection("新功能", listOf(
                "解析过程中按钮由旋转等待改为「取消解析」，可随时立即中断卡住的网络请求；播放列表请求新增 25 秒整体超时，超时提示更及时",
                "首页地址卡片下方新增胶囊加载条：中空粗体圆角轨道内滑动胶囊实心条，浅色模式为蓝色、深色模式为白色",
                "设置「下载与存储」新增「同时下载数」选择（1–5 个），超出上限的任务自动排队，任务卡片显示「排队中」",
                "关于页 AI 创作声明补充：软件 UI 与动画效果由 MiniMax-M4 模型重构",
            )),
            ReleaseSection("优化", listOf(
                "合并页输出文件名输入框默认为空，以灰色提示显示「merged」，无需再手动删除默认英文名；选择本地视频后仍会按文件名自动填充",
                "解析成功后的「预览」与「下载并合并」按钮改为左右并排、等宽等高（46dp），沿用锁定的 30dp 半圆角样式",
                "任务页文件夹按钮改为唤起系统「打开方式」面板（ACTION_SEND + createChooser），适配高版本 Android 的文件夹访问限制，可选择系统文件管理、MT 管理器或第三方播放器",
            )),
            ReleaseSection("修复", listOf(
                "修复重新打开应用后任务页下载历史被清空的问题：新增任务历史持久化，启动时合并持久化记录、输出目录扫描与运行中任务；重启后未完成的任务如实标记为已中断",
                "修复启动仅扫描私有目录导致公共下载目录中的任务不显示的问题",
            )),
        ),
    ),
    Release(
        version = "1.9.0",
        code = 12,
        date = "2026-12-30",
        title = "底栏对齐修正、动效速度分档、圆角锁定与关于/历史页",
        tag = "功能更新",
        sections = listOf(
            ReleaseSection("新功能", listOf(
                "新增「关于 流源析取」二级页面：展示版本号、MIT 许可与 AI 创作声明，并可一键跳转 GitHub 项目主页、提交 Issue、查看更新日志与开源说明",
                "首页原「预览」按钮改为「历史」按钮：保存最多 60 条已解析网络地址，点击即可重新解析，每条右侧标注「已下载 / 未下载」；解析成功卡片内仍保留「预览视频」入口",
            )),
            ReleaseSection("优化", listOf(
                "动效速度四档改为真实倍速：柔和 0.75× / 标准 1× / 轻快 1.5× / 极速 2×，选项弹窗同步显示各档实际时长与手感说明，所有动画（含不确定进度条）按倍速缩放",
                "删除圆角风格与圆角大小设置，代码层统一锁定为 30dp 半圆角，全应用卡片与按钮视觉一致",
            )),
            ReleaseSection("修复", listOf(
                "修复悬浮底部导航栏圆形选中指示与图标错位：修正左右 padding 重复扣除与指示圆垂直参考尺寸，四个图标与高亮圆水平、垂直精确同心",
            )),
        ),
    ),
    Release(
        version = "1.8.0",
        code = 11,
        date = "2026-12-30",
        title = "Material 3 原生重构：列表式设置、底部选择弹窗与悬浮导航栏",
        tag = "大更新",
        sections = listOf(
            ReleaseSection("界面重构", listOf(
                "彻底移除液态玻璃相关设置与实现代码，删除 Lens.kt、LiquidGlassDock.kt、GlassSlider.kt 与 miuix-blur 依赖，全应用迁移至原生 Jetpack Compose Material 3 组件与 ColorScheme",
                "支持 Material You 动态取色（跟随系统壁纸 / 自定义 HCT 种子色）、浅色、深色与 AMOLED 纯黑三种主题模式",
                "设置页重构为统一 SettingItemRow 列表行：左侧图标、标题、描述、当前值与右侧箭头，统一大触控热区；单选枚举统一使用 BottomSelectDialog 底部弹窗",
                "底部导航改为悬浮圆角浮岛 FloatingNavigationBar，与内容区分离不占全宽背景；滑块改为 AbsoluteSlider 并保留绝对定位交互",
            )),
            ReleaseSection("动效与规范", listOf(
                "全应用统一 EaseOutCubic 缓动、250–350ms 基准时长与列表交错入场，遵循系统动画缩放设置",
                "统一文本框、按钮与列表行文字自动换行与溢出省略，编写长期生效的 docs/UIDesignSpec.md",
                "业务逻辑保持不变：m3u8 解析、并发下载、AES-128、断点续传、Media3 封装与合并链路均未改动",
            )),
        ),
    ),
    Release(
        version = "1.7.0",
        code = 10,
        date = "2026-12-29",
        title = "界面与动效重构：统一主题、卡片与过渡动画",
        tag = "功能更新",
        sections = listOf(
            ReleaseSection("新功能", listOf(
                "参考 GPL 项目 FrameGIF 的设计思路独立实现动效体系：新增 FlowexColors 语义色板与 Dimens 间距规范，统一浅色/深色卡片的低对比度层次",
                "新增 AnimatedTaskCard（状态色过渡、阶段文案滑动淡入、高度自适应、进度缓动）、AnimatedButton / AnimatedIconButton（按压缩放回弹）、AnimatedListItem（列表交错入场）与 AnimatedProgressBar 平滑进度条",
                "主界面标签页切换与「界面设计」二级页进出加入柔和滑动 + 淡入淡出转场，并保留各页滚动位置",
            )),
            ReleaseSection("优化", listOf(
                "首页、任务、合并、设置与界面设计页卡片接入统一错开入场，规范页面留白与卡片间距",
                "底部 Dock 按钮加入按压反馈，任务页操作按钮统一使用带动画组件；补充 docs/MotionSpec.md 与 FrameGIF 仅设计参考声明",
                "业务逻辑保持不变：解析、多线程下载、解密、断点续传、暂停/取消与 MP4 合并链路未改动",
            )),
        ),
    ),
    Release(
        version = "1.6.0",
        code = 9,
        date = "2026-12-29",
        title = "任务中心重构、下载修复与预览全屏优化",
        tag = "大更新",
        sections = listOf(
            ReleaseSection("修复", listOf(
                "修复部分视频下载后无法播放、封面变绿：修正解复用器在收到编码信息前丢弃首个关键帧的问题，输出 MP4 首帧完整包含 SPS/PPS/IDR",
                "修复单路混流（音视频在同一播放列表）下载后丢失音频的问题，自动同时封装视频轨与音频轨",
                "修复深色主题下输入框文字为黑色看不清的问题，统一设置为深色主题前景色",
                "修复音量、亮度滑块拖动一次后卡住的问题，改用绝对定位滑块",
            )),
            ReleaseSection("新功能", listOf(
                "任务页重构：实时显示百分比、分片进度、已下载与预估总大小、实时速度；完成后可直接播放或跳转所在文件夹；删除任务增加二次确认（仅删记录 / 同时删文件）",
                "下载页加入剪贴板粘贴按钮，四个操作按钮统一尺寸；解析后默认使用网址文件名并支持重命名；新增「视频+音频 / 仅视频 / 仅音频」下载选项",
                "预览页新增全屏按钮，全屏后左右滑动可按手势距离最多调整 ±30 秒进度",
                "设置页新增「下载完成后清理缓存」开关与「立即清理下载缓存」按钮",
            )),
            ReleaseSection("优化", listOf(
                "字体缩放改为 1% 精确步进；并发分片数上限提升至 32",
                "底部导航栏背景改为全透明，仅保留按钮自身胶囊背景（选中按钮支持液态玻璃效果）",
            )),
        ),
    ),
    Release(
        version = "1.5.1",
        code = 8,
        date = "2026-12-29",
        title = "下载只保留最终 MP4，清理遗留分片",
        tag = "问题修复",
        sections = listOf(
            ReleaseSection("修复", listOf(
                "修复输出目录出现 video / audio 分片文件夹（乱码 TS 数据）的问题：合并时所有分片与中间文件改放应用缓存临时目录，输出目录只写入最终 MP4",
                "下载失败或取消时自动清理临时分片与中间产物，不再残留半成品",
                "启动与刷新任务时自动清理旧版遗留的分片文件夹、remux_* 中间文件与未完成 .part 文件（保留正常 MP4 及不自动合并模式下的 m3u8）",
            )),
        ),
    ),
    Release(
        version = "1.5.0",
        code = 7,
        date = "2026-12-28",
        title = "下载封装重写、滑块与液态玻璃修复",
        tag = "大更新",
        sections = listOf(
            ReleaseSection("核心改造", listOf(
                "彻底重写下载合并：移除原生 FFmpeg 依赖，改用 Media3 Extractor + Mp4Muxer 纯 Java 封装 TS / fMP4 分片为 MP4，兼容 16 KB 页大小设备并支持 AES-128 本地解密",
                "单文件混流、音视频分离双流与纯音频流均可自动识别封装；结果先写临时文件再原子替换，失败不留下损坏 MP4",
                "「合并」页改用 Media3 Transformer + Muxer：视频轨直拷，AAC 音频直拷，MP3 等其它编码自动转 AAC 后合并",
                "安装包大幅减小，不再包含体积庞大的 GPL 原生库",
            )),
            ReleaseSection("优化与修复", listOf(
                "修复设置页与界面设计滑块：改为绝对定位触摸，手指按哪里值到哪里，拖动跟手不抖动，松手才写入设置",
                "修复液态玻璃不生效：通过 layerBackdrop 录制背景层实现实时模糊，提供完整折射 / 轻量模糊 / 关闭三档",
                "修复 Dock 选中项出现方形色块，统一为胶囊高亮并移除默认矩形水波纹",
            )),
        ),
    ),
    Release(
        version = "1.4.0",
        code = 6,
        date = "2026-12-28",
        title = "完整设计语言重构、独立预览播放器与下载修复",
        tag = "功能更新",
        sections = listOf(
            ReleaseSection("新功能", listOf(
                "「界面设计」改为独立全屏二级页面；更新日志与开源说明改为不透明对话框",
                "预览改为独立不透明迷你播放器页面：播放/暂停、可拖动进度条与时长、音量、亮度与「下载此视频」",
            )),
            ReleaseSection("优化与修复", listOf(
                "重构界面形状体系，修复设置页顶部入口被裁成空白的问题；增加底部安全留白避免 Dock 遮挡内容",
                "修复更换 m3u8 地址后预览仍播放上一个视频：地址变化立即清空旧解析结果",
                "修复下载与预览清晰度/音轨错位：复用已解析直链并兼容嵌套主列表；分片下载失败自动重试 3 次并给出明确错误",
                "FFmpeg 合并按 TS / fMP4 自动决定是否启用 ADTS 转换并校验输出文件有效性",
            )),
        ),
    ),
    Release(
        version = "1.3.0",
        code = 5,
        date = "2026-12-28",
        title = "解析下载修复、导入 m3u8 与视频预览",
        tag = "功能更新",
        sections = listOf(
            ReleaseSection("新功能", listOf(
                "新增「导入 m3u8 文件」：选择本地 m3u8 读取解析并下载（支持绝对分片地址）",
                "新增「预览」：基于 Media3 ExoPlayer 在应用内实时播放 m3u8，解析结果卡片也可直接预览",
            )),
            ReleaseSection("修复与优化", listOf(
                "修复 m3u8 解析一直失败：网络请求改到 IO 线程，避免主线程网络异常",
                "增强解析兼容性：浏览器 UA 与 Referer、重定向最终地址作基准、内嵌主列表容错、相对地址编码、GBK 与 HTML 网页识别、清晰中文错误提示",
                "将「界面设计」「更新日志」「开源项目利用说明」入口移到设置页顶部",
            )),
        ),
    ),
    Release(
        version = "1.2.0",
        code = 4,
        date = "2026-12-28",
        title = "半圆角视觉、高帧率适配与界面设计",
        tag = "功能更新",
        sections = listOf(
            ReleaseSection("新功能", listOf(
                "设置页新增「界面设计」二级菜单：圆角风格与大小、字号缩放、字体族、刷新率偏好、动效速度、液态玻璃性能与恢复默认",
                "适配高刷新率：支持跟随系统 / 60 / 90 / 120 / 144 Hz 窗口刷新率偏好",
            )),
            ReleaseSection("优化与修复", listOf(
                "修复「开源项目利用说明」弹窗许可证文字被挤压成竖排的问题",
                "修复信息弹窗内列表滚动跳动，改用固定高度滚动容器",
                "图标与卡片统一半圆角视觉语言；缓存壁纸取色与 HCT 调色板生成、缓存权限查询，去掉切页 Crossfade 双页组合提升滑动流畅度",
            )),
        ),
    ),
    Release(
        version = "1.1.0",
        code = 3,
        date = "2026-12-28",
        title = "应用内更新日志与开源说明",
        tag = "功能更新",
        sections = listOf(
            ReleaseSection("新功能", listOf(
                "新增「更新日志」页面，记录从 v1.0.0 起的全部版本更新内容",
                "设置页新增「开源项目利用说明」，列出依赖库、参考项目、用途与许可证",
                "规范版本管理：此后每次更新同步递增版本号并登记日志",
            )),
        ),
    ),
    Release(
        version = "1.0.1",
        code = 2,
        date = "2026-12-28",
        title = "权限申请与后台保活",
        tag = "问题修复",
        sections = listOf(
            ReleaseSection("新功能", listOf(
                "新增 POST_NOTIFICATIONS 通知权限申请，下载期间通知栏实时显示阶段、百分比、分片数与取消按钮",
                "新增「全部文件访问权限」引导卡片与系统设置跳转，授权后可切换到公共「下载 / FlowexHLS」目录",
                "设置页新增「电池优化设置」入口，应对厂商省电策略",
            )),
            ReleaseSection("优化", listOf(
                "新增前台服务（foregroundServiceType=dataSync）与 PARTIAL_WAKE_LOCK，切后台、锁屏不被暂停",
                "下载任务改由 App 单例仓库托管，Activity 销毁不影响任务继续进行",
            )),
        ),
    ),
    Release(
        version = "1.0.0",
        code = 1,
        date = "2026-12-28",
        title = "首个版本",
        tag = "首发",
        sections = listOf(
            ReleaseSection("界面与主题", listOf(
                "采用与 FluxTie 一致的设计语言：Kotlin + Jetpack Compose + Material 2 组件基座 + MaterialKolor 动态配色",
                "实现 Material You HCT 主题：14 套种子色、9 种配色风格、跟随系统 / 浅色 / 深色 / AMOLED 纯黑、Android 12+ 壁纸动态取色",
                "实现 Liquid Glass 液态玻璃悬浮 Dock：SDF 折射透镜着色器 + miuix-blur，低版本自动降级；Bento 卡片与统一 MotionTokens 动效",
            )),
            ReleaseSection("下载与媒体处理", listOf(
                "m3u8 解析：Master 多码率与独立音轨、AES-128 加密、EXT-X-MAP fMP4、EXT-X-BYTERANGE、相对 URL 解析",
                "并发分片下载（1–16 可调）、.part 原子写入断点续传、取消与失败重试",
                "自动合并为 MP4：重建本地播放列表并调用 FFmpeg 封装，音视频分离流自动合并音画",
                "手动音视频合并：选择本地视频与音频，视频流无损拷贝、音频转 AAC，输出 MP4 并可分享",
            )),
            ReleaseSection("基础页面", listOf(
                "首页 / 任务 / 合并 / 设置四个页面，支持通过系统分享直接打开 .m3u8 链接",
            )),
        ),
    ),
)
