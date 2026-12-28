-- M11-TK047 工单与会话调阅：工单/时间线/调阅申请/调阅访问日志 + 风控具备调阅申请权限
-- 口径：SDD 3.2（complaint_ticket / ticket_event / conversation_access_request / conversation_access_log）+ API-ADMIN-20~23
-- 说明：DATA-001（1.0.0 冻结）无上述表，本迁移为运行期补充，差异见 DCF-021。

CREATE TABLE `complaint_ticket` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `ticket_no` VARCHAR(32) NOT NULL,
  `user_id` BIGINT NULL,
  `source_type` VARCHAR(32) NOT NULL DEFAULT 'USER_COMPLAINT',
  `order_id` BIGINT NULL,
  `session_id` BIGINT NULL,
  `type` VARCHAR(32) NOT NULL,
  `title` VARCHAR(128) NOT NULL,
  `content` TEXT NOT NULL,
  `attachments` TEXT NULL,
  `status` VARCHAR(16) NOT NULL DEFAULT 'OPEN',
  `handler_admin_id` BIGINT NULL,
  `conclusion` VARCHAR(500) NULL,
  `reply_text` TEXT NULL,
  `replied_at` DATETIME(3) NULL,
  `sla_first_response_at` DATETIME(3) NULL,
  `sla_resolve_at` DATETIME(3) NULL,
  `first_responded_at` DATETIME(3) NULL,
  `resolved_at` DATETIME(3) NULL,
  `closed_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL,
  `updated_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_complaint_ticket_no` (`ticket_no`),
  KEY `idx_ticket_status_created` (`status`, `created_at`),
  KEY `idx_ticket_order` (`order_id`),
  KEY `idx_ticket_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `ticket_event` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `ticket_id` BIGINT NOT NULL,
  `action` VARCHAR(32) NOT NULL,
  `operator_type` VARCHAR(16) NOT NULL,
  `operator_id` BIGINT NULL,
  `content` TEXT NULL,
  `attachments` TEXT NULL,
  `created_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_ticket_event_ticket` (`ticket_id`, `created_at`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `conversation_access_request` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `request_no` VARCHAR(32) NOT NULL,
  `ticket_id` BIGINT NOT NULL,
  `order_id` BIGINT NOT NULL,
  `session_id` BIGINT NOT NULL,
  `applicant_id` BIGINT NOT NULL,
  `reason` TEXT NOT NULL,
  `scope` TEXT NOT NULL,
  `time_range` VARCHAR(16) NOT NULL DEFAULT 'ALL',
  `status` VARCHAR(16) NOT NULL DEFAULT 'REQUESTED',
  `approver_id` BIGINT NULL,
  `review_note` VARCHAR(500) NULL,
  `approved_at` DATETIME(3) NULL,
  `expires_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL,
  `updated_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_access_request_no` (`request_no`),
  KEY `idx_access_ticket` (`ticket_id`),
  KEY `idx_access_order` (`order_id`),
  KEY `idx_access_applicant` (`applicant_id`, `created_at`),
  KEY `idx_access_status` (`status`, `expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `conversation_access_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `request_id` BIGINT NOT NULL,
  `admin_id` BIGINT NOT NULL,
  `session_id` BIGINT NOT NULL,
  `action` VARCHAR(32) NOT NULL,
  `viewed_seq_from` INT NULL,
  `viewed_seq_to` INT NULL,
  `ip` VARCHAR(64) NULL,
  `ua` VARCHAR(255) NULL,
  `created_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_access_log_request` (`request_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 风控按 PRD 6.7/6.12 可发起会话调阅申请（审批仍由 ACCESS_REVIEW 控制，且申请人不可自审）
UPDATE `admin_role`
SET `permissions` = JSON_ARRAY_APPEND(`permissions`, '$', 'ACCESS_APPLY'),
    `updated_at` = NOW(3)
WHERE `code` = 'RISK' AND NOT JSON_CONTAINS(`permissions`, '"ACCESS_APPLY"');
