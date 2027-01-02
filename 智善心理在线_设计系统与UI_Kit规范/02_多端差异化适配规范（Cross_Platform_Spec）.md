# 智善心理在线 — 多端差异化适配规范（Cross-Platform Spec）

> **文档版本**：v2.3.0 ｜ **更新日期**：2026-12-29 ｜ **适用端**：iOS / Android / HarmonyOS / 微信（支付宝）小程序 / 运营管理端 Web
>
> 本规范定义各端**原生 UI Kit 基线 + 品牌设计体系**的落地方案。原则：**原生交互遵循平台系统规范，视觉语言遵循品牌 Token，组件命名遵循 `ZS` 体系**。
>
> **视觉基准**：`智善心理/` 255 张页面设计图（App 91 / 小程序 71 / 咨询师端 93）；本版按设计图实测值修正边距、圆角、按钮形态与咨询师端样式。

---

## 1. 平台技术栈与原生基线

| 端 | 技术栈（原生语言） | 必须遵循的原生 UI 基线 | 品牌落地方式 |
| --- | --- | --- | --- |
| 用户端 / 咨询师端 iOS | Swift 5.9+ / **UIKit**（纯 UIKit，不使用 SwiftUI） | Apple Human Interface Guidelines、`UIViewController/UIView/UIButton/UITextField/UIScrollView`、SF Symbols（仅系统图标可用，功能图标用品牌 SVG） | 引入 `tokens_and_code/iOSUIKit/` Swift Package，使用 `UIColor.zs*`、`UIFont` Token 与 `ZS*` 原生 UIView/UIControl 组件 |
| 用户端 / 咨询师端 Android | Kotlin / **Android 原生 View 体系 + XML 布局**（不使用 Jetpack Compose） | Android Design / Material 组件基线：`AppCompatActivity`、`View`、`LinearLayout/FrameLayout/RecyclerView`、系统返回手势与 `WindowInsets` | 引入 `tokens_and_code/AndroidUIKit/`（`zhishan-uikit` 库），使用 `ZsColors/ZsDimens` 与 `Zs*` 自定义 View |
| 用户端 / 咨询师端 HarmonyOS | ArkTS / **ArkUI** | HarmonyOS Design：Navigation、Tabs、List、Button、系统安全区与返回手势 | 使用 `ZhishanTokens.ets` 与 `ZhishanComponents.ets` 的 `Zs*` 组件 |
| 微信 / 支付宝小程序 | 原生 WXML + WXSS + JavaScript（不使用 uni-app/Taro） | 微信小程序设计指南与 WeUI 交互规范：自定义导航栏避让胶囊、`tabBar` 原生配置、`scroll-view`、`safe-area-inset-bottom` | 引入 `styles/zhishan-tokens.wxss`，使用 `miniprogram/components/zs-*` 共 26 个原生自定义组件；总览页 `pages/design-system-gallery/index` |
| 运营管理端 Web | Vue 3 + TypeScript + Ant Design Vue + vxe-table（图灵标准） | 图灵后台规范：白底内容区、无页面标题、操作条左对齐、`base-modal-sm/md/lg`、`base-form-grid-1/2/3/4`、主表 vxe-table、`BaseStatusTag` | 以 `zhishan-tokens.css` 作为 CSS 变量层，映射 AntD theme token 与 admin-ui.css；禁止直接使用图灵紫 |

> **明确边界**：当前仓库已有运营管理端完整业务代码与微信小程序原生业务代码（`miniprogram/`，含 26 个原生组件与 UIKit 总览页）；iOS / Android / HarmonyOS 提供**可直接集成到原生工程的 Token 与 UI Kit 组件库**：`iOSUIKit/`（Swift Package，Xcode 模拟器编译通过）、`AndroidUIKit/`（Gradle 库，`assembleDebug` 构建通过）、`HarmonyOS/`（ArkTS 组件源码，本机暂无鸿蒙 SDK 未编译）。三端业务原生工程尚未创建，不冒充已在真机运行的业务页面。

---

## 2. 单位与尺寸换算

| 平台 | 设计稿 375pt 对应 | 单位 | 换算规则 | 实现说明 |
| --- | --- | --- | --- | --- |
| iOS UIKit | 375pt | pt | 1:1 | 设计稿数值直接作为 pt；使用 `UIFont` + Dynamic Type（`UIFontMetrics`） |
| Android 原生 View | 360–412dp | dp / sp | 设计稿 pt ≈ dp | 间距用 `dp`（`ZsDimens.*.dp`），字体用 `sp`；`fontScale` 放大至 1.3 倍不截断 |
| HarmonyOS ArkUI | 360–412vp | vp / fp | 设计稿 pt ≈ vp | 间距用 `vp`，字体用 `fp`；使用 `expandSafeArea` 处理安全区 |
| 小程序 | 750rpx | rpx | 1pt = 2rpx | 设计稿数值 ×2；胶囊按钮/底部安全区用 `env(safe-area-inset-*)` |
| Web 后台 | 1440px | px | 1pt = 1px（后台密度） | 控件高 32px，卡片内边距 24px，表格行高 44px |

### 2.1 触控目标（强制）

- iOS / HarmonyOS / 通用移动端：≥ **44×44pt**
- Android Material 3：≥ **48×48dp**
- 小程序：≥ **88×88rpx**
- Web 后台：按钮/输入框高度 ≥ **32px**；表格行操作图标点击区 ≥ 32×32px

---

## 3. 安全区与系统区域

### 3.1 iOS Swift + UIKit
- 顶部使用 `UINavigationController` 或自定义 `ZSNavBar` 时，内容避开状态栏/灵动岛：使用 `safeAreaLayoutGuide` / `additionalSafeAreaInsets`，仅让暖桃渐变背景视图延伸到屏幕顶部。
- 底部吸底栏约束到 `view.safeAreaLayoutGuide.bottomAnchor`，底部预留 Home Indicator 安全区（约 34pt）。
- 页面使用 `UIScrollView`/`UITableView` + `keyboardLayoutGuide` 做键盘避让，输入栏不贴键盘遮挡。

### 3.2 Android 原生 View（Kotlin + XML）
- 使用 `AppCompatActivity` + `WindowCompat.setDecorFitsSystemWindows(window, false)`，通过 `ViewCompat.setOnApplyWindowInsetsListener` 读取 `WindowInsetsCompat.Type.systemBars()`；不要手写固定状态栏高度。
- 底部导航使用原生 `BottomNavigationView` 或 `ZsTabBar` 并应用 `navigationBars` inset；吸底按钮使用 `ViewCompat.setOnApplyWindowInsetsListener` 添加底部 padding。
- 输入页监听 `WindowInsetsCompat.Type.ime()`，软键盘弹起时为表单容器增加底部 padding。

### 3.3 HarmonyOS ArkUI
- 页面根容器使用 `expandSafeArea([SafeAreaType.SYSTEM], [SafeAreaEdge.TOP, SafeAreaEdge.BOTTOM])` 仅扩展背景，交互控件保持在安全区内。
- 自定义导航栏需避让状态栏与挖孔区域；底部预留系统导航条高度。
- 返回手势遵循系统默认 `onBackPress` / `NavDestination` 行为，不拦截侧滑返回。

### 3.4 小程序
- **自定义导航栏**：通过 `wx.getWindowInfo()` + `wx.getMenuButtonBoundingClientRect()` 动态计算胶囊位置；导航栏高度 = 胶囊 bottom + 胶囊 margin，禁止在胶囊区放按钮。
- **TabBar**：使用 `app.json` 原生 `tabBar` 配置（用户端 5 项、咨询师端 4 项）；自定义 tabBar 须处理底部安全区。
- 底部吸底按钮：`padding-bottom: calc(24rpx + env(safe-area-inset-bottom))`；iPhone 刘海屏适配使用 `constant()` 兼容旧版。

### 3.5 Web 后台
- 固定侧边栏 `224px` + 顶栏 `56px`；主内容区 `padding: 24px`，`min-width: 1024px` 起支持完整表格，`<1024px` 侧边栏折叠为图标栏。
- 弹窗/抽屉锁定背景滚动；Esc 关闭弹窗；焦点循环限制在弹窗内（focus trap）。

---

## 4. 各端导航与信息架构

| 端 | 一级导航 | 二级页面 | 返回行为 |
| --- | --- | --- | --- |
| 用户端 iOS/Android/HarmonyOS | 底部 TabBar 5 项：首页 / 倾诉 / 咨询 / 消息 / 我的 | `ZSNavBar` 返回 + 标题；详情页头图可滚动透明渐变 | 左滑返回（iOS）、系统返回键/手势（Android/HarmonyOS） |
| 咨询师端 iOS/Android/HarmonyOS | 底部 TabBar 4 项：工作台 / 消息 / 日程 / 我的 | 订单详情、来访主页、钱包、认证等标准二级页 | 同系统返回行为 |
| 小程序 | 原生 `tabBar`：首页 / 倾听 / 咨询 / 消息 / 我的 | 自定义导航栏避让胶囊；页面栈最多 10 层 | 原生返回按钮/左滑 |
| 运营管理端 Web | 左侧分组菜单 + 顶部面包屑/管理员区 | 列表页 → 详情弹窗（md/lg）或独立详情页；不新开浏览器标签 | 面包屑/浏览器返回；弹窗 Esc 关闭 |

---

## 5. 各端视觉差异化（品牌允许的差异）

| 维度 | 用户端 | 咨询师端 | 运营管理端 |
| --- | --- | --- | --- |
| 主背景 | 暖桃渐变顶部 + 白底内容区 | 浅灰 `#FAFAFA` 工具底 + 白卡 | 白底内容区 + 浅灰分隔 |
| 信息密度 | 低，留白大，强调疗愈感 | 中高，强调效率与状态 | 高，表格/表单密集 |
| 主色使用 | 首页渐变、主 CTA、标签 | 工作台开关/数据、主 CTA | 侧边栏激活、主按钮、KPI 强调 |
| 圆角 | 标准卡片 12pt、金刚区 12pt，按钮 / 搜索 / 标签 pill | 标准卡片 12pt、数据卡 16pt，按钮 pill | 卡片 12px，按钮 8px，弹窗 12px |
| 字体 | 展示型字号（26pt 余额，标题 700） | 数据型字号（22pt 指标 / 26pt 收益大数字，700–800） | 13–14px 正文，16px 弹窗标题 |
| 页边距 / 间距 | 12pt 页边距；卡片间距 10pt | 12pt 页边距；3×2 快捷入口间距 10pt | 24px 内边距；表格行高 44px |

### 5.1 设计图实测规格（v2.2.0 固化）

| 规格 | 用户端 App / 小程序 | 咨询师端 | 来源设计图 |
| --- | --- | --- | --- |
| 页头背景 | 暖桃渐变 `#FFE1CB → #FFEFE3 → #FFFFFF`；登录页 `#FFE8D5 → #FFFDFC` | 白底 / 浅灰 `#FAFAFA`，认证 / 登录页沿用暖桃渐变 | 首页2 / 登录 / 工作台 / 登录 |
| 主按钮 | 高 46pt、pill、`#FF883D`、白字 16pt/700 | 主操作 pill；双拼吸底栏左 `#2B2B2B` 42% + 右 `#FF883D` | 登录 / 测评 / 详情 |
| 搜索 / 筛选 | 白底 pill 搜索框，高 36pt；筛选 chip 底 `#F7F7F7`，选中 `#FF883D` | 同用户端 | 首页2 / 咨询 / 测评 |
| 金刚区 | 2×2 四组渐变卡，圆角 12pt、间距 10pt，3D 插画居右 | — | 首页2 |
| 5 列分类入口 | 白色卡内 5 项均分，线性图标 24–26pt、文字 12pt | — | 首页2 |
| 咨询指南条 | 白底 + 1px `#FFCFAE` 描边 + 圆角 12pt + 高 42pt | — | 首页2 / 咨询 |
| 咨询师横卡 | 左图 106×126pt；姓名 16pt/800；数据行 10.5pt；价格红 `#FF3444` | — | 咨询 |
| 倾诉师横卡 | 左图 104×126pt；在线橙 / 忙碌红角标；圆形拨打钮 28pt | — | 倾诉 |
| 咨询师数据卡 | — | 标题条 `#F1F6FF` / `#FFF8F4`，3 列指标，数值 22pt/800、大数字 26pt/800 | 工作台 |
| 3×2 快捷入口 | — | 白卡 3 列 2 行，每格 36–40pt 浅色圆底 + 彩色图标 + 12pt 文字 | 工作台 |
| 底部 TabBar | 5 项：首页 / 倾诉 / 咨询 / 消息 / 我的 | 4 项：工作台 / 消息 / 日程 / 我的 | 首页2 / 工作台 |
| 页面边距 / 卡片间距 | 12pt / 10pt；标准卡片圆角 12pt | 同左；数据卡圆角 16pt | 750 宽设计图实测（22–24px / 20px） |

- 小程序端按 `1pt = 2rpx` 换算：页边距 `24rpx`、卡片圆角 `24rpx`、按钮高 `92rpx`、TabBar 图标 `48rpx`；底部安全区用 `env(safe-area-inset-bottom)`。
- 设计图内登录 / 启动页仍为旧双翼标志；各端按 §6.6 的 2026-12-29 官方 Logo 资产替换，容器尺寸与位置按设计图保持不变。

---

## 6. 品牌 Token 到各端原生 Theme 的映射

### 6.1 iOS Swift + UIKit
- `UIColor.zsPrimary` = `brand.primary`；`.zsPrimaryPressed` = `brand.primaryPressed`；`.zsPrimaryAccessible` = `stateColor.primaryAccessible`；全部颜色通过 `UIColor(zsHex:)` 从 `ZSTokens.swift` 读取。
- `ZSFont.display/h1/h2/h3/body/sub/caption/price` = `typography.*`（`UIFont.systemFont(ofSize:weight:)`）。
- `ZSSpacing` / `ZSRadius` / `ZSLineHeight` / `ZSShadow` / `ZSMotion` / `ZSSize` / `ZSZIndex` / `ZSOpacity` / `ZSIcon`。
- 组件使用 `UIButton` / `UILabel` / `UITextField` / `UIView` / `UIControl` 原生控件封装，业务页面不直接写颜色常量。

### 6.2 Android 原生 View（Kotlin + XML）
- `ZsColors` 提供 `Int` ARGB 颜色（`0xFFFF883D.toInt()`），组件通过 `setTextColor` / `setBackgroundColor` / `GradientDrawable` 应用；不使用 Compose `Color` 或 MaterialTheme。
- `ZsDimens`（`SpaceXs…SpaceXxl` / `RadiusXs…RadiusPill` / `Font*`）、`ZsOpacity`、`ZsSizes`、`ZsIcon` 与 `design-tokens.json` 一一对应；尺寸换算由 `Context.zsDp()` / `Context.zsSp()` 完成。
- 原生控件（`TextView`、`EditText`、`ImageView`、`LinearLayout`、`FrameLayout`、`RecyclerView`、`Switch`）承载系统交互与无障碍，`Zs*` 自定义 View 负责品牌视觉与业务语义。

### 6.3 HarmonyOS ArkUI
- `ZsColors` 颜色常量映射 `design-tokens.json`；`ZsDimens` 提供 spacing/radius/typography/sizes。
- 原生组件优先使用 `Button`、`Text`、`Column`、`Row`、`List`、`Tabs`、`Navigation`、`TextInput`、`Toggle`，通过 `.backgroundColor()`、`.borderRadius()`、`.fontSize()` 等应用 Zs Token。
- 品牌色不依赖系统主题色；深浅色模式 v2.0 不启用，后续通过 `ZsColors` 扩展。

### 6.4 小程序原生 WXSS
- `zhishan-tokens.wxss` 在 `app.wxss` 中 `@import`；所有颜色使用 `--zs-*` CSS 变量。
- 自定义组件 `components/zs-*` 共 26 个：基础 14 个（button/tag/card/price/search-bar/state-view/nav-bar/tab-bar/skeleton/progress/avatar/input/switch-row/segmented-tabs）与业务 12 个（test-option/counselor-card/listener-card/guarantee-bar/bento-grid/category-grid/guide-bar/data-card/quick-grid/order-card/chat-bubble/split-action-bar）；组件属性使用 properties 而不是外部覆盖样式。
- 组件自身在 `index.wxss` `@import "../../styles/zhishan-tokens.wxss"`，确保自定义组件样式隔离下 Token 变量仍可用；避免内联硬编码色值。
- 预览页：`miniprogram/pages/design-system-gallery/index` 覆盖 26 个组件与全部变体，可在微信开发者工具中直接编译查看。

### 6.5 Web 运营管理端
- `frontend/apps/base-web/src/styles/zhishan-tokens.css` 是所有后台 CSS 变量的唯一入口；`admin-ui.css` 逐步替换为 `var(--zs-*)`。
- Ant Design Vue 通过 `ConfigProvider` token 映射：`colorPrimary = #FF883D`、`colorSuccess = #34C759`、`colorWarning = #FF9F43`、`colorError = #FF3444`、`colorInfo = #4A90E2`、`borderRadius = 8`。
- 主表统一 `vxe-table`；弹窗统一 `base-modal-sm/md/lg`；表单网格 `base-form-grid-1/2/3/4`；状态标签统一 `BaseStatusTag` + 品牌语义色。

---

### 6.6 品牌 Logo 与资产适配（v2.1.0 官方新 Logo）

统一资产源：`智善心理在线_设计系统与UI_Kit规范/assets/logo/`。所有端禁止用文字“善”或旧版双翼图形作为 Logo 占位。

| 端 | 推荐资产 | 工程落位 | 规格与说明 |
| --- | --- | --- | --- |
| iOS UIKit | `zhishan-logo-mark.png` 导出 @1x/@2x/@3x 或 PDF 矢量 | `Assets.xcassets/BrandLogo.imageset`、`AppIcon.appiconset` | 登录页 / 关于页图形标 36–44pt；导航栏 24–28pt；AppIcon 用 `zhishan-app-icon.png` 1024×1024 |
| Android 原生 View | `zhishan-logo-mark.png` 导出 drawable-mdpi~xxxhdpi 或 VectorDrawable | `res/drawable/`、`res/mipmap-anydpi-v26/` | 使用 `painterResource(R.drawable.ic_zhishan_logo)` + `Image`；深色底用 white 版 |
| HarmonyOS ArkUI | `zhishan-logo-mark.png` / `svg` 放 `resources/base/media/` | `media/zhishan_logo`、`media/zhishan_logo_white` | `Image($r('app.media.zhishan_logo'))`；`objectFit(ImageFit.Contain)` |
| 微信小程序 | `zhishan-logo-mark.png`（透明底）、`zhishan-logo-horizontal.png` | `miniprogram/assets/logo/` | `<image mode="aspectFit">`；登录页 120rpx 图形标，关于页 128rpx 图形标 / 横版组合 |
| Web 运营管理端 | `zhishan-logo-mark.svg`（彩色 / 反白）、`zhishan-logo-horizontal.png` | `frontend/apps/base-web/public/brand/`、`public/home/` | 侧边栏 36px 图形标 + 平台名；登录页深色 / 品牌橙背景用反白版；`/home/logo.png` 同步替换为官方图形标 |

- **尺寸**：SVG 优先；位图按 2x/3x 导出，容器使用同一比例（1:1 图形标，横版 700:220）并 `aspectFit / ContentScale.Fit`，不得拉伸。
- **背景**：浅底用彩色 mark；品牌橙、深色背景用 `zhishan-logo-white`；不要在 Logo 后加圆角色块或投影底板。
- **登录 / 关于 / 品牌区**：统一采用“官方图形标 + 品牌名（+ Slogan）”结构，见 `03_前端UI_Kit组件库规范` §4.8 `BrandHeader`。

## 7. 平台能力与交互注意

| 能力 | iOS | Android | HarmonyOS | 小程序 | Web 后台 |
| --- | --- | --- | --- | --- | --- |
| 触觉反馈 | UIImpactFeedbackGenerator（成功/警告） | HapticFeedback | vibrate 轻触 | `wx.vibrateShort`（谨慎） | 无 |
| 图片选择 | PhotosPicker | Photo Picker | PhotoViewPicker | `wx.chooseMedia` | `<input type=file>` |
| 权限说明 | Info.plist + 首次引导 | Manifest + 运行时申请 | module.json5 + 运行时 | `wx.authorize` + 设置引导 | 浏览器权限提示 |
| 系统字体缩放 | Dynamic Type | fontScale | 系统字体大小 | 微信字体大小 | 浏览器缩放 |
| 键盘避让 | `.safeAreaInset` / ScrollView | `imePadding()` | `KeyboardAvoidMode` | `adjust-position` | 无（桌面） |

---

## 8. 适配验收清单

- [ ] 所有颜色/字号/圆角/间距来自 Token，无硬编码色值（后台 CSS 允许透明叠加变量）。
- [ ] 顶部状态栏/刘海/胶囊/底部 Home Indicator 无遮挡，吸底栏不压内容。
- [ ] 44pt / 48dp / 88rpx 触控目标达标。
- [ ] 1.3 倍系统字体下按钮、金额、表单不截断。
- [ ] 七状态（加载/空/错误/无权限/提交中/成功/只读）在各端按 `03_前端UI_Kit组件库规范` 实现。
- [ ] 键盘焦点环、读屏标签、错误提示文本符合无障碍基线。
- [ ] 每个端的原生组件命名、Token 文件路径与 `tokens_and_code` 对应。
---

## 9. 版本记录

- **v2.1.0（2026-12-29）**：补充官方新 Logo 在五端的落位规范（§6.6）。
- **v2.2.0（2026-12-29）**：以 255 张页面设计图为基准，新增 §5.1 设计图实测规格，修正咨询师端按钮为 pill、补充浅蓝 / 浅橙数据卡与 3×2 快捷入口、4 项 TabBar、12pt 页边距与胶囊按钮换算；同步五端新增 Token（`bg.counselorData/#F1F6FF`、`bg.counselorEarnings/#FFF8F4`、`semantic.workOnline/#55CD79`）。
- **v2.3.0（2026-12-29）**：锁定全端原生技术栈：iOS 改 Swift + UIKit、Android 改 Kotlin + 原生 View/XML、HarmonyOS 保持 ArkTS + ArkUI、小程序全量 26 个原生组件 + UIKit 总览页；同步 Token 路径与组件映射。
