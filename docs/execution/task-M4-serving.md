---
project_id: zhishanxinli-v2
doc_id: TASK-M4-SERVING
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M4 任务卡：TK-026 发起通话与活跃唯一、TK-027 接听/拒绝/取消/超时/挂断与通话记录、TK-028 服务计时器与自动开始/到期、TK-029 加时申请与响应、TK-030 结束服务与咨询记录
---

# 任务卡 M4 · 在线服务运行时（TK-026 / TK-027 / TK-028 / TK-029 / TK-030）

- 关联：计划 `docs/execution/plan-next-phase-2026-12-27.md`（M3-IM 之后顺序：RTC → 计时/加时/结束服务）；API-001 API-SESSION-07..13、API-ORDER-09..10（在线服务 8 个 operation）；TC-038~TC-040、TC-SES-01、TC-TIM-01、TC-EXT-01/02、TC-END-01；PRD 7.4 / 7.5 / 7.6、5.4.3；EVD-151；spec_version 1.1.0
- 依赖：EVD-144~150（S1 持久化 / S2 地基 / S3 账号与咨询师 / S4 商品与排期 / M2 订单支付退款 / M3-IM 会话与消息）
- 事实源：API-001 为唯一契约事实源（DCF-002）；运行期表/列调整以 V6 迁移为实库事实源（DCF-008）；状态机以 SDD §4.3 为准

## 范围

- **TK-026 发起通话与活跃唯一**：`POST /api/v1/app/sessions/{id}/calls`（`callType` VOICE/VIDEO）；仅 ORDER 会话（否则 403 `AUTH_FORBIDDEN`）；`timer.refresh` 后 `guard.requireSendable`（只读 → 409 `SESSION_READ_ONLY`；非服务中 → 409 `CALL_OUTSIDE_SERVICE`）；`lockConversation` 后同订单活跃通话冲突 → 429 `COMMON_RATE_LIMITED`「当前已有进行中的通话，请稍后再试」（若 RINGING 已超时先转 MISSED）；插入 RINGING 记录；返回 `callId`（字符串）、`rtcToken="mock-rtc-{callId}-{userId}"`、`ringTimeoutSeconds`（默认 60）、`expiresAt`
- **TK-027 接听 / 拒绝 / 取消 / 超时 / 挂断 / 通话记录**：`POST /api/v1/app/hangup`（`callId` + `action ∈ ACCEPT/REJECT/CANCEL/HANGUP|END`）：RINGING 超时先转 MISSED 并返回 message「对方无应答」；ACCEPT/REJECT 仅被叫、CANCEL 仅主叫，否则 403 `AUTH_FORBIDDEN`；END → ENDED 计算 `durationSec`（started→now）/`billableSec`（answered→now）；状态机 `callRecord()` 校验不通过 → 409 `ORDER_STATE_CONFLICT`；REJECTED 附 message「对方已拒绝」；ACCEPTED→ENDED 写 `CALL_RECORD` 消息（JSON：callId/callType/status/statusLabel/durationSec/billableSec/answeredAt/endedAt）；`GET /api/v1/app/sessions/{id}/calls`（仅参与方；cursor=上一页最后 callId，PAGE_SIZE=20）；`scanRingTimeouts`
- **TK-028 服务计时器与自动开始 / 到期**：`serving/ServiceTimerService`：`startIfDue`（`scanServiceStart` + 接口懒校验 `refresh`）预约到 `start_at` 点自动开始：预约 CONFIRMED→SERVING、会话 PENDING→SERVING、`started_at=预约 start_at`、`base_duration_sec=快照 duration_min×60`（缺省回退预约时段时长，再缺省 50 分钟）、流水 APPOINTMENT/CONVERSATION + SYSTEM_TIP「服务已开始，本次服务时长 N 分钟」；到期（含 `zhishan.service.grace-seconds=5`）`finishService(TIME_EXHAUSTED)`：会话 ENDED/read_only=1、待处理加时 CANCELED、进行中通话结束、订单 PENDING_CONSULT→PENDING_EVALUATE（used_count+1）、预约 SERVING→DONE、流水 SERVICE_END、通知 SERVICE_ENDED、CONVERSATION→ENDED 日志、SYSTEM_TIP「服务时间已到，会话已转为只读」；`scanRemainingNotify` 剩余 ≤300 秒发一次 SYSTEM_TIP「剩余 5 分钟，如需继续请申请加时」（`conversation.remaining_notified` 防重）；`ImSessionService.list/detail` 读前懒开始 / 懒到期
- **TK-029 加时申请与响应**：`POST /api/v1/app/sessions/{id}/extra-time`（仅 ORDER 会话；只读 → 409 `SESSION_READ_ONLY`；非 SERVING → 409 `CALL_OUTSIDE_SERVICE`；`minutes ∈ {15,30}` 否则 400 `COMMON_PARAM_INVALID`；旧 PENDING 过期自动 EXPIRED，否则 409 `EXTRA_TIME_STATE_CONFLICT`；`amount_cent = 1500 分/15 分钟 × (minutes/15)`；`expiresAt=now+120s`；SYSTEM_TIP「对方申请继续加时咨询（N 分钟），等待对方确认」）；`POST /api/v1/app/extra-time/{id}/respond`（发起人 → 403 `AUTH_FORBIDDEN`；`accept` 非布尔 → 400；非 PENDING/过期/会话非 SERVING → 409 `EXTRA_TIME_STATE_CONFLICT`；ACCEPT → ACCEPTED + responded_at + `extra_duration_sec += minutes×60` + SYSTEM_TIP「加时成功，服务时长顺延 N 分钟」+ 返回 remainingSec；REJECT → REJECTED + SYSTEM_TIP「对方拒绝加时，将按原服务时长结束」）；`scanTimeouts` → EXPIRED + SYSTEM_TIP「加时申请超时未响应，按原服务时长结束」
- **TK-030 结束服务与咨询记录**：`POST /api/v1/app/sessions/{id}/end`（仅 ORDER 会话；CONSULT 仅咨询师否则 403 `AUTH_FORBIDDEN`；只读/ENDED → 409 `SESSION_READ_ONLY`；非 SERVING → 409 `CALL_OUTSIDE_SERVICE`；`endReason ∈ COUNSELOR_ENDED/USER_ENDED` → `timer.finishService`）；`POST /api/v1/app/consult-orders/{id}/records`（仅本单咨询师 → 否则 403 `AUTH_FORBIDDEN`；仅 CONSULT；订单须 PENDING_CONSULT 或 PENDING_EVALUATE 否则 409 `ORDER_STATE_CONFLICT`；`appointmentId` 校验或自动取 SERVING（非 CANCELED）；同预约重复提交 → 409 `ORDER_STATE_CONFLICT`「该预约已提交咨询记录，请勿重复提交」；payload 必填非空校验（clientName/gender/age/occupation/maritalStatus/familyBackground/problemDesc/summary 等 12 字段，topic 可选）→ 400 `COMMON_PARAM_INVALID`「咨询记录缺少必填项：key」；`counseling_record` 落 JSON + 订单 PENDING_CONSULT 时结束服务并转 PENDING_EVALUATE）；`GET /api/v1/app/orders/{id}/records`（仅订单用户或本单咨询师）
- **持久化**：`V6__zhishan_service_runtime.sql`：`conversation.remaining_notified TINYINT(1)`；新建 `call_record`、`extra_time_request`（含 created_at）、`counseling_record`（字段与 DATA-001-ddl 对齐 + NOT NULL + 索引）
- **测试**：新增 6 个 L1/L2 类（`m4/`：`CallServiceTest` 14、`ServiceTimerServiceTest` 8、`ExtraTimeServiceTest` 9、`EndServiceTest` 9、`ServingHttpControllersTest` 7 + 夹具 `ServingFakes`、`M4TestStack`）+ `ServingPersistenceIT` 1 tests；全量 65 类 401 tests；`scripts/verify-l3.sh` 与 CI 纳入 M4 测试类

## 非目标

- 不接真实 RTC SDK（`rtcToken` 为 mock 凭证；真实音视频接入后续渠道阶段替换）
- 不做加时费用支付/结算/佣金（金额只记 `extra_time_request.amount_cent`，结算随 M5 评价与结算）
- 不做推送通知（通话/加时/剩余提醒仅写会话内 SYSTEM_TIP；`notification` 仅 SERVICE_END / SERVICE_ENDED）
- 不做手动「开始咨询」接口（仅预约到点自动开始 + 懒校验）
- 不做评价（TK-031 及之后 M5）
- 不改冻结文档口径（API-001、SDD、DATA-001、ERROR-CODES-001、MATRIX 均未改；差异登记 DCF-008）

## 交付物

| 路径 | 说明 |
| --- | --- |
| `backend/ruoyi-admin/src/main/resources/db/migration/V6__zhishan_service_runtime.sql` | V6 迁移 |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/serving/*.java`、`serving/mapper/ServiceSessionMapper.java` | `CallRecordRow`、`ExtraTimeRequestRow`、`CounselingRecordRow`、`ServingSupport`、`ServiceTimerService`、`CallService`、`ExtraTimeService`、`EndService`、`ServingController`、`ZhishanServingConfiguration`、`ServiceSessionMapper` |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/im/{ImConversationRow,ImSessionService,ZhishanImConfiguration}.java`、`im/mapper/ImMapper.java` | `remainingNotified` 字段、读前懒校验与 `ServiceTimerService` 注入 |
| `backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/m4/*.java` | `ServingFakes`、`M4TestStack`、`CallServiceTest`、`ServiceTimerServiceTest`、`ExtraTimeServiceTest`、`EndServiceTest`、`ServingHttpControllersTest`、`ServingPersistenceIT` |
| `backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/m3/ImPersistenceIT.java` | 模拟开始夹具补 `base_duration_sec='1800'`（与真实写入口径一致） |
| `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` | L3 与 CI 纳入 M4 测试类与 ServingPersistenceIT |
| `docs/99-assets/evidence/EVD-151/` | 证据 |
| `docs/execution/decisions.md` DCF-008 | 差异口径登记 |

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=ServingPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-151：全量 65 类 401 tests 0 failures；L3 `AuthPersistenceIT` 1/1 + `S3PersistenceIT` 2/2 + `S4PersistenceIT` 2/2 + `M2PersistenceIT` 2/2 + `ImPersistenceIT` 2/2 + `ServingPersistenceIT` 1/1；`VERIFY_ALL_PASS`
- TK-026 / TK-027 / TK-028 / TK-029 / TK-030 → 已完成
- M4（在线服务运行时）收口；下一步 M5 评价（TK-031）→ 倾听 → 钱包 → 通知 → 测评 → 内容 → 管理端 → E2E/合规