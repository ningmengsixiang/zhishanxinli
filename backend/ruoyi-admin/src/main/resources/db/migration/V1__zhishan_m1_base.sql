-- ============================================================
-- 智善心理在线 v2.0 · S1 持久化基线（M1 首批 9 张表）
-- 基线来源：docs/02-design/DATA-001-ddl.sql（冻结 1.1.0）
-- 口径对齐（DCF-003，2026-12-27）：
--   1) user 增加 wechat_open_id + 唯一键（API-AUTH-03 App 微信登录需要账号绑定；DATA-001 漏列）
--   2) user 增加 uk_user_phone_hash（SDD §3.2：phone_hash 唯一；DATA-001 DDL 漏索引）
--   3) user_login_log 增加 created_at + (user_id, created_at) 索引（SDD §3.2 要求；DDL 漏列）
--   4) consent_record.version 由 INT 改为 VARCHAR(32)（SDD §5.1 privacyVersion 为字符串，如 2026-12）
--   5) consent_record 增加 (user_id, doc_type, version) 唯一键（SDD §3.2 要求）
--   6) counselor 增加 uk_counselor_user_id（SDD §3.2：user_id 唯一）
--   7) counselor_cert 增加 (counselor_id, type) 索引；state_transition_log 增加 (entity_type, entity_id, created_at) 索引
--   8) service_order 增加 order_no 唯一键与 (user_id, status)、(counselor_id, status) 索引（SDD §3.2）
-- 其余 39 张表按 S3/S4/M2 业务迭代分批建（见 docs/execution/plan-next-phase-2026-12-27.md）
-- ============================================================

-- ----------------------------
-- 1. user
-- ----------------------------
CREATE TABLE `user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `phone_cipher` VARCHAR(255) NULL,
  `phone_hash` VARCHAR(255) NULL,
  `wechat_open_id` VARCHAR(128) NULL,
  `nickname` VARCHAR(255) NULL,
  `avatar` VARCHAR(255) NULL,
  `gender` VARCHAR(255) NULL,
  `age_range` VARCHAR(255) NULL,
  `city` VARCHAR(255) NULL,
  `status` VARCHAR(255) NULL,
  `frozen_reason` TEXT NULL,
  `privacy_version` VARCHAR(255) NULL,
  `agreed_at` DATETIME(3) NULL,
  `last_login_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_phone_hash` (`phone_hash`),
  UNIQUE KEY `uk_user_wechat_open_id` (`wechat_open_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 2. user_login_log（只追加；不落明文手机号）
-- ----------------------------
CREATE TABLE `user_login_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NULL,
  `phone_hash` VARCHAR(255) NULL,
  `login_type` VARCHAR(255) NULL,
  `ip` VARCHAR(255) NULL,
  `ua` VARCHAR(255) NULL,
  `result` TEXT NULL,
  `reason` TEXT NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_user_login_log_user_created` (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 3. consent_record
-- ----------------------------
CREATE TABLE `consent_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NULL,
  `doc_type` VARCHAR(255) NULL,
  `version` VARCHAR(32) NOT NULL DEFAULT '',
  `agreed_at` DATETIME(3) NULL,
  `ip` VARCHAR(255) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_consent_user_doc_version` (`user_id`, `doc_type`, `version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 4. counselor
-- ----------------------------
CREATE TABLE `counselor` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NULL,
  `name` VARCHAR(255) NULL,
  `avatar` VARCHAR(255) NULL,
  `gender` VARCHAR(255) NULL,
  `title_tags` JSON NULL,
  `specialties` JSON NULL,
  `tags` JSON NULL,
  `bio` TEXT NULL,
  `city` VARCHAR(255) NULL,
  `district` VARCHAR(255) NULL,
  `years_exp` VARCHAR(255) NULL,
  `audit_badge_year` VARCHAR(255) NULL,
  `work_status` VARCHAR(255) NULL,
  `account_status` VARCHAR(255) NULL,
  `switch_consult` VARCHAR(255) NULL,
  `switch_listen` VARCHAR(255) NULL,
  `switch_dispatch` VARCHAR(255) NULL,
  `presale_enabled` VARCHAR(255) NULL,
  `rating` VARCHAR(255) NULL,
  `service_count` VARCHAR(255) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_counselor_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 5. counselor_cert
-- ----------------------------
CREATE TABLE `counselor_cert` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NULL,
  `type` VARCHAR(255) NULL,
  `status` VARCHAR(255) NULL,
  `payload` JSON NULL,
  `reject_reason` TEXT NULL,
  `submitted_at` DATETIME(3) NULL,
  `approved_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_counselor_cert_counselor_type` (`counselor_id`, `type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 6. counselor_product
-- ----------------------------
CREATE TABLE `counselor_product` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NULL,
  `title` VARCHAR(255) NULL,
  `topic_tags` VARCHAR(255) NULL,
  `description` TEXT NULL,
  `modes` JSON NULL,
  `duration_options` JSON NULL,
  `status` VARCHAR(255) NULL,
  `audit_status` VARCHAR(255) NULL,
  `updated_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_counselor_product_counselor` (`counselor_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 7. schedule_slot
-- ----------------------------
CREATE TABLE `schedule_slot` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NULL,
  `date` VARCHAR(255) NULL,
  `start_at` DATETIME(3) NULL,
  `end_at` DATETIME(3) NULL,
  `status` VARCHAR(255) NULL,
  `order_id` BIGINT NULL,
  `appointment_id` BIGINT NULL,
  `source` VARCHAR(255) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_schedule_slot_counselor_date` (`counselor_id`, `date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 8. service_order
-- ----------------------------
CREATE TABLE `service_order` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_no` VARCHAR(255) NULL,
  `type` VARCHAR(255) NULL,
  `user_id` BIGINT NULL,
  `counselor_id` BIGINT NULL,
  `product_id` BIGINT NULL,
  `package_id` BIGINT NULL,
  `service_mode` VARCHAR(255) NULL,
  `quantity` VARCHAR(255) NULL,
  `used_count` VARCHAR(255) NULL,
  `unit_price_cent` BIGINT NOT NULL DEFAULT 0,
  `total_amount_cent` BIGINT NOT NULL DEFAULT 0,
  `discount_cent` BIGINT NOT NULL DEFAULT 0,
  `paid_amount_cent` BIGINT NOT NULL DEFAULT 0,
  `status` VARCHAR(255) NULL,
  `sub_status` VARCHAR(255) NULL,
  `commission_rate_bp` INT NOT NULL DEFAULT 0,
  `counselor_income_cent` BIGINT NOT NULL DEFAULT 0,
  `pay_channel` VARCHAR(255) NULL,
  `pay_expire_at` DATETIME(3) NULL,
  `paid_at` DATETIME(3) NULL,
  `confirmed_at` DATETIME(3) NULL,
  `completed_at` DATETIME(3) NULL,
  `cancel_reason` VARCHAR(255) NULL,
  `refund_status` VARCHAR(255) NULL,
  `version` INT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_service_order_no` (`order_no`),
  KEY `idx_service_order_user_status` (`user_id`, `status`),
  KEY `idx_service_order_counselor_status` (`counselor_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 9. state_transition_log（只追加）
-- ----------------------------
CREATE TABLE `state_transition_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `entity_type` VARCHAR(255) NULL,
  `entity_id` BIGINT NULL,
  `from_state` VARCHAR(255) NULL,
  `to_state` VARCHAR(255) NULL,
  `actor_id` BIGINT NULL,
  `actor_role` VARCHAR(255) NULL,
  `reason` TEXT NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_state_transition_entity_created` (`entity_type`, `entity_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;