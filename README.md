<div align="center">

<img src="docs/app-icon.png" width="140" alt="析下 M3U8 应用图标">

# 析下 M3U8 — M3U8 资源解析下载工具

**Android 上的 m3u8 解析、m3u8 下载与视频解析下载工具：支持 HLS / m3u8 / mp4 直链、边下边播与 MP4 封装**

![Platform](https://img.shields.io/badge/Platform-Android%2017%20(API%2037)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Min SDK](https://img.shields.io/badge/minSdk-26-3DDC84?style=flat-square)
![Language](https://img.shields.io/badge/Kotlin-2.3.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose%20Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-green?style=flat-square)

[界面预览](#-界面预览) · [功能特性](#-功能特性) · [技术说明](#-技术说明) · [下载安装](#-下载安装) · [从源码构建](#-从源码构建) · [许可证与免责声明](#-许可证与免责声明) · [问题反馈](#-问题反馈)

</div>

---

## 📌 项目简介

**析下 M3U8**（英文内部名 **XixiaM3U8**）是一款 Android 端的 **m3u8 资源解析下载**与**视频解析下载**工具，面向 M3U8 / HLS 流媒体与 mp4 / m4v / mov / webm 视频直链，提供解析、预览、下载、断点续传与本地封装。基于 **Kotlin + Jetpack Compose Material 3 + Material You + AndroidX Media3** 构建。

支持 Master / Media 播放列表、TS / fMP4、AES-128 加密、`EXT-X-BYTERANGE` 与独立音轨；通过 **Media3 Extractor + Mp4Muxer 纯 Java 封装**输出 MP4 / M4A，不依赖原生 FFmpeg 库，安装包更小，也避免 16 KB 页大小设备的原生库兼容问题。

免费开源、无账号、无广告、无统计 SDK，解析与下载全部在设备本地完成。

## 📱 界面预览

<table align="center">
  <tr>
    <td align="center" valign="top"><img src="docs/screenshots/home-resolved.jpg" width="230" alt="首页 · 解析成功"><br><sub><b>首页 · 解析成功</b></sub></td>
    <td align="center" valign="top"><img src="docs/screenshots/home-dark.jpg" width="230" alt="首页 · 支持能力（深色）"><br><sub><b>首页 · 支持能力（深色）</b></sub></td>
    <td align="center" valign="top"><img src="docs/screenshots/tasks.jpg" width="230" alt="下载任务 · 进度总览"><br><sub><b>下载任务 · 进度总览</b></sub></td>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="docs/screenshots/history.jpg" width="230" alt="解析历史 · 搜索与清理"><br><sub><b>解析历史 · 搜索与清理</b></sub></td>
    <td align="center" valign="top"><img src="docs/screenshots/settings.jpg" width="230" alt="设置 · 下载与存储"><br><sub><b>设置 · 下载与存储</b></sub></td>
    <td align="center" valign="top"><img src="docs/screenshots/request-headers.jpg" width="230" alt="自定义请求头 · 防盗链与适用域名"><br><sub><b>自定义请求头 · 防盗链与适用域名</b></sub></td>
  </tr>
  <tr>
    <td></td>
    <td align="center" valign="top"><img src="docs/screenshots/preview.jpg" width="230" alt="视频预览 · 播放与边下边播"><br><sub><b>视频预览 · 播放与边下边播</b></sub></td>
    <td></td>
  </tr>
</table>

---

## ✨ 功能特性

- **m3u8 解析与视频解析下载**
  - 粘贴剪贴板 m3u8 地址或导入本地 m3u8；同时支持 **mp4 / m4v / mov / webm 视频直链**与 Range 断点续传；解析中可随时「取消解析」
  - 跳转页自动穿透：中转页、播放页中的内嵌 m3u8、meta refresh 与脚本跳转地址自动提取继续解析
  - 解析成功后的默认名称优先取原网站当前页面标题（外部应用标题 / 网页 `<title>` / 来源页面标题），也可手动重命名
  - 直播 / 未结束播放列表自动识别并提示「仅保存当前可见片段」
  - 自定义请求头（Referer / Cookie / 任意 Header）：适配需要登录态或防盗链的源站，解析、下载与预览统一生效，仅本机保存且不随设置备份导出
  - 首页「历史」记录已解析地址，支持按标题或域名搜索、标注「已下载 / 未下载」；可单条红色垃圾桶删除、勾选多条批量删除或全部清理（仅删记录，不删已下载文件）
  - 多清晰度与独立音轨选择；视频 + 音频 / 仅视频 / 仅音频，自动封装为 MP4（或 M4A）
- **下载与任务中心**
  - **同时下载数 1–5**（超出自动排队）+ 单任务下载线程数 1–64，前台服务保活与断点续传
  - 暂停 / 取消 / 重试、中断任务「继续下载」，实时速度、已下载 / 预计大小与进度
  - 顶部总览条显示进行中数量与总速度，支持「全部取消」「清理已完成」
  - 多任务汇总通知 + 逐任务通知，通知栏「取消」精确对应具体任务
  - 「打开方式」唤起系统分享面板；删除任务二次确认（仅删除记录 / 同时删除文件）
- **预览与合并**
  - 支持其他应用跳转进来「预览下载」（范围可调：仅视频与 m3u8 / 全部链接 / 关闭）
  - 应用内播放器支持 HLS 与直接视频：画中画、后台音频播放、0.5×–2× 倍速、绝对定位进度条、音量 / 亮度调节与全屏手势（左右 ±75 秒、左侧亮度、右侧音量）
  - 预估文件大小与实时网速显示；支持「边下边播」后台缓存 MP4，完成后一键切换本地播放
  - 本地音视频合并为 MP4，非 AAC 音频自动转码
- **界面与工具**
  - 原生 Material 3、Material You（HCT）动态配色、9 种配色风格、14 套种子色、浅色 / 深色 / AMOLED
  - 锁定 30dp 半圆角、悬浮底部导航（背景透明度 0–100%、图标分离 + 大小/间隔自定义与水波纹、按住滑动切页）、软件界面缩放 80%–130%、底部单选弹窗、EaseOutCubic 四档动效
  - 设置一键备份 / 恢复、应用内检查更新与下载安装、脱敏诊断信息（含本地崩溃记录）与 Issue 反馈

---

## 🧩 技术说明

| 技术 | 应用 |
| --- | --- |
| Jetpack Compose **Material 3** | 全应用原生 M3 组件、`SettingItemRow` 列表行、`BottomSelectDialog` 单选弹窗、可自定义悬浮底部导航 |
| Material You / MaterialKolor (HCT) | 系统壁纸动态取色、种子色调色板与浅色 / 深色 / AMOLED 主题 |
| `MotionTokens` 动效体系 | 统一 EaseOutCubic 缓动与四档真实倍速（0.75× / 1× / 1.5× / 2×） |
| Coroutines + `Mutex` 任务队列 | 1–5 个同时下载数排队调度、`QUEUED` 阶段与实时状态流 |
| DataStore Preferences | 设置、解析历史与任务记录持久化 |
| AndroidX Media3 | HLS / 直接视频预览播放、TS / fMP4 解复用、MP4 / M4A 封装与本地音视频合并 |
| `PreviewSizeEstimator` | 三级文件大小预估：`EXT-X-BYTERANGE`、Range 探测首分片 × 分片数、码率 × 时长兜底 |
| `activity-alias` + `Density` 等比缩放 | 「预览下载」外部跳转入口及三档范围开关；全应用 dp / sp 等比界面缩放 |
| Range 断点续传 + `filesDir` 工作目录 | 直接视频流式下载与未完成分片持久化，系统清缓存不丢失续传进度 |
| Media3 PiP + `mediaPlayback` 前台服务 | 画中画与退到后台后的音频保活播放 |
| R8 + 资源压缩 | 自动剔除未引用图标与资源，安装包从约 24 MB 降至约 3 MB |
| GitHub Releases API + `FileProvider` | 应用内检查更新、APK 下载进度与速度展示、调起系统安装界面 |

### 主要开源依赖

| 项目 | 版本 | 许可证 | 用途 |
| --- | --- | --- | --- |
| [Kotlin](https://github.com/JetBrains/kotlin) | 2.3.21 | Apache-2.0 | 开发语言与协程 |
| [Jetpack Compose / AndroidX](https://github.com/androidx/androidx) | BOM 2026.05.01 | Apache-2.0 | 声明式 UI、生命周期与 DataStore |
| [MaterialKolor](https://github.com/jordond/materialkolor) | 5.0.1 | MIT | Material You HCT 动态调色 |
| [OkHttp](https://github.com/square/okhttp) | 5.3.2 | Apache-2.0 | 播放列表与分片网络请求 |
| [Kotlin Coroutines](https://github.com/Kotlin/kotlinx.coroutines) | 1.11.0 | Apache-2.0 | 并发与异步 |
| [AndroidX Media3](https://github.com/androidx/media) | 1.11.2 | Apache-2.0 | 预览、解复用、封装与合并 |

完整第三方许可清单见 [NOTICE](NOTICE)，应用内「设置 → 关于 析下 M3U8 → 开源项目利用说明」同步收录。

---

## 📦 下载安装

请前往 GitHub Releases 下载最新版（**推荐 v3.3.1**，全量审计修复断点续传、即时取消、防盗链隔离与后台播放；也可在设置页直接检查更新）：

👉 **[Releases · m3u8-parser-downloader](https://github.com/Huxor7/m3u8-parser-downloader/releases/latest)**

Release 页面显示为 `析下M3U8-<版本>.apk`（实际下载文件名为 `XixiaM3U8-<版本>.apk`，R8 瘦身版，约 3 MB）。3.1.0 起使用专用正式签名证书。安装后授予通知权限；如需保存到公共「下载 / XixiaM3U8」目录，请开启「所有文件访问权限」，否则默认使用应用私有目录。

> **从 3.1.0+ 升级到 3.3.1**：使用同一正式签名证书，可直接覆盖安装，设置与历史自动保留。
>
> **从 3.0.0 及更早升级到 3.1.0+**：因切换正式签名，无法直接覆盖安装。请先在旧版「设置 → 备份与排障」导出设置 JSON，再卸载旧版、安装新版并导入恢复；公共「下载 / XixiaM3U8」目录中的成品文件不受影响，应用私有解析 / 下载历史无法跨签名迁移。

> **从 2.x 升级**：3.0.0 使用全新包名，系统会作为新应用安装，不会覆盖旧版。公共目录中旧版「FlowexHLS」「StreamTie」的已下载文件会自动接管到「XixiaM3U8」；旧版的私有设置与解析 / 下载历史受 Android 沙箱限制无法自动读取，可先在旧版「设置 → 备份与排障」导出 JSON，再在新版导入恢复。

> 仓库不提交 APK 等构建产物，安装包仅通过 Releases 发布。

---

## 🔧 从源码构建

- JDK 17、Android SDK Platform 37、Build-Tools 36.0.0
- Gradle Wrapper，可访问 Maven 仓库

```bash
./gradlew testDebugUnitTest
./gradlew assembleRelease assembleDebug
```

产物位置：`app/build/outputs/apk/release/app-release.apk`（R8 瘦身、使用正式发布签名，需通过环境变量注入 keystore）与 `app/build/outputs/apk/debug/app-debug.apk`。

---

## ⚖️ 许可证与免责声明

本项目以 **[MIT License](LICENSE)** 开源，第三方依赖许可见 [NOTICE](NOTICE)。

本软件仅作为技术工具，用于下载与处理**您拥有版权、已获授权或允许离线保存**的媒体内容；禁止用于侵权、传播违法内容或绕过 DRM / 访问控制。软件按「现状（AS IS）」提供，不附带任何担保；作者不提供、不托管、不传播任何第三方视频资源。若涉及权利争议，请通过 Issue 联系处理。

---

## 🐛 问题反馈

- 🐞 [提交 Bug](https://github.com/Huxor7/m3u8-parser-downloader/issues/new?template=bug_report.yml)
- 💡 [提交优化建议](https://github.com/Huxor7/m3u8-parser-downloader/issues/new?template=feature_request.yml)

提交时请附应用版本、设备与系统版本、复现步骤与错误提示，**请勿包含隐私链接或敏感信息**。

---

## 📜 更新日志

应用内「设置 → 关于 析下 M3U8 → 更新日志」保留自 **v1.0.0** 起的完整记录。**v3.0.0**：全新品牌「析下 M3U8」与全新包名 `com.makise.xixia`，仓库更名为 `m3u8-parser-downloader`，公共目录旧文件自动接管；**v2.4.0**：直接视频下载与 Range 断点续传、中断任务继续、直播流提示、任务页总览与批量操作、播放器 PiP / 后台音频 / 亮度音量手势 / 0.5×–2× 倍速、外部跳转范围三档开关、多任务汇总与逐任务精确取消通知、设置备份恢复与诊断反馈、工作目录迁移至 filesDir、R8 瘦身、GitHub Actions；**v2.3.1**：封装进度条越界修复、任务指标独立胶囊行；**v2.3.0**：外部跳转补全 MIME 类型匹配、跳转页自动穿透、解析名称改用原网站当前页面标题、文本分享入口；**v2.2.0**：「预览下载」外部跳转、应用内检查更新与下载安装、软件界面缩放、图标分离大小与间隔自定义、全新应用图标、设置页精简；**v2.1.0**：任务进度条溢出修复、详细版本日志与版本按钮、预览播放器大更新、底栏透明度 / 图标分离 / 水波纹 / 滑动切页；**v2.0.0**：更名「流源析取」（内部标识 FlowexHLS），解析可取消、同时下载数最多 5 个、系统「打开方式」、下载历史持久化与多项 Bug 修复。
