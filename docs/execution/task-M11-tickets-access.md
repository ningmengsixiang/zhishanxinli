---
project_id: zhishanxinli-v2
doc_id: TASK-M11-TICKETS-ACCESS
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK047 任务卡：投诉举报工单与会话调阅（API-ADMIN-20~23）
---

# 任务卡 M11-TK047 · 投诉举报工单与会话调阅（API-ADMIN-20~23）

- 关联：任务登记册 TK-047（T-85-07）；API-ADMIN-20/21/22/23；TC-ADMIN-07/08/01；PRD 6.7/6.12/6.13；SDD 3.2/5.5/6.3；EVD-164；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源（DCF-002）；字段/权限/状态口径以 DCF-021 为准

## 范围

- **迁移 V15** `V15__zhishan_admin_tickets_access.sql`：新增 `complaint_ticket`、`ticket_event`、`conversation_access_request`、`conversation_access_log`；`admin_role` RISK 幂等追加 `ACCESS_APPLY`
- **API-ADMIN-20** `GET /admin/tickets`（TICKET_READ）：status/type/sourceType/orderId/page 校验 + 分页（pageSize=20）+ events 时间线 + SLA 截止/超时标记；`POST /admin/tickets/{id}/actions`（TICKET_WRITE）：action∈ACCEPT/RESOLVE/REJECT/CLOSE/REPLY，状态机 OPEN→PROCESSING→RESOLVED/REJECTED→CLOSED（OPEN→CLOSED 允许），驳回/结案结论与记录校验，回复/结果通知用户，ticket_event 只追加 + TICKET_ACTION 审计
- **API-ADMIN-21** `POST /admin/conversation-access`（ACCESS_APPLY）：ticketId/orderId/reason/scope/timeRange 校验；scope∈TEXT/IMAGE/VOICE/CALL（或 ALL），timeRange∈ALL/24H/7D/30D；订单须有 ORDER 会话；同工单+订单待审批 409；requestNo=`AR{yyyyMMdd}{id6}`、status=REQUESTED；写 ACCESS_APPLY 审计
- **API-ADMIN-22** `POST /admin/conversation-access/{id}/review`（ACCESS_REVIEW）：decision∈APPROVE/REJECT；驳回必填 note（400 REVIEW_REASON_REQUIRED）；非 REQUESTED 409；申请人自审 403 AUTH_FORBIDDEN；批准 24h 有效（`zhishan.admin.access.expire-hours`）；写 ACCESS_REVIEW 审计
- **API-ADMIN-23** `GET /admin/conversations/{id}/messages?requestId=`（ACCESS_APPLY）：仅申请人、仅关联订单会话；未审批/驳回 403 ACCESS_NOT_APPROVED，过期 410 ACCESS_EXPIRED 且置 EXPIRED；按 scope 过滤消息类型、timeRange 过滤时间，最多 500 条；TEXT 原文/撤回保留原文，IMAGE/VOICE 原始 URL 不下发（mediaRestricted=true + WATERMARK_ONLY 元信息）；返回 readOnly/watermarkToken/watermarkText/messages；每次查看写 conversation_access_log（VIEW、seqFrom/seqTo、IP、UA）+ ACCESS_VIEW 审计
- **装配**：`AdminTicketService`、`AdminTicketController`、`AdminTicketMapper`、`AdminTicketRow`、`TicketEventRow`、`AdminAccessRequestRow`；`ZhishanAdminConfiguration` 注册 `AdminTicketService` Bean
- **测试**：`AdminTicketTest`（5，MockMvc + Mockito 隔离 Mapper）+ `AdminPersistenceIT` 5b-7 真实 MySQL/HTTP 断言（含造数清理）；`m0-smoke.yml` 单测列表登记 `AdminTicketTest`、IT 描述改为 Flyway V1→V15

## 非目标

- 不实现 TK-048~050 与 TK-051~061；不新增 API op/错误码/审计枚举；冻结文档（API-001/SDD/DATA-001/ERROR-CODES-001/MATRIX）不改（差异 DCF-021）
- 不实现用户端投诉提交入口（API-SESSION-13 属 TK-055）；不实现图片/语音水印签名媒体网关（当前仅脱敏元信息，原始 URL 不下发）；不实现调阅申请撤销接口（API-001 无对应 op）

## 交付物

`admin/{AdminTicketService,AdminTicketController,AdminTicketRow,TicketEventRow,AdminAccessRequestRow}.java`、`admin/mapper/AdminTicketMapper.java`、`db/migration/V15__zhishan_admin_tickets_access.sql`、`ZhishanAdminConfiguration`、`m11/{AdminTicketTest,AdminPersistenceIT}.java`、`.github/workflows/m0-smoke.yml`、`EVD-164/`、DCF-021。

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=AdminPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-164：全量 87 类 520 tests 0 failures；L3 13 个 IT 共 17 tests；契约 127/120/30/294+38；`VERIFY_ALL_PASS`
- TK-047 → 已完成；下一步 TK-048 提现审核/财务对账/导出 → TK-049 系统配置 → TK-050 看板导出 → E2E/合规 TK-051~061
