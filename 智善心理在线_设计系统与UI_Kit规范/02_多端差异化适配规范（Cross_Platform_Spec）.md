# 智善心理在线 — 多端差异化适配规范（Cross-Platform Spec）

> 本规范针对「智善心理在线」现有的四套原生技术栈（**微信/支付宝小程序原生**、**Apple Swift/SwiftUI**、**HarmonyOS ArkTS/ArkUI**、**Android Kotlin/Jetpack Compose**），定义单位换算、系统安全区、导航栏避让及双端（用户端/咨询师端）适配标准。

---

## 1. 设计基准与多端单位换算

UI 设计稿以 **iPhone 标准宽度 750px（@2x，即 375pt）** 出图：

| 平台 | 技术栈 | 基准单位 | 与 750px 设计稿换算关系 | 适配原则 |
| :--- | :--- | :--- | :--- | :--- |
| **Apple iOS** | Swift / SwiftUI | `pt` | `1pt = 2px`（设计稿数值 ÷ 2） | 使用系统 AutoLayout / SwiftUI 弹性布局，禁止写死屏幕宽高 |
| **微信 / 支付宝小程序** | WXML+WXSS / AXML+ACSS | `rpx` | `1rpx = 1px`（设计稿数值 1:1） | 750rpx 满屏宽，字体与核心间距用 `rpx`，边框分割线用 `1px` |
| **HarmonyOS** | ArkTS / ArkUI | `vp` / `fp` | `1vp ≈ 2px`（设计稿数值 ÷ 2） | 布局间距用 `vp`，字体用 `fp`（支持系统字体缩放） |
| **Android** | Kotlin / Jetpack Compose | `dp` / `sp` | `1dp ≈ 2px`（设计稿数值 ÷ 2） | 布局间距用 `dp`，字体用 `sp`（支持无障碍大字模式） |

---

## 2. 微信 & 支付宝小程序原生规范

基于《用户端（小程序）》设计稿（含自定义顶部导航与右上角胶囊避让）：

### 2.1 顶部导航栏与胶囊避让
- 小程序首页及详情页采用**自定义透明/渐变导航栏**（`navigationStyle: "custom"`）。
- **微信小程序**：通过 `wx.getMenuButtonBoundingClientRect()` 与 `wx.getWindowInfo()` 动态计算：
  - 状态栏高度：`statusBarHeight`
  - 导航内容区高度：`(menuButton.top - statusBarHeight) * 2 + menuButton.height`
  - 右侧安全留白：必须避开胶囊按钮宽度（约 `94px` / `188rpx`）+ `16rpx` 右边距，防止首页标题或搜索框与胶囊重叠。
- **支付宝小程序**：使用 `my.getSystemInfoSync()` 获取 `statusBarHeight` 与 `titleBarHeight`，隐藏默认返回键或保留系统胶囊风格，确保“智善心理在线”品牌 Logo 与标题垂直居中对齐。

### 2.2 底部 TabBar 与安全区
- 用户端小程序共 5 个 Tab：**首页、倾诉、咨询、消息、我的**。
- 底部需兼容 iPhone X 及以上全面屏小黑条：`padding-bottom: env(safe-area-inset-bottom);`（支付宝同步支持 `constant(safe-area-inset-bottom)` 兜底）。
- 小程序端专属能力：**倾诉筛选吸顶面板**（`position: sticky; top: <navHeight>`）在微信与支付宝中需注意 `scroll-view` 嵌套吸顶限制，建议列表页直接使用页面级滚动（`onPageScroll`）。

### 2.3 样式隔离与跨端统一
- 微信使用 `wxss`，支付宝使用 `acss`，均支持 CSS Custom Properties（`--zs-brand-primary: #FF883D`）。
- 组件库封装在 `/components/zs-*` 目录下，保持相同的 `properties` 与事件名（如 `bind:tap` / `onTap` 统一封装）。

---

## 3. Apple iOS（Swift / SwiftUI）原生规范

作为整套前端 UI Kit 的标杆规范，SwiftUI 采用**声明式 Token 注入 + ViewModifier 组合模式**：

### 3.1 规范结构（对应 `ZhishanUIKit.swift`）
- **颜色系统（`ZhishanColors`）**：定义静态语义化 `Color` 扩展（如 `Color.zsPrimary`、`Color.zsBgGradient`、`Color.zsPriceRed`），支持十六进制初始化与未来深色模式（Dark Mode）扩展占位。
- **字体系统（`ZhishanFonts`）**：封装 `.zsDisplay()`、`.zsH1()`、`.zsBody()`、`.zsPrice()`（自动附带 `.monospacedDigit()`）。
- **容器与修饰符（`ViewModifier`）**：
  - `.zsCardStyle(padding: 16, radius: 12)`：统一白色背景 + 圆角 + `shadow(color: .black.opacity(0.04), radius: 6, y: 2)`。
  - `.zsWarmHeaderBackground()`：自动铺设 `#FFE3CE` → `#FFFFFF` 顶部线性渐变，配合 `.ignoresSafeArea(edges: .top)`。
- **交互与手势**：
  - 所有自定义按钮使用 `ButtonStyle` 实现按压缩放（`scaleEffect(configuration.isPressed ? 0.97 : 1.0)`）与色值过渡。
  - 底部「先聊聊 + 立即预约咨询」双拼胶囊使用 `HStack(spacing: 0)` 包裹在 `.clipShape(Capsule())` 中，与设计稿 100% 吻合。
  - 列表页使用 `LazyVStack` + `.safeAreaInset(edge: .bottom)` 放置悬浮操作栏，确保不遮挡最后一条内容。

---

## 4. HarmonyOS（ArkTS / ArkUI）原生规范

- **资源分层**：在 `resources/base/element/` 下维护 `color.json` 与 `float.json`，同时提供 `ZhishanTokens.ets` 导出 TypeScript 强类型常量供组件直接引用。
- **样式复用**：
  - 使用 `@Styles` 封装通用卡片样式（`zsCardStyle()`）、水平分割线（`zsDividerStyle()`）。
  - 使用 `@Extend(Text)` 封装标准排版（`zsPriceText()`、`zsTagText()`）。
- **沉浸式避让**：通过 `windowClass.setWindowLayoutFullScreen(true)` 开启沉浸式暖桃渐变顶栏，并监听 `avoidAreaChange` 获取顶部状态栏高度（`px2vp(area.topRect.height)`）与底部导航条高度（`px2vp(area.bottomRect.height)`）。
- **ArkUI 组件映射**：开关使用 `Toggle({ type: ToggleType.Switch })` 并设置 `.selectedColor('#34C759')`；测评单选卡片使用 `Radio` 配合自定义 `Row` 容器。

---

## 5. Android（Kotlin / Jetpack Compose）原生规范

- **主题定制**：构建 `ZhishanTheme`（基于 Material 3 `MaterialTheme` 包装，通过 `CompositionLocalProvider` 提供 `LocalZhishanColors` 与 `LocalZhishanTypography`），避免 Material 默认紫色/蓝色污染品牌暖橙视觉。
- **Edge-to-Edge 适配**：在 `Activity` 中调用 `enableEdgeToEdge()`，页面顶部暖桃渐变延伸至状态栏下方，内容区通过 `Modifier.statusBarsPadding()` 与 `Modifier.navigationBarsPadding()` 自动避让。
- **水波纹与按压态**：使用 `clickable(interactionSource, indication = ripple(color = Color(0xFFFF883D).copy(alpha = 0.12f)))` 替换默认灰色水波纹，贴合暖调品牌感。

---

## 6. 用户端 vs 咨询师端双端视觉区分

| 维度 | 用户端（APP / 小程序） | 咨询师端（APP） |
| :--- | :--- | :--- |
| **核心情绪** | 温暖、被倾听、无压力 | 专业、清晰、高效掌控 |
| **顶部背景** | 暖桃粉橙渐变（`#FFE3CE` → `#FFFFFF`） | 工作台/日程为纯白/浅灰 `#FAFAFA`；「我的」保留暖桃渐变 |
| **底部 Tab** | 5 Tab：首页、倾诉、咨询、消息、我的 | 4 Tab：工作台、消息、日程、我的 |
| **核心高频组件** | 咨询师横卡、4宫格金刚区、测评答题卡、双拼预约栏 | 工作状态 Switch、3列数据看板、九宫格快捷入口、日历时间轴 |
