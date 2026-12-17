---
project_id: zhishanxinli-v2
doc_id: UI-001
doc_type: UI
spec_version: 1.0.0
status: 已冻结
frozen_at: 2026-12-17
owner: 设计负责人
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 建立 UI 规范索引，映射 design-tokens.json 与设计系统三份规范，不复制/改动原规范
---

# UI-001 UX/UI 设计规范（索引）

> 唯一权威：`智善心理在线_设计系统与UI_Kit规范/`（三份 md + tokens_and_code）；视觉 Token 唯一源为 `design-tokens.json`。本文件只做索引与验收边界声明，冲突时以设计系统与 PDD 原文为准。

## 1. 权威源与编号

| 源 | 内容 | 用途 |
| --- | --- | --- |
| 01_品牌与视觉设计系统（Brand_Design_System）.md | 色彩、字体、间距、圆角、阴影、图标、插画 | Token 与品牌 |
| 02_多端差异化适配规范（Cross_Platform_Spec）.md | SwiftUI / Compose / ArkUI / 微信小程序差异与安全区 | 多端 |
| 03_前端UI_Kit组件库规范（UI_Kit_Components）.md | ZSNavBar、ZSTabBar、ZSPrimaryButton、ZSSplitActionBar、ZSCounselorCard、ZSListenerCard 等 | 组件 |
| tokens_and_code/design-tokens.json | 四端 Token 唯一源 | 一致性检查的基准 |
| docs/02_PDD_产品详细设计文档_V1.0.md | PDD-001：页面、状态、文案、设计验收 §10 | 页面级验收 |

## 2. 不可越过的 Token 基线（摘要，权威值见 design-tokens.json）

| 用途 | Token 值 |
| --- | --- |
| 主色 CTA | #FF883D |
| 按压 | #E6732B |
| 暖桃渐变 | #FFE3CE → #FFFFFF |
| 页面浅底 | #FAFAFA |
| 正文文字 | #1E1F23 |
| 价格红 | #FF3444 |
| 成功 | #34C759 |

- 禁止在页面硬编码规范外色值、字号与圆角；设计 Token 变更先改 design-tokens.json 与设计系统，再改四端。
- 四端文件与 design-tokens.json 逐项一致（Token 一致性 diff=0，见 NFR-026/027、SC-083–085）。

## 3. 跨端与无障碍边界

- iOS / Android / HarmonyOS / 微信小程序：系统字体放大到 1.3 倍不截断关键按钮与金额；触控目标 ≥44×44pt（小程序 88×88rpx）；小程序避让胶囊与底部安全区。
- 颜色不是唯一状态表达；读屏与键盘操作（运营后台）可用。目标 WCAG 2.2 AA 为建议，待 CLAR-032 确认。
- 运营管理端遵循图灵标准 UI：白底内容区、无页面标题、操作条左对齐、统计 #extra、弹窗 base-modal-sm/md/lg、表单 base-form-grid-1/2/3/4、主表 vxe-table、BaseStatusTag；业务视图禁 @vben/common-ui / @vben-core。

## 4. 页面状态验收（PDD §6.2 / §10）

- 每核心页面覆盖：加载中、空数据、网络异常、无权限、只读、提交中、成功（按适用）。
- 检查表见 PDD §10（设计验收清单）；设计走查截图、Token 检查结果、页面清单须归档到 EVD。
- 尚未实现，不得声称设计验收通过；本轮只建立目标。
