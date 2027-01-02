---
project_id: zhishanxinli-v2
doc_id: TASK-M11-VISITORS
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK054 任务卡：来访管理（API-COUNSELOR-16 / TC-095：列表筛选排序、有服务关系访问校验、来访主页）
---

# 任务卡 M11-TK054 · 来访管理

- 关联：任务登记册 TK-054（T-30-07）；PRD 5.5、6.14；BDD-001-f-visit-01.feature（@req-022 @sc-095）；TC-095；API-COUNSELOR-16；NFR-002；DCF-028；EVD-171；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源；不新增 API op/迁移/固定 30 错误码/20 审计动作，不改冻结文档；差异与口径以 DCF-028 为准

## 范围

- **API-COUNSELOR-16 单 op 双用**：`GET /api/v1/app/counselor/visitors` 无 `visitorId`（无 `userId`）时为来访列表；传 `visitorId`（或 `userId` 别名）时为来访主页；不新增 API op
- **有服务关系访问校验**：仅当前登录用户对应 `counselor` 可访问；只纳入 `service_order.counselor_id = 当前咨询师` 且 `paid_at IS NOT NULL OR status IN ('PENDING_CONFIRM','PENDING_CONSULT','PENDING_SERVE','SERVING','PENDING_EVALUATE','COMPLETED')` 的来访者；未支付取消单不形成服务关系；其他咨询师订单不计入、不在主页展示；非咨询师 403 `AUTH_FORBIDDEN`；无服务关系来访者主页 404 `ApiException.hiddenNotFound()`（固定错误码 `AUTH_FORBIDDEN` +「资源不存在」，不新增 NOT_FOUND 错误码）；响应不含手机号等 PII
- **列表筛选与排序**：`keyword`（昵称子串或来访者 ID，≤50 字）、`progress`（ALL/PENDING_SERVICE/SERVING/PENDING_EVALUATE/COMPLETED/CLOSED，默认 ALL）、`lastService`（ALL/7D/30D/ABOVE_30D/NEVER）、`tag`（ALL/IN_SERVICE/PENDING_SERVICE/REPEAT_VISITOR/NEW_VISITOR/RECENT_SERVICE/LONG_TIME_NO_SEE/NEVER_COMPLETED）、`sort`（LAST_SERVICE_DESC 默认 / LAST_SERVICE_ASC / TOTAL_ORDERS_DESC / TOTAL_ORDERS_ASC / LAST_ORDER_DESC）、`cursor`（`v:<offset>`，PAGE_SIZE=20）；非法参数 400 `COMMON_PARAM_INVALID`
- **卡片字段**：昵称、头像/性别/城市/年龄区间、总订单数、业务类型标签（心理咨询/在线倾听）、按类型/状态细分计数、履约进度（标签）、距上一次服务（days +「x天前/今天/暂无服务记录」）、快捷标签；列表整体含 items/total/pageSize/nextCursor/sort/filters/quickTags 计数
- **履约进度与快捷标签口径**：进度按 SERVING > PENDING_SERVICE > PENDING_EVALUATE > COMPLETED > CLOSED；快捷标签含服务中、待服务、新来访（总单=1）、复购来访（总单≥2）、近30天服务、久未见（>30天）、未完成服务（无完成记录）
- **来访主页**：`visitorId` 返回 profile、stats（含 totalPaidCent、bizTypes/bizTypeLabels）、progress、lastService、quickTags、orders（≤50，仅当前咨询师有服务关系订单，含状态/服务方式中文标签、评价星级）、records（≤50）、evaluations（≤50，tags JSON 解析为数组、anonymous 布尔）、generatedAt
- **实现与测试**：新增 `com.ruoyi.zhishan.visit`（VisitorController、VisitorService、ZhishanVisitConfiguration、4 个行类、VisitorMapper 只读聚合 SQL）；`VisitorServiceTest` 3 个 L1；`VisitorPersistenceIT` 1 个真实 MySQL/HTTP IT；同步 `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml`、`scripts/verify-e2e.sh` 注释、`docs/03-quality/E2E-REGRESSION-001.md`（L3 14→15 IT、18→19 tests）
- **回归验证**：干净库重置后 `./scripts/verify-all.sh`（L0→L1→L2→L3→L4）与四道文档门禁
- **证据**：`docs/99-assets/evidence/EVD-171/`（EVD-171.md、junit-summary.txt、visitor-acceptance.txt、verify-all.txt、verify-all-full.log、full-suite.txt、l3-integration-full.txt、invariant-patrol.txt、contract-check.txt、doc-gates.txt）

## 非目标

- 不实现 TK-055~061；不改表结构/迁移/API op/固定错误码/审计动作；不改冻结文档（API-001/SDD/DATA-001/ERROR-CODES-001/MATRIX）；不改 MATRIX 既有 332 行通过结论；不实现前端页面

## 交付物

`VisitorController.java`、`VisitorService.java`、`ZhishanVisitConfiguration.java`、`VisitorMapper.java`、4 个 Row 类、`VisitorServiceTest.java`、`VisitorPersistenceIT.java`、`EVD-171/`、DCF-028、任务卡/交接/状态/dev-log、L3/CI/E2E 回归清单。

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

- EVD-171：干净库 `./scripts/verify-all.sh` rc=0 → `ALL_DOC_CHECKS_PASS` → L1 537 tests 0 failures → `API_CONTRACT_PASS`（127/120/30/294+38）→ `L2_CONTRACT_PASS` → `L3_INTEGRATION_PASS`（15 IT / 19 tests，`VisitorPersistenceIT` 1 test 0.168s 0 failures）→ `L4_INVARIANTS_PASS: 20/20 项 0 违例` → `VERIFY_ALL_PASS`；四道文档门禁 rc=0（MATRIX 332 行 0 警告）。
- 验证：TC-095 由 `VisitorServiceTest`（列表筛选/排序/分页/快捷标签/详情历史/非法参数/非咨询师 403/无关系 404）与 `VisitorPersistenceIT`（真实 MySQL/HTTP 造数隔离与清理）覆盖；修复 Comparator 空值排序、7D 边界断言与 JSON 数字比较。
- TK-054 → 已完成；下一步 TK-055 内容安全与消息留存
