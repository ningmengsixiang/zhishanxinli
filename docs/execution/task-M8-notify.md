---
project_id: zhishanxinli-v2
doc_id: TASK-M8-NOTIFY
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M8 任务卡：TK-038 通知中心（站内通知列表与已读 / outbox 推送占位 / 确认短信 / 通知设置沿用）
---

# 任务卡 M8 · 通知中心与推送事件（TK-038）

- 关联：计划 `docs/execution/plan-next-phase-2026-12-27.md`（M7 之后顺序：通知 → 测评 → 内容 → 管理端 → E2E/合规）；API-001 API-NOTIFY-01（通知列表与已读）；TC-096；PRD 4.7 通知中心 / 8.3 通知与推送；SDD §3.2（notification/outbox_event）、§5.6 通知、§7 任务表（notificationDispatchJob）；CLAR-011（notify.sms.events=["CONSULT_CONFIRMED"]，notify.push.enabled=true，站内通知全量）；EVD-155；spec_version 1.1.0
- 依赖：EVD-145~155（S1/S2/S3/S4/M2/M3-IM/M4/M5/M6/M7）
- 事实源：API-001 为唯一契约事实源（DCF-002）；API-NOTIFY-01 字段/已读口径与 outbox_event event_id 调整以 DCF-012 为准

## 范围

- **通知列表与已读（API-NOTIFY-01；TC-096）**：`GET /api/v1/app/notifications`；鉴权（未登录 403 `AUTH_FORBIDDEN`）；`userType` ∈ USER/COUNSELOR（缺省按当前登录角色，非法 400 `COMMON_PARAM_INVALID`「userType 不合法」）；`cursor=n:<offset>`（缺省 0，非法 400「cursor 不合法」）；`PAGE_SIZE=20`；按 `created_at DESC,id DESC`；返回 `userType,items,total,unreadTotal,updatedCount,pageSize,hasMore,nextCursor`；item：`notificationId,type,title,body,refType,refId,read,readAt,createdAt`；可选 `markRead=true` 将当前页未读置为已读（`read_at` 单调写入、幂等，返回 updatedCount）；不同 user_id/user_type 隔离
- **站内通知全量**：M2–M7 既有 notification 写入保持（ORDER_PAID / ORDER_CONFIRMED / ORDER_REJECTED / ORDER_CONFIRM_TIMEOUT / SERVICE_STARTED / SERVICE_ENDED / EVALUATION_* / LISTENING_* 等）
- **出站事件 outbox（V10）**：`V10__zhishan_notification_outbox.sql` 新建 `outbox_event`（event_id 唯一、event_type、aggregate_type/aggregate_id、payload、status、retry_count、next_retry_at、created_at + (status,next_retry_at,id) / aggregate 索引）；`notification` 新增 `idx_notification_user_created(user_id,user_type,created_at,id)`
- **推送占位**：`PushGateway` / `MockPushGateway`（本地占位，不调用外部渠道）；`zhishan.notify.push.enabled=true`；覆盖 `PAYMENT_SUCCESS`（支付成功）、`CONSULT_CONFIRMED`（确认）、`NEW_MESSAGE`（新消息）、`CALL_RINGING`（来电）、`SERVICE_ENDED`（服务结束）；通过 `NotifyEventPublisher` 在 PaymentService / OrderService / ImMessageService / CallService / EndService / ServiceTimerService 事件点写 outbox
- **确认短信**：`NotifySmsGateway` / `MockNotifySmsGateway`；仅 `CONSULT_CONFIRMED` 且 `zhishan.notify.sms.events` 包含该事件（默认 CONSULT_CONFIRMED，CLAR-011）时发送；`AppUserPhoneLookup` 解密 `user.phone_cipher`，内容含订单号；其它事件不发短信；不落明文/不写日志；无手机号跳过短信仍推送
- **分发器**：`NotificationService.dispatchPending(limit)`：消费 PENDING（或 FAILED 且 next_retry_at<=now）；成功后 `SENT`；异常置 `FAILED`、retry_count+1、next_retry_at=now+60s*retry_count；无待处理事件幂等 0
- **装配**：`ZhishanNotifyConfiguration`（NotificationService / MockPushGateway / MockNotifySmsGateway / UserPhoneLookup）；订单/支付/IM/服务配置注入 `NotifyEventPublisher`（旧构造器保留 noop 以兼容 M2–M7 测试栈）
- **测试**：`com.ruoyi.zhishan.m8`：`M8Fakes`、`M8TestStack` + `NotificationServiceTest`(10)、`NotifyHttpControllersTest`(4) + `NotifyPersistenceIT`(1，真实 MySQL/Redis/Flyway V1→V10/HTTP + 落库断言)；`scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` 纳入 M8 测试类与 NotifyPersistenceIT；全量 76 类 467 tests

## 非目标

- 不接真实 App/小程序推送通道与真实短信通道（占位 Mock，生产替换 `PushGateway` / `NotifySmsGateway` 实现）
- 不做通知设置接口（咨询师新消息提醒开关 API-COUNSELOR-07 已在 S3 实现；用户通知偏好无契约 op）
- 不做独立已读 POST op（DCF-012：复用 GET `markRead=true` 完成当前页已读，不新增 API op）
- 不做 `notificationDispatchJob` 定时调度接线（`dispatchPending` 已实现，触发随 `DeterministicScheduler` 统一接入）
- 不新增错误码（沿用 30 码）；不改冻结文档（差异登记 DCF-012）

## 交付物

| 路径 | 说明 |
| --- | --- |
| `backend/ruoyi-admin/src/main/resources/db/migration/V10__zhishan_notification_outbox.sql` | V10 迁移（outbox_event + notification 索引） |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/notify/*.java`、`notify/mapper/NotifyMapper.java` | NotificationService、NotificationController、NotifyEventPublisher、PushGateway/Mock、NotifySmsGateway/Mock、UserPhoneLookup/AppUserPhoneLookup、OutboxEventRow、ZhishanNotifyConfiguration、NotifyMapper |
| `order/OrderService.java`、`order/PaymentService.java`、`im/ImMessageService.java`、`serving/CallService.java`、`serving/EndService.java`、`serving/ServiceTimerService.java`、`serving/ServingSupport.java`、3 个 Configuration | 事件打点 + publisher 注入（旧构造器保留） |
| `backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/m8/*.java` | M8 测试栈 + 单测/HTTP/IT |
| `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` | L3 与 CI 纳入 M8 测试类与 NotifyPersistenceIT、V1→V10 |
| `docs/99-assets/evidence/EVD-155/`、`docs/execution/decisions.md` DCF-012 | 证据与差异口径 |

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=NotifyPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-155：全量 76 类 467 tests 0 failures；L3 Auth 1/1 + S3 2/2 + S4 2/2 + M2 2/2 + Im 2/2 + Serving 1/1 + Evaluation 1/1 + Listen 1/1 + Wallet 1/1 + Notify 1/1；契约 127/120/30/294+38；`VERIFY_ALL_PASS`
- TK-038 → 已完成
- M8（通知）收口；下一步测评（TK-039）→ 内容（TK-040）→ 管理端（TK-041~050）→ E2E/合规（TK-051~061）

- CI 修复（2026-12-28）：PR #22 CI `NotifyPersistenceIT` 首条断言失败（CI MySQL NOW(3) UTC 与 JVM LocalDateTime UTC+8 混用导致测试通知排在 ORDER_CONFIRMED 通知之后）；改为以订单确认通知 created_at 为基准 `DATE_ADD` 构造 24 条测试通知；重置库重跑 `./scripts/verify-all.sh` → `VERIFY_ALL_PASS`（76 类 467 tests，L3 10 个 IT 全绿）。
