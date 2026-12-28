-- =====================================================================
-- V16__zhishan_admin_finance_export.sql
-- M11-TK048 提现审核、财务对账与受控导出（API-ADMIN-24~27）
-- 口径来源：API-001（API-ADMIN-24/25/26/27）+ PRD 6.8 / 6.12 / 6.13 + SDD §3.2 / §5.4 / §9
-- 说明：DATA-001（1.0.0 冻结）的 reconciliation_batch / reconciliation_diff 为草稿列类型，
--       本迁移按 SDD §3.2 调整为运行期强类型并补充批次金额/时间列；export_task 为受控导出任务表
--       （DATA-001/SDD 未建模）。冻结文档不改，差异见 DCF-022。
-- =====================================================================

-- 1. reconciliation_batch：对账批次（按渠道 + 业务日 + 周期类型唯一；本地账 vs 渠道账单）
CREATE TABLE `reconciliation_batch` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `batch_no` VARCHAR(40) NULL,
  `channel` VARCHAR(16) NOT NULL,
  `biz_date` DATE NOT NULL,
  `period_type` VARCHAR(8) NOT NULL DEFAULT 'DAY',
  `total_count` INT NOT NULL DEFAULT 0,
  `total_amount_cent` BIGINT NOT NULL DEFAULT 0,
  `local_amount_cent` BIGINT NOT NULL DEFAULT 0,
  `channel_amount_cent` BIGINT NOT NULL DEFAULT 0,
  `diff_count` INT NOT NULL DEFAULT 0,
  `status` VARCHAR(16) NOT NULL DEFAULT 'MATCHED',
  `created_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_recon_batch_no` (`batch_no`),
  UNIQUE KEY `uk_recon_batch_key` (`channel`, `biz_date`, `period_type`),
  KEY `idx_recon_batch_date` (`biz_date`, `channel`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 2. reconciliation_diff：对账差异（按批次；diff_type ∈ MISSING_IN_CHANNEL / EXTRA_IN_CHANNEL / AMOUNT_MISMATCH）
CREATE TABLE `reconciliation_diff` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `batch_id` BIGINT NOT NULL,
  `ref_type` VARCHAR(16) NOT NULL,
  `ref_no` VARCHAR(64) NOT NULL,
  `expected_amount_cent` BIGINT NOT NULL DEFAULT 0,
  `actual_amount_cent` BIGINT NOT NULL DEFAULT 0,
  `diff_type` VARCHAR(32) NOT NULL,
  `status` VARCHAR(16) NOT NULL DEFAULT 'OPEN',
  `created_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_recon_diff_batch` (`batch_id`),
  KEY `idx_recon_diff_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 3. export_task：受控导出任务（带操作人/时间/原因水印；不存会话原文；内容随任务落库便于审计追溯）
CREATE TABLE `export_task` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `task_no` VARCHAR(40) NULL,
  `report_type` VARCHAR(32) NOT NULL,
  `filters` JSON NULL,
  `reason` VARCHAR(500) NOT NULL,
  `requested_by` BIGINT NOT NULL,
  `requested_by_name` VARCHAR(128) NOT NULL,
  `status` VARCHAR(16) NOT NULL DEFAULT 'COMPLETED',
  `file_name` VARCHAR(128) NOT NULL,
  `row_count` INT NOT NULL DEFAULT 0,
  `truncated` TINYINT(1) NOT NULL DEFAULT 0,
  `watermark` VARCHAR(200) NOT NULL,
  `content` MEDIUMTEXT NULL,
  `created_at` DATETIME(3) NOT NULL,
  `finished_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_export_task_no` (`task_no`),
  KEY `idx_export_task_requested` (`requested_by`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 4. 风控按 PRD 6.13 可查看提现银行卡（脱敏：开户行 + 卡号后 4 位）
UPDATE `admin_role`
SET `permissions` = JSON_ARRAY_APPEND(`permissions`, '$', 'WITHDRAWAL_READ'),
    `updated_at` = NOW(3)
WHERE `code` = 'RISK' AND NOT JSON_CONTAINS(`permissions`, '"WITHDRAWAL_READ"');