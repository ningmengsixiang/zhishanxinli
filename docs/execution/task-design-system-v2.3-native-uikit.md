---
project_id: zhishanxinli-v2
doc_id: TASK-DESIGN-SYSTEM-V2.3-NATIVE-UIKIT
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-29
changelog:
  - 1.1.0 | 2026-12-29 | 建立全端原生 UI Kit 设计系统 v2.3 任务卡（EVD-185 / DCF-040）
---

# 任务卡 · 全端原生语言 UI Kit 与设计系统 v2.3

- 关联：猛爷要求基于现有 UIKit 与 255 张页面设计图基准，形成遵循各端原生语言的全端设计规范与全部组件，并完善回「智善心理在线」设计系统；`智善心理在线_设计系统与UI_Kit规范/`；EVD-185；DCF-040；spec_version 1.1.0（冻结文档未改）。

## 范围

- **技术栈锁定**：iOS Swift 5.9 + UIKit（纯 UIKit，不用 SwiftUI）；Android Kotlin + Android 原生 View / XML（不用 Compose）；HarmonyOS ArkTS + ArkUI；小程序原生 WXML/WXSS/JS（不用 uni-app/Taro）；Web 管理端保持 Vue 3 + AntD + vxe-table。
- **iOS UIKit**：`tokens_and_code/iOSUIKit/` Swift Package（库 `ZhishanUIKit`，iOS 15+），含 `ZSTokens.swift`、`ZSButton`、`ZSButtonStyle`、`ZSSplitActionBar`、`ZSTagView`、`ZSBadgeView`、`ZSDotView`、`ZSCardView`、`ZSPriceLabel`、`ZSSearchBar`、`ZSNavBar`、`ZSTabBar`、`ZSStatusView`、`ZSSkeletonView`、`ZSProgressBar`、`ZSAvatarView`、`ZSTestOptionView`、`ZSGuaranteeBar`、`ZSCounselorCardView`、`ZSListenerCardView`、`ZSBentoGridView`、`ZSCategoryGridView`、`ZSGuideBarView`、`ZSCounselorDataCardView`、`ZSQuickGridView`、`ZSInputField`、`ZSSwitchRow`、`ZSSegmentedTabs`、`ZSOrderCardView`、`ZSChatBubbleView`、`ZSToast`、`ZSUIKitGalleryViewController`。
- **Android 原生 View**：`tokens_and_code/AndroidUIKit/` Gradle 库（`zhishan-uikit`，compileSdk 34 / minSdk 24 / Java 17），含 `ZsTokens.kt`、`ZsButton`、`ZsSplitActionBar`、`ZsTagView`、`ZsBadgeView`、`ZsCardView`、`ZsPriceView`、`ZsSearchBar`、`ZsNavBar`、`ZsTabBar`、`ZsStatusView`、`ZsSkeletonView`、`ZsProgressView`、`ZsAvatarView`、`ZsTestOptionView`、`ZsGuaranteeBar`、`ZsCounselorCardView`、`ZsListenerCardView`、`ZsBentoGridView`、`ZsCategoryGridView`、`ZsGuideBarView`、`ZsCounselorDataCardView`、`ZsQuickGridView`、`ZsInputView`、`ZsSwitchRow`、`ZsSegmentedTabs`、`ZsOrderCardView`、`ZsChatBubbleView`、`ZsUIKitGalleryView`、`res/values/{attrs,strings}.xml`。
- **HarmonyOS**：`ZhishanComponents.ets` 重写为全量 ArkUI 组件（`ZsPrimaryButton` / `ZsOutlineButton` / `ZsButton` / `ZsSplitActionBar` / `ZsTag` / `ZsBadge` / `ZsPriceText` / `ZsCard` / `ZsSearchBar` / `ZsNavBar` / `ZsTabBar` / `ZsStatusView` / `ZsSkeletonBar` / `ZsProgressBar` / `ZsAvatar` / `ZsTestOptionRow` / `ZsGuaranteeBar` / `ZsCounselorCard` / `ZsListenerCard` / `ZsBentoGrid` / `ZsCategoryGrid` / `ZsGuideBar` / `ZsCounselorDataCard` / `ZsQuickGrid` / `ZsOrderCard` / `ZsInputField` / `ZsSwitchRow` / `ZsSegmentedTabs` / `ZsChatBubble` + `ZS_USER_TABS` / `ZS_COUNSELOR_TABS`），`ZhishanTokens.ets` 头版本同步 v2.3.0。
- **小程序原生**：26 个组件（`zs-button`、`zs-tag`、`zs-card`、`zs-price`、`zs-search-bar`、`zs-state-view`、`zs-nav-bar`、`zs-tab-bar`、`zs-skeleton`、`zs-progress`、`zs-avatar`、`zs-test-option`、`zs-counselor-card`、`zs-listener-card`、`zs-guarantee-bar`、`zs-bento-grid`、`zs-category-grid`、`zs-guide-bar`、`zs-data-card`、`zs-quick-grid`、`zs-order-card`、`zs-input`、`zs-switch-row`、`zs-segmented-tabs`、`zs-chat-bubble`、`zs-split-action-bar`），设计系统参考副本与 `miniprogram/components/` 同步；`miniprogram/styles/zhishan-tokens.wxss` 同步 v2.2/v2.3 Token；修复组件 `@import` 路径；新增 `miniprogram/pages/design-system-gallery/index` 并注册 `app.json`。
- **规范与 Token**：`design-tokens.json` 升 2.3.0（色值不变，`meta.platforms` 为 `[iOS-UIKit, Android-View, HarmonyOS-ArkUI, MiniProgram-Native, Web-Admin]`）；01–05 + README 升 2.3.0 并改写原生技术栈 / 映射；新增 `06_原生UI_Kit组件开发规范（Native_UIKit_Implementation）.md`；删除旧 `SwiftUI/`、`Android/` 目录。
- **脚本**：`verify-tokens.py` 改读 `iOSUIKit/.../ZSTokens.swift` 与 `AndroidUIKit/.../ZsTokens.kt`；`verify-design-system.py` 升级 v2.3.0 / 6 文档 / 新路径 / 26 小程序组件 / 总览页 / Token 副本同步校验。

## 非目标 / 边界

- 不改冻结的 REQ / SC / MATRIX / API 契约 / 数据库 / 后端 / 管理端业务页面。
- 不创建 iOS / Android / HarmonyOS 业务原生工程，仅交付可集成的设计系统 Token 与 UI Kit 组件库及总览页。
- HarmonyOS 本机无 SDK / DevEco / hvigor，**不做编译与真机验证**，不宣称已编译通过。
- 小程序不替换业务页面，仅补全组件库与独立总览页；不改微信开发者工具生成的 `project.config.json` 与 `project.private.config.json`。

## 验收与证据

- `EVD-185/checks.txt`：`TOKEN_CONSISTENCY_PASS: diff=0 platforms=iOS-UIKit,Android-View,HarmonyOS-ArkUI,MiniProgram-Native,WebCSS`；`DESIGN_SYSTEM_VERIFY_PASS: checks=517 docs=6 logos=3 icons=16 mini_components=26`；`MINI_JS_SYNTAX_PASS`；`verify_docs.py` PASS；`verify_selfdev.py` PASS；`check_matrix.py` 332 行 0 警告。
- `EVD-185/ios-build.log`：`xcodebuild -scheme ZhishanUIKit -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build` → `** BUILD SUCCEEDED **`。
- `EVD-185/android-build.log`：`gradle :zhishan-uikit:assembleDebug` → `BUILD SUCCESSFUL`。
- 小程序：26 × 4 组件文件、JSON 与 `usingComponents` 引用、页面注册与 WXML 标签声明校验通过（详见 `EVD-185/checks.txt`）。
- `EVD-185/README.md`：证据说明与未验证项（HarmonyOS 未编译）。
