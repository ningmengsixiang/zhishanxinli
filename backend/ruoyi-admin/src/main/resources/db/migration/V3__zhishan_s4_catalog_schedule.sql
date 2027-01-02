-- =====================================================================
-- V3__zhishan_s4_catalog_schedule.sql
-- S4 商品与排期（TK-011 / TK-012 / TK-013 / TK-014 / TK-015）持久化扩展
-- 口径来源：API-001（API-COUNSELOR-01..05/09/10/11/15、API-PRODUCT-01/02、API-PRESALE-01）
--           + PRD 4.3.1–4.3.4 / 5.7 / 5.14 / 7.1–7.2 + SDD §3.2（counselor_product / schedule_slot / conversation）
-- 说明：DATA-001（1.0.0 冻结）未覆盖的 S4 运行期表/列，以本迁移为实库事实源；
--       冻结文档不改，差异登记见 docs/execution/decisions.md DCF-005。
-- =====================================================================

-- 1. counselor_product：分类、最小可约时长、审核/下架原因、排序、创建时间
ALTER TABLE `counselor_product`
  ADD COLUMN `category` VARCHAR(64) NULL AFTER `counselor_id`,
  ADD COLUMN `min_duration_min` INT NULL AFTER `description`,
  ADD COLUMN `reject_reason` VARCHAR(255) NULL AFTER `audit_status`,
  ADD COLUMN `force_off_reason` VARCHAR(255) NULL AFTER `reject_reason`,
  ADD COLUMN `sort_order` INT NOT NULL DEFAULT 0 AFTER `force_off_reason`,
  ADD COLUMN `created_at` DATETIME(3) NULL AFTER `updated_at`,
  ADD KEY `idx_counselor_product_status` (`counselor_id`, `status`);

-- 2. schedule_slot：时间戳与查询索引（状态 AVAILABLE / LOCKED / BOOKED；同咨询师不可重叠由应用层事务校验）
ALTER TABLE `schedule_slot`
  ADD COLUMN `created_at` DATETIME(3) NULL AFTER `source`,
  ADD COLUMN `updated_at` DATETIME(3) NULL AFTER `created_at`,
  ADD KEY `idx_schedule_slot_counselor_status_start` (`counselor_id`, `status`, `start_at`);

-- 3. counselor_special_rule：特殊约定（PRD 5.7；平台约定为固定规则不入表，自拟约定按咨询师存储）
CREATE TABLE `counselor_special_rule` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NOT NULL,
  `rule_type` VARCHAR(32) NOT NULL DEFAULT 'CUSTOM',
  `title` VARCHAR(64) NOT NULL,
  `content` VARCHAR(600) NOT NULL,
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `min_sessions` INT NULL,
  `sort` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME(3) NULL,
  `updated_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_counselor_special_rule_counselor` (`counselor_id`, `sort`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 4. counselor_follow：关注关系（API-COUNSELOR-04；同一用户对同一咨询师唯一）
CREATE TABLE `counselor_follow` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `counselor_id` BIGINT NOT NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_counselor_follow` (`user_id`, `counselor_id`),
  KEY `idx_counselor_follow_counselor` (`counselor_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 5. search_history：用户搜索历史（PRD 4.3.2；可一键清空）
CREATE TABLE `search_history` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `keyword` VARCHAR(100) NOT NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_search_history_user_created` (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 6. conversation：会话（DATA-001 定义 + 创建/更新时间；售前私聊 type=PRESALE、status=OPEN、不计时）
CREATE TABLE `conversation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `type` VARCHAR(32) NOT NULL,
  `order_id` BIGINT NULL,
  `user_id` BIGINT NULL,
  `counselor_id` BIGINT NULL,
  `status` VARCHAR(32) NOT NULL DEFAULT 'OPEN',
  `read_only` TINYINT(1) NOT NULL DEFAULT 0,
  `started_at` DATETIME(3) NULL,
  `ended_at` DATETIME(3) NULL,
  `end_reason` VARCHAR(64) NULL,
  `base_duration_sec` VARCHAR(32) NULL,
  `extra_duration_sec` VARCHAR(32) NULL,
  `version` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME(3) NULL,
  `updated_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_conversation_presale` (`type`, `user_id`, `counselor_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 7. message：会话消息（DATA-001 定义；session_id 指向 conversation.id）
CREATE TABLE `message` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `session_id` BIGINT NOT NULL,
  `seq` INT NOT NULL DEFAULT 0,
  `sender_id` BIGINT NULL,
  `sender_role` VARCHAR(32) NULL,
  `type` VARCHAR(32) NULL,
  `content` TEXT NULL,
  `client_msg_id` BIGINT NULL,
  `created_at` DATETIME(3) NULL,
  `recalled_at` DATETIME(3) NULL,
  `risk_flag` VARCHAR(64) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_session_seq` (`session_id`, `seq`),
  KEY `idx_message_session_created` (`session_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;