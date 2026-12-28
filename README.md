<div align="center">

# StreamTie

**为流畅而生 · 简洁好用的 Android m3u8 视频下载、封装与预览工具**

![Platform](https://img.shields.io/badge/Platform-Android%2017%20(API%2037)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Min SDK](https://img.shields.io/badge/minSdk-26-3DDC84?style=flat-square)
![Language](https://img.shields.io/badge/Kotlin-2.3.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-green?style=flat-square)
![AI](https://img.shields.io/badge/AI%20Practice-DeepSeek%20V4.1%20Flash%20%2F%20HY%204.1%20Flash-8A2BE2?style=flat-square)

[功能特性](#-功能特性) · [下载安装](#-下载与安装) · [从源码构建](#-从源码构建) · [AI 创作声明](#-ai-创作声明) · [开源声明](#-开源项目与许可证) · [免责声明](#-免责声明) · [问题反馈](https://github.com/Huxor7/StreamTie/issues)

</div>

---

## 📌 项目简介

**StreamTie** 是一款面向 Android 的 m3u8 / HLS 视频下载与本地媒体处理工具，使用 **Kotlin + Jetpack Compose + Material 2 + Media3** 开发，采用 Material You 动态配色与液态玻璃（Liquid Glass）视觉元素。

它可以把 HLS 播放列表（Media / Master、TS / fMP4、AES-128 加密、EXT-X-BYTERANGE、独立音轨 / 混流）下载到本地，并通过 **纯 Java 的 Media3 Extractor + Mp4Muxer** 直接封装为可播放的 MP4 / M4A，**不依赖原生 FFmpeg 库**，因此安装包更小，也不会遇到 16 KB 页大小设备的原生库兼容问题。同时提供在线预览播放器、本地音视频合并、实时任务进度、高度可定制的界面设计设置等功能。

> 本项目是**个人 AI 练习作品**，免费开源，不含任何商业用途。作者并非 Android 专业开发者，项目主要用于学习 Android 开发与 AI 辅助编程。

---

## ✨ 功能特性

- **m3u8 解析与下载**
  - 支持 Master / Media 播放列表、多码率清晰度、独立音频音轨、嵌套主列表
  - 支持 AES-128 加密分片（本地解密）、`EXT-X-BYTERANGE` 切片、fMP4（`EXT-X-MAP`）
  - 支持粘贴剪贴板地址、导入本地 m3u8 文件解析
  - 下载前可重命名文件，默认采用网址给出的文件名
  - 下载内容可选：**视频 + 音频 / 仅视频 / 仅音频**（仅音频输出 M4A）
  - 并发分片下载，可在设置中调整 **1–32** 并发数
  - 自动合并为 MP4，也可关闭合并保留本地 m3u8
- **任务中心**
  - 实时进度条、分片进度（已完成 / 总数）、已下载大小与预估总大小、实时下载速度
  - 完成后可直接调用系统播放器播放，或跳转到所在文件夹
  - 删除任务二次确认，可选择「仅删除记录」或「删除文件与记录」
  - 前台服务保活（通知栏实时进度 + 取消按钮 + WakeLock）
- **视频预览**
  - 应用内不透明迷你播放器：播放 / 暂停、绝对定位进度条、音量与亮度调节
  - 全屏模式：全屏后可左右滑动调整进度，按手势距离最多快进 / 快退 ±30 秒
- **本地音视频合并**
  - 将任意本地视频 + 音频合并为 MP4；视频轨直拷，非 AAC 音频自动转码为 AAC
- **界面与个性化**
  - Material You（HCT）动态配色、9 种配色风格、14 套预置种子色、深色 / AMOLED 纯黑
  - 液态玻璃 Dock（完整折射 / 轻量模糊 / 关闭三档性能模式）
  - 独立「界面设计」二级页面：圆角风格与大小、字体族与 1% 步进字号缩放、刷新率偏好、动效速度
  - 底部导航栏透明背景、选中按钮胶囊高亮
- **隐私与本地优先**
  - 无账号、无广告、无统计 SDK；所有下载与封装均在设备本地完成
  - 输出目录可选公共「下载 / StreamTie」或应用私有目录（Android 11+ 按权限自动回退）

---

## 🏷️ 用途标签

`#Android` `#Kotlin` `#JetpackCompose` `#m3u8` `#m3u8下载器` `#HLS` `#视频下载` `#音视频合并` `#MP4封装` `#MaterialYou` `#LiquidGlass` `#Media3` `#AI创作` `#个人练习作品`

> 用途定位：**学习交流 / 个人媒体备份与格式转换工具**。请仅下载你有权保存的内容，详见[免责声明](#-免责声明)。

---

## 📱 运行环境

| 项目 | 说明 |
| --- | --- |
| 目标与编译 SDK | **Android 17 (API 37)**，适配 Android 17 全面屏与边缘到边缘显示 |
| 最低系统 | Android 8.0 (API 26) |
| 已测试环境 | 用户提供的 Android 17（API 37）真机环境；JVM / Robolectric 单元测试（28 项全部通过） |
| 安装包 | Debug 签名，约 25 MB，仅包含 `arm64-v8a` / `armeabi-v7a` ABI 筛选配置 |
| 权限 | 网络、通知（Android 13+）、前台服务、WakeLock、「所有文件访问权限」（可选，用于保存到公共下载目录） |

> 项目在 Android 17 上已完成适配与实机测试运行。由于不同厂商系统与网络环境存在差异，无法保证所有设备上“零问题”，遇到异常欢迎提交 [Issue](https://github.com/Huxor7/StreamTie/issues)。

---

## 🧱 技术栈

| 分类 | 选型 |
| --- | --- |
| 语言与构建 | Kotlin 2.3.21、AGP 9.4.0、Gradle 9.7.1、JDK 17 |
| UI | Jetpack Compose（BOM 2026.05.01）、Material 2 组件基座、Material 3 配色承载 |
| 动态配色 | MaterialKolor 5.0.1（HCT 种子色 / Material You） |
| 液态玻璃 | miuix-blur 0.9.4 + 自研 `Lens.kt` SDF 折射着色器（移植自 AndroidLiquidGlass，Apache-2.0） |
| 网络 | OkHttp 5.3.2 |
| 媒体处理 | AndroidX Media3 1.11.2（ExoPlayer / Extractor / Muxer / Transformer） |
| 状态与存储 | Kotlin Coroutines 1.11.0、StateFlow、DataStore Preferences |
| 测试 | JUnit 4.13.2、Robolectric 4.16 |

### 项目结构

```text
StreamTie/
├── app/src/main/java/com/makise/streamtie/
│   ├── MainActivity.kt          # 主界面、Dock 导航、权限与背景录制
│   ├── PreviewActivity.kt       # 独立预览播放器（含全屏手势快进）
│   ├── core/                    # 设置存储、ViewModel、更新日志、开源声明
│   ├── data/                    # m3u8 解析、下载引擎、分片拼接、MP4 封装、任务仓库
│   └── ui/                      # 主题、组件（玻璃 Dock / 滑块 / 卡片）与页面
├── app/src/test/                # 28 项单元测试与本地测试素材
├── LICENSE                      # MIT License
├── NOTICE                       # 第三方库版权与许可证声明
└── README.md
```

---

## 📦 下载与安装

请前往 **GitHub Releases** 下载最新版本：

👉 **[Releases · StreamTie v1.6.0](https://github.com/Huxor7/StreamTie/releases/latest)**

Release 仅保留最新 **v1.6.0** 版本，包含：

| 文件 | 说明 |
| --- | --- |
| `StreamTie-1.6.0.apk` | 可直接安装的 Debug 版 APK（Android 8.0+） |
| `StreamTie-1.6.0-source.zip` | 完整工程源码包（不含构建产物） |

安装步骤：

1. 下载并安装 APK（首次安装需允许「安装未知来源应用」）；
2. 首次启动按提示授予通知权限；
3. 如需保存到公共「下载 / StreamTie」目录，请按提示开启「所有文件访问权限」，否则默认保存到应用私有目录（不影响下载与播放）；
4. 在「下载」页粘贴 m3u8 地址 → 解析 → 选择清晰度 / 下载内容 → 开始下载。

> 仓库中**不提交** APK、构建目录、压缩包等产物，避免文件混乱；所有构建产物仅通过 Releases 发布。

---

## 🔧 从源码构建

环境要求：

- JDK 17
- Android SDK Platform 37（Android 17）
- Android SDK Build-Tools 36.0.0
- 网络可访问 Maven 仓库（项目默认使用腾讯云 / 阿里云镜像，可按需修改 `settings.gradle.kts`）

```bash
# 编译 Debug APK
./gradlew assembleDebug

# 运行全部单元测试
./gradlew testDebugUnitTest
```

产物位置：`app/build/outputs/apk/debug/app-debug.apk`。

> 说明：项目使用 Gradle Wrapper 9.7.1，`gradle-wrapper.properties` 指向腾讯镜像；如在海外网络构建，可自行改为官方 `services.gradle.org` 地址。

---

## 🤖 AI 创作声明

- 本项目是**个人 AI 练习作品**，非商业项目，亦非团队商业产品。
- 项目的主要代码、文档与测试在 AI 编程助手协助下生成，主要使用的模型为 **DeepSeek V4.1 Flash** 与 **HY 4.1 Flash**。
- 需求提出、功能设计取舍、真机测试、问题反馈与迭代验证由作者完成；AI 负责代码生成、重构与文案草拟。
- AI 生成的代码可能存在缺陷、遗漏或不够严谨之处，本人能力有限，无法保证所有边界场景正确。欢迎通过 Issues 指出问题或提出优化建议。
- 本项目不代表任何 AI 模型厂商或第三方平台的立场，与它们不存在隶属、合作或背书关系。

---

## ⚖️ 开源项目与许可证

本项目以 **MIT License** 开源，完整许可文本见 [LICENSE](LICENSE)；第三方库版权、许可证与参考项目说明见 [NOTICE](NOTICE)。应用内「设置 → 开源项目利用说明」也内置了同样的清单。

### 主要运行时依赖

| 项目 | 版本 | 许可证 | 用途 |
| --- | --- | --- | --- |
| Kotlin | 2.3.21 | Apache-2.0 | 开发语言与协程 |
| Jetpack Compose / AndroidX | BOM 2026.05.01 等 | Apache-2.0 | 声明式 UI 与基础组件 |
| MaterialKolor | 5.0.1 | MIT | Material You 动态取色 |
| miuix-blur | 0.9.4 | Apache-2.0 | 背景模糊与液态玻璃底座 |
| OkHttp | 5.3.2 | Apache-2.0 | 网络请求 |
| Kotlinx Coroutines | 1.11.0 | Apache-2.0 | 并发与异步 |
| AndroidX Media3 | 1.11.2 | Apache-2.0 | HLS 预览、解复用、MP4 封装与音视频合并 |

测试依赖：JUnit 4（EPL-1.0）、Robolectric（MIT），不打包进 APK。

### 设计参考与代码移植说明

| 项目 | 许可证 | 说明 |
| --- | --- | --- |
| [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) | Apache-2.0 | `Lens.kt` 中的圆角矩形 SDF 折射与色散着色器按其 Apache-2.0 许可移植（保留源码头注释） |
| [FluxTie](https://github.com/makise2060/FluxTie) | GPL-3.0 | **仅作设计语言、主题架构、悬浮 Dock 与项目结构参考，未复制其源代码**；本项目不包含 GPL 代码 |
| [fluxdo](https://github.com/Lingyan000/fluxdo) | 详见上游 | 仅 UI 视觉风格参考，未复制代码 |

> 若您认为本项目中有任何内容侵犯了您的权利，请通过 Issues 联系作者，我们会及时核实并处理。

---

## ⚠️ 免责声明

1. **性质声明**：StreamTie 为个人学习与技术实践作品，免费开源，**不用于任何商业用途**，不提供任何付费服务、会员或广告。
2. **使用边界**：本软件仅作为技术工具，用于下载与处理**您拥有版权、已获授权或允许离线保存**的媒体内容。请遵守所在国家 / 地区的法律法规以及内容平台的服务条款。
3. **禁止滥用**：禁止将本软件用于侵犯著作权、传播违法内容、绕过 DRM / 付费墙 / 访问控制或任何违法用途。因使用者违规使用产生的一切后果由使用者自行承担，作者不承担任何责任。
4. **无担保**：本软件按「现状（AS IS）」提供，不附带任何明示或暗示的担保，包括但不限于适销性、特定用途适用性与不侵权担保。作者不对下载失败、数据丢失、设备异常或任何间接损失承担责任。
5. **第三方内容**：软件中解析、下载、预览的媒体内容均来自用户自行提供的链接或文件，作者不提供、不托管、不传播任何视频资源，也不对第三方内容的合法性负责。
6. **AI 生成说明**：代码主要由 AI 生成，可能存在缺陷或安全问题，请自行评估风险后使用。
7. **无关联声明**：本项目与 Google、Android、Jetpack、Kotlin、JetBrains、Square、小米 / miuix 等任何公司或组织均无隶属、合作或背书关系；文中提及的商标归各自权利人所有。
8. **侵权处理**：如权利人认为本项目中的代码、文档或素材侵犯其合法权益，请提交 Issue 或联系作者，核实后将立即修改或删除相关内容。

---

## 🐛 问题反馈

遇到 Bug、兼容性问题或有优化建议，欢迎提交 **GitHub Issues**：

- 🐞 [提交 Bug](https://github.com/Huxor7/StreamTie/issues/new?template=bug_report.yml)
- 💡 [提交优化建议](https://github.com/Huxor7/StreamTie/issues/new?template=feature_request.yml)

提交 Bug 时请尽量附上：手机型号与系统版本（Android 17 等）、复现步骤、m3u8 类型（TS / fMP4 / 加密 / 独立音轨）、错误提示或截图（**请勿包含隐私链接或敏感信息**）。

---

## 📜 更新日志

应用内「设置 → 更新日志」保留了从 **v1.0.0** 起的完整更新记录。最近版本摘要：

| 版本 | 摘要 |
| --- | --- |
| **v1.6.0** | 修复部分视频首帧关键帧丢失导致无法播放 / 封面变绿；混流单文件保留音频；任务页实时进度、大小、速度与完成操作；删除确认；下载页粘贴、重命名、仅视频 / 仅音频；预览滑块修复与全屏手势快进；深色输入框文字修复；字体 1% 步进；并发上限 32；透明 Dock；设置页缓存清理 |
| v1.5.1 | 自动合并临时文件移入缓存，清理旧版遗留分片与音视频中间产物 |
| v1.5.0 | 移除 FFmpeg 原生库，改用 Media3 解复用 + Mp4Muxer 纯 Java 封装；绝对定位滑块；液态玻璃背景采样修复；Dock 胶囊高亮修复 |
| v1.4.0 | 设计语言重构、独立预览播放器、独立「界面设计」页、下载链路修复 |
| v1.3.0 | 修复主线程网络异常、浏览器 UA / Referer、导入 m3u8、ExoPlayer 预览 |
| v1.2.0 | 高刷新率适配、半圆角、界面设计页 |
| v1.1.0 | 权限申请与前台保活、更新日志、开源说明 |
| v1.0.0 | 初版发布 |

---

<div align="center">

**如果这个项目对你有帮助，欢迎点一个 ⭐ Star；有任何问题请提交 Issue。**

Made with ❤️ and AI · © 2026 Huxor7

</div>
