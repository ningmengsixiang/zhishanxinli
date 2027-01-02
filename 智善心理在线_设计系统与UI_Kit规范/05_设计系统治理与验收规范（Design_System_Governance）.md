# 智善心理在线 — 设计系统治理与验收规范

> **文档版本**：v2.3.0 ｜ **更新日期**：2026-12-29 ｜ **适用范围**：品牌设计、设计 Token、五端 UI Kit、页面验收、版本发布

---

## 1. 职责与权威边界

| 角色 | 职责 |
| --- | --- |
| 设计负责人 | 维护品牌规范、Token 语义、组件视觉与交互标准；审批 Token breaking change |
| 前端/客户端负责人 | 维护各端 Token 文件、原生 UI Kit 组件与示例页；保证与 JSON 一致 |
| 产品/测试 | 按页面验收清单检查七状态、无障碍、多端一致性；登记 EVD |
| AI 开发代理 | 只从 `design-tokens.json` 与组件规范取值；不得私自定义品牌色/字号/圆角 |

**视觉基准与权威顺序**：视觉还原以项目根目录 `智善心理/` 的 255 张页面设计图为唯一基准；落地取值以 `design-tokens.json` > `01_品牌与视觉设计系统` > `02_多端差异化适配规范` > `03_前端UI_Kit组件库规范` > `04_运营管理端UI_Kit规范` 为准（PDD 页面设计服从 01–04 与设计图基准）。规范与设计图不一致时停止实现，先在 `docs/execution/decisions.md` 登记 DCF，修订规范与 Token 后再实现，禁止自由发挥。

---

## 2. 设计系统版本与变更流程

1. **提案**：说明变更动机、影响端、影响的组件/页面、是否破坏兼容。
2. **评审**：设计负责人 + 至少一个客户端/前端负责人确认；涉及无障碍或品牌主色变更须产品负责人确认。
3. **更新顺序**：
   1) 修改 `tokens_and_code/design-tokens.json`（版本号按 semver：patch/minor/major）；
   2) 更新 01–06 规范文档与 changelog；
   3) 更新五端 Token 文件与原生组件代码（iOS UIKit / Android View / HarmonyOS ArkUI / 小程序原生 / Web CSS）；
   4) 运行 `python3 scripts/verify-tokens.py`、`python3 scripts/verify-design-system.py`；
   5) 更新预览页/截图证据与 `docs/execution` 记录。
4. **Breaking Change**：删除/重命名 Token 或组件、修改主色/语义色、修改核心组件 API 必须升 major，并提供迁移映射表与一个迭代的兼容期。

### 2.1 文件结构

```
智善心理在线_设计系统与UI_Kit规范/
├── 01_品牌与视觉设计系统（Brand_Design_System）.md
├── 02_多端差异化适配规范（Cross_Platform_Spec）.md
├── 03_前端UI_Kit组件库规范（UI_Kit_Components）.md
├── 04_运营管理端UI_Kit规范（Web_Admin_UI_Kit）.md
├── 05_设计系统治理与验收规范（Design_System_Governance）.md
├── 06_原生UI_Kit组件开发规范（Native_UIKit_Implementation）.md
├── assets/logo/                 # Logo SVG（mark / horizontal / white）+ PNG / App 图标 / 源图归档
├── assets/mockup_manifest.json  # 255 张设计图压缩资产清单（关键页 / 裁剪素材 / 26 组图册 URL）
├── 智善心理在线_设计系统与UI_Kit规范_v2.2.html  # 以设计图为基准的可视化规范总览页
├── assets/icons/                # 24px 线性功能图标 SVG
└── tokens_and_code/
    ├── design-tokens.json       # 唯一 Token 源
    ├── iOSUIKit/                # Swift Package：Sources/ZhishanUIKit/ZSTokens.swift + ZS*.swift（纯 UIKit）
    ├── AndroidUIKit/            # Gradle 库：zhishan-uikit/src/main/java/com/zhishan/uikit/{theme,widget}/（原生 View）
    ├── HarmonyOS/               # ArkTS：ZhishanTokens.ets + ZhishanComponents.ets
    ├── MiniProgram/             # zhishan-tokens.wxss + components/zs-*（26 个原生组件）
    └── Web/                     # 与外层 zhishan-tokens.css 同步的 Web 说明
```

---

## 3. Token 治理规则

- **命名**：`color.<family>.<key>`、`stateColor.<key>`、`typography.<level>`、`spacing.<size>`、`radius.<size>`、`shadow.<level>`、`motion.<key>`、`opacity.<key>`、`zIndex.<key>`、`size.<key>`、`icon.<key>`、`breakpoint.<key>`。
- **禁止**：在业务代码写 `#FF883D` 等字面色值、手写 `border-radius: 12px`、复制 Token 到组件私有变量；平台原生动画/系统控件必须保留原生语义。
- **允许的派生**：透明度叠加只能基于 Token 颜色（如 `brand.primary.opacity(0.45)`），不得构造新的品牌色相。
- **Web 后台**：`frontend/apps/base-web/src/styles/zhishan-tokens.css` 为后台 CSS 变量入口；组件 CSS 使用 `var(--zs-*)`；`@base/ui-kit` 不改品牌色。
- **同步校验**：`scripts/verify-tokens.py` 校验全部 35 个颜色（含 `bg.counselorData`、`bg.counselorEarnings`、`semantic.workOnline`）+ 间距 + 圆角跨五端 0 diff；`scripts/verify-design-system.py` 校验 Token 版本、规范文档、Logo/图标资产、五端组件代码、小程序组件文件、`智善心理/` 255 张设计图基准、`mockup_manifest.json` 与 v2.2 HTML。

---

## 4. 组件生命周期

| 状态 | 定义 | 要求 |
| --- | --- | --- |
| Proposed | 规范立项，未实现 | 在组件清单登记优先级与责任端 |
| Alpha | 参考实现可用 | 有 Token 绑定与基础状态，允许 API 调整 |
| Stable | 五端实现一致并通过验收 | 有预览/截图证据；API 变更走 semver |
| Deprecated | 不建议新页面使用 | 文档标注替代组件与迁移方式 |
| Removed | major 版本移除 | 迁移映射表已生效一个迭代 |

---

## 5. 验收门禁

### 5.1 自动化校验（每个设计系统变更必跑）

```bash
python3 scripts/verify-tokens.py
python3 scripts/verify-design-system.py
```

- 必须输出 `TOKEN_CONSISTENCY_PASS: diff=0 platforms=iOS-UIKit,Android-View,HarmonyOS-ArkUI,MiniProgram-Native,WebCSS` 与 `DESIGN_SYSTEM_VERIFY_PASS: ... mini_components=26`；设计图基准校验需覆盖：`智善心理/` 255 张 PNG、manifest 26 组 255 页、HTML 含设计图 URL 与热点拆解。
- iOS 编译验收：`cd tokens_and_code/iOSUIKit && xcodebuild -scheme ZhishanUIKit -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build`；Android 构建验收：`cd tokens_and_code/AndroidUIKit && gradle :zhishan-uikit:assembleDebug`；小程序语法验收：`node --check miniprogram/components/*/index.js` 与 `node --check miniprogram/pages/design-system-gallery/index.js`；HarmonyOS 无本地 SDK 时至少静态校验 Token 一致性与组件导出完整性，并在证据中如实标注“未编译”。
- 修改后台时追加：`pnpm lint`、`pnpm -F base-web typecheck`、`pnpm verify:turing`、`bash scripts/verify-doc-baseline.sh`。

### 5.2 人工/视觉验收

- [ ] Token 全量覆盖：颜色、状态色、字体字号/行高/字重、间距、圆角、阴影、动效、透明度、层级、尺寸、断点、图标。
- [ ] 五个端各自原生实现：iOS Swift+UIKit / Android Kotlin+原生 View / HarmonyOS ArkUI / 小程序原生 26 组件 / Web AntD+vxe 均有参考实现或已上线代码；不得引入 SwiftUI / Compose / uni-app / Taro。
- [ ] 七状态（加载/空/错误/无权限/提交中/成功/只读）覆盖。
- [ ] 无障碍：44pt/48dp/88rpx 触控、AA 对比度、焦点环、键盘、读屏、1.3 倍字体、减弱动效。
- [ ] 资产包：官方 Logo SVG 三版（mark / horizontal / white）+ PNG 导出、App 图标、24px 线性图标集、插画导出规范。
- [ ] 设计图基准：`智善心理/` 255 张设计图（App 91 / 小程序 71 / 咨询师端 93）可访问；`mockup_manifest.json` 与 v2.2 HTML 中 26 组图册、关键页与组件还原齐全。
- [ ] 运营后台 15 模块真实接口 E2E 不回退（EVD-179 基准）。

---

## 6. 证据与记录

- 设计系统变更需记录：变更摘要、版本号、影响端、验证命令输出、截图/预览路径。
- 证据目录：`docs/99-assets/evidence/EVD-<编号>/`；执行日志：`docs/execution/dev-log-YYYY-MM-DD.md`；状态：`docs/execution/state.json`；交接：`docs/execution/handoff.md`。
- 基线 v2.0.0 证据：EVD-180（设计系统与多端原生 UI Kit 完善）。
- v2.1.0 证据：EVD-183（官方 Logo 更新与多端落地）。
- v2.2.0 证据：EVD-184（以 255 张页面设计图为基准重做设计系统、Token 校准与展示页 v2.2）。
- 本版（v2.3.0）证据：EVD-185（全端原生语言技术栈锁定、iOS UIKit / Android 原生 View / ArkUI / 小程序 26 组件全量实现与规范同步）。

---

## 7. 版本记录

- **v2.0.0（2026-12-29）**：设计系统与多端原生 UI Kit 完善；建立 01–05 规范、Token 扩展与五端参考实现（EVD-180）。
- **v2.1.0（2026-12-29）**：启用 2026-12-29 官方新 Logo，替换三版 SVG 并新增 PNG / App 图标 / 源图归档；同步品牌规范、多端适配、BrandHeader、管理端 Logo 落位、校验脚本与管理端 / 小程序实际品牌位；Token 色值不变（EVD-183）。
- **v2.2.0（2026-12-29）**：以 255 张页面设计图为唯一视觉基准，新增设计图基准与取色校准、3 个实测 Token、v2.2 文档修订与可视化总览页重做、校验脚本增加设计图 / manifest / HTML 校验（EVD-184）。
- **v2.3.0（2026-12-29）**：规范升级为全端原生实现（Swift+UIKit / Kotlin+View / ArkUI / 原生小程序），新增 06 原生实现规范；Token 色值不变，校验脚本升级至新路径与新组件计数（EVD-185）。
