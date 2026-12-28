---
project_id: zhishanxinli-v2
doc_id: TASK-M11-ADMIN-THEME
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK059 任务卡：运营后台品牌主题与 ui-kit 适配（智善橙主题 / 品牌文案 / 弹窗分档 / 表单网格 / Playwright 走查）
---

# 任务卡 M11-TK059 · 运营后台品牌主题与 ui-kit 适配

- 关联：任务登记册 TK-059（T-91-03）；NFR-028 / TC-228；PDD §9、§10；DCF-032；EVD-176；spec_version 1.1.0
- 事实源：PDD §9 图灵标准后台 + 品牌设计系统（`design-tokens.json` `#FF883D` / `#E6732B`）

## 范围

- `@base/theme` 主题由图灵紫整体替换为智善橙：`--base-primary-50..950` 橙阶（500 #ff883d、600 #f0742a、active #e6732b），hover/active、阴影、portal 渐变、body 渐变同步；`brandColors.primary=primary[500]`；`overridesPreferences.theme.colorPrimary` 自动取品牌橙
- 品牌文案替换：`VITE_APP_TITLE=智善心理在线运营管理平台`、`companyName=智善心理在线`、登录页/基础布局/登录组件/index.html/中文 page locale 中“图灵软件工厂”替换为“智善心理在线/运营管理平台”；水印同步为新品牌名
- 登录页左侧渐变改深橙阶；分类色 `--base-tone-purple` 保留用于多值分类（非品牌色）
- 新增 `AdminThemePreview.vue`（路由 `/zhishan-admin-theme-preview`）：橙阶色板、BaseStatusTag 6 语义 + 5 分类色、`base-form-grid-4`、`base-modal-sm/md/lg` + `base-form-grid-1/2/3`
- 新增 `frontend/scripts/zhishan-admin-theme-walkthrough.mjs`：Playwright 校验 primary/active、11 个状态标签、无紫色、弹窗宽度 sm=640/md=1040/lg≥1280、无 page error，输出 4 张截图与报告
- 兼容性修复：form-ui 6 处 `from 'zod'` 改 `'zod/v3'` 适配 zod 4.6.6；`form-field.vue` 移除未用 `ZodType` 并做类型桥接；`pnpm-workspace.yaml` lint 排序与 catalog 调整（新增 axe-core/playwright、删除未用 xlsx）；lint/typecheck 全绿

## 非目标

- 不实现完整运营后台 CRUD 页面（TUR-03 登记 ADR-002 §3）；不改后端；不改冻结文档与固定错误码

## 交付物

主题/文案/预览页/走查脚本、EVD-176、DCF-032。

## 验收命令

```bash
cd frontend && pnpm -F base-web typecheck
cd frontend && pnpm lint
cd frontend && node scripts/zhishan-admin-theme-walkthrough.mjs
```

## 结果

- EVD-176：Playwright `result=pass`（primary500=#ff883d、primaryActive=#e6732b、11 tags、sm 640 / md 1040 / lg 1296、无紫色、无 page error）；4 张截图 + `theme-walkthrough-report.json` 归档；lint 0 error/0 warning、typecheck rc=0
- TK-059 → 已完成；下一步 TK-060 PDD 页面走查与状态补齐
