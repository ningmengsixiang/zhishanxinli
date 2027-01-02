---
project_id: zhishanxinli-v2
doc_id: TASK-M11-FEEDBACK
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK056 任务卡：意见反馈与关于我们（PRD 5.16 / TC-099 / SC-099：反馈提交、反馈记录、关于我们与帮助入口）
---

# 任务卡 M11-TK056 · 意见反馈与关于我们

- 关联：任务登记册 TK-056（T-80-06）；PRD 5.16、6.7；BDD-001-f-feedback-01.feature（@req-033 @sc-099）；BDD-001-f-cmine-01.feature；TC-099；REQ-033；US-012；DCF-030；EVD-173；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源；API-001（1.0.0 冻结）无反馈/关于我们 op，经 DCF-030 记录运行期补充 `/api/v1/app/feedback`、`/api/v1/app/about`，复用既有 complaint_ticket/ticket_event；不新增固定 30 错误码/20 审计动作、不改冻结文档

## 范围

- **反馈提交（POST /api/v1/app/feedback）**：`type` 支持 `FEEDBACK`（意见反馈，默认）/`COMPLAINT_SUGGESTION`（投诉建议，兼容 COMPLAINT/SUGGESTION 别名）；`content` 必填 ≤1000 字；`images` 可选（字符串或 ≤9 条数组、每条 ≤500）；`name` 可选 ≤50（缺省取用户昵称，无昵称用「用户」）；`contact` 可选 ≤100；落 `complaint_ticket`（ticket_no `FB`+时间戳+随机重试 3 次、source_type=USER_FEEDBACK/USER_SUGGESTION、type=OTHER、title=意见反馈/投诉建议、attachments、contact_name、contact_contact、status=OPEN、SLA 24h/72h）+ `ticket_event`（SUBMIT/USER）；响应 `success=true`、`message=提交成功`、feedbackId/ticketNo/type/typeLabel/content/images/name/contactMasked/status/statusLabel/SLA/progress/timeline，绝不返回明文联系方式
- **反馈记录**：`GET /api/v1/app/feedback?page=1` 仅本人、按创建时间倒序、PAGE_SIZE=20，返回 items/total/page/pageSize/hasMore；`GET /api/v1/app/feedback/{id}` 单条详情（本人），含状态/结论/官方回复/进度/时间线（后续管理端处理事件与处理人一并回显）；他人记录 `ApiException.hiddenNotFound()`（404 AUTH_FORBIDDEN「资源不存在」，不泄露内容）；非法 page/ID 400 `COMMON_PARAM_INVALID`；未登录 403
- **关于我们与帮助入口（GET /api/v1/app/about）**：brandName=智善心理、logoUrl、version=心理咨询 V1.0、brandIntro、servicePhone=0537-2215666、workdays=工作日 9:00–17:00、workHours、cancelAccountEntry（注销您的账号，POST /api/v1/app/users/me/cancel，二次确认）、helpEntries（帮助中心/联系客服/意见反馈/关于我们）、generatedAt
- **管理端联动**：`AdminTicketService.SOURCE_TYPES` 补充 `USER_FEEDBACK`（意见反馈）/`USER_SUGGESTION`（投诉建议）与中文标签，既有工单列表可按来源筛选、处理并回写状态/回复，用户反馈记录同步可见
- **迁移与联系方式脱敏**：新增 `V19__zhishan_feedback.sql` 对 `complaint_ticket` 增 `contact_name`/`contact_contact`（运行期补充，不改既有表结构语义）；响应/列表 `contactMasked`（手机号 138****1234、邮箱 u***r@example.com、短文本首尾掩码），不写日志
- **测试与回归**：`FeedbackServiceTest` 5 tests（L1）；`FeedbackPersistenceIT` 1 test（真实 MySQL V1→V19/Redis/HTTP：反馈/投诉建议提交落库、记录列表/详情/脱敏、他人 404、参数 400、未登录 403、关于我们字段、造数清理）；同步 `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml`、`scripts/verify-e2e.sh` 注释、`docs/03-quality/E2E-REGRESSION-001.md`（L3 16→17 IT、20→21 tests，版本保持 1.1.0 追加 changelog）
- **回归验证**：干净库 `./scripts/verify-all.sh`（L0→L1→L2→L3→L4）与四道文档门禁
- **证据**：`docs/99-assets/evidence/EVD-173/`（EVD-173.md、junit-summary.txt、feedback-acceptance.txt、verify-all.txt、verify-all-full.log、l3-integration-full.txt、invariant-patrol.txt、contract-check.txt、doc-gates.txt）

## 非目标

- 不实现 TK-057~061（文档族/Token 同步/后台主题/PDD 走查/图灵合规审计）；不新增 API-001 op、不改固定 30 错误码与 20 审计动作、不改冻结文档；不实现图片上传/审核（images 接收已上传 URL）；不实现前端页面；不改 MATRIX 既有 332 行通过结论

## 交付物

`V19__zhishan_feedback.sql`、`com.ruoyi.zhishan.feedback`（FeedbackService、FeedbackController、ZhishanFeedbackConfiguration、FeedbackMapper、FeedbackTicketRow、FeedbackEventRow）、`AdminTicketService` 来源扩展、`FeedbackServiceTest`、`FeedbackPersistenceIT`、`EVD-173/`、DCF-030、任务卡/交接/状态/dev-log、L3/CI/E2E 回归清单。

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

- EVD-173：干净库 `./scripts/verify-all.sh` rc=0 → `ALL_DOC_CHECKS_PASS` → L1 548 tests 0 failures/0 errors/0 skips（`FeedbackServiceTest` 5 tests 0 failures）→ `API_CONTRACT_PASS`（127/120/30/294+38）→ `L2_CONTRACT_PASS` → `L3_INTEGRATION_PASS`（17 IT / 21 tests；`FeedbackPersistenceIT` 1 test 0.093s 0 failures）→ `L4_INVARIANTS_PASS: 20/20 项 0 违例` → `VERIFY_ALL_PASS`；四道文档门禁 rc=0（MATRIX 332 行 0 警告）。
- 验证：TC-099 / SC-099 由 `FeedbackServiceTest` 与 `FeedbackPersistenceIT` 覆盖。
- TK-056 → 已完成；下一步 TK-057 文档族基线与 CI 校验