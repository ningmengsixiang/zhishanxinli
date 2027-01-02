-- =====================================================================
-- V2__zhishan_s3_account_counselor.sql
-- S3 账号与咨询师（TK-007 / TK-008 / TK-009 / TK-010）持久化扩展
-- 口径来源：API-001（API-USER-01/02、API-COUNSELOR-06/07/08/12/13/14）
--           + PRD 4.8 / 5.1 / 5.2 / 5.6 / 5.8–5.11 / 5.15
-- 说明：DATA-001（1.0.0 冻结）未覆盖的 S3 运行期列/表，以本迁移为实库事实源；
--       冻结文档不改，差异登记见 docs/execution/decisions.md DCF-004。
-- =====================================================================

-- 1. counselor：聊天设置「新消息提醒」开关（API-COUNSELOR-08 messageNotify）
ALTER TABLE `counselor`
  ADD COLUMN `message_notify` VARCHAR(16) NULL DEFAULT 'true' AFTER `presale_enabled`;

-- 2. counselor_cert：审核原因码、重提关联原申请、通知标记、审核/创建/更新时间
ALTER TABLE `counselor_cert`
  ADD COLUMN `reason_code` VARCHAR(64) NULL AFTER `reject_reason`,
  ADD COLUMN `parent_id` BIGINT NULL AFTER `reason_code`,
  ADD COLUMN `notified` TINYINT(1) NOT NULL DEFAULT 0 AFTER `parent_id`,
  ADD COLUMN `reviewed_at` DATETIME(3) NULL AFTER `notified`,
  ADD COLUMN `created_at` DATETIME(3) NULL AFTER `reviewed_at`,
  ADD COLUMN `updated_at` DATETIME(3) NULL AFTER `created_at`,
  ADD KEY `idx_counselor_cert_type_status` (`counselor_id`, `type`, `status`);

-- 3. counselor_profile_item：专业信息 / 执业档案条目（DATA-001 定义 + 驳回原因与时间戳；PRD 5.9）
CREATE TABLE `counselor_profile_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NOT NULL,
  `category` VARCHAR(64) NOT NULL,
  `payload` JSON NULL,
  `audit_status` VARCHAR(32) NOT NULL DEFAULT 'PENDING',
  `sort` INT NOT NULL DEFAULT 0,
  `reject_reason` TEXT NULL,
  `reason_code` VARCHAR(64) NULL,
  `created_at` DATETIME(3) NULL,
  `updated_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_counselor_profile_item_counselor_category` (`counselor_id`, `category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 3b. review_task：统一审核任务（DATA-001 定义；认证 / 档案条目提交即生成 PENDING 任务）
CREATE TABLE `review_task` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `task_no` VARCHAR(64) NULL,
  `biz_type` VARCHAR(64) NULL,
  `biz_id` BIGINT NULL,
  `submitter_id` BIGINT NULL,
  `status` VARCHAR(32) NULL,
  `assignee_admin_id` BIGINT NULL,
  `reason_code` TEXT NULL,
  `reason_text` TEXT NULL,
  `snapshot` JSON NULL,
  `reviewed_at` DATETIME(3) NULL,
  `version` INT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_review_task_biz` (`biz_type`, `biz_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 3c. review_log：审核操作日志（DATA-001 定义；只追加）
CREATE TABLE `review_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `task_id` BIGINT NULL,
  `action` VARCHAR(32) NULL,
  `admin_id` BIGINT NULL,
  `reason_code` TEXT NULL,
  `reason_text` TEXT NULL,
  `before_snapshot` JSON NULL,
  `after_snapshot` JSON NULL,
  `trace_id` BIGINT NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_review_log_task` (`task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 4. counselor_album：我的相册（PRD 5.11 / API-COUNSELOR-14）
CREATE TABLE `counselor_album` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NOT NULL,
  `image_url` VARCHAR(255) NOT NULL,
  `title` VARCHAR(100) NULL,
  `sort_order` INT NOT NULL DEFAULT 0,
  `is_cover` TINYINT(1) NOT NULL DEFAULT 0,
  `created_at` DATETIME(3) NULL,
  `updated_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_counselor_album_counselor_sort` (`counselor_id`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 5. account_cancel_log：注销操作日志（TC-006「写入注销操作日志」，只追加，不落明文手机号）
CREATE TABLE `account_cancel_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `phone_hash` VARCHAR(255) NULL,
  `reason` VARCHAR(255) NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_account_cancel_log_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;