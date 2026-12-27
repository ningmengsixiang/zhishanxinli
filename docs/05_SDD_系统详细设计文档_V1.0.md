---
project_id: zhishanxinli-v2
doc_id: SDD-001
doc_type: SDD
spec_version: 1.1.0
status: 已冻结
frozen_at: 2026-12-17
owner: 架构负责人
updated_at: 2026-12-17
legacy_version: V1.0
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 纳入统一文档体系：补 YAML 头（正文未改）；原版本标签保留在 legacy_version
---
# 智善心理在线 v2.0 系统详细设计文档（SDD）

> 文档编号：DOC-SDD ｜ 版本：V1.0 ｜ 日期：2026-12-17
> 上游：PRD V2.0、PDD V1.0、BDD V1.0、TDD V1.0、AI 开发自验证文档 V2.0
> 定位：把 TDD 的架构决策细化为可直接编码的表结构、枚举、状态迁移、接口 schema、时序、任务、缓存、错误码与安全实现。
> 一致性规则：表名、状态枚举优先对齐 AI 文档 V2.0 第 3 章；金额一律整数分（`*_cent`），佣金比例用基点（`*_bp`）；会话实体为 `conversation`，消息 / 通话 / 加时的物理外键字段为 `session_id`，接口路径沿用 `/sessions`。如本文件与 AI 文档冲突，以本文件 + 变更记录（DCR）为准并同步回 AI 文档。

## 1. 模块与包级设计

### 1.1 后端包与依赖方向

```text
com.ruoyi.psych
  common       枚举、Clock、IdGenerator、Result、ErrorCode、幂等注解、Outbox
  user         用户、登录、协议、注销
  counselor    咨询师、认证、资料、排期、特殊约定、商品
  order        订单、预约、状态机、快照
  payment      支付记录、退款单、渠道适配器、回调
  listen       倾听服务包、派单匹配、接单
  im           会话、消息、WebSocket、撤回、已读
  call         通话记录、RTC 信令适配
  timer        服务计时、加时、到期结束
  evaluation   评价、回复
  content      内容、首页运营位
  assessment   测评定义、题目、答卷
  wallet       账户、流水、结算、提现、对账
  ticket       投诉工单、工单事件
  access       会话调阅申请、审批、访问
  review       审核任务、审核日志、审核处理器
  config       配置项、版本、发布、回滚
  audit        管理端审计
  dashboard    指标查询与导出
```

依赖方向：controller → application service → domain service → repository / mapper + gateway；领域模块之间只通过 application service 或领域事件协作，不允许 mapper 直接跨模块写表。状态机统一在 domain service 内执行守卫、迁移、写 `state_transition_log` 与 `outbox_event`。

### 1.2 管理端前端目录

```text
apps/base-web/src/views/psych/
  dashboard/ users/ counselors/ reviews/ products/ contents/ assessments/
  orders/ refunds/ dispatches/ tickets/ access/ withdrawal/ finance/
  marketing/ config/ audit/
apps/base-web/src/api/psych/
  users.ts counselors.ts reviews.ts orders.ts refunds.ts tickets.ts
  access.ts withdrawal.ts config.ts audit.ts dashboard.ts
```

页面必须使用 `BaseSearchTablePage`、`BaseCardPage`、`BaseListPage`、`BasePage` 之一作为根模板；详情字段 ≥28 或需要 URL 的直接进入 `.../detail/:id`；其余用 `base-modal-sm/md/lg` 或 Drawer。菜单初始数据写入 `sys_menu` 初始化脚本（`sql/base` 与 `sql/full` 同步），`component` 与 `views/psych/**` 一一对应。

## 2. 枚举字典（与 AI 文档 3.2 对齐）

| 枚举 | 取值 | 说明 |
| --- | --- | --- |
| `OrderType` | `CONSULT` / `LISTENING` / `ASSESSMENT` | 订单类型 |
| `ServiceMode` | `TEXT` / `VOICE` / `VIDEO` / `ONSITE` | 服务方式；`ONSITE` 仅咨询订单 |
| `ConsultOrderStatus` | `PENDING_PAY` / `PENDING_CONFIRM` / `PENDING_CONSULT` / `PENDING_EVALUATE` / `COMPLETED` / `CANCELED` / `REFUNDED` | 咨询订单；待咨询子状态由 `order_appointment` 推导 |
| `ConsultSubStatus` | `PENDING_APPOINTMENT` / `PENDING_CONFIRM` / `PENDING_SERVE` | 待预约 / 待确认 / 待服务 |
| `ListeningOrderStatus` | `PENDING_PAY` / `PENDING_SERVE` / `SERVING` / `PENDING_EVALUATE` / `COMPLETED` / `CANCELED` / `REFUNDED` | 倾听订单 |
| `AssessmentOrderStatus` | `PENDING_PAY` / `IN_PROGRESS` / `COMPLETED` / `CANCELED` / `REFUNDED` | 测评订单（前三个与 AI 文档一致） |
| `AppointmentStatus` | `PENDING_CONFIRM` / `CONFIRMED` / `SERVING` / `DONE` / `CANCELED` | 单次预约 |
| `ConversationStatus` | `OPEN` / `PENDING` / `SERVING` / `ENDED` | `OPEN` 仅售前；`read_only` 辅助表示只读 |
| `MessageType` | `TEXT` / `IMAGE` / `VOICE` / `CALL_RECORD` / `ORDER_CARD` / `SYSTEM_TIP` | 消息类型 |
| `CallStatus` | `RINGING` / `ACCEPTED` / `REJECTED` / `MISSED` / `CANCELED` / `ENDED` | 通话 |
| `ExtraTimeStatus` | `PENDING` / `ACCEPTED` / `REJECTED` / `EXPIRED` / `CANCELED` | 加时 |
| `DispatchStatus` | `WAITING` / `ACCEPTED` / `FAILED_TIMEOUT` / `CANCELED` | 派单 |
| `WalletBalanceType` | `PLATFORM` / `WECHAT` | 平台余额 / 微信收付通余额 |
| `WalletBizType` | `ORDER_INCOME` / `EXTRA_INCOME` / `WITHDRAW_FREEZE` / `WITHDRAW_PAID` / `WITHDRAW_RELEASE` | 账本业务 |
| `WithdrawStatus` | `PENDING` / `PAID` / `REJECTED` / `FAILED` | 提现；`review_stage` 表示初审 / 复核阶段 |
| `EndReason` | `COUNSELOR_ENDED` / `USER_ENDED` / `TIME_EXHAUSTED` / `ORDER_CANCELED` / `ORDER_REFUNDED` / `RECORD_TIMEOUT` | 结束原因 |
| `WorkStatus` | `ONLINE` / `BUSY` / `OFFLINE` | 工作状态 |
| `AdminRoleType` | `SUPER_ADMIN` / `OPERATOR` / `REVIEWER` / `CS` / `FINANCE` / `RISK` | 系统角色；可追加自定义角色 |
| `ReviewTargetType` | `REAL_NAME_CERT` / `PROFESSIONAL_CERT` / `PROFILE_ITEM` / `PRACTICE_ARCHIVE` / `PRODUCT` / `CONTENT` | 审核对象 |
| `ReviewStatus` | `PENDING` / `APPROVED` / `REJECTED` / `CANCELED` | 审核任务 |
| `TicketStatus` | `OPEN` / `PROCESSING` / `RESOLVED` / `REJECTED` / `CLOSED` | 工单 |
| `AccessStatus` | `REQUESTED` / `APPROVED` / `REJECTED` / `EXPIRED` / `REVOKED` | 调阅申请 |
| `RefundStatus` | `PENDING_REVIEW` / `APPROVED` / `REJECTED` / `REFUNDED` / `FAILED` | 退款 / 仲裁 |
| `RefundResponsibility` | `PLATFORM` / `COUNSELOR` / `USER` | 退款责任方 |
| `ConfigStatus` | `DRAFT` / `PUBLISHED` / `ROLLED_BACK` | 配置版本；待复核用 `approval_status` 辅助 |
| `ContentStatus` | `DRAFT` / `PUBLISHED` / `OFFLINE` | 内容与运营位 |
| `AdminAuditAction` | `LOGIN` / `LOGOUT` / `REVIEW_APPROVE` / `REVIEW_REJECT` / `USER_FREEZE` / `USER_UNFREEZE` / `COUNSELOR_RESTRICT` / `PRODUCT_FORCE_OFF` / `CONTENT_STATUS` / `REFUND_APPLY` / `REFUND_REVIEW` / `TICKET_ACTION` / `ACCESS_APPLY` / `ACCESS_REVIEW` / `ACCESS_VIEW` / `WITHDRAWAL_REVIEW` / `CONFIG_PUBLISH` / `CONFIG_ROLLBACK` / `ROLE_UPDATE` / `EXPORT` | 审计动作 |

## 3. 数据库详细设计

### 3.1 通用约定

- MySQL 8 / InnoDB / utf8mb4，时间 `DATETIME(3)`，金额整数分，布尔 `TINYINT(1)`；主键 `BIGINT`；每表含 `created_at`、`updated_at`（只追加表仅 `created_at`）。
- 逻辑外键 + 唯一索引保证幂等，如支付 / 退款 / 结算流水 `idempotency_key` 唯一；订单业务编号 `order_no` 唯一；预约 slot 唯一约束见 3.3。
- 历史与只追加表：`wallet_transaction`、`state_transition_log`、`admin_audit_log`、`conversation_access_log`、`message`（撤回软标记保留原文）、`review_log`；应用 DB 账号无 `DELETE` 权限。
- 大字段（材料、答卷、快照、消息内容）用 JSON；查询频繁字段建普通索引；模糊搜索仅在标题 / 名称等受控字段使用，避免无索引全表扫描。

### 3.2 核心表字典

| 表 | 关键字段 | 约束 / 索引 |
| --- | --- | --- |
| `user` | id, phone_cipher, phone_hash, nickname, avatar, gender, age_range, city, status, frozen_reason, privacy_version, agreed_at, last_login_at | `phone_hash` 唯一；`status` ACTIVE / FROZEN / CANCELED；冻结不可登录与新增交易 |
| `user_login_log` | id, user_id, phone_hash, login_type, ip, ua, result, reason | 只追加；`user_id, created_at` 索引 |
| `consent_record` | id, user_id, doc_type, version, agreed_at, ip | `user_id, doc_type, version` 唯一 |
| `counselor` | id, user_id, name, avatar, gender, title_tags, specialties, tags, bio, city, district, years_exp, audit_badge_year, work_status, account_status, switch_consult, switch_listen, switch_dispatch, presale_enabled, rating, service_count | `user_id` 唯一；`account_status` ACTIVE / FROZEN / RESTRICTED；`work_status` ONLINE / BUSY / OFFLINE |
| `counselor_cert` | id, counselor_id, type, status, payload, reject_reason, submitted_at, approved_at | `type` 见 AI 文档 3.2；`counselor_id, type` 索引 |
| `counselor_profile_item` | id, counselor_id, category, payload, audit_status, sort | 专业信息 / 执业档案 / 受训 / 体验 / 督导 / 工作 / 相册统一条目；`category` 校验 payload |
| `counselor_special_rule` | id, counselor_id, rule_type, title, content, enabled, min_sessions | 平台规则只读；自定义规则可启停 |
| `counselor_product` | id, counselor_id, title, topic_tags, description, modes, duration_options, status, audit_status, updated_at | `modes` 为数组（mode + price_cent）；`status` DRAFT / PENDING_REVIEW / ON_SALE / OFF_SHELF / REJECTED |
| `listening_package` | id, counselor_id, name, price_cent, duration_min, is_welfare, status | 0 元公益包允许 `price_cent=0` |
| `schedule_slot` | id, counselor_id, date, start_at, end_at, status, order_id, appointment_id, source | `status` AVAILABLE / LOCKED / BOOKED；同一咨询师不可重叠（应用事务 + 唯一冲突校验） |
| `service_order` | id, order_no, type, user_id, counselor_id, product_id, package_id, service_mode, quantity, used_count, unit_price_cent, total_amount_cent, discount_cent, paid_amount_cent, status, sub_status, commission_rate_bp, counselor_income_cent, pay_channel, pay_expire_at, paid_at, confirmed_at, completed_at, cancel_reason, refund_status, version | `order_no` 唯一；`user_id, status`、`counselor_id, status` 索引；`version` 乐观锁 |
| `order_snapshot` | id, order_id, product_name, price_cent, duration_min, modes, commission_rate_bp, refund_rule, special_rules, appointment_json, sha256, created_at | `order_id` 唯一；不可变 |
| `order_appointment` | id, order_id, seq, slot_id, start_at, end_at, status | `order_id, seq` 唯一；有效预约对同一 `slot_id` 唯一（状态非 CANCELED） |
| `state_transition_log` | id, entity_type, entity_id, from_state, to_state, actor_id, actor_role, reason, created_at | 只追加；`entity_type, entity_id, created_at` 索引 |
| `payment_record` | id, payment_no, order_id, channel, amount_cent, status, channel_trade_no, paid_at, idempotency_key | `payment_no` 唯一；`channel_trade_no` 唯一；`idempotency_key` 唯一 |
| `payment_callback_log` | id, channel, callback_no, payload, verify_result, process_result, created_at | `channel, callback_no` 唯一；保留原始回调 |
| `refund_order` | id, refund_no, order_id, payment_id, amount_cent, refund_type, responsibility, reason_code, reason_text, status, review_stage, need_second_review, first_reviewer_id, second_reviewer_id, channel_refund_no, snapshot, created_at | `refund_no` 唯一；`order_id` 索引；`status` 见枚举；`review_stage` NONE / FIRST / SECOND / DONE |
| `dispatch_record` | id, order_id, counselor_id, status, timeout_at, accepted_at, fail_reason | `order_id, status` 索引；唯一活跃派单 `(order_id, status=WAITING)` 由服务层 + 唯一键保障 |
| `conversation` | id, type, order_id, user_id, counselor_id, status, read_only, started_at, ended_at, end_reason, base_duration_sec, extra_duration_sec, version | `type` PRESALE / ORDER；ORDER 时 `order_id` 唯一；`status` OPEN / PENDING / SERVING / ENDED |
| `message` | id, session_id, seq, sender_id, sender_role, type, content, client_msg_id, created_at, recalled_at, risk_flag | 唯一 `(session_id, client_msg_id)`；唯一 `(session_id, seq)`；撤回保留原文并写 `recalled_at` |
| `message_read` | id, session_id, user_id, last_read_seq, updated_at | 唯一 `(session_id, user_id)` |
| `call_record` | id, session_id, order_id, initiator_id, call_type, status, started_at, answered_at, ended_at, duration_sec, billable_sec | 同一订单同一时刻仅允许一个 RINGING / ACCEPTED 通话（服务层锁 + 查询校验） |
| `extra_time_request` | id, session_id, order_id, initiator_id, minutes, amount_cent, status, expires_at, responded_at | `status` PENDING / ACCEPTED / REJECTED / EXPIRED / CANCELED；同一订单同时仅一个 PENDING |
| `counseling_record` | id, order_id, appointment_id, counselor_id, payload, submitted_at | 每次预约一条；`order_id, appointment_id` 唯一 |
| `evaluation` | id, order_id, user_id, counselor_id, rating, tags, content, anonymous, reply_content, replied_at, created_at | `order_id` 唯一；rating 1–5；content ≤500 字；回复 ≤500 字且仅一次 |
| `content_item` | id, type, title, summary, cover_url, body_url, duration_min, category, status, sort, published_at | `type` ARTICLE / VIDEO / COURSE / MEDITATION；`status` DRAFT / PUBLISHED / OFFLINE |
| `home_slot` | id, slot_code, title, image_url, link_type, link_value, start_at, end_at, status, sort | `slot_code, status` 索引；生效时间过滤 |
| `assessment_definition` | id, title, description, price_cent, question_count, status, disclaimer, result_template | `status` DRAFT / PUBLISHED / OFFLINE；下架不影响已支付订单 |
| `assessment_question` | id, assessment_id, seq, type, title, options, score_rule | `assessment_id, seq` 唯一 |
| `assessment_order` | id, order_id, user_id, assessment_id, status, answers, report, paid_at, submitted_at, progress | `order_id` 唯一；`status` PENDING_PAY / IN_PROGRESS / COMPLETED / CANCELED / REFUNDED |
| `wallet_account` | id, counselor_id, platform_balance_cent, wechat_balance_cent, frozen_cent, version | `counselor_id` 唯一；CHECK 各项余额 ≥ 0；`version` 乐观锁 |
| `wallet_transaction` | id, account_id, biz_type, balance_type, amount_cent, balance_after_cent, order_id, idempotency_key, created_at | 只追加；`idempotency_key` 唯一；`account_id, created_at` 索引 |
| `withdrawal` | id, counselor_id, account_id, amount_cent, fee_cent, actual_amount_cent, bank_info, status, review_stage, need_second_review, first_reviewer_id, second_reviewer_id, reject_reason, channel_txn_no, created_at, reviewed_at, paid_at | `status` PENDING / PAID / REJECTED / FAILED；`review_stage` FIRST / SECOND / DONE；`counselor_id, created_at` 索引 |
| `bank_card` | id, counselor_id, bank_name, branch_name, account_name_cipher, card_no_cipher, card_no_tail, is_default | 同一咨询师默认卡唯一；敏感字段加密 |
| `reconciliation_batch` | id, batch_no, channel, biz_date, total_count, total_amount_cent, diff_count, status | `batch_no` 唯一；按日唯一 `(channel, biz_date)` |
| `reconciliation_diff` | id, batch_id, ref_type, ref_no, expected_amount_cent, actual_amount_cent, diff_type, status | `batch_id` 索引；差异处理留痕 |
| `review_task` | id, task_no, biz_type, biz_id, submitter_id, status, assignee_admin_id, reason_code, reason_text, snapshot, reviewed_at, version | `task_no` 唯一；同一 `biz_type, biz_id` 仅允许一个 PENDING；`version` 乐观锁 |
| `review_log` | id, task_id, action, admin_id, reason_code, reason_text, before_snapshot, after_snapshot, trace_id, created_at | 只追加 |
| `complaint_ticket` | id, ticket_no, user_id, source_type, order_id, session_id, type, title, content, attachments, status, handler_admin_id, conclusion, created_at | `ticket_no` 唯一；`status` OPEN / PROCESSING / RESOLVED / REJECTED / CLOSED |
| `ticket_event` | id, ticket_id, action, operator_type, operator_id, content, attachments, created_at | 只追加；工单时间线 |
| `conversation_access_request` | id, request_no, ticket_id, order_id, session_id, applicant_id, reason, scope, status, approver_id, approved_at, expires_at | `request_no` 唯一；`status` REQUESTED / APPROVED / REJECTED / EXPIRED / REVOKED |
| `conversation_access_log` | id, request_id, admin_id, session_id, action, viewed_seq_from, viewed_seq_to, ip, ua, created_at | 只追加；每次进入查看与翻页写日志 |
| `config_item` | id, config_key, config_group, config_name, value, value_type, need_review, current_version | `config_key` 唯一；当前生效值由已发布版本回写缓存 |
| `config_version` | id, config_key, version_no, value, status, approval_status, submitted_by, reviewed_by, published_by, published_at, change_reason, created_at | 唯一 `(config_key, version_no)`；只追加历史 |
| `admin_audit_log` | id, admin_id, admin_name, role_codes, module, action, biz_type, biz_id, reason_code, reason_text, before_data, after_data, ip, ua, trace_id, result, created_at | 只追加；`admin_id, created_at`、`biz_type, biz_id` 索引 |
| `notification` | id, user_id, user_type, type, title, body, ref_type, ref_id, read_at, created_at | `user_id, created_at` 索引 |
| `file_object` | id, object_key, mime, size, sha256, uploader_type, uploader_id, biz_type, biz_id, private_flag | `object_key` 唯一；私有对象仅签名访问 |
| `outbox_event` | id, event_id, event_type, aggregate_type, aggregate_id, payload, status, retry_count, next_retry_at, created_at | `event_id` 唯一；`status, next_retry_at` 索引 |

### 3.3 关键 DDL 片段（MySQL 8）

```sql
CREATE TABLE service_order (
  id BIGINT PRIMARY KEY,
  order_no VARCHAR(32) NOT NULL,
  type VARCHAR(16) NOT NULL COMMENT 'CONSULT/LISTENING/ASSESSMENT',
  user_id BIGINT NOT NULL,
  counselor_id BIGINT NULL,
  product_id BIGINT NULL,
  package_id BIGINT NULL,
  service_mode VARCHAR(16) NULL COMMENT 'TEXT/VOICE/VIDEO/ONSITE',
  quantity INT NOT NULL DEFAULT 1,
  used_count INT NOT NULL DEFAULT 0,
  unit_price_cent INT NOT NULL,
  total_amount_cent INT NOT NULL,
  discount_cent INT NOT NULL DEFAULT 0,
  paid_amount_cent INT NOT NULL DEFAULT 0,
  status VARCHAR(32) NOT NULL,
  sub_status VARCHAR(32) NULL,
  commission_rate_bp INT NOT NULL DEFAULT 0,
  counselor_income_cent INT NOT NULL DEFAULT 0,
  pay_channel VARCHAR(16) NULL,
  pay_expire_at DATETIME(3) NULL,
  paid_at DATETIME(3) NULL,
  confirmed_at DATETIME(3) NULL,
  completed_at DATETIME(3) NULL,
  cancel_reason VARCHAR(255) NULL,
  refund_status VARCHAR(16) NULL,
  version INT NOT NULL DEFAULT 0,
  created_at DATETIME(3) NOT NULL,
  updated_at DATETIME(3) NOT NULL,
  UNIQUE KEY uk_order_no (order_no),
  KEY idx_user_status (user_id, status),
  KEY idx_counselor_status (counselor_id, status),
  KEY idx_pay_expire (status, pay_expire_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

```sql
CREATE TABLE conversation (
  id BIGINT PRIMARY KEY,
  type VARCHAR(16) NOT NULL COMMENT 'PRESALE/ORDER',
  order_id BIGINT NULL,
  user_id BIGINT NOT NULL,
  counselor_id BIGINT NOT NULL,
  status VARCHAR(16) NOT NULL COMMENT 'OPEN/PENDING/SERVING/ENDED',
  read_only TINYINT(1) NOT NULL DEFAULT 0,
  started_at DATETIME(3) NULL,
  ended_at DATETIME(3) NULL,
  end_reason VARCHAR(32) NULL,
  base_duration_sec INT NOT NULL DEFAULT 0,
  extra_duration_sec INT NOT NULL DEFAULT 0,
  version INT NOT NULL DEFAULT 0,
  created_at DATETIME(3) NOT NULL,
  updated_at DATETIME(3) NOT NULL,
  UNIQUE KEY uk_order_conversation (order_id),
  KEY idx_user (user_id, updated_at),
  KEY idx_counselor (counselor_id, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE message (
  id BIGINT PRIMARY KEY,
  session_id BIGINT NOT NULL,
  seq BIGINT NOT NULL,
  sender_id BIGINT NOT NULL,
  sender_role VARCHAR(16) NOT NULL COMMENT 'USER/COUNSELOR/SYSTEM',
  type VARCHAR(20) NOT NULL,
  content JSON NOT NULL,
  client_msg_id VARCHAR(64) NULL,
  recalled_at DATETIME(3) NULL,
  risk_flag VARCHAR(16) NULL,
  created_at DATETIME(3) NOT NULL,
  UNIQUE KEY uk_session_client (session_id, client_msg_id),
  UNIQUE KEY uk_session_seq (session_id, seq),
  KEY idx_session_created (session_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

```sql
CREATE TABLE refund_order (
  id BIGINT PRIMARY KEY,
  refund_no VARCHAR(32) NOT NULL,
  order_id BIGINT NOT NULL,
  payment_id BIGINT NOT NULL,
  amount_cent INT NOT NULL,
  refund_type VARCHAR(16) NOT NULL COMMENT 'FULL/PARTIAL',
  responsibility VARCHAR(16) NOT NULL COMMENT 'PLATFORM/COUNSELOR/USER',
  reason_code VARCHAR(64) NOT NULL,
  reason_text VARCHAR(500) NULL,
  status VARCHAR(24) NOT NULL COMMENT 'PENDING_REVIEW/APPROVED/REJECTED/REFUNDED/FAILED',
  review_stage VARCHAR(16) NOT NULL DEFAULT 'NONE',
  need_second_review TINYINT(1) NOT NULL DEFAULT 0,
  first_reviewer_id BIGINT NULL,
  second_reviewer_id BIGINT NULL,
  channel_refund_no VARCHAR(64) NULL,
  snapshot JSON NULL,
  created_at DATETIME(3) NOT NULL,
  updated_at DATETIME(3) NOT NULL,
  UNIQUE KEY uk_refund_no (refund_no),
  KEY idx_order (order_id),
  KEY idx_status (status),
  KEY idx_reviewers (first_reviewer_id, second_reviewer_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE admin_audit_log (
  id BIGINT PRIMARY KEY,
  admin_id BIGINT NOT NULL,
  admin_name VARCHAR(64) NOT NULL,
  role_codes VARCHAR(255) NULL,
  module VARCHAR(64) NOT NULL,
  action VARCHAR(64) NOT NULL,
  biz_type VARCHAR(64) NULL,
  biz_id VARCHAR(64) NULL,
  reason_code VARCHAR(64) NULL,
  reason_text VARCHAR(500) NULL,
  before_data JSON NULL,
  after_data JSON NULL,
  ip VARCHAR(64) NULL,
  ua VARCHAR(255) NULL,
  trace_id VARCHAR(64) NOT NULL,
  result VARCHAR(16) NOT NULL,
  created_at DATETIME(3) NOT NULL,
  KEY idx_admin_time (admin_id, created_at),
  KEY idx_biz (biz_type, biz_id),
  KEY idx_action_time (action, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

## 4. 状态机详细设计

所有迁移统一调用 `StateMachineService.transit(entityType, id, event, actor, expectedVersion)`：校验当前状态、守卫条件、幂等键，CAS 更新，写 `state_transition_log` 与 `outbox_event`；失败返回 `STATE_CONFLICT` 并带当前状态。

### 4.1 咨询订单状态机

| 当前状态 | 触发 | 守卫 | 目标状态 | 副作用 |
| --- | --- | --- | --- | --- |
| `PENDING_PAY` | 支付回调 | 金额一致、未超 `pay_expire_at`、渠道验签成功 | `PENDING_CONFIRM` | 写 `paid_at`；slot 保持 LOCKED；通知咨询师 |
| `PENDING_PAY` | 用户取消 / 超时 | — | `CANCELED` | 释放 slot；无会话 |
| `PENDING_CONFIRM` | 咨询师确认 | 未超确认时限、咨询师有效 | `PENDING_CONSULT` | 预约 `CONFIRMED`；创建 `conversation(PENDING)`；通知用户 |
| `PENDING_CONFIRM` | 咨询师拒单 / 超时 | 拒单填原因 | `CANCELED` | 生成全额退款；释放 slot；通知双方 |
| `PENDING_CONSULT` | 开始服务 | 到达预约时间或咨询师提前开始；`service_mode != ONSITE` | `PENDING_CONSULT` + serving | 预约 `SERVING`；会话 `SERVING`；启动 `service_timer` |
| `PENDING_CONSULT` | 协商 / 取消 | 距开始 >24h 自助，≤24h 走客服 / 协商 | `CANCELED` | 生成退款单；释放 slot；会话只读 |
| `PENDING_CONSULT` | 服务结束 | 咨询师提交 `counseling_record` 或时长用尽 | `PENDING_EVALUATE` | 预约 `DONE`；会话 `ENDED` 只读；启动评价期计时 |
| `PENDING_EVALUATE` | 用户评价 / 评价期到期 | 已评价或到期 | `COMPLETED` | 写 `completed_at`；触发 T+1 结算 |
| `PENDING_CONFIRM` / `PENDING_CONSULT` | 退款成功 | 渠道退款完成 | `REFUNDED` | 会话只读；slot 释放；写流水 |
| `COMPLETED` | 售后退款 | 需有权限与审核 | `REFUNDED` 或保持完成 + 退款记录 | 生成反向流水；不回改历史评价原文 |

待咨询子状态推导：存在 `PENDING_CONFIRM` 预约为待确认；存在 `CONFIRMED` 未开始为待服务；无有效预约且仍有剩余次数为待预约。

### 4.2 倾听订单与派单

| 实体 | 当前 | 触发 | 目标 | 副作用 |
| --- | --- | --- | --- | --- |
| `service_order` | `PENDING_PAY` | 支付成功 | `PENDING_SERVE` | 创建 `dispatch_record(WAITING)`；设置 `timeout_at` |
| `service_order` | `PENDING_SERVE` | 接单 | `SERVING` | dispatch `ACCEPTED`；创建 `conversation(SERVING)`；启动 timer |
| `service_order` | `PENDING_SERVE` | 派单超时 | `CANCELED` / 重新派单按配置 | dispatch `FAILED_TIMEOUT`；退款或引导重新发起 |
| `service_order` | `SERVING` | 结束 / 时长用尽 | `PENDING_EVALUATE` | 会话只读；启动评价期 |
| `service_order` | `PENDING_EVALUATE` | 评价 / 到期 | `COMPLETED` | 触发结算 |
| `dispatch_record` | `WAITING` | 超时 | `FAILED_TIMEOUT` | 写失败原因 `TIMEOUT` |
| `dispatch_record` | `WAITING` | 取消 | `CANCELED` | 不再派单 |

### 4.3 会话、通话、加时

- `conversation`：咨询订单确认 / 倾听接单后创建 `PENDING` 或 `SERVING`；到达服务时间或开始服务 → `SERVING`；服务结束 / 取消 / 退款 / 时长用尽 → `ENDED` 且 `read_only=1`；售前私聊 `OPEN` 不参与计时。只读后服务端拒绝发消息与发起通话。
- `call_record`：`RINGING` → `ACCEPTED` → `ENDED`；分支 `REJECTED`、`MISSED`（60 秒无应答）、`CANCELED`（主叫取消）。仅 `ACCEPTED` 区间计入 `billable_sec`；同一订单同刻仅一通活跃通话。
- `extra_time_request`：`PENDING` → `ACCEPTED` / `REJECTED` / `EXPIRED`（响应超时，建议 120 秒，可配置）/ `CANCELED`（订单结束）。仅 `ACCEPTED` 时增加 `extra_duration_sec` 并生成加时费用；拒绝 / 超时不得延长。
- `service_timer`：逻辑字段落 `conversation` 的 `base_duration_sec / extra_duration_sec`，到期时间 = `started_at + base + extra + grace`（宽限期默认 5 秒）。接口访问时懒校验 + 15 秒定时兜底；到期迁移到待评价、会话只读、发系统消息与推送。

### 4.4 运营侧状态机

| 实体 | 状态迁移 | 关键规则 |
| --- | --- | --- |
| `review_task` | `PENDING` → `APPROVED` / `REJECTED` / `CANCELED` | 驳回必填原因码 + 说明；通过后回写业务表；重复审核返回冲突 |
| `refund_order` | `PENDING_REVIEW` → `APPROVED` → `REFUNDED` / `FAILED`；`PENDING_REVIEW` → `REJECTED` | 金额 ≥ 阈值时 `review_stage` 先 FIRST 后 SECOND，且两名审核人不同；低于阈值一次审核；渠道结果以回调为准 |
| `withdrawal` | `PENDING`（FIRST/SECOND）→ `PAID`；`PENDING` → `REJECTED` / `FAILED` | 申请冻结余额；审核通过后打款，失败释放冻结并置 FAILED；驳回释放冻结 |
| `complaint_ticket` | `OPEN` → `PROCESSING` → `RESOLVED` / `REJECTED` → `CLOSED` | 处理结论通知用户；关闭后仅可追加说明不可改历史 |
| `conversation_access_request` | `REQUESTED` → `APPROVED` / `REJECTED`；`APPROVED` → `EXPIRED` / `REVOKED` | 审批人与申请人规则按配置；批准后最长 24 小时有效；每次查看写日志 |
| `config_version` | `DRAFT` → `PUBLISHED` / `ARCHIVED`；回滚生成新版本；待复核用 `approval_status=PENDING_REVIEW` | 发布后仅新请求 / 新订单生效；回滚不删除历史版本 |
| `counselor.account_status` | `ACTIVE` → `RESTRICTED` / `FROZEN`；恢复 `ACTIVE` | 限制接单不影响已支付 / 服务中订单；冻结禁止登录与新交易 |

## 5. 关键接口详细设计

基础响应结构：`{ "code": 0, "msg": "ok", "data": {...}, "traceId": "..." }`；错误时 `code != 0`，`msg` 为用户可读文案。以下示例省略外层包装。

### 5.1 移动端登录与用户

```http
POST /api/v1/app/auth/sms/send
{ "phone": "13800001234", "scene": "LOGIN" }
→ 200 { "sent": true, "expiresIn": 300, "nextSendIn": 60 }

POST /api/v1/app/auth/login
{ "phone": "13800001234", "code": "123456", "agreed": true, "privacyVersion": "2026-12" }
→ 200 { "token": "...", "expiresIn": 604800, "user": { "id": 1001, "nickname": "用户1234", "isNew": true } }
```

失败码：`AUTH_AGREEMENT_REQUIRED`、`AUTH_CODE_INVALID`、`AUTH_CODE_EXPIRED`、`AUTH_RATE_LIMITED`、`AUTH_ACCOUNT_FROZEN`、`AUTH_ACCOUNT_CANCELED`。

> 注（DCF-002，2026-12-27 用户确认）：登录接口以 `docs/02-design/API-001.openapi.yaml` 为唯一事实源，主路径为 `POST /api/v1/app/auth/login/sms`；本节的 `/api/v1/app/auth/login` 为兼容别名（deprecated，保留至 M2 结束）。成功响应 `data` 同时返回 `token`/`accessToken`（同值）、`expiresIn`、`isNew`、`home`、`profileGuide`、`loginLogCount`、`user{id,nickname,isNew}`。

### 5.2 创建咨询订单与支付

```http
POST /api/v1/app/orders/consult
Idempotency-Key: 6f0c...
{
  "counselorId": 2001,
  "productId": 3001,
  "serviceMode": "VIDEO",
  "quantity": 1,
  "appointments": [{ "slotId": 41001, "startAt": "2026-12-20T10:00:00+08:00" }],
  "contact": { "name": "张三", "phone": "13800001234" }
}
→ 200 {
  "orderId": 90001,
  "orderNo": "CS202612170001",
  "status": "PENDING_PAY",
  "unitPriceCent": 20000,
  "totalAmountCent": 20000,
  "discountCent": 0,
  "paidAmountCent": 20000,
  "commissionRateBp": 2000,
  "payExpireAt": "2026-12-17T12:15:00+08:00",
  "payment": { "paymentNo": "PAY...", "channel": "WECHAT", "payParams": {...} }
}
```

校验：商品必须 `ON_SALE` 且支持所选方式；slot 必须 `AVAILABLE` 且在该咨询师可约范围；预约开始时间不得早于当前时间 + 最小提前预约时间（配置）；特殊约定校验（如家庭咨询至少 2 节）；同一用户同一 slot 幂等键防重。支付回调：

```http
POST /api/v1/callback/wechat/pay
{ "out_trade_no": "PAY...", "transaction_id": "...", "trade_state": "SUCCESS", "amount": { "total": 20000 } }
→ 200 { "code": "SUCCESS" }
```

处理顺序：验签 → 查 `payment_record` → 金额与渠道一致 → 更新支付成功（幂等）→ 迁移订单到 `PENDING_CONFIRM` → 写 outbox 通知。

### 5.3 会话、消息、加时

```http
GET /api/v1/app/sessions?pageNum=1&pageSize=20
→ 200 { "list": [{ "sessionId": 70001, "type": "ORDER", "orderId": 90001, "title": "李咨询师", "status": "SERVING", "remainingSec": 1820, "unread": 2, "lastMessage": "..." }], "total": 1 }

POST /api/v1/app/sessions/{sessionId}/messages
Idempotency-Key: clientMsgId
{ "type": "TEXT", "content": { "text": "你好" }, "clientMsgId": "c-123" }
→ 200 { "messageId": 88001, "seq": 102, "createdAt": "2026-12-20T10:02:11+08:00" }

POST /api/v1/app/sessions/{sessionId}/extra-time
{ "minutes": 15, "expectedAmountCent": 5000 }
→ 200 { "requestId": 66001, "status": "PENDING", "expiresAt": "..." }
```

消息校验：发送者必须是会话参与方；会话 `read_only=0` 且订单处于服务中（售前私聊除外）；单条文本 ≤1000 字；图片最多 9 张且已上传校验；撤回只允许发送者、2 分钟内、类型为 TEXT / IMAGE / VOICE；`client_msg_id` 唯一保证重发幂等。

### 5.4 退款仲裁与提现（管理端）

```http
POST /api/v1/admin/refunds
{
  "orderId": 90001,
  "amountCent": 20000,
  "refundType": "FULL",
  "responsibility": "COUNSELOR",
  "reasonCode": "COUNSELOR_NO_SHOW",
  "reasonText": "咨询师未按约提供服务"
}
→ 200 { "refundNo": "RF...", "status": "PENDING_REVIEW", "needSecondReview": true, "reviewStage": "FIRST" }

POST /api/v1/admin/refunds/{refundNo}/review
{ "decision": "APPROVE", "remark": "材料属实" }
→ 200 { "status": "APPROVED", "reviewStage": "SECOND" }  // 或 REFUNDED（小额）
```

规则：金额阈值读取配置并固化到 `refund_order.snapshot`；同一管理员不能同时初审与复核；复核通过后调用 `PaymentGateway.refund` 并等待回调；回调幂等更新 `REFUNDED` 或 `FAILED`；任何决定写 `admin_audit_log`。

```http
POST /api/v1/admin/withdrawals/{withdrawNo}/review
{ "decision": "APPROVE", "remark": "" }
→ 200 { "status": "PAID", "reviewStage": "DONE" } // 大额时先返回 PENDING+SECOND
```

提现审核校验：提现单 `PENDING`；审核人有财务权限；若需双人复核，复核人与初审人不同；通过后调用 `PayoutGateway`，受理成功前状态保持 `PENDING`（`review_stage=DONE`），最终由回调置 `PAID` 或 `FAILED`；驳回释放冻结并写流水。

### 5.5 会话调阅与配置发布

```http
POST /api/v1/admin/access-requests
{ "ticketId": 50001, "sessionId": 70001, "reason": "处理用户投诉", "scope": { "seqFrom": 1, "seqTo": 200 } }
→ 200 { "requestNo": "AC...", "status": "REQUESTED" }

POST /api/v1/admin/access-requests/{requestNo}/review
{ "decision": "APPROVE", "remark": "范围合理", "expireHours": 24 }
→ 200 { "status": "APPROVED", "expiresAt": "..." }

GET /api/v1/admin/access-requests/{requestNo}/messages?fromSeq=1&toSeq=200
→ 200 { "watermark": "管理员A 2026-12-17 10:00 AC...", "readOnly": true, "list": [...] }
```

调阅接口校验：申请 `APPROVED` 且未过期；查看人有权；访问写 `conversation_access_log`；响应不包含原始媒体下载地址，只返回带水印 / 短时签名媒体；禁止修改与转发；导出一律禁用。

```http
POST /api/v1/admin/configs/{configKey}/publish
{ "versionNo": 12, "changeReason": "调整支付超时时长" }
→ 200 { "status": "PUBLISHED", "versionNo": 12 }
```

若 `need_review=1`，返回 `approval_status=PENDING_REVIEW`，线上值不变；复核通过后才写入 `config_item` 与 Redis 缓存，并写审计。回滚接口以历史版本内容生成新版本，不修改历史行。

## 6. 核心时序

### 6.1 咨询预约、支付、确认与服务

```mermaid
sequenceDiagram
  participant U as 用户端
  participant S as 订单服务
  participant P as 支付网关
  participant C as 咨询师端
  participant IM as 会话/计时服务
  U->>S: POST /orders/consult (Idempotency-Key)
  S->>S: 校验商品/时段/约定，创建 PENDING_PAY + 锁定 slot + 快照
  S-->>U: 返回支付参数与 payExpireAt
  U->>P: 支付
  P->>S: 支付回调（验签）
  S->>S: 幂等更新支付记录，订单→PENDING_CONFIRM
  S-->>C: 待确认通知
  C->>S: 确认接单
  S->>S: 订单→PENDING_CONSULT，预约→CONFIRMED
  S->>IM: 创建 conversation(PENDING)
  IM-->>U: 会话与订单通知
  Note over IM: 到达预约时间或咨询师提前开始
  IM->>IM: 预约→SERVING，会话→SERVING，timer 启动
  C->>S: 结束咨询并提交咨询记录
  S->>IM: 订单→PENDING_EVALUATE，会话→ENDED 只读
  U->>S: 提交评价
  S->>S: 订单→COMPLETED，触发结算 outbox
```

### 6.2 退款双人复核

```mermaid
sequenceDiagram
  participant CS as 客服
  participant R as 退款服务
  participant F as 财务复核人
  participant P as 支付网关
  CS->>R: 创建退款单（金额、责任方、原因）
  R->>R: 读取阈值并固化快照，写 PENDING_REVIEW/FIRST
  F->>R: 初审通过
  R->>R: review_stage=SECOND（小额直接 APPROVED）
  F2->>R: 复核通过（必须非初审人）
  R->>P: 发起渠道退款
  P->>R: 退款结果回调（幂等）
  R->>R: 更新 REFUNDED/FAILED，写流水与审计
```

### 6.3 会话调阅

```mermaid
sequenceDiagram
  participant A as 客服申请人
  participant T as 调阅服务
  participant R as 风控复核人
  A->>T: 提交调阅申请（工单、会话、范围、原因）
  T->>T: 状态 REQUESTED，写审计
  R->>T: 审批通过（设置有效期）
  T->>T: 状态 APPROVED，写审计
  A->>T: 读取消息（fromSeq/toSeq）
  T->>T: 校验有效期与权限，写 conversation_access_log
  T-->>A: 只读消息 + 水印，短时媒体 URL
  Note over T: 到期后状态 EXPIRED，拒绝访问
```

### 6.4 配置发布与回滚

```mermaid
sequenceDiagram
  participant OP as 运营管理员
  participant C as 配置服务
  participant RV as 复核人
  participant RD as Redis/本地缓存
  OP->>C: 保存草稿
  C->>C: config_version(status=DRAFT)
  OP->>C: 提交发布
  alt 需要复核
    C->>C: approval_status=PENDING_REVIEW
    RV->>C: 复核通过
  end
  C->>C: 生成/标记 PUBLISHED 版本，config_item.current_version 更新
  C->>RD: 失效并重建缓存
  C->>C: 写 admin_audit_log(CONFIG_PUBLISH)
  OP->>C: 回滚到 V1
  C->>C: 以 V1 内容生成 V3 并发布，写 CONFIG_ROLLBACK
```

## 7. 定时任务与异步处理

| 任务 | 频率 | 处理逻辑 | 幂等 / 锁 |
| --- | --- | --- | --- |
| `orderPayTimeoutJob` | 30 秒 | 扫描 `PENDING_PAY` 且超 `pay_expire_at`，取消订单、释放 slot、写日志 | 按 orderId 锁 + CAS |
| `orderConfirmTimeoutJob` | 60 秒 | 扫描 `PENDING_CONFIRM` 且超确认时限，取消并生成全额退款 | 按 orderId 锁 + 幂等退款单 |
| `dispatchTimeoutJob` | 15 秒 | 扫描 `WAITING` 且超 `timeout_at`，置 `FAILED_TIMEOUT`，退款或提示重发 | 按 dispatchId 锁 |
| `serviceStartJob` | 15 秒 | 扫描已确认预约到达开始时间，进入服务中、启动 timer、创建会话 | 按 appointmentId 锁 |
| `serviceExpireJob` | 15 秒 | 扫描服务到期会话，迁移待评价、只读、发系统消息；同时接口懒触发 | 按 sessionId 锁 + CAS |
| `remainingNotifyJob` | 15 秒 | 对剩余时长跨过 5 分钟的会话发一次提醒 | 会话级标记防重 |
| `extraTimeTimeoutJob` | 15 秒 | 扫描 `PENDING` 超 `expires_at`，置 `EXPIRED` | 按 requestId 锁 |
| `evaluationTimeoutJob` | 5 分钟 | 评价期到期订单自动完成并触发结算 | 按 orderId 锁 |
| `settlementJob` | T+1 02:00 + outbox 重试 | 对已完成未结算订单按快照佣金写收入流水，更新余额 | `idempotency_key = settle:{orderId}:{type}` |
| `withdrawPayoutRetryJob` | 1 分钟 | 重试未确认的提现打款请求 | 渠道幂等 + 状态校验 |
| `reconciliationJob` | 每日 03:00 | 拉取渠道账单与本地流水核对，生成批次与差异 | 按日期 + 渠道唯一 |
| `accessExpireJob` | 1 分钟 | `APPROVED` 且超 `expires_at` 置 `EXPIRED` | 按 requestId 更新 |
| `outboxRetryJob` | 10 秒 | 投递未成功 outbox 事件，指数退避，超过阈值告警 | eventId 幂等 |
| `dataArchiveJob` | 每月 | 归档超期消息 / 日志，按法务配置保留 | 分批 + 游标 |

Quartz 多实例部署时启用集群模式（或 ShedLock 等价分布式锁），同一任务同一时刻仅一个实例执行；执行记录写入 Quartz 日志 / 监控指标。

## 8. 缓存、锁与限流

| Key / 锁 | 用途 | TTL / 策略 |
| --- | --- | --- |
| `auth:sms:code:{phone}` | 验证码 | 300 秒 |
| `auth:sms:send:{phone}` | 发送间隔 | 60 秒 |
| `auth:login:fail:{account}` | 登录失败计数 / 锁定 | 15 分钟 |
| `idem:{scene}:{key}` | 写接口幂等 | 10 分钟，返回首次结果摘要 |
| `config:{configKey}` | 已发布配置缓存 | 10 分钟或发布时主动失效 |
| `presence:{userId}` | 在线状态 | 90 秒，心跳续期 |
| `ws:route:{userId}` | WebSocket 实例路由 | 90 秒 |
| `rate:{api}:{subject}` | 限流计数 | 1 分钟窗口 |
| `access:grant:{requestNo}` | 调阅授权缓存 | 与 `expires_at` 一致，不超 24 小时 |
| `lock:slot:{counselorId}:{date}` | 排期占用 / 释放 | 5 秒，Redis 分布式锁 |
| `lock:order:{orderId}` | 订单状态迁移串行化 | 5 秒，Redisson / SET NX PX |
| `lock:wallet:{counselorId}` | 钱包余额与提现变更 | 5 秒；数据库乐观锁双保险 |
| `lock:config:{configKey}` | 配置发布 / 回滚 | 10 秒 |

限流建议：验证码按手机号 60 秒 1 次、单日 10 次；按 IP 每分钟 20 次；消息发送每用户每秒 3 条；撤回每分钟 10 次；下单每用户每分钟 5 次；提现申请每小时 3 次；登录失败按账号 5 次锁定 15 分钟。

## 9. 配置项与安全默认值

配置以 AI 文档 7.3 配置清单（69 项）为准；SDD 列关键项与安全默认值。所有配置支持草稿 / 发布 / 回滚，订单快照固化当时值。

| 配置键 | 默认值 | 说明 | 是否需复核 |
| --- | --- | --- | --- |
| `consult.pay_timeout_minutes` | 15 | 待付款支付有效期 | 否 |
| `consult.confirm_timeout_hours` | 24 | 待确认超时自动退款 | 是（影响用户权益） |
| `order.cancel_free_hours` | 24 | 距预约开始超过该时长可自助取消 | 是 |
| `dispatch.timeout_seconds` | 60 | 派单等待接单超时 | 否 |
| `call.ring_timeout_seconds` | 60 | 通话无人接听超时 | 否 |
| `extra_time.response_timeout_seconds` | 120 | 加时响应超时 | 否 |
| `extra_time.supported_minutes` | `[15,30]` | 可选加时时长 | 是 |
| `extra_time.price_per_15min_cent` | 按业务配置 | 加时费用（建议按 15 分钟单价） | 是 |
| `service.grace_seconds` | 5 | 到时结束宽限 | 否 |
| `evaluation.period_days` | 7 | 评价期，到期自动完成 | 否 |
| `message.recall_minutes` | 2 | 消息可撤回时长 | 否 |
| `retention.months` | 6 | 会话与通话最低留存月数 | 是 |
| `admin.audit.retention_months` | 12 | 审计日志留存月数 | 是 |
| `admin.login.max_failures` | 5 | 登录失败锁定阈值 | 否 |
| `admin.login.lock_minutes` | 15 | 锁定分钟数 | 否 |
| `admin.idle_timeout_minutes` | 30 | 运营后台空闲退出 | 否 |
| `refund.second_review_threshold_cent` | 50000 | 大额退款双人复核阈值（示例，上线前确认） | 是 |
| `withdrawal.second_review_threshold_cent` | 50000 | 大额提现双人复核阈值（示例，上线前确认） | 是 |
| `withdrawal.min_amount_cent` | 1000 | 最低提现金额（示例） | 是 |
| `access.expire_hours` | 24 | 调阅授权最长有效期 | 是 |
| `moderation.text` | `true` | 文本敏感词过滤开关 | 是 |
| `moderation.image_ocr` / `moderation.voice_asr` | `false` | 图片 / 语音审核开关（待确认） | 是 |
| `promotion.enabled` | `false` | 优惠券 / 红包功能开关 | 是 |
| `admin.export.max_rows` | 10000 | 单次导出上限 | 是 |

## 10. 审计、日志与脱敏

### 10.1 审计字段

`admin_audit_log` 固定字段见 3.2。写入时机：登录 / 登出、审核通过 / 驳回、冻结 / 解冻、限制接单、强制下架、退款申请 / 审核、工单动作、调阅申请 / 审批 / 查看、提现审核、配置发布 / 回滚、角色权限变更、导出、敏感数据完整值查看。审计写入与业务写在同一事务内使用独立 REQUIRES_NEW 或 outbox 保障不丢；审计失败按高优先级告警并阻断敏感操作（可配置为强一致）。

### 10.2 脱敏规则

| 字段 | 默认展示 | 完整查看权限 | 记录 |
| --- | --- | --- | --- |
| 手机号 | `138****1234` | 客服 / 管理员按需，显式权限 | 写审计 |
| 身份证 / 证件号 | 仅后 4 位 | 审核员查看证件时可见完整图，不展示原号 | 写审计 |
| 银行卡 | 仅后 4 位 | 财务审核打款时可见必要字段 | 写审计 |
| 会话消息 | 仅订单双方与获批调阅人 | 调阅审批通过且有效期内 | `conversation_access_log` |
| 测评报告 / 咨询记录 | 本人与有服务关系的咨询师 | 平台仅合规 / 投诉处理按权限 | 写审计 |
| 资质证件图片 | 限时签名 URL + 审核水印 | 审核员 | 查看日志 |

日志分级：INFO 业务关键节点；WARN 可恢复异常（渠道重试、锁冲突）；ERROR 业务失败（支付回调失败、退款失败、审计失败）；安全事件单独 `SECURITY` logger。日志禁止打印验证码、身份证号、银行卡号、消息全文与 token。

## 11. 错误码与异常处理

| 错误码 | HTTP | 含义 | 用户提示 | 处理 |
| --- | --- | --- | --- | --- |
| `COMMON_PARAM_INVALID` | 400 | 参数校验失败 | 请检查输入内容 | 返回字段级错误 |
| `COMMON_RATE_LIMITED` | 429 | 请求过于频繁 | 操作过于频繁，请稍后再试 | 带重试时间 |
| `AUTH_AGREEMENT_REQUIRED` | 400 | 未同意协议 | 请先阅读并同意协议 | — |
| `AUTH_CODE_INVALID` / `AUTH_CODE_EXPIRED` | 400 | 验证码错误 / 过期 | 验证码错误或已过期 | — |
| `AUTH_ACCOUNT_FROZEN` | 403 | 账号冻结 | 账号已被限制，请联系客服 | 记录原因 |
| `AUTH_FORBIDDEN` | 403 | 无权限 | 无权执行该操作 | 后台写安全日志 |
| `ORDER_PRODUCT_UNAVAILABLE` | 409 | 商品下架 / 不可售 | 该服务暂不可预约 | 刷新商品 |
| `ORDER_SLOT_UNAVAILABLE` | 409 | 时段被占用 | 该时间已被预约，请选择其他时间 | 返回最新可约时段 |
| `ORDER_STATE_CONFLICT` | 409 | 状态不允许该操作 | 当前状态不可操作，请刷新后重试 | 带当前状态 |
| `ORDER_AMOUNT_MISMATCH` | 400 | 金额不一致 | 订单金额已变化，请重新确认 | 防篡改 |
| `ORDER_PAY_EXPIRED` | 410 | 支付超时 | 订单已超时关闭 | 释放时段 |
| `ORDER_IDEMPOTENT_REPLAY` | 200 / 409 | 幂等重复 | 请勿重复提交 | 返回首次结果 |
| `PAYMENT_VERIFY_FAILED` | 401 | 回调验签失败 | 内部错误 | 记录安全日志 |
| `REFUND_STATE_CONFLICT` | 409 | 退款状态冲突 / 重复审核 | 退款状态已变化，请刷新 | — |
| `REFUND_SAME_REVIEWER` | 403 | 初审与复核为同一人 | 初审人不能复核该申请 | 拒绝 |
| `SESSION_READ_ONLY` | 409 | 会话只读 | 会话已结束，仅可查看 | — |
| `MESSAGE_RECALL_EXPIRED` | 409 | 撤回超时 | 消息已超过撤回时间 | — |
| `CALL_OUTSIDE_SERVICE` | 409 | 非服务时段 | 当前不在服务时间内 | 置灰入口 |
| `EXTRA_TIME_STATE_CONFLICT` | 409 | 加时申请已处理 | 申请已处理，请刷新 | — |
| `WALLET_INSUFFICIENT` | 400 | 余额不足 | 可提现余额不足 | — |
| `WALLET_SAME_REVIEWER` | 403 | 提现初审与复核同一人 | 初审人不能复核该申请 | — |
| `ACCESS_NOT_APPROVED` / `ACCESS_EXPIRED` | 403 / 410 | 调阅未审批 / 已过期 | 调阅授权无效或已过期 | 重新申请 |
| `REVIEW_STATE_CONFLICT` | 409 | 审核任务已被处理 | 该记录已被处理，请刷新 | — |
| `REVIEW_REASON_REQUIRED` | 400 | 驳回 / 处置未填原因 | 请填写驳回原因 | — |
| `CONFIG_VERSION_CONFLICT` | 409 | 配置版本冲突 | 配置已被更新，请刷新后重试 | 乐观锁 |
| `CONFIG_APPROVAL_REQUIRED` | 202 | 配置待复核 | 已提交复核，复核通过后生效 | 返回待复核状态 |
| `SYSTEM_INTERNAL_ERROR` | 500 | 未预期异常 | 系统繁忙，请稍后重试 | 记录 traceId 并告警 |

统一异常处理：`@RestControllerAdvice` 将业务异常映射为 `Result`，校验异常落到字段级；第三方异常包装为领域异常并保留渠道码；移动端不展示堆栈，管理端返回 `traceId` 便于检索。

## 12. 部署、配置与运维检查

- 环境：dev / test / staging / prod；配置通过环境变量 / 配置中心注入，密钥不入 Git。关键环境变量：`DB_URL`、`DB_USER`、`DB_PASSWORD`、`REDIS_URL`、`JWT_SECRET`、`OSS_ENDPOINT`、`OSS_BUCKET`、`PAY_*`、`RTC_*`、`PUSH_*`。
- 端口：后端 8080，运营前端 5777（以图灵仓库脚本为准），Nginx 443 → 前端静态 + `/api` + `/ws`。WebSocket 路径 `/ws`，需带 token 握手并校验会话归属。
- 健康：`/actuator/health` 检查 DB、Redis、磁盘；启动冒烟脚本检查登录、首页接口、下单（Mock）、发消息、管理端菜单与权限。
- 备份：MySQL 每日全量 + binlog 增量；对象存储跨可用区或版本化；每季度恢复演练并记录 RTO / RPO。
- 发布：先执行 `sql/base`、`sql/full` 兼容变更；后端滚动发布；前端发布后清 CDN 缓存；配置变更走配置版本，不直接改库。
- 容量与归档：`message` 按月分区/归档策略；`admin_audit_log` 按年归档；`outbox_event` 成功记录 7 天后清理；监控磁盘与水位的预警阈值。

## 13. 验收与追溯

| SDD 章节 | 关联 BDD Feature | 关联 TDD | 验证方式 |
| --- | --- | --- | --- |
| 3 数据库、4 状态机、5 接口 | F-ORD-01~05、F-LIS-01~02、F-IM-01~03、F-CSL-01~04 | 第 4–5 章 | 集成测试 + 状态迁移覆盖测试 |
| 5.4/5.5 退款 / 提现 / 调阅 / 配置 | F-ADM-03~06、F-CSL-04 | 4.2 节双人复核、7 节安全 | 权限矩阵 + 并发 / 幂等 / 越权测试 |
| 6 时序、7 任务 | F-ORD-03、F-ORD-04、F-LIS-02、F-ADM-07 | 4.4、5.1 | 时钟注入 + Quartz 调度测试 + 故障重试 |
| 8 缓存锁、9 配置、10 审计 | 全部 Feature | 5.1、7、9 | Redis 故障演练 + 审计完整性检查 |
| 11 错误码 | 全部 Feature 异常分支 | 6.1 | 契约测试断言错误码与文案 |

完成标准：上述表结构 DDL 与索引在 `sql/base` / `sql/full` 主脚本落地；所有状态机分支有单测；关键接口有契约测试与幂等测试；BDD 场景全部可执行并通过；审计、调阅、双人复核与金额一致性检查无失败。