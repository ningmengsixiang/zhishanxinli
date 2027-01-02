---
project_id: zhishanxinli-v2
doc_id: TASK-M11-ADMIN-PAGES
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-29
changelog:
  - 1.1.0 | 2026-12-29 | 建立 M11-TK062 任务卡：运营后台完整业务页面接入（15 模块真实 /admin/* 接口 + E2E + TUR-03 清零）
---

# 任务卡 M11-TK062 · 运营后台完整业务页面接入（TUR-03 清零）

- 关联：TK-062（延续 ADR-002 TUR-03）；API-001 唯一契约事实源；PDD §6/§9；TDD §12；NFR-028；DCF-035；EVD-179；spec_version 1.1.0
- 事实源：后端 `/admin/*` 接口（API-ADMIN-01~28，不改冻结 API-001）；`frontend/apps/base-web/src/api/zhishan-admin.ts` 统一 `adminRequest` 封装

## 范围

- **运营管理端独立入口与壳层**：`/zhishan-admin/login`、`/zhishan-admin`（重定向 dashboard）与 15 个子路由；`AdminShell.vue` 侧边导航按登录管理员权限裁剪，登录态 401 清理回登录页；`Login.vue` 错误提示、`AdminDetailModal.vue`、`AdminFormModal.vue`、`admin-ui.css`、`admin-utils.ts`
- **15 个业务模块接入真实接口**：数据看板（筛选/指标/趋势/看板）、数据分析、账号与权限（管理员新建/禁用启用、角色创建/权限编辑）、用户管理（列表/详情/冻结解冻）、咨询师管理（列表/详情多页签/限制接单/冻结解冻）、认证与资料审核（通过/驳回/理由必填）、商品审核（列表/详情/通过/驳回/强制下架）、内容与运营位（运营位编辑、百科/测评上下架）、订单管理（列表/详情/部分退款/全额退款/双人复核）、派单监管、工单与调阅（接单/回复/办结/驳回/关闭、发起调阅、调阅审批、只读调阅会话水印消息）、钱包财务（提现列表/详情、财务对账、受控导出 CSV）、营销配置（优惠券占位字段表）、系统配置（草稿/提交/复核/发布/版本历史/回滚）、审计日志（筛选/详情）
- **关键口径与修复**：退款详情 `refundOrderId` 与 `refundId` 字段兼容（前端从详情 `refunds[].refundOrderId` 正确取 ID，修复复核接口 404/参数错误）；涉敏配置提交 HTTP 202 `CONFIG_APPROVAL_REQUIRED` 提示按业务信息提示并刷新待复核状态；管理员新建前自动加载角色列表
- **E2E 真实接口验收**：`frontend/scripts/zhishan-admin-e2e.mjs` 走真实 Vite 5778 → 代理 8080 → MySQL 3307；含夹具重建（QA 角色/管理员、商品 1 待审核、QA 工单、动态选择可部分退款且触发双人复核的订单）、24 张截图、`TK062-report.json`、`TK062-export.csv`，断言 56 项全 PASS、pageErrors=0、仅预期 403（错误密码/同人复核）无未预期接口错误
- **质量门禁**：`pnpm lint`（oxfmt/oxlint/eslint）0 error 0 warning；`pnpm -F base-web typecheck` rc=0；`pnpm verify:turing` pass；`TURING-COMPLIANCE-AUDIT-001.md` TUR-03 清零、`PDD-WALKTHROUGH-001.md` 后台 15 模块更新为已接入、`ADR-002 §3` 更新为独立路由接入说明

## 非目标

- 不改冻结文档（API-001 / SDD / DATA-001 / ERROR-CODES-001 / MATRIX）；不改固定 30 错误码、20 审计动作、24 权限点；不改后端接口；不新增数据库迁移；不实现原生 App 工程；不为本地无 PENDING 数据的提现单伪造审核动作（列表/详情/对账/导出已真实验证，提现审核后端 EVD-165 已覆盖）

## 交付物

`frontend/apps/base-web/src/api/zhishan-admin.ts`；`frontend/apps/base-web/src/views/zhishan/admin/`（20 个文件：admin-ui.css、admin-utils.ts、AdminDetailModal.vue、AdminFormModal.vue、Login.vue、AdminShell.vue 及 15 个业务页面/审核详情弹窗）；`frontend/apps/base-web/src/router/routes/core.ts` 路由注册；`frontend/scripts/zhishan-admin-e2e.mjs`；`docs/99-assets/evidence/EVD-179/`；EVD-179、DCF-035、任务卡/日志/交接/状态更新；TURING-COMPLIANCE-AUDIT-001 / PDD-WALKTHROUGH-001 / ADR-002 同步。

## 验收命令

```bash
cd frontend && pnpm lint
cd frontend && pnpm -F base-web typecheck
cd frontend && pnpm verify:turing
cd frontend && node scripts/zhishan-admin-e2e.mjs
python3 docs/verify_docs.py
python3 docs/verify_selfdev.py
```

## 结果

- E2E：`ALL DONE 56 pageErrors 0 serverErrors [403 /admin/auth/login（错误密码用例）, 403 /admin/refunds/<id>/review（同人复核拦截用例）] unexpected []`；24 张截图与 `TK062-report.json`、`TK062-export.csv`（725 bytes）落盘 EVD-179。
- 门禁：`pnpm lint` 0 warnings / 0 errors；`pnpm -F base-web typecheck` rc=0；`pnpm verify:turing` → `TURING_STANDARD_PASS: views=66 modals=45 vxe=26 grid=20 permissionCodes=24 migrations=19 tokenDiff=0`。
- 结论：TUR-03 运营后台完整业务页面接入清零；TK-062 完成（待 PR #22 CI 全绿后回填状态）。
