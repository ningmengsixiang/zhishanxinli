# 智善心理在线 · 品牌与视觉设计系统 & UI Kit（v2.1.0）

本目录是「智善心理在线」品牌视觉、设计 Token 与五端原生 UI Kit 的唯一权威源，2026-12-29 启用官方新 Logo。

## 文档索引

| 文档 | 内容 |
| --- | --- |
| `01_品牌与视觉设计系统（Brand_Design_System）.md` | 品牌内核、官方 Logo 与资产、色彩 / 无障碍、字体、间距、圆角、阴影、动效、图标 |
| `02_多端差异化适配规范（Cross_Platform_Spec）.md` | iOS / Android / HarmonyOS / 微信小程序 / Web 后台的原生基线、单位换算、Token 映射与 Logo 落位 |
| `03_前端UI_Kit组件库规范（UI_Kit_Components）.md` | 全端组件清单、基础 / 业务组件规格、BrandHeader、七状态、多端映射与 DoD |
| `04_运营管理端UI_Kit规范（Web_Admin_UI_Kit）.md` | 图灵后台兼容、AntD / vxe-table 映射、后台布局、品牌 Logo 落位与验收 |
| `05_设计系统治理与验收规范（Design_System_Governance）.md` | 职责、版本流程、Token 治理、组件生命周期、自动化门禁、证据与版本记录 |

## 资产与代码

- `assets/logo/`：官方新 Logo（mark / horizontal / white 的 SVG + PNG、App 图标、源图归档与资产说明）。
- `assets/icons/`：16 个 24px 线性功能图标 SVG。
- `tokens_and_code/design-tokens.json`：唯一 Token 源（v2.1.0，色值不变）。
- `tokens_and_code/{SwiftUI,Android,HarmonyOS,MiniProgram,Web}/`：五端原生 Token 与参考组件。
- `智善心理在线_设计系统与UI_Kit规范_v2.1.html`：可交互总览页。

## 自动化校验

```bash
python3 scripts/verify-tokens.py
python3 scripts/verify-design-system.py
```

预期：`TOKEN_CONSISTENCY_PASS: diff=0 ...` 与 `DESIGN_SYSTEM_VERIFY_PASS: checks=278 docs=5 logos=3 ...`。
