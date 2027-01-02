# 智善心理在线 · 品牌与视觉设计系统 & UI Kit（v2.3.0）

本目录是「智善心理在线」品牌视觉、设计 Token 与五端原生 UI Kit 的唯一权威源；v2.2.0 以项目根目录 `智善心理/` 的 255 张页面设计图为唯一视觉基准，v2.3.0 锁定全端**原生语言 + 原生 UI Kit** 技术栈并补齐全量原生组件，同时保留 2026-12-29 官方新 Logo。

## 技术栈（v2.3.0 锁定）

| 端 | 原生技术栈 | UI Kit 落位 |
| --- | --- | --- |
| iOS（用户端 / 咨询师端） | Swift 5.9 + **UIKit**（不使用 SwiftUI） | `tokens_and_code/iOSUIKit/`（Swift Package `ZhishanUIKit`） |
| Android（用户端 / 咨询师端） | Kotlin + **Android 原生 View / XML**（不使用 Jetpack Compose） | `tokens_and_code/AndroidUIKit/`（Gradle 库 `zhishan-uikit`） |
| HarmonyOS（用户端 / 咨询师端） | ArkTS + **ArkUI** | `tokens_and_code/HarmonyOS/` |
| 微信 / 支付宝小程序 | 原生 **WXML / WXSS / JavaScript**（不使用 uni-app / Taro） | `miniprogram/components/zs-*`（26 个）+ `tokens_and_code/MiniProgram/` |
| 运营管理端 Web | Vue 3 + TypeScript + Ant Design Vue + vxe-table | `frontend/packages/@base/ui-kit` + `frontend/apps/base-web/src/views/zhishan/admin/` |

## 文档索引

| 文档 | 内容 |
| --- | --- |
| `01_品牌与视觉设计系统（Brand_Design_System）.md` | 品牌内核、设计图基准（§1.2）、原生技术栈、官方 Logo 与资产、色彩 / 无障碍、字体、间距、圆角、阴影、动效、图标 |
| `02_多端差异化适配规范（Cross_Platform_Spec）.md` | iOS UIKit / Android 原生 View / HarmonyOS ArkUI / 原生小程序 / Web 后台的原生基线、单位换算、安全区、Token 映射、设计图实测规格（§5.1）与 Logo 落位 |
| `03_前端UI_Kit组件库规范（UI_Kit_Components）.md` | 全端组件清单、基础 / 业务组件规格、首页金刚区 / TabBar（§4.9）、七状态、五端原生组件映射与 DoD |
| `04_运营管理端UI_Kit规范（Web_Admin_UI_Kit）.md` | 图灵后台兼容、AntD / vxe-table 映射、后台布局、品牌 Logo 落位与验收 |
| `05_设计系统治理与验收规范（Design_System_Governance）.md` | 职责、版本流程、Token 治理、组件生命周期、自动化门禁、证据与版本记录 |
| `06_原生UI_Kit组件开发规范（Native_UIKit_Implementation）.md` | iOS UIKit / Android View / ArkUI / 小程序原生的工程结构、26 组件映射、实现约束与编译验收 |

## 资产与代码

- `assets/logo/`：官方新 Logo（mark / horizontal / white 的 SVG + PNG、App 图标、源图归档与资产说明）。
- `assets/icons/`：16 个 24px 线性功能图标 SVG。
- `assets/mockup_manifest.json`：255 张页面设计图压缩资产清单（11 张关键页、8 张裁剪素材、26 组图册托管 URL）。
- `tokens_and_code/design-tokens.json`：唯一 Token 源（v2.3.0；色值与 v2.2.0 一致，`meta.platforms` 更新为原生技术栈）。
- `tokens_and_code/iOSUIKit/`：iOS Swift + UIKit 组件库（`ZSTokens.swift`、基础/业务组件 `ZS*.swift`、`ZSUIKitGalleryViewController`）。
- `tokens_and_code/AndroidUIKit/`：Android 原生 View 组件库（`theme/ZsTokens.kt`、`widget/Zs*.kt`、`res/values/attrs.xml`、`ZsUIKitGalleryView`）。
- `tokens_and_code/HarmonyOS/`：ArkTS Token 与 `ZhishanComponents.ets` 全量组件。
- `tokens_and_code/MiniProgram/` + `miniprogram/components/`：小程序 Token 与 26 个原生组件；总览页 `miniprogram/pages/design-system-gallery/index`。
- `智善心理在线_设计系统与UI_Kit规范_v2.2.html`：以设计图为基准的可交互总览页（由 `scripts/build-design-system-html.py` 生成，保留为 255 张设计图基准展示）。

## 自动化校验

```bash
python3 scripts/verify-tokens.py
python3 scripts/verify-design-system.py
```

预期：`TOKEN_CONSISTENCY_PASS: diff=0 platforms=iOS-UIKit,Android-View,HarmonyOS-ArkUI,MiniProgram-Native,WebCSS` 与 `DESIGN_SYSTEM_VERIFY_PASS: checks=... docs=6 logos=3 icons=16 mini_components=26`。
