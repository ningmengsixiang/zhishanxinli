---
project_id: zhishanxinli-v2
doc_id: TASK-M11-ADMIN-ACCEPTANCE
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK053 任务卡：运营管理端端到端验收与回归（TC-ADMIN-01~14，权限越权 404、审计只追加 405、审核/退款/工单/调阅/提现/配置/导出/看板）
---

# 任务卡 M11-TK053 · 运营管理端端到端验收与回归

- 关联：任务登记册 TK-053（T-90-03）；PRD 第 6 章、第十二章；TC-ADMIN-01~14；DCF-027；EVD-170；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源；不新增 API op/迁移/固定 30 错误码/20 审计动作，不改冻结文档；差异与口径以 DCF-027 为准

## 范围

- **RBAC 无权限统一 404（TC-ADMIN-02/12）**：`AdminService.requirePermission` 权限点缺失由 403 改为 `ApiException.hiddenNotFound()`（HTTP 404 + 固定错误码 `AUTH_FORBIDDEN` + 「资源不存在」，不新增 NOT_FOUND 错误码）；管理员不存在/禁用保持 403；业务角色限制（同人复核、自审、仅申请人、调阅未审批等）保持 403
- **审计日志只追加（TC-ADMIN-11）**：`ApiExceptionHandler` 新增 `@Order(Ordered.HIGHEST_PRECEDENCE)` 与 `HttpRequestMethodNotSupportedException` 处理 → HTTP 405 + `COMMON_PARAM_INVALID`「请求方式不支持」，替代若依默认处理器返回 HTTP 200 + code 500 的行为；`POST/PUT/DELETE /admin/audit-logs` 均 405 且 `admin_audit_log` 行数不变；审计字段操作人/动作/对象/原因/前后值/traceId 完整断言
- **`AdminPersistenceIT` 扩展（真实 MySQL + HTTP）**：审核员临时账号 `rev8`/`rev10` 覆盖 TC-ADMIN-02/12/13（提现列表/退款复核/对账/对账导出 404 且不泄露资源信息；看板 200 但指标与看板按角色裁剪、`restrictedBoards` 含 orders/finance）；审计只追加探针；审计字段（adminName/action/targetType/targetId/detail before/after + traceId）断言；新增临时账号清理
- **L1 断言同步**：m11 单测 `AdminFoundationTest`、`AdminConfigTest`、`AdminCatalogTest`、`AdminTicketTest`、`AdminOrderTest`、`AdminFinanceTest`、`AdminAccountTest`、`AdminReviewTest`、`AdminDashboardTest` 中仅「权限点缺失」状态期望 403→404（msg「资源不存在」）；业务角色 403（同人复核、自审、仅申请人、未审批调阅等）保留
- **回归验证**：干净库重置后 `./scripts/verify-all.sh`（L0→L1→L2→L3→L4）与四道文档门禁
- **证据**：`docs/99-assets/evidence/EVD-170/`（EVD-170.md、junit-summary.txt、admin-acceptance.txt、verify-all.txt、verify-all-full.log、full-suite.txt、l3-integration-full.txt、invariant-patrol.txt、contract-check.txt、doc-gates.txt）

## 非目标

- 不实现 TK-054~061；不改表结构/迁移/API op/固定错误码/审计动作；不改冻结文档（API-001/SDD/DATA-001/ERROR-CODES-001/MATRIX）；不修改 L3 14 IT 名单

## 交付物

`AdminService.java`、`ApiExceptionHandler.java`、m11 9 个单测类、`AdminPersistenceIT.java`、`EVD-170/`、DCF-027、任务卡/交接/状态/dev-log。

## 验收命令

```bash
/opt/homebrew/opt/mysql@8.0/bin/mysql -h127.0.0.1 -P3307 -uroot -e "DROP DATABASE IF EXISTS zhishanxinli; CREATE DATABASE zhishanxinli DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
./scripts/dev-deps.sh init-db
./scripts/verify-all.sh
python3 docs/verify_docs.py
python3 docs/verify_selfdev.py
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.0.0
python3 docs/03-quality/tools/check_api_contract.py
```

## 结果

- EVD-170：干净库 `./scripts/verify-all.sh` rc=0 → `ALL_DOC_CHECKS_PASS` → L1 534 tests → `API_CONTRACT_PASS`（127/120/30/294+38）→ `L2_CONTRACT_PASS` → `L3_INTEGRATION_PASS`（14 IT 18 tests，`AdminPersistenceIT` 1 test 1.695s 0 failures）→ `L4_INVARIANTS_PASS: 20/20 项 0 违例` → `VERIFY_ALL_PASS`；四道文档门禁 rc=0（MATRIX 332 行 0 警告）。
- 修复：无权限 403→404 隐藏；审计日志不支持的 HTTP 方法由 200+code500 改为真实 405；TC-ADMIN-01~14 全量回归通过。
- TK-053 → 已完成；下一步 TK-054 来访管理
