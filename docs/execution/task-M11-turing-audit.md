---
project_id: zhishanxinli-v2
doc_id: TASK-M11-TURING-AUDIT
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK061 任务卡：图灵标准合规审计（权限串/菜单/sql base-full/@Log/BaseEntity/UI 规范 + verify:turing + ADR-002）
---

# 任务卡 M11-TK061 · 图灵标准合规审计

- 关联：任务登记册 TK-061（T-91-05，原 §13.7 T-90-05）；NFR-028 / TC-228；TDD §12；PDD §9；DCF-034；EVD-178；spec_version 1.1.0
- 事实源：TDD §12 图灵标准对照清单 + PDD §9 运营管理端设计系统对接

## 范围

- 新增 `frontend/scripts/verify-turing.mjs` 与 `package.json` script `verify:turing`：扫描 46 个业务视图（排除 `_core`）禁止 `@vben/common-ui` / `@vben-core`；43 个 `<Modal>` 强制 `wrap-class-name="base-modal-sm|md|lg"` 且无 `:width`；`BasePage` 禁止 title；统计表单网格 19 / vxe-table 26；后端 9 个管理端运行时服务全部显式 `requirePermission`（24 个权限点）且 `admin_audit_log` 写入；`sql/base`（含 `sys_menu` 种子）与 `sql/full` 存在；Flyway V1..V19 连续；ADR-002 豁免关键词；Token diff=0
- 修复 `frontend/apps/base-web/src/views/flowable/task/detail.vue` 的 `<Modal width="90%" wrap-class-name="base-modal-raw">` 违规为 `wrap-class-name="base-modal-lg"`
- 新增 `docs/02-design/ADR-002-turing-standard-deviations.md`：豁免 ① `AdminAuthFilter` + `AdminService.requirePermission` + `admin_audit_log` 替代 RuoYi `@PreAuthorize` / `@Log` / `BaseEntity`（管理端独立账号体系）；② 业务 DDL 由 Flyway 管理、`sql/base` 与 `sql/full` 保留框架基线；说明验收页范围（TUR-03）
- 新增 `docs/03-quality/TURING-COMPLIANCE-AUDIT-001.md`：审计范围、结果表、问题清单 TUR-01~05（记录 sql/base 演示组织种子为运维前置项 TUR-04）
- 接入 CI：`.github/workflows/m0-smoke.yml` frontend job 追加 `pnpm verify:turing`
- 验收：`pnpm verify:turing` 0 违规；ADR 豁免可追溯；审计报告落盘；CI 全绿

## 非目标

- 不改冻结文档（API-001 / SDD / DATA-001 / ERROR-CODES-001 / MATRIX）；不新增 API op/错误码/审计动作；不改 `sql/base`/`sql/full` 大文件；不实现完整运营后台 CRUD 页面

## 交付物

`verify-turing.mjs`、`package.json` script、`detail.vue` 修复、ADR-002、TURING-COMPLIANCE-AUDIT-001.md、`m0-smoke.yml`、EVD-178、DCF-034。

## 验收命令

```bash
cd frontend && pnpm verify:turing
cd frontend && pnpm lint
cd frontend && pnpm -F base-web typecheck
```

## 结果

- EVD-178：`TURING_STANDARD_PASS: views=46 modals=43 vxe=26 grid=19 permissionCodes=24 migrations=19 tokenDiff=0`；报告 `result=pass / failed=[] / violations=[]`；问题 TUR-01~05 全部豁免闭环/清零/登记；CI m0-smoke 已接入
- TK-061 → 已完成；M11-TK057~061 全部收口，PR #22 待最终推送与 CI 验证
