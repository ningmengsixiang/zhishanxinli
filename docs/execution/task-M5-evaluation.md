---
project_id: zhishanxinli-v2
doc_id: TASK-M5-EVALUATION
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M5 任务卡：TK-031 评价（提交评价 / 同一订单不可重复评价 / 咨询师回复一次 / 评价列表 / 评价期 7 天到期自动完成）
---

# 任务卡 M5 · 评价（TK-031）

- 关联：计划 `docs/execution/plan-next-phase-2026-12-27.md`（M4 之后顺序：M5 评价 → 倾听 → 钱包 → 通知 → 测评 → 内容 → 管理端 → E2E/合规）；API-001 API-ORDER-11（提交评价）/ API-ORDER-12（咨询师回复评价）/ API-ORDER-13（咨询师评价列表）；TC-023 / TC-024 / TC-025 / TC-EVA-02（旧编号 superseded）；PRD 4.3.7 服务评价 / 5.13 评价列表 / 8.4 结算与提现（评价后完成）；SDD §4.1 咨询订单状态机、§7 任务表（evaluationTimeoutJob）、§9 配置表（评价期 7 天）；EVD-152；spec_version 1.1.0
- 依赖：EVD-144~151（S1 持久化 / S2 地基 / S3 账号与咨询师 / S4 商品与排期 / M2 订单支付退款 / M3-IM 会话与消息 / M4 在线服务运行时）
- 事实源：API-001 为唯一契约事实源（DCF-002）；运行期表/列调整以 V7 迁移为实库事实源（DCF-009）；状态机以 SDD §4.1 为准

## 范围

- **提交评价（API-ORDER-11）**：`POST /api/v1/app/orders/{id}/evaluation`：仅订单用户（否则 403 `AUTH_FORBIDDEN`）；订单不存在 400 `COMMON_PARAM_INVALID`；仅 `PENDING_EVALUATE` 可评价（否则 409 `ORDER_STATE_CONFLICT`「订单当前不可评价」）；一单一评（已评价 409「该订单已评价」，唯一键 `uk_evaluation_order` + 应用层判重，TC-024）；参数 `rating` 1–5 整数、`tags` 最多 9 个且每个 ≤20 字、`content` ≤500 字、`anonymous` 布尔（非法 400）；成功：`evaluation` 落库 + 状态机 `PENDING_EVALUATE --EVALUATE--> COMPLETED` + 订单 `COMPLETED`/`completed_at` + 状态流水 `CONSULT_ORDER EVALUATE`（USER）+ 回写 `counselor.rating`（均分 2 位小数）+ 通知咨询师 `EVALUATION_RECEIVED`（TC-023）
- **咨询师回复（API-ORDER-12）**：`POST /api/v1/app/evaluations/{id}/reply`：仅被评价咨询师（否则 403）；评价不存在 400；`content` 必填非空 ≤500 字（否则 400）；仅一次（已回复 409 `ORDER_STATE_CONFLICT`「该评价已回复」；条件更新 `reply_content IS NULL` 防并发）→ 写 `reply_content`/`replied_at`（TC-025）
- **评价列表（API-ORDER-13）**：`GET /api/v1/app/counselors/{id}/evaluations?cursor=e:<offset>`：咨询师不存在 400； cursor 非法 400；`PAGE_SIZE=10` 按 `created_at DESC, id DESC`；返回 `counselorId`/`averageRating`/`total`/`counts{ALL,GOOD,MEDIUM,BAD}`/`items`/`pageSize`/`nextCursor`；匿名评价列表脱敏「匿名用户」/null 头像；非匿名返回昵称头像；含咨询师回复字段 `replyContent`/`repliedAt`
- **评价期到期自动完成（evaluationTimeoutJob）**：`OrderEvaluationService.scanEvaluationTimeouts`：`type=CONSULT AND status=PENDING_EVALUATE AND updated_at <= now - periodDays`（默认 7 天，`zhishan.evaluation.period-days`）→ CAS `markCompleted` + 状态流水 `EVALUATION_TIMEOUT`（SYSTEM）+ 通知咨询师 `EVALUATION_TIMEOUT`；未到期不受影响；幂等；到期后不可再评价；结算入账由 TK-036 钱包/结算任务扫描 `COMPLETED` 订单承接（DCF-009）
- **持久化**：`V7__zhishan_evaluation.sql`：新建 `evaluation`（`uk_evaluation_order`、`idx_evaluation_counselor_created`）；`service_order` 增索引 `idx_service_order_status_updated (status, updated_at)`；`OrderMapper` 新增 `markCompleted`、`findPendingEvaluateTimeoutIds`（Fake 同步）
- **测试**：新增 `com.ruoyi.zhishan.m5`：`EvaluationFakes`、`M5TestStack` + `OrderEvaluationServiceTest`(10)、`EvaluationHttpControllersTest`(5) + `EvaluationPersistenceIT`(1，真实 MySQL/Redis/Flyway V1→V7/HTTP + 落库断言)；`scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` 纳入 M5 测试类与 EvaluationPersistenceIT；全量 67 类 416 tests

## 非目标

- 不建钱包/结算账本表、不计算佣金/咨询师收入/提现（TK-036~037）；`counselor_income_cent` 保持建单初始 0，结算任务后续计算
- 不提供评价编辑/删除接口（PRD 4.3.7 提交后不可修改）
- 不发评价推送（仅 `notification` 站内记录）
- 不做评价图片/追评/投诉举报与后台审核（后续模块）
- 不改 `CatalogService.evaluationSummary` 占位（保留 S4 既有断言）
- 不改冻结文档口径（API-001、SDD、DATA-001、ERROR-CODES-001、MATRIX 均未改；新增错误码 0；差异登记 DCF-009）

## 交付物

| 路径 | 说明 |
| --- | --- |
| `backend/ruoyi-admin/src/main/resources/db/migration/V7__zhishan_evaluation.sql` | V7 迁移（evaluation 表 + service_order 索引） |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/evaluation/{EvaluationRow,OrderEvaluationService,EvaluationController,ZhishanEvaluationConfiguration}.java`、`evaluation/mapper/EvaluationMapper.java` | 评价行对象、服务、控制器、配置、Mapper |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/order/mapper/OrderMapper.java` | 新增 `markCompleted` / `findPendingEvaluateTimeoutIds` |
| `backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/m2/M2Fakes.java` | `OrderMapperFake` 同步实现新方法 |
| `backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/m5/*.java` | `EvaluationFakes`、`M5TestStack`、`OrderEvaluationServiceTest`、`EvaluationHttpControllersTest`、`EvaluationPersistenceIT` |
| `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` | L3 与 CI 纳入 M5 测试类与 EvaluationPersistenceIT |
| `docs/99-assets/evidence/EVD-152/` | 证据 |
| `docs/execution/decisions.md` DCF-009 | 差异口径登记 |

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=EvaluationPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-152：全量 67 类 416 tests 0 failures；L3 `AuthPersistenceIT` 1/1 + `S3PersistenceIT` 2/2 + `S4PersistenceIT` 2/2 + `M2PersistenceIT` 2/2 + `ImPersistenceIT` 2/2 + `ServingPersistenceIT` 1/1 + `EvaluationPersistenceIT` 1/1；`VERIFY_ALL_PASS`
- TK-031 → 已完成
- M5（评价）收口；下一步 M6 倾听（TK-032~035）→ 钱包（TK-036~037）→ 通知 → 测评 → 内容 → 管理端 → E2E/合规