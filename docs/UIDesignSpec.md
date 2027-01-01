# XixiaM3U8 UI 设计规范（1.8.0 起长期生效，2.2.0 补充）

> 本规范自 v1.8.0 起适用于全应用所有页面。后续修改下载页、任务列表页、合并页或新增页面时，必须沿用同一套标准，不再更换样式。
> 参考 BiliPai 的交互与视觉风格（GPL-3.0，仅设计思路，未复制源码），完全基于原生 Jetpack Compose Material 3 独立实现。

## 1. 技术基座

- **组件库**：`androidx.compose.material3.*`（不再使用 Material 2 组件与 miuix-blur / 液态玻璃）。
- **主题**：`XixiaTheme` 提供原生 M3 `ColorScheme` + `XixiaColors` 语义派生色。
- **配色**：Material You 动态取色（Android 12+ 使用系统 `dynamicLightColorScheme` / `dynamicDarkColorScheme`；更低版本或自定义种子色走 MaterialKolor HCT）；支持浅色、深色、AMOLED 纯黑。
- **圆角与间距**：圆角在代码层锁定为**半圆角 30dp**（`LOCKED_CORNER_RADIUS_DP = 30` / `LockedSquircleShape`），1.9.0 起不再提供圆角设置；间距由 `Dimens` 全局统一。

## 2. 设置页与列表条目

- 设置页为**纯列表行**结构，不使用铺满页面的大卡片堆叠；每行由 `SettingItemRow` 渲染：
  - 左侧轮廓图标（26dp）+ 标题（16sp SemiBold）+ 小字描述（13sp，最多 3 行）
  - 右侧统一显示当前值（13sp，单行省略）与 `>` 箭头（20dp）
  - 行高 `heightIn(min = 80.dp)`，整行可点击，按压缩放 0.985，底部分隔线 0.75dp
- 分组标题用 `SettingSectionTitle`（13sp Medium，浅灰）。
- 开关与滑块放列表行内：`SettingItemRow(trailing = { Switch(...) })`、`SettingSliderRow`（标题 + 当前值 + `AbsoluteSlider`）。
- 「界面设计」「更新日志」「开源项目利用说明」入口均为 `SettingItemRow` + `>` 箭头。

## 3. 单选枚举 → 底部选择弹窗

- 所有单选设置（主题模式、主题颜色来源、种子配色、配色风格、字体族、屏幕刷新率、动效速度）**统一调用 `BottomSelectDialog`**：
  - Material 3 `ModalBottomSheet`，顶部圆角 28dp，标题 18sp Bold
  - 每个选项行高 ≥ 60dp，16sp 文字自动换行并省略，选中项显示 `Check` 图标
  - 点击选项立即选择并关闭弹窗，列表行右侧同步显示当前值
- **禁止**在设置或二级详情页直接堆放 FilterChip / RadioButton / 一排按钮。

## 4. 控件规范

- 触控热区统一：列表行 ≥ 80dp，弹窗选项 ≥ 60dp，独立按钮 48dp 高。
- 独立功能按钮（恢复默认设置、立即清理缓存、电池优化设置等）使用 `AnimatedButton`（M3 填充按钮），宽度 `widthIn(min = 140.dp, max = 260.dp)`，**不做细长通栏**；文字 `maxLines = 1` + `TextOverflow.Ellipsis`。
- 所有文本（标题、描述、当前值、路径、选项、按钮）必须设置 `maxLines` 与 `overflow = TextOverflow.Ellipsis`，杜绝超出屏幕边界。
- 绝对定位滑块统一使用 `AbsoluteSlider`：按下即定位，松手才持久化，支持 1% 步进。

## 5. 悬浮底部标签栏

- `FloatingNavigationBar`：独立圆角浮岛（`surfaceContainerHigh` + 细描边 + 10dp 阴影），左右 16dp、底部 16dp + 系统导航栏留白，高 72dp，圆角锁定 30dp。
- 4 个等宽图标槽位（左右内边距 10dp），选中项为 56dp 圆形高亮（`primaryContainer`），位置由槽位中心公式统一计算，与图标水平/垂直精确同心；以 EaseOutCubic 280ms 平滑滑向目标项，无突兀闪烁。
- 页面内容统一设置 `contentPadding.bottom = Dimens.BottomContentInset`（128dp）避让悬浮栏。

## 6. 动效规范

- 唯一缓动曲线：**EaseOutCubic** `CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)`。
- 常规时长 **250–350ms**：按压反馈 90ms / 回弹 280ms、标准 280ms、弹窗内容 280ms、页面切换 300ms、列表交错入场 320ms、进度 300ms、退出 250ms。
- 列表交错入场：`Modifier.staggeredEntrance(index)`（淡入 + 上移 12dp + 0.985 缩放，步长 36ms，最多 7 项）；页面切换淡入 + 轻微位移；选择态、状态色与内容高度平滑过渡，无闪烁。
- 全部时长通过 `MotionTokens.scaled()` 同时遵循系统动画缩放设置与「界面设计 → 动效速度」。
- 动效速度四档对应不同倍率与时长（弹窗内显示各自范围）：柔和 0.75×（约 333–427ms）、标准 1×（约 250–320ms）、轻快 1.5×（约 167–213ms）、极速 2×（约 125–160ms）。

## 7. 通用组件清单

| 组件 | 文件 | 职责 |
|---|---|---|
| `SettingItemRow` | `ui/components/SettingItemRow.kt` | 设置列表行（图标 + 标题 + 描述 + 当前值 + `>`） |
| `SettingSliderRow` | `ui/components/SettingItemRow.kt` | 列表行内嵌滑块 |
| `SettingSectionTitle` | `ui/components/SettingItemRow.kt` | 分组标题 |
| `BottomSelectDialog` | `ui/components/BottomSelectDialog.kt` | 底部单选选择弹窗 |
| `FloatingNavigationBar` | `ui/components/FloatingNavigationBar.kt` | 悬浮底部标签栏 |
| `AbsoluteSlider` | `ui/components/AbsoluteSlider.kt` | 绝对定位 M3 滑块 |

## 8. 二级页面与首页入口（1.9.0 起）

- 所有二级页面（`InterfaceDesignPage`、`AboutPage`、`HistoryPage`）统一使用顶部返回箭头 + 标题，状态栏留白，不显示底部悬浮导航栏，进出遵循 EaseOutCubic 淡入 + 轻微位移；系统返回键可回到主界面。
- `AboutPage`：应用信息卡 + `SettingItemRow` 列表，提供 GitHub 项目主页、提交 Issue、更新日志、开源项目利用说明、MIT 许可与 AI 创作声明。
- 首页四个主按钮保持等宽等高：解析地址 / **历史** / 导入 m3u8 / 查看任务。「历史」进入 `HistoryPage`，展示以往成功解析的网络地址，每行右侧注明「已下载」或「未下载」，点击重新解析；解析成功卡片内仍保留「预览视频」按钮。
| `AnimatedButton` / `AnimatedIconButton` | `ui/components/AnimatedComponents.kt` | 带按压反馈的 M3 按钮 |
| `CapsuleLoadingBar` | `ui/components/AnimatedComponents.kt` | 中空圆角轨道 + 胶囊实心条加载动画 |
| `AnimatedTaskCard` / `AnimatedProgressBar` | `ui/components/AnimatedComponents.kt` | 任务卡片与平滑进度条 |
| `BentoCard` / `SwitchRow` | `ui/components/BentoCard.kt` | 低对比度 M3 卡片与开关行 |
| `XixiaColors` / `Dimens` / `MotionTokens` | `ui/theme/`, `core/` | 统一配色、尺寸与动效令牌 |

## 8. 合规边界

- BiliPai（GPL-3.0）、FluxTie（GPL-3.0）、FrameGIF（GPL-3.0-only）均**只作设计与交互参考**，未复制其源码；本项目保持 MIT 许可，声明见 `NOTICE` 与应用内「开源项目利用说明」。

## 9. 2.0.0 补充

- **解析加载反馈**：解析按钮在加载期间不再显示旋转动画，而是变为「取消解析」按钮（`Close` 图标 + 文字），点击立即中断网络请求；加载动画统一放到首页地址卡片下方的 `CapsuleLoadingBar`：一条中空粗体圆角轨道，轨道内一条胶囊形实心圆角条来回滑动，实心条颜色为当前主题的鲜艳显眼色（浅色模式蓝色 `#2979FF`，深色模式白色）。
- **解析成功卡片按钮**：「预览」与「下载并合并」改为左右并排，等宽等高（46dp），沿用全应用锁定的半圆角按钮样式。
- **文件操作**：高版本 Android 不允许直接跳转到任意文件夹，任务页的文件夹按钮改为唤起系统「打开方式」面板（`ACTION_SEND` + `createChooser`），由用户选择系统文件管理、MT 管理器或第三方播放器。
- **合并页输入框**：输出文件名默认为空，以灰色提示显示「merged」，用户无需手动删除默认英文名。

## 10. 2.1.0 补充

- **任务卡片进度条**：`AnimatedTaskCard` 移除 `animateContentSize` 宽度抖动风险，外层二次 `clip(shape)`，进度条严格约束在卡片内容区，不再溢出边界。
- **底栏自定义**（界面设计页）：`dockBackgroundAlpha`（0–100%，0% 仅显示图标）、`dockSplitIcons`（四个独立圆形图标 + 14dp 间隔 + 点击柔和扩散水波纹，水波纹仅在分离模式生效）；底栏支持按住左右滑动实时切页，拖动时切换动画缩短为 170/150ms 以保持丝滑来回。
- **更新日志**：`Changelog.kt` 改为分组详细日志（`ReleaseSection`），覆盖 v1.0.0–v2.1.0；`ChangelogDialog` 顶部提供版本按钮，点击对应版本才显示该版本详情。
- **预览播放器**：全屏按钮移至画面右下角并增大至 48dp；新增预估文件大小与实时网速（`AnalyticsListener.onBandwidthEstimate`）；全屏手势步进上限 ±75 秒；新增「边下边播」后台缓存 MP4 并可切换本地播放。

## 11. 2.2.0 补充

- **全局界面缩放**：`UiDesign.uiScale`（80%–130%，1% 步进），在 `XixiaTheme` 中等比缩放 `Density.density` 与 `fontScale`，保留独立字体大小设置。
- **底栏分离自定义**：`dockSplitIconSize`（40–72dp）、`dockSplitIconGap`（4–32dp）；背景透明度 0–100% 对分离模式与浮岛模式均生效，0% 时完全隐藏圆形背景仅留图标；水波纹仅在分离模式生效。
- **检查更新弹窗**：居中、宽度约 86% 屏宽（最大 420dp）、30dp 圆角，`scrimColor = Color.Transparent` 保持周边透明且底层设置页可见；检查/最新版/标红新版本/下载进度与速度/安装按钮分态展示。
- **外部应用跳转**：`activity-alias .PreviewDownloadActivity`（label「预览下载」）承接 http/https 与 content m3u8 的 ACTION_VIEW，直接解析并进入预览播放器。
- **设置页精简**：更新日志与开源项目利用说明仅保留在「关于」页；设置页新增「检查更新」。

## 12. 2.3.0 补充

- **外部跳转 MIME 适配**：`activity-alias .PreviewDownloadActivity` 拆分为三组过滤器：① 无 MIME 的 http/https；② 带 MIME 的 http/https（`video/*`、HLS 播放列表相关类型）；③ content / file 本地 m3u8。另新增 `ACTION_SEND` + `text/plain` 文本分享入口。Android 规则要求过滤器必须声明 MIME 才能匹配带类型的 Intent，这是此前「预览下载」不出现在系统「打开方式」中的根因。
- **跳转页穿透**：`DownloadEngine.resolve()` 支持目标为网页时自动提取内嵌 m3u8 地址、meta refresh 与脚本跳转目标继续解析（最多 3 层，每层最多 4 个候选），失败时提示中附带已读取到的页面标题。
- **原网页标题命名**：解析标题优先级 = 外部 Intent 带来的标题（`EXTRA_TITLE` / `document_title` / `EXTRA_SUBJECT` / `ClipData` 标签）→ 跳转页或播放页的 `<title>`（`og:title` 兜底、HTML 实体解码）→ 地址查询参数中的标题 → 来源页面（`EXTRA_REFERRER`）的 `<title>` → 地址路径名。清洗规则：折叠空白、长度 ≤160、忽略链接与纯文件名。
- **入口解析**：`MainActivity.handleIncomingIntent()` 统一处理 http/https、content/file、`EXTRA_DOWNLOAD_URL` 与 `ACTION_SEND` 文本（自动分离标题与链接）。

## 13. 2.3.1 补充

- **进度条边界**：`AnimatedProgressBar` 的不确定进度滑块限制在 `[0, width - barWidth]` 内往复（`RepeatMode.Reverse`），两个分支的 Canvas 均启用 `clipToBounds()`，杜绝封装阶段滑块越过轨道与卡片边缘。
- **任务指标胶囊行**：`AnimatedTaskCard.metrics` 在状态文案下方独占一行，使用 `weight(1f)` 等宽三等分胶囊（30dp 高、30dp 半圆角、柔和背景 + 细描边），每项 `maxLines = 1` + 省略号，移除 `/`、`·` 分隔符；下载指标的「已下载 / 预计 / 速度」数值变化不再引起换行与高度跳动。

## 14. 2.4.0 补充

- **任务页总览条**：`TasksPage` 顶部新增 BentoCard 总览，展示「进行中 N 个 · 总速度」与「全部取消」「清理已完成」两个等宽胶囊按钮（沿用 30dp 半圆角与 CompactButtonHeight）；仅存在对应任务时显示。
- **继续下载入口**：失败 / 已取消且 `DownloadTask.canResume` 的任务卡片底部增加整行「继续下载」按钮（`CompactButtonHeight`）；工作目录持久化至 `filesDir/download`，`PersistedTask` 保存完整 `DownloadRequest` JSON。
- **直播流标识**：解析卡片与任务完成文案中明确标注「直播或未结束的播放列表，仅能保存当前可见片段」，颜色使用 `colors.error`。
- **外部跳转范围设置**：`SettingItemRow` + `BottomSelectDialog` 三档（全部链接 / 仅视频、音频与 m3u8（默认）/ 关闭），通过 `activity-alias` 启用状态切换，不改现有 UI 样式。
- **预览播放器增强**：全屏左上/右上为画中画与退出全屏圆形按钮；全屏手势支持左右 ±75 秒快进与左半屏亮度 / 右半屏音量滑动提示浮层；播放速度行与「预估文件大小 / 实时网速」同卡，使用 `BottomSelectDialog` 选择 0.5×–2×。后台音频播放由 `mediaPlayback` 前台服务保活。
- **历史页搜索**：顶部 30dp 半圆角搜索框，按标题 / 域名实时过滤并显示「匹配 X / Y 条记录」。
- **设置备份与排障**：「备份与排障」分组沿用统一列表行与底部单选弹窗；诊断信息脱敏后复制，不含链接鉴权参数与本机用户目录。
- **瘦身与 CI**：release 开启 R8 + 资源压缩（枚举常量名与组件名明确保留），新增 `.github/workflows/ci.yml`。

## 15. 3.0.0 补充

- **品牌与包名**：应用显示名「析下 M3U8」，全称「析下 M3U8 — M3U8 资源解析下载工具」，英文内部名 `XixiaM3U8`，包名 `com.makise.xixia`，GitHub 仓库 `Huxor7/m3u8-parser-downloader`。主题样式改名 `Theme.XixiaM3U8`，语义色板 `XixiaColors` / `LocalXixiaColors`，主题入口 `XixiaTheme`；30dp 半圆角、悬浮底栏与 Material You 动效规范不变。
- **README 与说明精简**：项目介绍突出「m3u8 解析 / m3u8 下载 / 视频解析下载」关键词，移除设计参考、借鉴与 AI 创作声明，仅保留直接依赖库与许可证说明。
- **输出目录接管**：公共输出目录由 `FlowexHLS` 改为 `XixiaM3U8`，`LegacyMigration.migrateOutputDir()` 自动把旧版 `FlowexHLS` / `StreamTie` 的成品文件移入新目录；Release 资产实际文件名为 `XixiaM3U8-<version>.apk` 与 `XixiaM3U8-<version>-source.zip`，通过 asset label 在页面显示中文名 `析下M3U8-<version>.apk` / `析下M3U8-<version>-source.zip`（GitHub 资产文件名仅保留 ASCII，中文需用 label）。
- **检查更新**：GitHub Releases API 切至新仓库，User-Agent 与下载文件名同步为 `XixiaM3U8`。

## 16. 3.1.0 补充

- **自定义请求头弹窗**：`RequestHeadersDialog` 沿用 28dp 顶部圆角 `ModalBottomSheet`、EaseOutCubic 入场、统一输入框配色 `flowexTextFieldColors()` 与 48dp 按钮（140–260dp 宽度）；提供 Referer、Cookie 与「名称: 值」多行请求头编辑，右侧当前值显示「未设置 / 已启用」。仅本机保存，不随设置备份导出，诊断信息脱敏 Cookie 与鉴权头。
- **请求头统一注入**：`CustomHeaders` / `ActiveRequestHeaders` 为 `DownloadEngine.requestBuilder`、`PreviewSizeEstimator` 与 Media3 `DefaultHttpDataSource` 提供一致的请求头；自定义 Referer 优先于自动 Referer，协议头（Host / Content-Length 等）自动忽略。
- **本地崩溃记录**：`DiagnosticLog` 在保留内存日志的同时，将未捕获异常脱敏落盘到应用私有 `filesDir/crashes.log`（最多 3 次），并纳入「反馈问题 → 复制脱敏诊断信息」；不联网、不接入第三方统计。
- **正式发布签名**：release 改用专用 keystore（环境变量注入，不入库；CI 支持 Repository Secrets），3.0.0 及更早版本升级需先导出设置、卸载后重装并导入恢复。

## 17. 3.2.0 补充

- **解析卡片文案**：输入框标题改为「网页或视频地址」，说明粘贴网站播放页会自动穿透提取 m3u8，也支持 m3u8 列表与 mp4 / m4v / mov / webm 直链；占位提示改为「粘贴网页链接、m3u8 地址或视频直链」。首页「支持能力」按 3.2.0 能力全量重写。
- **下载线程数与同时下载数区分**：设置页「同时下载数」保留 1–5（任务级并行），「并发分片数」改名「下载线程数」并提升至 1–64（单任务分片并行，`SettingSliderRow` 1f..64f / 63 steps）；OkHttp Dispatcher 单域名上限同步提升至 128；设置备份与任务请求序列化同步 64 上限。
- **全部取消即时反馈**：`TasksPage` 总览条按钮在 `MainViewModel.cancellingAll` 为 true 时显示旋转 `CircularProgressIndicator` +「正在取消」并禁用重复点击；`DownloadRepository.cancelAllActive()` 立即把活跃任务置为 CANCELLED 并中断全部 OkHttp 请求，迟到进度回调不再覆盖取消态。
- **新图标**：去掉源图外围黑色，生成深蓝渐变圆角底 + 浅蓝三道切口场记板的 `ic_launcher.png` 多密度无黑边图标；后续移除自适应图标 XML 覆盖，直接使用完整 PNG 原图以兼容各桌面裁切规则。
- **预览返回稳定性**：`PreviewActivity` 仅在非 finishing 且真正退到后台时启动 `mediaPlayback` 服务、仅非 finishing 时进入画中画；播放器初始化与服务启动增加异常兜底；`HomePage` 先消费一次性预览请求再启动预览。

## 18. 3.3.0 补充

- **历史清理入口**：顶部标题栏右侧新增「清理」描边按钮（带 `DeleteSweep` 图标）；进入清理模式后返回箭头变为关闭，副标题显示「已选 N / 总数 · 不删除已下载文件」。
- **三种清理方式**：每条历史右侧新增 `colors.error` 红色 `DeleteOutline` 垃圾桶图标，点击单独删除；清理模式每行左侧显示 `Checkbox`，点行切换勾选，支持「全选 / 取消全选」（搜索时仅作用于当前匹配项）与「删除所选 (N)」；工具栏另提供红色「全部清理」入口。批量与全部清理弹出统一确认对话框（红色确认按钮），明确仅删除解析记录、不删除已下载文件。
- **数据层**：`ParseHistoryStore.delete(urls: Collection<String>)` 支持批量过滤删除，`MainViewModel.deleteHistoryEntries(urls: Set<String>)` 暴露给界面；单条删除同步清理勾选态。
