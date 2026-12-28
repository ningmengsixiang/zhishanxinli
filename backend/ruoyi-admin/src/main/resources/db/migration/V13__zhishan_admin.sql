-- =====================================================================
-- V13__zhishan_admin.sql
-- M11 管理端底座（TK-041）：管理员账号 / 角色权限 / 审计日志 / 登录日志
-- 口径：API-ADMIN-01/02/30/31/32 + SDD §2 AdminRoleType/AdminAuditAction + TC-ADMIN-01/02
-- 说明：DATA-001（1.0.0 冻结）无 admin_* 表，本迁移为运行期补充，差异见 DCF-015。
-- =====================================================================

CREATE TABLE `admin_role` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `code` VARCHAR(32) NOT NULL,
  `name` VARCHAR(64) NOT NULL,
  `permissions` TEXT NOT NULL,
  `created_at` DATETIME(3) NOT NULL,
  `updated_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admin_role_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `admin_user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `login_name` VARCHAR(64) NOT NULL,
  `password_hash` VARCHAR(255) NOT NULL,
  `display_name` VARCHAR(64) NOT NULL,
  `role_id` BIGINT NOT NULL,
  `status` VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  `failed_count` INT NOT NULL DEFAULT 0,
  `locked_until` DATETIME(3) NULL,
  `last_login_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL,
  `updated_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admin_user_login` (`login_name`),
  KEY `idx_admin_user_role` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `admin_audit_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `admin_id` BIGINT NULL,
  `admin_name` VARCHAR(64) NOT NULL,
  `action` VARCHAR(32) NOT NULL,
  `target_type` VARCHAR(32) NULL,
  `target_id` VARCHAR(64) NULL,
  `detail` TEXT NULL,
  `trace_id` VARCHAR(64) NULL,
  `created_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_admin_audit_created` (`created_at`, `id`),
  KEY `idx_admin_audit_action` (`action`, `created_at`),
  KEY `idx_admin_audit_operator` (`admin_name`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `admin_login_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `login_name` VARCHAR(64) NOT NULL,
  `success` TINYINT(1) NOT NULL,
  `created_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_admin_login_name` (`login_name`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 角色预置：权限点 * 表示全部；CS 不含 CONFIG_* / ADMIN_WRITE / ROLE_WRITE（TC-ADMIN-01 客服不可访问系统配置）
INSERT INTO `admin_role` (`code`, `name`, `permissions`, `created_at`, `updated_at`) VALUES
  ('SUPER_ADMIN', '超级管理员', '["*"]', NOW(3), NOW(3)),
  ('OPERATOR', '运营', '["DASHBOARD_READ","USER_READ","USER_WRITE","COUNSELOR_READ","REVIEW_READ","CONTENT_READ","CONTENT_WRITE","ASSESSMENT_READ","ASSESSMENT_WRITE","ORDER_READ","TICKET_READ","TICKET_WRITE","CONFIG_READ","CONFIG_WRITE","CONFIG_PUBLISH","EXPORT"]', NOW(3), NOW(3)),
  ('REVIEWER', '审核员', '["DASHBOARD_READ","REVIEW_READ","REVIEW_WRITE","CONTENT_READ","CONTENT_WRITE","ASSESSMENT_READ","ASSESSMENT_WRITE","COUNSELOR_READ"]', NOW(3), NOW(3)),
  ('CS', '客服', '["DASHBOARD_READ","USER_READ","COUNSELOR_READ","REVIEW_READ","ORDER_READ","TICKET_READ","TICKET_WRITE","ACCESS_APPLY","CONTENT_READ"]', NOW(3), NOW(3)),
  ('FINANCE', '财务', '["DASHBOARD_READ","ORDER_READ","WITHDRAWAL_READ","WITHDRAWAL_REVIEW","RECONCILIATION_READ","EXPORT"]', NOW(3), NOW(3)),
  ('RISK', '风控', '["DASHBOARD_READ","ORDER_READ","REFUND_REVIEW","ACCESS_REVIEW","WITHDRAWAL_REVIEW","AUDIT_READ","EXPORT"]', NOW(3), NOW(3));

-- 初始超级管理员：admin / Admin@123456（PBKDF2-HMAC-SHA256 120000 迭代；上线前须改密）
INSERT INTO `admin_user` (`login_name`, `password_hash`, `display_name`, `role_id`, `status`, `failed_count`, `created_at`, `updated_at`)
VALUES ('admin', 'pbkdf2$120000$ABEiM0RVZneImaq7zN3u/w==$Q8eqSgeK8I3qmHjcYpV4j1DMhRqtZqexuH98ixu0Fm0=', '超级管理员',
        (SELECT id FROM `admin_role` WHERE `code` = 'SUPER_ADMIN'), 'ACTIVE', 0, NOW(3), NOW(3));