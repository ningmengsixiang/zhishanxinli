-- =====================================================================
-- V4__zhishan_m2_order_payment_refund.sql
-- M2 订单 / 支付 / 退款（TK-016 / TK-017 / TK-018 / TK-019 / TK-020 / TK-021）持久化
-- 口径来源：API-001（API-ORDER-01..08、API-PAY-01）
--           + PRD 4.3.5 / 4.3.6 / 5.3 / 5.4 / 8.1–8.3 + SDD §3.2 / §4.1 / §5.2 / §9
-- 说明：DATA-001（1.0.0 冻结）未覆盖的 M2 运行期表/列以本迁移为实库事实源；
--       冻结文档不改，差异登记见 docs/execution/decisions.md DCF-006。
-- =====================================================================

-- 1. service_order：咨询人 / 问题描述 / 取消原因码 / 幂等键 / 时间戳 / 超时扫描索引
ALTER TABLE `service_order`
  ADD COLUMN `contact_name` VARCHAR(64) NULL AFTER `service_mode`,
  ADD COLUMN `question_desc` VARCHAR(1000) NULL AFTER `contact_name`,
  ADD COLUMN `cancel_reason_code` VARCHAR(64) NULL AFTER `cancel_reason`,
  ADD COLUMN `idempotency_key` VARCHAR(128) NULL AFTER `cancel_reason_code`,
  ADD COLUMN `created_at` DATETIME(3) NULL AFTER `refund_status`,
  ADD COLUMN `updated_at` DATETIME(3) NULL AFTER `created_at`,
  ADD UNIQUE KEY `uk_service_order_idem` (`idempotency_key`),
  ADD KEY `idx_service_order_status_pay_expire` (`status`, `pay_expire_at`),
  ADD KEY `idx_service_order_status_paid_at` (`status`, `paid_at`);

-- 2. order_snapshot：订单快照（DATA-001 定义 + product_id / service_mode）
CREATE TABLE `order_snapshot` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_id` BIGINT NOT NULL,
  `product_id` BIGINT NULL,
  `product_name` VARCHAR(255) NULL,
  `price_cent` BIGINT NOT NULL DEFAULT 0,
  `duration_min` INT NOT NULL DEFAULT 0,
  `modes` JSON NULL,
  `service_mode` VARCHAR(32) NULL,
  `commission_rate_bp` INT NOT NULL DEFAULT 0,
  `refund_rule` VARCHAR(255) NULL,
  `special_rules` VARCHAR(1000) NULL,
  `appointment_json` JSON NULL,
  `sha256` VARCHAR(64) NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_snapshot_order` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 3. order_appointment：订单预约（多次订单每次预约一行；seq 订单内唯一）
CREATE TABLE `order_appointment` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_id` BIGINT NOT NULL,
  `seq` INT NOT NULL DEFAULT 0,
  `slot_id` BIGINT NULL,
  `start_at` DATETIME(3) NULL,
  `end_at` DATETIME(3) NULL,
  `status` VARCHAR(32) NOT NULL DEFAULT 'PENDING_CONFIRM',
  `created_at` DATETIME(3) NULL,
  `updated_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_appointment_seq` (`order_id`, `seq`),
  KEY `idx_order_appointment_slot` (`slot_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 4. payment_record：支付单（DATA-001 定义 + 时间戳）
CREATE TABLE `payment_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `payment_no` VARCHAR(64) NULL,
  `order_id` BIGINT NOT NULL,
  `channel` VARCHAR(16) NULL,
  `amount_cent` BIGINT NOT NULL DEFAULT 0,
  `status` VARCHAR(32) NOT NULL DEFAULT 'PENDING',
  `channel_trade_no` VARCHAR(128) NULL,
  `paid_at` DATETIME(3) NULL,
  `idempotency_key` VARCHAR(128) NULL,
  `created_at` DATETIME(3) NULL,
  `updated_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_payment_no` (`payment_no`),
  UNIQUE KEY `uk_payment_channel_trade_no` (`channel_trade_no`),
  UNIQUE KEY `uk_payment_idempotency` (`idempotency_key`),
  KEY `idx_payment_order` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 5. payment_callback_log：支付 / 退款回调原始日志（渠道 + 回调号唯一）
CREATE TABLE `payment_callback_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `channel` VARCHAR(16) NULL,
  `callback_no` VARCHAR(128) NULL,
  `payload` JSON NULL,
  `verify_result` VARCHAR(32) NULL,
  `process_result` VARCHAR(64) NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_payment_callback` (`channel`, `callback_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 6. refund_order：退款单（DATA-001 定义 + idempotency_key / updated_at）
CREATE TABLE `refund_order` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `refund_no` VARCHAR(64) NULL,
  `order_id` BIGINT NOT NULL,
  `payment_id` BIGINT NULL,
  `amount_cent` BIGINT NOT NULL DEFAULT 0,
  `refund_type` VARCHAR(32) NULL,
  `responsibility` VARCHAR(32) NULL,
  `reason_code` VARCHAR(64) NULL,
  `reason_text` VARCHAR(500) NULL,
  `status` VARCHAR(32) NOT NULL DEFAULT 'PENDING_REVIEW',
  `review_stage` VARCHAR(32) NULL,
  `need_second_review` TINYINT(1) NOT NULL DEFAULT 0,
  `first_reviewer_id` BIGINT NULL,
  `second_reviewer_id` BIGINT NULL,
  `channel_refund_no` VARCHAR(128) NULL,
  `snapshot` JSON NULL,
  `idempotency_key` VARCHAR(128) NULL,
  `created_at` DATETIME(3) NULL,
  `updated_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_refund_no` (`refund_no`),
  UNIQUE KEY `uk_refund_idempotency` (`idempotency_key`),
  KEY `idx_refund_order` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 7. notification：站内通知（DATA-001 定义）
CREATE TABLE `notification` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `user_type` VARCHAR(16) NULL,
  `type` VARCHAR(64) NULL,
  `title` VARCHAR(128) NULL,
  `body` VARCHAR(500) NULL,
  `ref_type` VARCHAR(32) NULL,
  `ref_id` BIGINT NULL,
  `read_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_notification_user` (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 8. conversation：订单会话按订单唯一（售前私聊 order_id 为 NULL，不受唯一键影响）
ALTER TABLE `conversation`
  ADD UNIQUE KEY `uk_conversation_order` (`order_id`);