---
project_id: zhishanxinli-v2
doc_id: TASK-M11-CONTENT-SAFETY
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK055 任务卡：内容安全与消息留存（TC-041 危机干预、TC-042 站外导流拦截、API-SESSION-13 投诉举报、NFR-010 默认开关与留存清理）
---

# 任务卡 M11-TK055 · 内容安全与消息留存

- 关联：任务登记册 TK-055（T-40-05）；PRD 7.8、8.6、6.7；BDD-001-f-im-03.feature（@req-040 @req-055 @req-061 @sc-041 @sc-042）；TC-041、TC-042；NFR-009、NFR-010；API-SESSION-13、API-SESSION-04/03；DCF-029；EVD-172；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源；不改冻结文档（API-001/SDD/DATA-001/ERROR-CODES-001/MATRIX），不新增 API op/固定 30 错误码/20 审计动作；差异以 DCF-029 为准

## 范围

- **文本内容筛查**：`ImMessageService.send` 接入 `ContentSafetyService.screen`（仅 TEXT，开关 `moderation.text` 读取 `config_item` 已发布值，默认 true）；优先级 CRISIS（自伤/自杀高风险词）→ 放行消息 + 响应附 `safety` 与 `crisisCard`（12356/120/110 + 求助入口）→ 落 `content_safety_event`（CRISIS / ALLOW_WITH_CRISIS_CARD / OPEN）；消息列表返回会话最近 `crisisCard`（刷新后仍展示）；OFF_SITE（手机号/微信号/QQ/二维码/外链）→ 拦截 400 `COMMON_PARAM_INVALID`（提示站外联系方式违规）→ 独立事务落违规事件（BLOCK / OPEN，摘要脱敏、消息不落库）；SENSITIVE（违规敏感词）→ 拦截 + 事件；`moderation.image_ocr` / `moderation.voice_asr` 默认 false（与 PRD 7.3/V17 一致，未接入外部 OCR/ASR 服务）
- **用户投诉 / 举报**：新增 `POST /api/v1/app/sessions/{id}/complaints`（API-SESSION-13）：仅会话参与方（越权 404 `hiddenNotFound`、未登录 403）；`reason` 必填（≤500）、`evidence` 可选（字符串或 ≤9 条数组、每条 ≤500）、`sourceType` 默认 `USER_COMPLAINT`（可传 `USER_REPORT`）、`type` 默认 `CONTENT_VIOLATION`（允许 SERVICE_ATTITUDE/FAKE_QUALIFICATION/CONTENT_VIOLATION/REFUND_DISPUTE/OTHER）；落 `complaint_ticket`（ticket_no 唯一、order_id/session_id、OPEN、SLA 24h/72h）+ `ticket_event`（SUBMIT / USER）；返回 ticketId/ticketNo/sourceType/type/status/progress/SLA；每人每日 10 次限流
- **留存清理**：`retention.months` 读取 `config_item`（默认 6、下限 6）；`cleanupRetention()` 删除早于 cutoff 的 `message` / `call_record`，保留期内消息与 conversation/order/content_safety_event；`@Scheduled` 每日 03:30（`zhishan.retention.cleanup-cron` 可配，`@EnableScheduling`）
- **迁移**：新增 `V18__zhishan_content_safety.sql` 仅建 `content_safety_event` 表（session_id/message_id/order_id/sender_id/sender_role/target_user_id/event_type/rule_code/matched_text/action/content_excerpt/detail/status/reviewed_by/reviewed_at/created_at + 3 索引）；不改既有表
- **兼容**：保留 M0 骨架 `ContentSafetyService()` 无参构造、`handle()/Result/默认常量`，既有 `SafetyAndCertTest`/`CoverageClosureTest` 不回退；保留既有 `ImMessageService` 5/6 参构造（safety=null 时等价关闭），旧单测不受影响
- **测试**：新增 `ContentSafetyServiceTest` 6 tests（L1）；新增 `ContentSafetyPersistenceIT` 1 test（真实 MySQL/HTTP：危机卡片/事件、站外与敏感词拦截/脱敏、投诉举报/越权/参数校验、默认开关、留存清理、造数清理）；同步 `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml`、`scripts/verify-e2e.sh` 注释、`docs/03-quality/E2E-REGRESSION-001.md`（L3 15→16 IT、19→20 tests）
- **回归验证**：干净库 `./scripts/verify-all.sh`（L0→L1→L2→L3→L4）与四道文档门禁
- **证据**：`docs/99-assets/evidence/EVD-172/`（EVD-172.md、junit-summary.txt、content-safety-acceptance.txt、verify-all.txt、verify-all-full.log、l3-integration-full.txt、invariant-patrol.txt、contract-check.txt、doc-gates.txt）

## 非目标

- 不实现 TK-056~061；不新增 API op（仅登记已存在的 API-SESSION-13）；不改固定错误码/审计枚举/冻结文档；不实现图片 OCR/语音转写外部服务（开关默认关闭）；不新增管理端内容安全事件查询 UI/接口（事件表 status=OPEN 供后续人工复核/后续任务接入）；不改 MATRIX 既有 332 行通过结论

## 交付物

`V18__zhishan_content_safety.sql`、`ModerationLexicon.java`、`ContentSafetyService.java`、`ContentSafetyEventRow.java`、`ComplaintTicketRow.java`、`ZhishanSafetyConfiguration.java`、`SafetyMapper.java`、改造 `ImMessageService.java`/`ImController.java`/`ZhishanImConfiguration.java`、`ContentSafetyServiceTest.java`、`ContentSafetyPersistenceIT.java`、`EVD-172/`、DCF-029、任务卡/交接/状态/dev-log、L3/CI/E2E 回归清单。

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

- EVD-172：干净库 `./scripts/verify-all.sh` rc=0 → `ALL_DOC_CHECKS_PASS` → L1 543 tests 0 failures/0 errors/0 skips → `API_CONTRACT_PASS`（127/120/30/294+38）→ `L2_CONTRACT_PASS` → `L3_INTEGRATION_PASS`（16 IT / 20 tests，`ContentSafetyPersistenceIT` 1 test 0.144s 0 failures）→ `L4_INVARIANTS_PASS: 20/20 项 0 违例` → `VERIFY_ALL_PASS`；四道文档门禁 rc=0（MATRIX 332 行 0 警告）。
- 验证：TC-041 / TC-042 / NFR-010 由 `ContentSafetyServiceTest`（词库/脱敏/开关/事件/举报校验/留存阈值）与 `ContentSafetyPersistenceIT`（真实 MySQL V1→V18/Redis/HTTP 造数与清理）覆盖。
- TK-055 → 已完成；下一步 TK-056