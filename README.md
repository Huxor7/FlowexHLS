<div align="center">

# FlowexHLS · 流源析取

**为流畅而生 · Android m3u8 / HLS 下载、MP4 封装与预览工具**

![Platform](https://img.shields.io/badge/Platform-Android%2017%20(API%2037)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Min SDK](https://img.shields.io/badge/minSdk-26-3DDC84?style=flat-square)
![Language](https://img.shields.io/badge/Kotlin-2.3.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose%20Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-green?style=flat-square)
![AI](https://img.shields.io/badge/AI-DeepSeek%20V4.1%20Flash%20%2F%20HY%204.1%20Flash%20%2F%20MiniMax--M4-8A2BE2?style=flat-square)

[功能特性](#-功能特性) · [新技术与开源项目](#-新技术与开源项目) · [下载安装](#-下载安装) · [从源码构建](#-从源码构建) · [AI 创作声明](#-ai-创作声明) · [许可证与免责声明](#-许可证与免责声明) · [问题反馈](#-问题反馈)

</div>

---

## 📌 项目简介

**FlowexHLS**（应用名「流源析取」）是一款面向 Android 的 m3u8 / HLS 视频下载与本地媒体处理工具，基于 **Kotlin + Jetpack Compose Material 3 + Material You + AndroidX Media3** 构建，采用原生 Material 3、动态配色与统一动效体系。

支持 Master / Media 播放列表、TS / fMP4、AES-128 加密、`EXT-X-BYTERANGE` 与独立音轨；通过 **Media3 Extractor + Mp4Muxer 纯 Java 封装** 输出 MP4 / M4A，不依赖原生 FFmpeg 库，安装包更小，也避免 16 KB 页大小设备的原生库兼容问题。

> 个人 AI 练习作品，免费开源、非商业用途。

---

## ✨ 功能特性

- **解析与下载**
  - 粘贴剪贴板地址或导入本地 m3u8；也支持 **mp4 / m4v / mov / webm 直链**与 Range 断点续传；解析中可随时「取消解析」
  - 首页「历史」记录已解析地址，支持按标题或域名搜索，并标注「已下载 / 未下载」
  - 多清晰度与独立音轨选择；视频 + 音频 / 仅视频 / 仅音频，自动合并为 MP4（或 M4A）
  - 直播 / 未结束列表自动识别并提示「仅保存当前可见片段」
  - **同时下载数 1–5**（超出自动排队）+ 并发分片数 1–32，前台服务保活与断点续传
  - 暂停 / 取消 / 重试、中断任务「继续下载」，实时速度、大小与进度
- **任务中心**
  - 顶部总览条显示进行中数量与总速度，支持「全部取消」「清理已完成」
  - 下载历史持久化，重启应用不丢失；未完成任务可一键续传
  - 多任务汇总通知 + 逐任务通知，通知栏「取消」精确对应具体任务
  - 「打开方式」唤起系统分享面板，可选择系统文件管理、MT 管理器或第三方播放器
  - 删除任务二次确认（仅删除记录 / 同时删除文件）
- **预览与合并**
  - 支持其他应用跳转进来「预览下载」（范围可调：仅视频与 m3u8 / 全部链接 / 关闭）
  - 应用内播放器支持 HLS 与直接视频：画中画、后台音频播放、0.5×–2× 倍速、绝对定位进度条、音量 / 亮度调节与全屏手势（左右 ±75 秒、左侧亮度、右侧音量）
  - 预估文件大小与实时网速显示；支持「边下边播」后台缓存 MP4，完成后一键切换本地播放
  - 本地音视频合并为 MP4，非 AAC 音频自动转码；输出文件名默认灰色提示 `merged`
- **界面与隐私**
  - 原生 Material 3、Material You（HCT）动态配色、9 种配色风格、14 套种子色、浅色 / 深色 / AMOLED
  - 锁定 30dp 半圆角、悬浮底部导航（背景透明度 0–100%、图标分离 + 大小/间隔自定义与水波纹、按住滑动切页）、软件界面缩放 80%–130%、底部单选弹窗、EaseOutCubic 四档真实倍速动效
  - 设置一键备份 / 恢复、脱敏诊断信息与 Issue 反馈；无账号、无广告、无统计 SDK，全部在设备本地完成

---

## 🧩 新技术与开源项目

### 本版本采用的技术

| 技术 | 应用 |
| --- | --- |
| Jetpack Compose **Material 3** | 全应用原生 M3 组件、`SettingItemRow` 列表行、`BottomSelectDialog` 单选弹窗、可自定义悬浮底部导航（背景透明度、图标分离、点击水波纹） |
| Material You / MaterialKolor (HCT) | 系统壁纸动态取色、种子色调色板与浅色 / 深色 / AMOLED 主题 |
| `MotionTokens` 动效体系 | 统一 EaseOutCubic 缓动与四档真实倍速（0.75× / 1× / 1.5× / 2×），遵循系统动画缩放 |
| Coroutines + `Mutex` 任务队列 | 1–5 个同时下载数排队调度、`QUEUED` 阶段与实时状态流 |
| DataStore Preferences | 设置、解析历史与任务记录持久化；旧版数据自动迁移 |
| `ACTION_SEND` + `createChooser` | 适配高版本 Android 文件夹访问限制，唤起系统「打开方式」 |
| AndroidX Media3 | HLS 预览播放、TS / fMP4 解复用、MP4 / M4A 封装与本地音视频合并 |
| Media3 `AnalyticsListener.onBandwidthEstimate` | 预览播放器实时网速采样与平滑显示；边下边播时优先展示后台缓存速度 |
| `PreviewSizeEstimator` | 三级文件大小预估：解析 `EXT-X-BYTERANGE`、Range 探测首分片 × 分片数、码率 × 时长兜底 |
| Compose `pointerInput` 手势与扩散动画 | 底栏按住左右滑动实时切页（跨阈值切换 + 缩短转场）、图标分离模式下柔和短促的水波纹扩散 |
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

### 设计参考项目

- **[FrameGIF](https://github.com/yuncold/FrameGIF)**（GPL-3.0-only）：UI 视觉风格与动效节奏**设计思路参考**，Compose 动效组件为独立实现，未复制其任何代码。
- **[BiliPai](https://github.com/jay3-yy/BiliPai)**（GPL-3.0）：设置列表行、底部单选弹窗与悬浮导航栏交互**设计思路参考**，组件为独立实现，未复制其任何代码。
- **[FluxTie](https://github.com/makise2060/FluxTie)**、**[fluxdo](https://github.com/Lingyan000/fluxdo)**：早期视觉风格参考，未复制代码。

本项目不包含上述 GPL-3.0 项目的任何源码，仍以 MIT 许可发布。完整版权与许可清单见 [NOTICE](NOTICE)，应用内「设置 → 关于 流源析取 → 开源项目利用说明」同步收录。

---

## 📦 下载安装

请前往 GitHub Releases 下载最新版（**推荐 v2.4.0**，新增直接视频下载与断点续传、中断任务继续、画中画与后台音频播放、外部跳转范围开关、设置备份恢复与诊断反馈，并完成多任务通知与 R8 瘦身；也可在设置页直接检查更新）：

👉 **[Releases · FlowexHLS](https://github.com/Huxor7/FlowexHLS/releases/latest)**

安装后授予通知权限；如需保存到公共「下载 / FlowexHLS」目录，请开启「所有文件访问权限」，否则默认使用应用私有目录。

> 仓库不提交 APK 等构建产物，安装包仅通过 Releases 发布。

---

## 🔧 从源码构建

- JDK 17、Android SDK Platform 37、Build-Tools 36.0.0
- Gradle Wrapper 9.7.1，可访问 Maven 仓库

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

产物位置：`app/build/outputs/apk/debug/app-debug.apk`。

---

## 🤖 AI 创作声明

- 本项目是**个人 AI 练习作品**，非商业项目，与任何 AI 模型厂商无隶属、合作或背书关系。
- 主要代码、文档与测试由 **DeepSeek V4.1 Flash** 与 **HY 4.1 Flash** 辅助创作；**2.0.0 的 Material 3 UI 与动画效果由 MiniMax-M4 模型重构**。
- 需求提出、功能取舍、真机测试与迭代验证由作者完成；AI 生成代码可能存在缺陷，欢迎通过 Issues 反馈。

---

## ⚖️ 许可证与免责声明

本项目以 **[MIT License](LICENSE)** 开源，第三方依赖与参考项目声明见 [NOTICE](NOTICE)。

本软件仅作为技术工具，用于下载与处理**您拥有版权、已获授权或允许离线保存**的媒体内容；禁止用于侵权、传播违法内容或绕过 DRM / 访问控制。软件按「现状（AS IS）」提供，不附带任何担保；作者不提供、不托管、不传播任何第三方视频资源。若涉及权利争议，请通过 Issue 联系处理。

---

## 🐛 问题反馈

- 🐞 [提交 Bug](https://github.com/Huxor7/FlowexHLS/issues/new?template=bug_report.yml)
- 💡 [提交优化建议](https://github.com/Huxor7/FlowexHLS/issues/new?template=feature_request.yml)

提交时请附应用版本、设备与系统版本、复现步骤与错误提示，**请勿包含隐私链接或敏感信息**。

---

## 📜 更新日志

应用内「设置 → 关于 流源析取 → 更新日志」保留自 **v1.0.0** 起的完整记录。**v2.4.0**：直接视频下载与 Range 断点续传、中断任务继续下载、直播流提示、任务页总览与批量操作、播放器 PiP / 后台音频 / 亮度音量手势 / 0.5×–2× 倍速、外部跳转范围三档开关、多任务汇总与逐任务精确取消通知、设置备份恢复与脱敏诊断反馈、工作目录迁移至 filesDir、R8 瘦身至约 3 MB、GitHub Actions；**v2.3.1**：封装进度条越界修复、任务指标独立胶囊行（消除数字变化跳动）；**v2.3.0**：外部跳转补全 MIME 类型匹配（视频 / HLS 播放列表均会出现在「打开方式」）、跳转页自动穿透、解析名称改用原网站当前页面标题、来源页面标题回溯、文本分享入口；**v2.2.0**：「预览下载」外部跳转、应用内检查更新与下载安装、软件界面缩放、图标分离大小与间隔自定义、透明度对分离模式生效、全新应用图标、设置页精简；**v2.1.0**：任务进度条溢出修复、详细版本日志与版本按钮切换、预览播放器大更新（全屏按钮位置、预估大小与实时网速、±75 秒步进、边下边播）、底栏背景透明度 / 图标分离 / 水波纹 / 滑动切页；**v2.0.0（大更新）**：更名「流源析取」（内部标识 FlowexHLS），解析可取消 + 胶囊加载条，同时下载数最多 5 个，预览 / 下载按钮并排，系统「打开方式」面板，下载历史持久化，并修复多项 Bug、优化 Material 3 UI 与动画。
