---
project_id: zhishanxinli-v2
doc_id: TURING-COMPLIANCE-AUDIT-001
doc_type: COMPLIANCE-AUDIT
spec_version: 1.1.0
status: 已执行
owner: 技术负责人
updated_at: 2026-12-29
changelog:
  - 1.1.0 | 2026-12-29 | TK-062 运营后台 15 模块完整页面接入真实 /admin/*：TUR-03 清零，verify:turing 最新计数 views=66 modals=45 vxe=26 grid=20 permissionCodes=24 migrations=19 tokenDiff=0（EVD-179）
  - 1.1.0 | 2026-12-28 | TK-061 初版：图灵标准审计（权限串/菜单 component/sql base-full/@Log/BaseEntity/UI 规范）与 0 违规证据、ADR-002 豁免
---

# TURING-COMPLIANCE-AUDIT-001 图灵标准合规审计报告

## 1. 一句话结论

- **`pnpm verify:turing` 通过，0 违规**：扫描 66 个业务视图（排除 `_core`），禁止 `@vben/common-ui` / `@vben-core` 引用 0 个；45 个 `<Modal>` 全部使用 `base-modal-sm|md|lg` 分档且无固定 `:width`；20 个业务视图使用 `base-form-grid-*`、26 个使用 `vxe-table` / `VxeTableGridOptions`；`BasePage` 带 title 0 个；Token 一致性 `diff=0`。
- **后端 9 个管理端运行时服务全部显式 `requirePermission`**：覆盖 24 个权限点，审计日志写入 `admin_audit_log`；框架底座 `sql/base`（含 `sys_menu` 种子）与 `sql/full` 均存在，Flyway `V1..V19` 连续无缺口。
- **两处图灵范式偏离已按 ADR-002 豁免并自动校验**：① 运营后台使用 `AdminAuthFilter` + `AdminService.requirePermission` + `admin_audit_log` 替代 RuoYi `@PreAuthorize` / `@Log` / `BaseEntity`（账号体系独立）；② 业务 DDL 由 Flyway 迁移管理，不追加到 `sql/base` / `sql/full`。
- 证据：`docs/99-assets/evidence/EVD-178/turing-standard-report.json`、`turing-standard-check.txt`、`verify-turing.txt`，以及 TK-062 复检 `docs/99-assets/evidence/EVD-179/verify-turing.txt`；命令入口 `cd frontend && pnpm verify:turing`。

## 2. 审计范围与结果

| 审计项 | 图灵标准（TDD §12 / PDD §9） | 现状检查 | 结果 |
| --- | --- | --- | --- |
| 业务视图依赖边界 | 业务视图禁 `@vben/common-ui` / `@vben-core` | 66 个业务视图全量扫描，0 引用 | PASS |
| 弹窗分档 | `wrap-class-name` 取 `base-modal-sm|md|lg`，不写 `:width` | 45 个 `<Modal>` 全部合规，0 固定宽度 | PASS |
| 表单网格 | `base-form-grid-1/2/3/4`，整行 `base-col-span-full` | 20 个业务视图使用；验收页覆盖 1/2/3/4 档 | PASS |
| 主表模板 | `VxeTableGridOptions` + `BaseSearchTablePage` | 26 个业务视图使用 vxe-table 适配 | PASS |
| 无页面标题 | `BasePage` 不传 title | 0 处 `<BasePage title=...>` | PASS |
| 品牌 Token | 智善橙 `--base-primary*` + 四端 Token 一致 | `verify-tokens.py` diff=0（5 平台） | PASS |
| 权限串 | 每个管理端接口需权限校验 | 9 个运行时 `Admin*Service` 全部调用 `requirePermission`，24 个权限点 | PASS（替代实现，ADR-002 §1） |
| 审计留痕 | `@Log` 记录操作审计 | `admin_audit_log` + `AdminMapper.insertAudit` 已落库；固定 20 审计动作 | PASS（替代实现，ADR-002 §1） |
| 领域实体 | domain 继承 `BaseEntity` | 管理端为 record/Row + JdbcTemplate/MyBatis 读模型；RuoYi demo 保留 `BaseEntity` | 豁免（ADR-002 §1） |
| sql/base 与 sql/full | DDL/菜单/字典写入主脚本 | 两脚本存在且含 `sys_menu`；业务 DDL 在 Flyway `V1..V19` | 豁免（ADR-002 §2） |
| 菜单 component | 菜单由 `sys_menu` 下发，component 与 views 对齐 | 框架菜单保留 `sql/base` `sys_menu` 种子；运营后台 15 模块采用独立路由 `/zhishan-admin/**`（`AdminShell.vue` 按权限裁剪，管理端独立账号体系，见 ADR-002 §3） | 已接入（独立路由，ADR-002 §3） |
| 代码生成器 | 禁止代码生成器 | 仓库无 generator 运行入口/生成物 | PASS |

## 3. 问题清单与清零 / 豁免

| 编号 | 问题 | 处置 | 状态 |
| --- | --- | --- | --- |
| TUR-01 | 运营后台未使用 `@PreAuthorize("@ss.hasPermi(...)")` 与 `@Log`，domain 未继承 `BaseEntity` | 独立账号体系下采用 `AdminAuthFilter` + `AdminService.requirePermission` + `admin_audit_log`；记录 ADR-002 §1，`verify:turing` 强制校验 ADR 关键词 | 豁免闭环 |
| TUR-02 | 业务 DDL 在 Flyway `V1..V19`，未写入 `sql/base` / `sql/full` | 明确 `sql/base` 为框架基线 + Flyway 为业务唯一增量；记录 ADR-002 §2，CI 每次全新库验证 `base → Flyway` | 豁免闭环 |
| TUR-03 | 运营后台完整 CRUD 页面尚未接入前端，当前为验收预览页 | TK-062 已完成 15 模块完整业务页面接入真实 `/admin/*` 接口（独立路由 `/zhishan-admin/**`，20 个前端文件、统一 API 客户端），E2E 56 项断言 + 24 张截图通过（EVD-179）；`pnpm verify:turing` 复检 pass；ADR-002 §3 同步 | 已清零（TK-062，EVD-179） |
| TUR-04 | `sql/base` 部门种子仍含图灵演示组织（如“山东图灵软件技术有限责任公司”） | 属图灵租户基线种子，不影响本项目运营后台账号表（`admin_user`/`admin_role` 独立）；上线部署前由运维按租户替换；记录在本报告，不修改冻结基线 SQL | 已登记（运维前置项） |
| TUR-05 | `pnpm verify:turing` 原不存在 | 新增 `frontend/scripts/verify-turing.mjs`，覆盖前端视图/TUI 规范、后端权限与审计、SQL/Flyway、ADR 豁免、Token 一致性 | 已清零 |

## 4. 验证入口与证据

```bash
cd frontend && pnpm verify:turing
cd frontend && EVD_DIR=../docs/99-assets/evidence/EVD-178 pnpm verify:turing
```

- 结果：`TURING_STANDARD_PASS: views=66 modals=45 vxe=26 grid=20 permissionCodes=24 migrations=19 tokenDiff=0`，0 违规；EVD-178 基线证据存档 `docs/99-assets/evidence/EVD-178/`，TK-062 复检输出存档 `docs/99-assets/evidence/EVD-179/verify-turing.txt`。
- 关联：`docs/02-design/ADR-002-turing-standard-deviations.md`、DCF-034、DCF-035、EVD-178、EVD-179。
