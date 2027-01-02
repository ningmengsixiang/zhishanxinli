---
project_id: zhishanxinli-v2
doc_id: TASK-M3-IM
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M3-IM 任务卡：TK-022 会话模型与守卫、TK-023 消息收发与幂等、TK-024 撤回/已读/未读/分页、TK-025 会话列表与详情
---

# 任务卡 M3-IM · 会话与消息（TK-022 / TK-023 / TK-024 / TK-025）

- 关联：计划 `docs/execution/plan-next-phase-2026-12-27.md`（M2 之后顺序：IM → RTC → 计时/加时/结束服务）；API-001 API-SESSION-01..06；TC-034~TC-037、TC-040；EVD-150；spec_version 1.1.0
- 依赖：EVD-144~149（S1 持久化 / S2 地基 / S3 账号与咨询师 / S4 商品与排期 / M2 订单支付退款）
- 事实源：API-001 为唯一契约事实源（DCF-002）；运行期表/列调整以 V5 迁移为实库事实源（DCF-007）；状态机以 SDD §4.1 / §4.3 为准

## 范围

- **TK-022 会话模型与创建 / 会话守卫**：复用 `conversation`（PRESALE / ORDER）与 `message` 表；`SessionGuard`：参与方 = 会话用户本人或对应咨询师（否则 403 `AUTH_FORBIDDEN`；会话不存在 400 `COMMON_PARAM_INVALID`）；只读 / ENDED → 409 `SESSION_READ_ONLY`「会话已结束，仅可查看」；订单会话非 SERVING → 409 `CALL_OUTSIDE_SERVICE`「当前不在服务时间内」；售前 OPEN 可发；`disabledReason` 供列表/详情输入区提示（「服务尚未开始」/「会话已结束，仅可查看」）
- **TK-023 消息收发与存储**：`POST /api/v1/app/sessions/{id}/messages`（`clientMsgId` 或 header `Idempotency-Key` 幂等键；TEXT 1–1000 字 trim 存原文、IMAGE `content.urls` 1–9 张 http(s) URL、VOICE `content.url`+`durationSec` 1–60 秒，IMAGE/VOICE 存 JSON；CALL_RECORD/ORDER_CARD/SYSTEM_TIP 拒绝发送 400；`seq=MAX(seq)+1` 唯一键冲突重试至多 3 次；重发返回首次结果 `duplicate=true`；`touchConversation`）；售前用户侧每日每会话 TEXT 上限 20（`zhishan.presale.daily-message-limit`）超出 429 `COMMON_RATE_LIMITED`
- **TK-024 撤回 / 已读 / 未读 / 分页**：`POST /api/v1/app/messages/{id}/recall`（仅发送者、2 分钟内 `zhishan.im.recall-minutes` 默认 2、仅 TEXT/IMAGE/VOICE；`recalled_at` 置位保留原文；对外 `content=null`、`displayText=对方撤回了一条消息`；`state_transition_log` 审计 entity_type=MESSAGE SENT→RECALLED reason=RECALL；重复撤回幂等不重复留痕；超时 409 `MESSAGE_RECALL_EXPIRED`）；`POST /api/v1/app/sessions/{id}/read`（`lastSeq` 单调取大、越界钳制、未读只计对方消息、`message_read` 落库）；`GET /api/v1/app/sessions/{id}/messages`（limit 默认 20 最大 50；默认最新 N 条升序；`cursor=m:<seq>` 取更早；`seq=<n>` 增量；`nextCursor`/`hasMore`/`latestSeq`/`total`）
- **TK-025 会话列表与详情**：`GET /api/v1/app/sessions`（type=ORDER/PRESALE/ALL、cursor `s:<offset>` PAGE_SIZE=20、用户+咨询师双身份全部会话、`updated_at DESC,id DESC`、counts{ORDER,PRESALE}、unreadTotal、会话项含 peer/status/readOnly/remainingSec/unread/lastMessage/inputEnabled/inputDisabledReason/order 摘要）；`GET /api/v1/app/sessions/{id}`（补 recallMinutes/latestSeq/totalMessages/unsupportedMessageTypes 与订单摘要 orderNo/status/serviceMode/productTitle/durationMin/quantity/appointment/remainingSec；`remainingSec` = SERVING 时 max(0, base+extra−已用秒)，base 缺省回退快照 duration_min×60；PENDING null；ENDED/只读 0；售前 null）
- **持久化**：`V5__zhishan_im_session_message.sql`：`message.client_msg_id` 改 `VARCHAR(128) NULL` + `uq_message_client(session_id, client_msg_id)`；新建 `message_read`（`uk_message_read_session_user`、`idx_message_read_user`）
- **测试**：新增 3 个 L1/L2 类 32 tests（`ImMessageServiceTest` 19、`ImSessionServiceTest` 9、`ImHttpControllersTest` 4）+ `ImPersistenceIT` 2 tests；全量 60 类 354 tests；`scripts/verify-l3.sh` 与 CI 纳入 IM 测试类

## 非目标

- 不做 RTC 通话（`call_record`，TK-026~027）；不做开始服务 / 计时 / 加时 / 结束服务（`extra_time_request`，TK-028~030，订单会话 PENDING→SERVING 由 TK-028 触发）
- 不做每用户每秒 3 条发送限流（SDD §8 建议，无 Redis 限流中间件接线，记待办）
- 不做媒体上传（图片/语音仅校验 URL 前缀与长度）
- 不做 CALL_RECORD / ORDER_CARD / SYSTEM_TIP 写入（后续 RTC / 订单卡片 / 系统通知）
- 不改冻结文档口径（API-001、SDD、DATA-001、ERROR-CODES-001、MATRIX 均未改；差异登记 DCF-007）

## 交付物

| 路径 | 说明 |
| --- | --- |
| `backend/ruoyi-admin/src/main/resources/db/migration/V5__zhishan_im_session_message.sql` | V5 迁移 |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/im/*.java`、`im/mapper/ImMapper.java` | `ImConversationRow`、`ImMessageRow`、`ImMapper`、`SessionGuard`、`ImMessageService`、`ImSessionService`、`ImController`、`ZhishanImConfiguration` |
| `backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/m3/*.java` | `ImFakes`、`ImTestStack`、`ImMessageServiceTest`、`ImSessionServiceTest`、`ImHttpControllersTest`、`ImPersistenceIT` |
| `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` | L3 与 CI 纳入 IM 测试类 |
| `docs/99-assets/evidence/EVD-150/` | 证据 |
| `docs/execution/decisions.md` DCF-007 | 差异口径登记 |

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=ImPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-150：全量 60 类 354 tests 0 failures；L3 `AuthPersistenceIT` 1/1 + `S3PersistenceIT` 2/2 + `S4PersistenceIT` 2/2 + `M2PersistenceIT` 2/2 + `ImPersistenceIT` 2/2；`VERIFY_ALL_PASS`
- TK-022 / TK-023 / TK-024 / TK-025 → 已完成
- M3-IM（会话与消息）收口
