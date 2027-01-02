---
project_id: zhishanxinli-v2
doc_id: TASK-DESIGN-SYSTEM-V2
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-29
changelog:
  - 1.1.0 | 2026-12-29 | 建立设计系统与多端原生 UI Kit v2.0 任务卡
---

# 任务卡 · 品牌设计体系与多端 UI Kit v2.0

- 关联：UI-001（索引，已冻结，本次不修改）；`智善心理在线_设计系统与UI_Kit规范/`；设计 Token 源 `tokens_and_code/design-tokens.json` v2.0.0；EVD-180；DCF-036；spec_version 1.1.0
- 目标：基于各端原生 UI 基线（iOS SwiftUI/HIG、Android Material 3/Compose、HarmonyOS ArkUI、微信小程序原生 WXML/WXSS/JS、运营管理端 Vue3 + AntD Vue + vxe-table）补齐品牌设计系统、Token、资产与参考组件。

## 范围

- **文档体系（5 份）**：01 品牌与视觉设计系统（v2.0.0）、02 多端差异化适配规范（v2.0.0）、03 前端 UI Kit 组件库规范（v2.0.0）、04 运营管理端 UI Kit 规范（新建）、05 设计系统治理与验收规范（新建）
- **Token 源**：`design-tokens.json` v2.0.0 在保留 color/spacing/radius 原值基础上新增 stateColor、typography、fontFamily、shadow、motion、opacity、zIndex、size、icon、breakpoint；新增无障碍主色 `#BD5514`（白字对比度 4.69:1）
- **资产**：Logo 3 件（mark/horizontal/white）、16 个 24px 线性图标
- **五端代码**：SwiftUI 扩展 + 组件、Android Compose 主题 + 组件、HarmonyOS ArkTS Token + 组件、微信小程序 Token + 6 个原生自定义组件（zs-button/zs-tag/zs-card/zs-price/zs-search-bar/zs-state-view，各 json/wxml/wxss/js）、Web 全量 CSS 变量 + 管理端 `admin-ui.css` 去硬编码色值并引入 Token
- **校验**：新增 `scripts/verify-design-system.py`；既有 `scripts/verify-tokens.py` 保持 PASS

## 非目标

- 不修改冻结文档（API-001 / SDD / DATA-001 / ERROR-CODES-001 / MATRIX / UI-001）；不修改 `spec_version` 1.1.0；不创建原生客户端工程；不声明 Android/HarmonyOS/小程序已真机验证；不改后端/数据库。

## 验收命令与结果

```bash
python3 scripts/verify-tokens.py          # TOKEN_CONSISTENCY_PASS diff=0 五端
python3 scripts/verify-design-system.py   # DESIGN_SYSTEM_VERIFY_PASS checks=255
xcrun --sdk iphonesimulator swiftc -typecheck -target arm64-apple-ios17.0-simulator "智善心理在线_设计系统与UI_Kit规范/tokens_and_code/SwiftUI/ZhishanUIKit.swift"  # PASS
cd frontend && pnpm --filter base-web typecheck  # rc=0
bash scripts/verify-doc-baseline.sh       # DOC_BASELINE_PASS
```

证据：`docs/99-assets/evidence/EVD-180/`。

## 遗留 / 待办

- 原生工程创建后需分别做 Android Gradle、HarmonyOS DevEco、微信开发者工具真实编译与真机验收。
- UI-001 为 2026-12-17 冻结文档，本次未改写其索引内容；后续如需更新 UI-001 需走 CR 并升版（见 DCF-036）。
- 管理端完整 E2E 待下一次全量回归重跑（本次仅 token 化 CSS，未改业务逻辑）。
