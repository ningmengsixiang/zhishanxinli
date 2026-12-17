---
project_id: zhishanxinli-v2
doc_id: DATA-001
doc_type: DATA
spec_version: 1.1.0
status: 已冻结
frozen_at: 2026-12-17
owner: 架构 / 数据
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 新增 DATA-001-schema.json（48 表 / 490 字段机读清单）、PII 候选初筛 39 条、迁移与回滚说明；schema_version=schema-0.2.0-draft
  - 0.1.0 | 2026-12-17 | 建立数据模型索引，引用 SDD §3（48 张核心表）与 5 段 DDL；标出 schema 版本/迁移/PII 待补
---

# DATA-001 数据模型与迁移

## 1. 当前状态（未冻结）

- 权威定义：`docs/05_SDD_系统详细设计文档_V1.0.md` §3（通用约定、48 张核心表字典、5 段关键 DDL）。
- **机读清单**：`docs/02-design/DATA-001-schema.json`（48 实体 / 490 字段 + 约束 + PII 候选）。这是与 SDD §3.2 同步的字段索引，不是完整 DDL 类型定义。
- schema 标识：`schema_version: schema-1.0.0-draft`，未冻结。与 `spec_version: 1.0.0` 概念不同，后者升版规则见 IDREG-001。
- 引擎：MySQL 8 / InnoDB / utf8mb4；时间 DATETIME(3)；金额 `*_cent` 整数分；佣金 `*_bp`；逻辑外键 + 唯一索引。
- DDL / 菜单 / 字典必须进入 `sql/base` 与 `sql/full` 主脚本（原图灵标准）；目前尚未创建，不能称数据库可用。

## 2. 核心表清单（完整字段见 DATA-001-schema.json / SDD §3.2）

| 域 | 关键表 |
| --- | --- |
| 用户与认证 | user, user_login_log, consent_record, admin_user, admin_role |
| 咨询师 | counselor, counselor_cert, counselor_profile_item, counselor_special_rule, counselor_product, listening_package, schedule_slot |
| 订单与支付 | service_order, order_snapshot, order_appointment, payment_record, payment_callback_log, refund_order |
| 会话与履约 | conversation, message, message_read, call_record, extra_time_request, counseling_record, evaluation, dispatch_record |
| 内容与测评 | content_item, home_slot, assessment_definition, assessment_question, assessment_order |
| 钱包与提现 | wallet_account, wallet_transaction, withdrawal, bank_card, reconciliation_batch, reconciliation_diff |
| 审核与工单 | review_task, review_log, complaint_ticket, ticket_event, conversation_access_request, conversation_access_log |
| 配置与审计 | config_item, config_version, state_transition_log, admin_audit_log, outbox_event |

## 3. 约束与不变量（引用原 SDD / AI 主文档）

- 会话实体 conversation，物理外键 session_id，接口路径 /sessions；禁止 conversation_id。
- 只追加表：wallet_transaction、state_transition_log、admin_audit_log、conversation_access_log、message（撤回软标记保留原文）、review_log；应用 DB 账号无 DELETE 权限。
- 幂等：payment_record(idempotency_key)、payment_callback_log(channel, callback_no)、wallet_transaction(idempotency_key)、order_appointment(active slot unique)、refund_order(order_id 未完成唯一) 等。
- 金额 / 状态：service_order.status 见 SDD §2；不得从运营端直接改余额、订单状态、评价原文（INV-20）。

## 4. PII 初筛（1.0.0 新增；候选，不是批准结论）

完整清单在 `DATA-001-schema.json` 的 `pii` 节点。初筛 39 个字段：
- 直接标识 8：user.phone_cipher / phone_hash、user_login_log.phone_hash、counselor.name、bank_card.account_name_cipher / card_no_cipher / card_no_tail、withdrawal.bank_info。
- 准标识 15：nickname、avatar、gender、age_range、city、district、bio、ip、ua、admin_name 等。
- 敏感内容 16：counselor_cert.payload、counseling_record.payload、assessment_order.answers / report、message.content、evaluation.content / reply_content、complaint_ticket.content / attachments、review_log 快照等。
- 状态：**候选（待安全 / 法务复核）**；加密方式、脱敏展示、访问审计与留存期限须逐项确认，不能按「已批准」。
- 保留期限配置：retention.months=6（消息 / 通话，≥6 个月）；admin.audit.retention_months=12（审计，≥12 个月）；outbox_event 7 天清理。

## 5. 迁移与回滚（1.0.0 新增）

- 详见 `docs/02-design/DATA-001-migration.md`：初始迁移步骤、验证查询、回滚顺序与数据回填原则。
- 状态：设计已有，**未在任何数据库执行**；没有可运行迁移，不得声称数据验收通过。
- 缺口：SDD 字段字典不含每列 SQL 类型/空值/默认值；类型化 DDL 需在 M0 与数据库评审后生成，本轮不编造。

## 6. 验收对应

- 数据相关 NFR：NFR-003、NFR-004、NFR-005、NFR-006、NFR-013、NFR-014、NFR-015。
- 数据不变量：INV-01、02、03、05、07、08、11、13、14、15、16、17、18、19、20（原文见 AI 文档 §6.3）。
- 尚未接入自动化；当前没有可运行的数据迁移，不得宣称数据验收通过。
