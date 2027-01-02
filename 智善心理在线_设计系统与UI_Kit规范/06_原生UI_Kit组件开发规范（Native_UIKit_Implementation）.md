# 智善心理在线 — 原生 UI Kit 组件开发规范（Native UIKit Implementation）

> **文档版本**：v2.3.0 ｜ **更新日期**：2026-12-29 ｜ **适用范围**：iOS UIKit / Android 原生 View / HarmonyOS ArkUI / 微信（支付宝）原生小程序
>
> 本规范是 `01`–`05` 规范在**原生语言与原生 UI Kit** 上的工程落地约束：所有端以 `tokens_and_code/design-tokens.json` 为唯一 Token 源，以 `智善心理/` 255 张页面设计图为视觉基准，使用平台原生控件与语言实现，不引入跨端框架替代原生 UI。

---

## 1. 技术栈红线

| 端 | 必须使用 | 明确禁止 | 代码落位 |
| --- | --- | --- | --- |
| iOS | Swift 5.9+、UIKit（`UIView` / `UIButton` / `UILabel` / `UITextField` / `UIControl`） | SwiftUI、跨端框架、在业务页面硬编码色值 | `tokens_and_code/iOSUIKit/Sources/ZhishanUIKit/` |
| Android | Kotlin、Android View 体系（`View` / `LinearLayout` / `FrameLayout` / 自定义 View）+ XML 资源 | Jetpack Compose、Flutter、RN | `tokens_and_code/AndroidUIKit/zhishan-uikit/` |
| HarmonyOS | ArkTS、ArkUI 声明式组件（`Column` / `Row` / `Text` / `Button` / `TextInput`） | WebView 套壳、跨端框架 | `tokens_and_code/HarmonyOS/` |
| 小程序 | 原生 WXML + WXSS + JavaScript 自定义组件 | uni-app、Taro、把 H5 直接嵌入 | `miniprogram/components/zs-*`、`tokens_and_code/MiniProgram/components/zs-*` |

原生控件承担系统返回、键盘、读屏、权限与无障碍语义；`ZS*` / `Zs*` / `zs-*` 只负责品牌视觉、尺寸与业务语义，不重造系统级交互。

---

## 2. Token 映射与使用约束

| 类别 | iOS UIKit | Android View | HarmonyOS ArkUI | 小程序 WXSS |
| --- | --- | --- | --- | --- |
| 颜色 | `UIColor.zsPrimary` 等（`ZSTokens.swift`，`UIColor(zsHex:)`） | `ZsColors.primary` 等（`Int` ARGB，`ZsTokens.kt`） | `ZsColors.PRIMARY` 等（`ZhishanTokens.ets`） | `var(--zs-brand-primary)` 等（`zhishan-tokens.wxss`） |
| 间距 | `ZSSpacing.xs…xxl`（CGFloat pt） | `ZsDimens.SpaceXs…SpaceXxl`（`dp`） | `ZsDimens.SPACE_XS…SPACE_XXL`（vp） | `--zs-space-xs…xxl`（rpx） |
| 圆角 | `ZSRadius.xs/sm/md/lg/pill` | `ZsDimens.RadiusXs…RadiusPill` | `ZsDimens.RADIUS_XS…RADIUS_PILL` | `--zs-radius-xs…pill` |
| 字体 | `ZSFont.display…price`（`UIFont`） | `ZsDimens.FontDisplay…FontPrice`（`sp`） | 字号/字重按 `typography.*` | `--zs-font-display…price`（rpx） |
| 状态色 | `UIColor.zsFocusRing/zsPrimaryAccessible/zsSkeleton` | `ZsColors.focusRing/primaryAccessible/skeleton` | `ZsColors.FOCUS_RING/PRIMARY_ACCESSIBLE/SKELETON` | `--zs-state-*` |
| 绘制方式 | Auto Layout / `draw(_:)` / `CALayer` | `GradientDrawable` + `setPadding` + LayoutParams | 链式属性 `.backgroundColor()` `.borderRadius()` `.fontSize()` | Flex 布局 + CSS 变量 |

- 所有组件代码禁止出现 `#FF883D` 等裸色值（透明叠加只允许基于 Token 颜色构造）；小程序组件 `index.wxss` 必须 `@import` 对应路径的 `zhishan-tokens.wxss`，防止组件样式隔离丢失 CSS 变量。
- Token 文件与 `design-tokens.json` 逐项一致，由 `scripts/verify-tokens.py` 自动校验 `diff=0`。

---

## 3. 全量组件映射（26 个）

> 下列编号与 `03_前端UI_Kit组件库规范` 的组件清单一致；iOS / Android 类名、HarmonyOS 结构体、小程序标签全部采用各端原生命名。

| # | 规范组件 | iOS（UIKit） | Android（原生 View） | HarmonyOS（ArkUI） | 小程序原生 |
| --- | --- | --- | --- | --- | --- |
| 1 | Button 按钮 | `ZSButton`（`ZSButtonStyle`） | `ZsButton` | `ZsButton` / `ZsPrimaryButton` / `ZsOutlineButton` | `<zs-button>` |
| 2 | SplitActionBar 双拼吸底栏 | `ZSSplitActionBar` | `ZsSplitActionBar` | `ZsSplitActionBar` | `<zs-split-action-bar>` |
| 3 | Tag / Badge | `ZSTagView` / `ZSBadgeView` / `ZSDotView` | `ZsTagView` / `ZsBadgeView` | `ZsTag` / `ZsBadge` | `<zs-tag>` |
| 4 | Card 卡片 | `ZSCardView` | `ZsCardView` | `ZsCard` | `<zs-card>` |
| 5 | Price 价格 | `ZSPriceLabel` | `ZsPriceView` | `ZsPriceText` | `<zs-price>` |
| 6 | SearchBar 搜索栏 | `ZSSearchBar`（`Surface`） | `ZsSearchBar` | `ZsSearchBar` | `<zs-search-bar>` |
| 7 | StateView 七状态 | `ZSStatusView` / `ZSSkeletonView` / `ZSProgressBar` | `ZsStatusView` / `ZsSkeletonView` / `ZsProgressView` | `ZsStatusView` / `ZsSkeletonBar` / `ZsProgressBar` | `<zs-state-view>` / `<zs-skeleton>` / `<zs-progress>` |
| 8 | NavBar 导航栏 | `ZSNavBar` | `ZsNavBar` | `ZsNavBar` | `<zs-nav-bar>` |
| 9 | TabBar 标签栏 | `ZSTabBar` | `ZsTabBar` | `ZsTabBar` | 原生 `app.json tabBar` + `<zs-tab-bar>` |
| 10 | Avatar 头像 | `ZSAvatarView` | `ZsAvatarView` | `ZsAvatar` | `<zs-avatar>` |
| 11 | Input 输入框 | `ZSInputField` | `ZsInputView` | `ZsInputField` | `<zs-input>` |
| 12 | SwitchRow 开关行 | `ZSSwitchRow` | `ZsSwitchRow` | `ZsSwitchRow` | `<zs-switch-row>` |
| 13 | SegmentedTabs 分段 | `ZSSegmentedTabs` | `ZsSegmentedTabs` | `ZsSegmentedTabs` | `<zs-segmented-tabs>` |
| 14 | TestOption 测评选项 | `ZSTestOptionView` | `ZsTestOptionView` | `ZsTestOptionRow` | `<zs-test-option>` |
| 15 | CounselorCard 咨询师卡 | `ZSCounselorCardView` | `ZsCounselorCardView` | `ZsCounselorCard` | `<zs-counselor-card>` |
| 16 | ListenerCard 倾诉师卡 | `ZSListenerCardView` | `ZsListenerCardView` | `ZsListenerCard` | `<zs-listener-card>` |
| 17 | GuaranteeBar 交易保障 | `ZSGuaranteeBar` | `ZsGuaranteeBar` | `ZsGuaranteeBar` | `<zs-guarantee-bar>` |
| 18 | BentoGrid 金刚区 | `ZSBentoGridView` / `ZSBentoCardView` | `ZsBentoGridView` | `ZsBentoGrid` | `<zs-bento-grid>` |
| 19 | CategoryGrid 分类入口 | `ZSCategoryGridView` | `ZsCategoryGridView` | `ZsCategoryGrid` | `<zs-category-grid>` |
| 20 | GuideBar 咨询指南 | `ZSGuideBarView` | `ZsGuideBarView` | `ZsGuideBar` | `<zs-guide-bar>` |
| 21 | CounselorDataCard 数据卡 | `ZSCounselorDataCardView` | `ZsCounselorDataCardView` | `ZsCounselorDataCard` | `<zs-data-card>` |
| 22 | QuickGrid 快捷入口 | `ZSQuickGridView` | `ZsQuickGridView` | `ZsQuickGrid` | `<zs-quick-grid>` |
| 23 | OrderCard 订单卡 | `ZSOrderCardView` | `ZsOrderCardView` | `ZsOrderCard` | `<zs-order-card>` |
| 24 | ChatBubble 会话气泡 | `ZSChatBubbleView` | `ZsChatBubbleView` | `ZsChatBubble` | `<zs-chat-bubble>` |
| 25 | Toast 轻提示 | `ZSToast` | 原生 `Toast` + 品牌样式 | PromptAction | `wx.showToast` 封装 |
| 26 | Gallery 总览页 | `ZSUIKitGalleryViewController` | `ZsUIKitGalleryView` | 由组件文件导出清单验收 | `pages/design-system-gallery/index` |

---

## 4. 各端实现要点

### 4.1 iOS（Swift + UIKit）

- 工程：`tokens_and_code/iOSUIKit/Package.swift`（Swift Package，iOS 15+，库 `ZhishanUIKit`）。
- Token：`ZSTokens.swift` 定义 `UIColor` 扩展、`ZSFont`、`ZSSpacing`、`ZSRadius`、`ZSLineHeight`、`ZSShadow`、`ZSMotion`、`ZSOpacity`、`ZSZIndex`、`ZSIcon`、`ZSSize`、`ZSZScreen`。
- 组件：全部为 `UIView` / `UIControl` / `UIButton` 子类，使用 Auto Layout（`translatesAutoresizingMaskIntoConstraints = false`）；列表/表单在业务工程中用 `UIScrollView` / `UITableView` / `UICollectionView` 承载。
- 交互：`UIButton` / `UIControl` 的 target-action 或闭包回调，支持 `isEnabled` / `isSelected` / 加载态；无障碍设置 `accessibilityLabel` / `accessibilityTraits`。
- 总览：`ZSUIKitGalleryViewController` 展示全部 Token 与组件；可在业务工程中 `present` 或 `push` 预览。

### 4.2 Android（Kotlin + 原生 View / XML）

- 工程：`tokens_and_code/AndroidUIKit/`（Gradle 库模块 `zhishan-uikit`，namespace `com.zhishan.uikit`，compileSdk 34 / minSdk 24，Java 17）。
- Token：`theme/ZsTokens.kt` 提供 `ZsColors`（ARGB `Int`）、`ZsDimens`、`ZsOpacity`、`ZsSizes` 与 `Context.zsDp()/zsSp()/zsGradient()/zsPill()` 扩展。
- 组件：`widget/*.kt` 全部继承 `View` / `ViewGroup` / `LinearLayout` / `FrameLayout` 等原生类型；单位统一用 `zsDp` / `zsSp`，圆角通过 `GradientDrawable`，不使用任何 Compose 依赖。
- XML 属性：`res/values/attrs.xml` 定义 `ZsButton` / `ZsTagView` / `ZsStatusView` 等 enum 属性；`res/values/strings.xml` 提供默认文案。
- 业务布局：推荐 XML 中直接使用 `com.zhishan.uikit.widget.Zs*`，配合 `AppCompatActivity` 与 `WindowInsetsCompat` 处理安全区；总览使用 `ZsUIKitGalleryView`。

### 4.3 HarmonyOS（ArkTS + ArkUI）

- Token：`ZhishanTokens.ets` 提供 `ZsColors` / `ZsDimens` / `ZsSizes` / `ZsIcon` / `ZsShadow` / `ZsMotion` / `ZsOpacity` / `ZsZIndex`。
- 组件：`ZhishanComponents.ets` 导出 `@Component` 结构体（`ZsPrimaryButton` / `ZsOutlineButton` / `ZsButton` / `ZsSplitActionBar` / `ZsTag` / `ZsBadge` / `ZsPriceText` / `ZsCard` / `ZsSearchBar` / `ZsNavBar` / `ZsTabBar` / `ZsStatusView` / `ZsSkeletonBar` / `ZsProgressBar` / `ZsAvatar` / `ZsTestOptionRow` / `ZsGuaranteeBar` / `ZsCounselorCard` / `ZsListenerCard` / `ZsBentoGrid` / `ZsCategoryGrid` / `ZsGuideBar` / `ZsCounselorDataCard` / `ZsQuickGrid` / `ZsOrderCard` / `ZsInputField` / `ZsSwitchRow` / `ZsSegmentedTabs` / `ZsChatBubble`），并导出 `ZS_USER_TABS` / `ZS_COUNSELOR_TABS`。
- 原生交互：使用 `Button` / `TextInput` / `Toggle` / `List` / `Navigation` / `Tabs` 等 ArkUI 组件，`onClick` / `onChange` 回调向外抛出事件；安全区使用 `expandSafeArea`。
- 校验状态：当前执行环境无 HarmonyOS SDK / DevEco / hvigor，本轮完成源码级全量组件与静态检查，**未做 ArkTS 编译与真机验证**，不得宣称已通过鸿蒙编译。

### 4.4 微信 / 支付宝小程序（原生 WXML/WXSS/JS）

- 组件目录：`miniprogram/components/zs-*`，设计系统同步副本在 `tokens_and_code/MiniProgram/components/zs-*`（共 26 个，每个组件含 `index.json` / `index.wxml` / `index.wxss` / `index.js`）。
- 既有组件保持向后兼容：`zs-button`（label/type/small/disabled/loading/loadingText/accessible）、`zs-tag`（text/type）、`zs-card`（padded/tappable）、`zs-price`（amount/suffix/size/freeText）、`zs-search-bar`（value/placeholder/surface，事件 `input`/`search`/`clear`）、`zs-state-view`（kind/message/actionText，事件 `action`）。
- 新增组件属性和事件以组件 `index.js` 的 `properties` / `triggerEvent` 为准；组合组件（`zs-counselor-card`、`zs-listener-card`、`zs-order-card`）在 `index.json` 中显式声明 `usingComponents` 引用 `zs-tag` / `zs-price`。
- 导航栏 `zs-nav-bar` 通过 `wx.getWindowInfo()` + `wx.getMenuButtonBoundingClientRect()` 动态避让胶囊；底部 `zs-tab-bar` / `zs-split-action-bar` 使用 `env(safe-area-inset-bottom)`。
- 总览页：`miniprogram/pages/design-system-gallery/index`（已注册到 `app.json`，`navigationStyle: custom`），按 7 个区块展示 26 个组件；在微信开发者工具中可直接编译该页查看。

---

## 5. 构建与验收

```bash
# 1) Token 跨端一致性（0 diff）
python3 scripts/verify-tokens.py

# 2) 设计系统完整性（文档 6 份、图标/Logo、五端组件、小程序 26 组件与总览页）
python3 scripts/verify-design-system.py

# 3) iOS UIKit 编译（本机 Xcode 模拟器 SDK）
cd 智善心理在线_设计系统与UI_Kit规范/tokens_and_code/iOSUIKit
xcodebuild -scheme ZhishanUIKit -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build

# 4) Android 原生 View 库构建
cd 智善心理在线_设计系统与UI_Kit规范/tokens_and_code/AndroidUIKit
gradle :zhishan-uikit:assembleDebug

# 5) 小程序 JS 语法与 JSON 配置
for f in miniprogram/components/*/index.js miniprogram/pages/design-system-gallery/index.js; do node --check "$f"; done
python3 -c "import json; json.load(open('miniprogram/app.json'))"
```

验收口径：
- iOS / Android 必须以实际编译/构建成功为准，并保留构建日志路径；
- 小程序以 JS 语法检查 + JSON 校验 + 微信开发者工具编译/真机预览为准；
- HarmonyOS 在缺少 SDK 的环境下仅记录静态校验与“未编译”事实，后续在 DevEco Studio 环境补编译与真机验收；
- 各端不得以“已写源码”替代“已编译/已构建”的结论。

---

## 6. 版本记录

- **v2.3.0（2026-12-29）**：新建原生 UI Kit 实现规范；锁定 Swift+UIKit / Kotlin+原生 View / ArkTS+ArkUI / 原生小程序；完成 iOS、Android、HarmonyOS、小程序全量组件并同步 26 组件映射、构建命令与验收口径（EVD-185）。
