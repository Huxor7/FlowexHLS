# FrameGIF 设计拆解与 FlowexHLS 动效规范

> **注意：自 v1.8.0 起，项目生效的动效规范以 [UIDesignSpec.md](UIDesignSpec.md) 为准**（统一 EaseOutCubic、250–350ms）；本文档仅保留为 FrameGIF 思路分析存档。
>
> 本文档分两部分：  
> 1. 对开源项目 [yuncold/FrameGIF](https://github.com/yuncold/FrameGIF) 的 UI / Compose 动效**思路分析**；  
> 2. FlowexHLS 1.7.0 起采用的**独立实现规范**（代码已落在项目中）。  
>
> **协议提示：** FrameGIF 采用 **GPL-3.0-only**。本文档与 FlowexHLS 代码均未复制其任何源码、资源或注释文字；仅归纳可借鉴的设计思路与交互节奏。FlowexHLS 仍以 MIT 发布，详见根目录 `NOTICE`。

---

## 一、FrameGIF 设计风格观察

- **设计语言**：Material 3（含 Expressive 组件）+ 动态取色（Material You），支持跟随系统/浅色/深色。
- **深色主题**：背景与卡片均为低饱和暗色（示例 `#141219`），卡片使用 `surfaceContainer` 系列略提亮表面，主要靠色阶而非厚重阴影分层；浅色主题使用柔和色调混合，避免纯白卡片硬对比。
- **圆角**：`Shapes` 使用 6 / 12 / 18 / 24 / 32 dp 梯度，按钮与卡片多为 18–24 dp 大圆角，小控件 12 dp。
- **间距**：页面左右约 18 dp，卡片纵向间隔约 12 dp，卡片内边距 16–20 dp；底部留白约 28 dp。
- **字体**：标题使用较粗字重（Bold/SemiBold），说明文字使用 `onSurfaceVariant` 降低视觉权重。
- **层次**：列表页 = 固定标题 + 分区标题 + 圆角卡片；进度/任务卡片通过背景色变化表达状态，减少边框与分隔线。

---

## 二、FrameGIF 的 Compose 动效拆解

### 1. 页面转场

| 场景 | 实现思路 | 观察到的参数 |
| --- | --- | --- |
| 主标签页切换 | `AnimatedContent` 按标签顺序判断方向，左右两页同距离整体滑动，不加淡入淡出 | `tween(365, CubicBezierEasing(.25,.08,.17,1))`，两侧位移均为容器宽度的移动 |
| 进入编辑器层级 | 新页从底部轻微上滑 + 淡入，旧页缩小并淡出 | 上滑 `tween(340, Settle)` 位移约 1/9；旧页 `scaleOut 200ms → 0.955`；淡入 180ms / 淡出 145ms |
| 返回主界面 | 新页轻微放大 + 淡入，旧页立即移除 | `scaleIn 260ms → 0.965` + `fadeIn 145ms` |
| 设置页展开 | 以设置按钮为圆心做圆形揭示，基于 `GraphicsLayer` 截图 + `clipPath` 圆遮罩 | 打开 430ms（曲线 `.25,.08,.17,1`），关闭 320ms（`CubicBezierEasing(.44,0,.58,1)`） |
| 主题切换 | 记录旧页面成 `ImageBitmap`，圆形波纹扩散并逐层揭示新主题 | 460ms，半径覆盖到最远角，状态栏/导航栏图标随波纹到达边缘再翻转 |

**用到的 API**：`AnimatedContent` + `ContentTransform` / `SizeTransform`、`transition.animateFloat`、`GraphicsLayer`、`drawWithCache`、`clipPath`。

### 2. 列表项入场动画

- 使用 `LazyColumn` + `Modifier.animateItem()` 处理重排、增删。
- 自定义 `Modifier.reveal(lift, delayMillis, initialScale)`：
  - `Animatable(0f) → 1f`，`tween(320, Settle)`；
  - `graphicsLayer` 中映射：`alpha = progress`、`translationY = lift * (1 - progress)`、`scale = 1 - (1 - initialScale) * (1 - progress)`；
  - 默认 `lift = 12dp`、`initialScale = 0.97f`，部分元素使用 `lift = 16dp`、`lift = 8dp`。
- **错开方式**：FrameGIF 多数是在具体卡片上手写 `delayMillis = 80 / 115`，属于**显式延迟**而非通用 `index * step` 循环；一个页面内元素不多。

**用到的 API**：`Animatable`、`graphicsLayer`、`LazyItemScope.animateItem`。

### 3. 卡片状态变化

- 任务卡：`Surface` 背景色用 `animateColorAsState(230ms)` 在 `primaryContainer` / `errorContainer` / `surfaceContainer` 间切换。
- 高度自适应：`Modifier.animateContentSize(tween(220, Settle))`，让进度区出现/消失不突兀。
- 阶段文案：`AnimatedContent`，新文案从下方 1/2 滑入 + 淡入 160ms，旧文案向上 1/3 滑出 + 淡出 100ms（约 215ms / 125ms）。
- 进度数值：`animateFloatAsState(progress, tween(250, Settle))`，再交给 `LinearProgressIndicator`。
- 状态大卡片（作品保存成功）：用 1050ms `Animatable` 驱动 Canvas 手绘对勾/圆形展开，颜色随进度淡出。

**用到的 API**：`animateColorAsState`、`animateFloatAsState`、`animateContentSize`、`AnimatedContent`。

### 4. 按钮点击反馈

- 通过 `MutableInteractionSource` + `collectIsPressedAsState` 读取按压状态。
- 按下：`tween(85ms)` 缩放到 `0.965`；松手：`spring(dampingRatio = 0.62, stiffness = 580f)` 回弹到 1。
- 用 `graphicsLayer { scaleX/scaleY }` 渲染缩放，而不是修改布局尺寸，避免抖动与重排。
- 封装为 `Modifier.pressFeedback(source)` 与 `ActionButton`。

### 5. 进度 / 加载动画

- 确定进度：`LinearProgressIndicator(progress)`，外层数值先经 250ms 缓动。
- 不确定进度：直接使用控件自带的无限循环指示器；素材读取阶段用 195ms 缓动更新数值。
- 角色动画 `FrameArt`：单个 `Animatable` 0→1 跑 820ms `LinearEasing`，内部按不同起点/区间切分（front / left / right / play / sparkle / smallSpark），每个子阶段分别套 `Settle` 或带回弹的 `Pop` 曲线，形成有先后顺序的“编排”，并随系统动画缩放走同一时钟。

### 6. 显隐动画

- 徽标显隐：`AnimatedVisibility`，进入 `scaleIn(spring(dampingRatio = .58, stiffness = 540f)) + fadeIn(120ms)`，退出 `scaleOut(130ms) + fadeOut(105ms)`。
- 作品详情展开：自定义 `Animatable` 在 410ms 内插值卡片矩形到目标矩形（宽度先于高度通过二次项提前展开），关闭 300ms 反向；同时交叉淡入内容，关闭可中途反向。
- Tab 图标选中：`animateFloatAsState(spring(dampingRatio = .57, stiffness = 470f))` 驱动缩放/位移/旋转。

### 7. FrameGIF 常用时长与曲线汇总

| 类别 | 时长 | 曲线/弹簧 |
| --- | --- | --- |
| 主页面滑动 | 365ms | `CubicBezierEasing(.25,.08,.17,1)` |
| 元素入场 reveal | 320ms | `CubicBezierEasing(.18,.85,.22,1)`（Settle） |
| 页面层级进入 | 340 / 200 / 180 / 145ms | Settle + 标准淡入淡出 |
| 卡片状态色 | 230ms | 默认 tween |
| 内容高度 | 220ms | Settle |
| 阶段文案 | 215 / 160 / 125 / 100ms | Settle + 线性淡出 |
| 进度数值 | 250ms | Settle |
| 按钮按下 / 回弹 | 85ms / spring | `damping .62, stiffness 580` |
| 小徽标出现 | spring | `damping .58, stiffness 540` |
| 详情面板展开 / 收起 | 410 / 300ms | 自定义贝塞尔 `.19,.72,.22,1` / `.38,0,.25,1` |
| 主题圆形揭示 | 460ms | `.25,.08,.17,1` |

### 8. 组件封装方式

- `Motion.kt` 集中放共享曲线、弹簧、`Modifier.reveal`、`Modifier.pressFeedback`、`AnimatedContent` 过渡函数与主题揭示工具。
- `ActionButton` 把按压反馈封装进按钮；`TabIcon` 把选中弹簧封装进导航图标。
- 动画状态多数通过 `graphicsLayer` 读取（避免每帧重组），共享常量在文件级 `internal val`。

---

## 三、可借鉴 vs 不可照搬

| 可借鉴的设计思路 | 不能直接照搬的内容 |
| --- | --- |
| 深色低对比度表面 + 色阶分层，弱化重阴影 | 任何 `.kt` 源码、注释、函数/类命名、文件拆分方式 |
| 列表项淡入 + 小幅上移 + 轻微缩放的入场组合 | 逐字复制 `reveal` / `pressFeedback` / 圆形揭示实现 |
| 卡片状态色与高度平滑过渡，避免硬切 | 复制 Canvas 绘制（`FrameArt`、对勾、图标路径等）或 drawable |
| 按压用缩放而非改布局，松手带轻阻尼弹簧 | 直接搬运其构图、插画资源、文案或页面结构 |
| 进度数值缓动 + 不确定进度条 | 将 GPL-3.0-only 代码并入 MIT 项目（许可不兼容） |
| 多元素共用时钟做有节奏的编排 | 声称本项目由 FrameGIF 衍生或获得其背书 |

> 结论：只提取“低对比暗色卡片、轻量位移、短促按压反馈、柔和落位曲线、同页编排”等**抽象原则**，用自有组件、参数与结构重写。

---

## 四、FlowexHLS 独立实现规范（1.7.0）

### 1. 主题与间距

- **统一语义色**：`ui/theme/FlowexColors.kt` 的 `FlowexColors` + `LocalFlowexColors`，由 MaterialKolor 的 HCT 方案派生。
  - 深色：`card = lerp(background, onSurface, 6.5%)`（AMOLED 8.5%），`cardElevated = 11%`，`cardBorder = onSurface @ 8.5%`，不启用阴影。
  - 浅色：`card = lerp(surface, primaryContainer, 12%)`，`cardBorder = outlineVariant @ 50%`，启用 2dp 柔和阴影。
  - 状态色：`accentSoft`（进行中，深色为卡片叠 17% primary，浅色为卡片向 primaryContainer 混合）、`errorSoft`（失败）、`progressTrack`（轨道）。
- **间距规范**：`ui/theme/Dimens.kt`
  - 页面左右 16dp；卡片间距 12dp；列表间距 12dp；卡片内边距 16dp；卡片描边 1dp；卡片阴影 2dp；进度条高 6dp；底部内容避让 104dp。
- **圆角**：继续沿用「界面设计」的圆角风格与半径设置（半圆角/标准圆角/胶囊/直角），所有新组件通过 `UiDesign.cardShape()` 取值，保持可自定义。

### 2. 动效令牌（`core/MotionTokens.kt`）

所有时长按「界面设计 → 动效速度」统一除以倍速（0.75x / 1x / 1.5x / 2x），并遵循系统 `MotionDurationScale`（关闭系统动画时入场直接落到终态）。

| 令牌 | 值 | 用途 |
| --- | --- | --- |
| `EaseGentle` | `CubicBezierEasing(0.20, 0.78, 0.18, 1.0)` | 入场、展开、颜色、进度、页面进入 |
| `EaseExit` | `CubicBezierEasing(0.40, 0.0, 0.72, 0.22)` | 退出、离场 |
| `DurationPressDown` | 80ms | 按下缩放 |
| `DurationMicro` | 160ms | 文案淡出等微交互 |
| `DurationStandard` | 260ms | 颜色与高度过渡 |
| `DurationEntrance` | 340ms | 卡片/列表入场 |
| `DurationPage` | 320ms | 标签页与二级页转场 |
| `DurationProgress` | 360ms | 进度条数值缓动 |
| `DurationExit` | 200ms | 页面与元素退出 |
| `StaggerStep` | 38ms | 列表交错步长 |
| `StaggerMaxIndex` | 6 | 最多参与错开的条目数（避免长列表尾部等待） |
| `pressSpring()` | damping 0.68 / stiffness 560 | 松手回弹 |
| `selectionSpring()` | damping 0.66 / stiffness 430 | Dock / 选中反馈 |

### 3. 组件封装（`ui/components/AnimatedComponents.kt`）

| 组件 / 修饰符 | 行为 | 参数 |
| --- | --- | --- |
| `Modifier.staggeredEntrance(index, lift, initialScale)` | `Animatable(0→1)` 驱动 `graphicsLayer`：淡入 + 上移 + 轻缩放 | `lift = 14dp`，`initialScale = 0.985f`，延迟 `min(index,6) × 38ms / speed`，时长 `340ms / speed` |
| `AnimatedListItem(index)` | 列表条目容器，内部套 `staggeredEntrance` | 与 LazyColumn `key` 搭配；配合 `Modifier.animateItem()` 处理增删重排 |
| `Modifier.pressScale(source, pressedScale)` | 按压缩小、松手弹簧回弹 | 默认 `0.97f`，按钮按下 80ms；图标按钮 `0.90f`，Dock `0.965f` |
| `AnimatedButton` | 封装 M2 `Button` / `OutlinedButton` / `TextButton` + 按压反馈 | `outlined`、`textOnly`、`contentPadding` |
| `AnimatedIconButton` | 图标按钮 + 按压反馈 | 缩放 0.90 |
| `AnimatedProgressBar(progress)` | `null` = 不确定进度（1300ms 线性滑动条）；数值 = 360ms 缓动 + 圆角轨道 | 高 6dp，颜色取 `accent` / `error` |
| `AnimatedTaskCard` | 任务卡片：状态色 260ms 过渡、内容高度 240ms 自适应、阶段文案 220ms 滑入/140ms 滑出、进度条缓动、`index` 错开入场 | `TaskCardState.ACTIVE/DONE/FAILED/CANCELLED` |

### 4. 页面与列表接入位置

- **标签页切换**：`MainActivity` 的 `AnimatedContent`，新页从右侧 1/10 宽度滑入 + 淡入（220ms），旧页向左 1/14 滑出 + 淡出（200ms）；反向切换镜像；`rememberSaveableStateHolder` 保留各页滚动位置。
- **界面设计二级页**：同层 `AnimatedContent` 横向滑入/滑出 + 淡入淡出，保留独立顶部返回。
- **首页 / 任务 / 合并 / 设置 / 界面设计**：主卡片统一 `Modifier.staggeredEntrance(index)`，页面左右 16dp 留白，卡片间距 12dp。
- **任务列表**：`itemsIndexed(..., key = task.id)` + `Modifier.animateItem()` + `AnimatedTaskCard`，状态变化与进度更新不再跳变。
- **设置入口**：三张入口卡片每项独立错开入场，带 0.985 按压反馈。
- **Dock**：每个胶囊按钮增加 0.965 按压反馈，保留原液态玻璃/胶囊背景逻辑。

### 5. 业务逻辑边界

本次改动只涉及 `ui/`、`ui/theme/`、`core/MotionTokens.kt` 与主界面导航容器；未修改任何 `data/` 业务实现（m3u8 解析、多线程分片下载、AES-128 解密、断点续传、任务暂停/取消、Media3 MP4 封装与本地音视频合并均保持原样）。版本号升至 **1.7.0（versionCode 10）**，更新日志见 `core/Changelog.kt`。
