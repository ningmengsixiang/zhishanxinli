---
project_id: zhishanxinli-v2
doc_id: TASK-M2-ORDER-PAYMENT
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M2 订单/支付/退款任务卡：TK-016 建单/支付参数、TK-017 支付回调、TK-018 订单列表/详情、TK-019 取消/确认/拒单、TK-020 定时超时扫描、TK-021 追加预约与退款落库
---

# 任务卡 M2 · 订单 / 支付 / 退款（TK-016 / TK-017 / TK-018 / TK-019 / TK-020 / TK-021）

- 关联：计划 `docs/execution/plan-next-phase-2026-12-27.md` §M2 及以后（订单/支付/退款 TK-016–021）；API-001 API-ORDER-01..08、API-PAY-01；TC-009~015、TC-021、TC-022、TC-093、TC-094；EVD-149；spec_version 1.1.0
- 依赖：EVD-144~148（S1 持久化基线 / S2 地基 / S3 账号与咨询师 / S4 商品与排期）
- 事实源：API-001 为唯一契约事实源（DCF-002）；运行期表/列扩展以 V4 迁移为实库事实源（DCF-006）；状态迁移以 SDD §4.1 状态机表为准

## 范围

- **TK-016 创建订单 / 发起支付**：`POST /api/v1/app/consult-orders`（header `Idempotency-Key`：`uk_service_order_idem`；同用户同活跃订单占时段重复提交 → 409 `ORDER_IDEMPOTENT_REPLAY`「请求重复，请勿重复提交」；校验商品 ON_SALE、咨询师可见、serviceMode ∈ 商品 modes、quantity 1–20、slot 属于该咨询师且 AVAILABLE 且晚于 now；单价=商品 mode 价、total=paid=单价×quantity、discount=0、commissionRateBp=2000、payExpireAt=now+15min；orderNo `CS`+yyyyMMdd+%06d(id)；`order_snapshot` 快照；预约 seq=1 PENDING_CONFIRM；时段 LOCKED）；`POST /api/v1/app/orders/{id}/pay`（渠道 WECHAT/ALIPAY，否则 400 `COMMON_PARAM_INVALID`；非本人 403；支付超时先关单并 410 `ORDER_PAY_EXPIRED`；非待付款 409；`payment_record` 幂等 key `pay:{orderId}:{channel}`、paymentNo `PAY`+yyyyMMdd+%06d(id)；返回 orderId/orderNo/paymentNo/channel/amountCent/payParams/expireAt）
- **TK-017 支付回调**：`POST /api/v1/payments/callback/{channel}` 公开入口（`AuthContextFilter` 放行 `/api/v1/payments/callback/`）；字段兼容 `paymentNo|payment_no|out_trade_no`、`channelTradeNo|channel_trade_no|transaction_id`、`tradeState|trade_state|tradeStatus`、`amountCent|amount_cent|total_fee|totalFee|amount.total`；缺失 400；`PaymentSigner` HMAC-SHA256（canonical `channel|paymentNo|channelTradeNo|tradeState|amountCent`）失败 401 `PAYMENT_VERIFY_FAILED`；金额不符 400 `ORDER_AMOUNT_MISMATCH`；非 SUCCESS → ack `TRADE_<state>`；同 callback_no（默认 channelTradeNo）重复 → `{code:SUCCESS,duplicate:true}`；成功 → `payment_record` SUCCESS + `service_order` PENDING_CONFIRM（`markPaid` CAS）+ 状态流水 `PAY_SUCCESS` + 通知咨询师 `ORDER_PAID`；关单后到账 → `refund:{id}:PAID_AFTER_CLOSE` 全额退款（PLATFORM）应答 `ORDER_CLOSED_REFUND`；回调日志 `payment_callback_log` 以独立新事务（REQUIRES_NEW）落库，验签失败/金额不符日志不随外层回滚丢失
- **TK-018 订单列表 / 详情**：`GET /api/v1/app/orders`（`type`、`tab` ALL/PENDING_PAY/PENDING_CONFIRM/PENDING_CONSULT/PENDING_EVALUATE/COMPLETED/CANCELED/REFUNDED + 中文别名、`cursor` `o:<offset>` PAGE_SIZE=10、`role=COUNSELOR` 咨询师视角、`subTab` PENDING_APPOINTMENT/PENDING_CONFIRM/PENDING_SERVE；返回 items/total/nextCursor/tab/subTab/role/counts 8 键/subCounts 3 键；列表项含 orderNo/status/subStatus/userNickname/counselorName/productTitle/quantity/金额/appointment/payExpireAt 与操作权限位）；`GET /api/v1/app/orders/{id}`（viewerRole、订单字段、snapshot、appointments/appointment、conversation{conversationId,status,readOnly}、progress{5 步}、cancelPolicy{freeHours,selfCancelAllowed,message}、refunds[]、permissions 6 键；仅订单用户或该单咨询师可见，他人 403 `AUTH_FORBIDDEN`，不存在 400 `COMMON_PARAM_INVALID`）
- **TK-019 取消 / 确认 / 拒单**：`POST /api/v1/app/orders/{id}/cancel`（待付款 → 取消 + 释放时段；待咨询且 `now <= 最早有效预约开始 - 24h` → 取消 + 全额退款 PLATFORM `refund:{id}:CANCEL` + 会话 ENDED/read_only=1/end_reason=ORDER_CANCELED + 通知咨询师 `ORDER_CANCELED`；≤24h → 409 含「24 小时」「协商」「客服」；待确认 → 409 含「客服」）；`POST /api/v1/app/consult-orders/{id}/confirm`（待确认→待咨询 sub_status=PENDING_SERVE、预约 CONFIRMED、时段 BOOKED、创建 conversation type=ORDER status=PENDING read_only=0、通知用户 `ORDER_CONFIRMED`、流水 `COUNSELOR_CONFIRM`）；`POST /api/v1/app/consult-orders/{id}/reject`（必填 reasonCode ≤64 + reason ≤500；→ 已取消 + 预约 CANCELED + 释放时段 + 全额退款 COUNSELOR `refund:{id}:REJECT` + 双方通知 `ORDER_REJECTED` + 流水 `COUNSELOR_REJECT:{reasonCode}`）
- **TK-020 定时超时扫描**：`scanPayTimeouts()`（PENDING_PAY 且 `pay_expire_at <= now` → CANCELED `PAY_TIMEOUT` + 预约 CANCELED + 释放时段 + 无退款/无会话 + 流水）；`scanConfirmTimeouts()`（PENDING_CONFIRM 且 `paid_at + 24h <= now` → CANCELED `CONFIRM_TIMEOUT` + 全额退款 COUNSELOR `refund:{id}:CONFIRM_TIMEOUT` + 释放时段 + 通知用户 `ORDER_CONFIRM_TIMEOUT` + 不创建会话 + 流水）
- **TK-021 追加预约 / 退款落库**：`POST /api/v1/app/consult-orders/{id}/appointments`（仅 PENDING_CONSULT、有效预约数 < quantity、slot 属于该咨询师且 AVAILABLE 且晚于 now、不与既有有效预约重叠 → seq=max+1 CONFIRMED + 时段 BOOKED + 通知咨询师 `ORDER_APPOINTMENT_ADDED`；次数用完 409 `ORDER_STATE_CONFLICT`；冲突 400；他人 403）；`RefundService.fullRefund`（幂等键幂等；PENDING_REVIEW→APPROVED→REFUNDED/FAILED；更新 `service_order.refund_status`；流水 `REFUND_ORDER`；`MockRefundGateway` channelRefundNo=`CHNRF-`+refundNo；`refundStatusLabel`）
- **持久化**：`V4__zhishan_m2_order_payment_refund.sql`：ALTER `service_order`（contact_name/question_desc/cancel_reason_code/idempotency_key/created_at/updated_at + uk idem + 2 索引）；新建 `order_snapshot`、`order_appointment`（uk order_id+seq）、`payment_record`（uk payment_no/channel_trade_no/idempotency_key）、`payment_callback_log`（uk channel+callback_no）、`refund_order`（uk refund_no/idempotency_key）、`notification`；ALTER `conversation` 增 uk order_id
- **测试**：新增 4 个 L1 类 34 tests（`OrderServiceTest` 14、`PaymentServiceTest` 10、`OrderQueryServiceTest` 7、`M2HttpControllersTest` 3）+ `M2PersistenceIT` 2 tests；全量 57 类 322 tests；`scripts/verify-l3.sh` 与 CI 纳入 M2 测试类

## 非目标

- 不做真实微信/支付宝下单与回调验签（本地 Mock：`PaymentSigner` + `MockRefundGateway`；渠道接入时替换实现，方法签名不变）
- 不做服务中计时 / 结束服务 / 加时（M3 RTC、M4 计时与加时）
- 不做评价与完成结算（评价模块）
- 不做退款审核管理端 HTTP、人工复核 / 大额双人复核（DATA-001 字段已预留 need_second_review 等，M2 自动退款均走自动审核）
- 不做通知列表 / 已读接口（`notification` 表已落库，HTTP 属通知模块后续 TK）
- 不改冻结文档口径（API-001、SDD、DATA-001、ERROR-CODES-001、MATRIX 均未改；差异登记 DCF-006）

## 交付物

| 路径 | 说明 |
| --- | --- |
| `backend/ruoyi-admin/src/main/resources/db/migration/V4__zhishan_m2_order_payment_refund.sql` | V4 迁移 |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/order/*.java`、`order/mapper/*.java` | 订单/支付/退款服务、控制器、行对象、Mapper、`PaymentSigner`、`RefundGateway`/`MockRefundGateway`、`ZhishanM2Configuration` |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/common/auth/AuthContextFilter.java` | 放行 `/api/v1/payments/callback/` 公开前缀 |
| `backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/m2/*.java` | 4 个 L1 测试类 + `M2PersistenceIT` + `M2TestStack`/`M2Fakes` |
| `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` | L3 与 CI 纳入 M2 测试类 |
| `docs/99-assets/evidence/EVD-149/` | 证据 |
| `docs/execution/decisions.md` DCF-006 | 差异口径登记 |

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=M2PersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-149：全量 57 类 322 tests 0 failures；L3 `AuthPersistenceIT` 1/1 + `S3PersistenceIT` 2/2 + `S4PersistenceIT` 2/2 + `M2PersistenceIT` 2/2；`VERIFY_ALL_PASS`
- TK-016 / TK-017 / TK-018 / TK-019 / TK-020 / TK-021 → 已完成
- M2（订单/支付/退款）收口