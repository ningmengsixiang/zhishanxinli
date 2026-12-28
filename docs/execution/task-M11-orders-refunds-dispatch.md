---
project_id: zhishanxinli-v2
doc_id: TASK-M11-ORDERS-REFUNDS-DISPATCH
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK046 任务卡：订单、退款与派单管理（API-ADMIN-16~19）
---

# 任务卡 M11-TK046 · 订单、退款与派单管理（API-ADMIN-16~19）

- 关联：任务登记册 TK-046；API-ADMIN-16/17/18/19；TC-066/067/068/069/215/TC-ADMIN-01；PRD 6.6/6.12；EVD-163；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源（DCF-002）；字段/权限/状态/阈值口径以 DCF-020 为准

## 范围

- **迁移 V14**：`refund_order` 增 `order_type`（SERVICE/ASSESSMENT）与索引 `idx_refund_order_type`；`admin_role` FINANCE 追加 `REFUND_REVIEW`
- **API-ADMIN-16** `GET /admin/orders`、`GET /admin/orders/{id}`（ORDER_READ）：orderNo/type/status/phoneSuffix/page 筛选，合并 service_order 与 assessment_order（测评 `orderId=A{id}`）；手机号仅输出 `phoneMasked`；详情聚合 order（含 refunds）/payment/records/evaluation/timeline/conversation（仅统计摘要，不返回消息正文）
- **API-ADMIN-17** `POST /admin/refunds`（复用 ORDER_READ）：responsibility/refundType/amountCent/reason/attachments 校验；可退余额=实付−已 REFUNDED；已有待审核退款 409；大额（≥50000 分或 ≥实付 50%，默认 `zhishan.admin.refund.dual-review-cent=50000`、`ratio=0.5`）进入 `PENDING_REVIEW/PENDING_SECOND` 待复核，小额自动初审并调 `RefundGateway` 渠道退款生效；退款单号 `RF{yyyyMMdd}{id6}`；写 REFUND_ORDER 流水与 `REFUND_APPLY` 审计
- **API-ADMIN-18** `POST /admin/refunds/{id}/review`（REFUND_REVIEW）：APPROVE/REJECT；REJECT 必填 reasonCode+note；发起人自审返回 `REFUND_SAME_REVIEWER`（固定 ErrorCode HTTP 403）；驳回 → REJECTED 不退款不改订单；通过 → 调渠道成功置 REFUNDED、订单置 REFUNDED、取消预约/释放时段/会话只读（ORDER_REFUNDED）、通知用户与咨询师、写订单流水与 `REFUND_REVIEW` 审计；渠道失败 → FAILED + service_order.refund_status=FAILED + 通知用户；重复复核 409
- **API-ADMIN-19** `GET /admin/dispatch-records`（ORDER_READ）：status/counselorId/timeRange∈TODAY/7D/30D/ALL/page；输出 waitSeconds、statusLabel、abnormal（FAILED_TIMEOUT 或 WAITING 已超时）
- **装配**：`AdminOrderService`、`AdminOrderController`、`AdminOrderRow`、`AdminDispatchRow`、`AdminOrderMapper`；RefundMapper/PaymentMapper 扩展；`ZhishanAdminConfiguration` 注册 Bean
- **测试**：`AdminOrderTest`（5，Mockito 隔离 Mapper/网关）+ `AdminPersistenceIT` 5b-6 真实 MySQL/HTTP 断言（含造数清理）；`m0-smoke.yml` 单测列表登记 `AdminOrderTest`、IT 描述改为 Flyway V1→V14

## 非目标

- 不实现 TK-047~050；不新增 API op/错误码；冻结文档（API-001/SDD/DATA-001/ERROR-CODES-001/MATRIX）不改（差异 DCF-020）
- 不做退款渠道真实对接（沿用 MockRefundGateway）；不新增管理端站内通知（申请人结果以审计与流水留痕）

## 交付物

`admin/{AdminOrderService,AdminOrderController,AdminOrderRow,AdminDispatchRow}.java`、`admin/mapper/AdminOrderMapper.java`、`order/{RefundOrderRow,mapper/RefundMapper,mapper/PaymentMapper}.java`、`db/migration/V14__zhishan_admin_orders.sql`、`ZhishanAdminConfiguration`、`m11/{AdminOrderTest,AdminPersistenceIT}.java`、`.github/workflows/m0-smoke.yml`、`EVD-163/`、DCF-020。

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=AdminPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-163：全量 86 类 515 tests 0 failures；L3 13 个 IT 共 17 tests；契约 127/120/30/294+38；`VERIFY_ALL_PASS`
- TK-046 → 已完成；下一步 TK-047 工单与会话调阅 → TK-048 提现对账 → TK-049 系统配置 → TK-050 看板导出 → E2E/合规 TK-051~061
