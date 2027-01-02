-- =====================================================================
-- V9__zhishan_wallet.sql
-- M7 钱包与结算（TK-036 / TK-037）持久化
-- 口径来源：API-001（API-WALLET-01..04、API-ADMIN-24/25）
--           + PRD 5.12 / 8.3 + SDD §3.2 / §5.4 / §7 / §9 + TC-055/056/057
-- 说明：DATA-001（1.0.0 冻结）未覆盖的运行期字段（withdraw_no / balance_type /
--       idempotency_key / 时间戳等）以本迁移为实库事实源；冻结文档不改，差异见 DCF-011。
-- =====================================================================

-- 1. wallet_account：咨询师钱包账户（平台余额 + 微信收付通余额 + 冻结金额，version 乐观锁）
CREATE TABLE `wallet_account` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NOT NULL,
  `platform_balance_cent` BIGINT NOT NULL DEFAULT 0,
  `wechat_balance_cent` BIGINT NOT NULL DEFAULT 0,
  `frozen_cent` BIGINT NOT NULL DEFAULT 0,
  `version` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME(3) NULL,
  `updated_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_wallet_account_counselor` (`counselor_id`),
  CONSTRAINT `chk_wallet_platform_nonneg` CHECK (`platform_balance_cent` >= 0),
  CONSTRAINT `chk_wallet_wechat_nonneg` CHECK (`wechat_balance_cent` >= 0),
  CONSTRAINT `chk_wallet_frozen_nonneg` CHECK (`frozen_cent` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 2. wallet_transaction：钱包流水（只追加；idempotency_key 唯一幂等；金额带符号，入账为正、提现冻结为负）
CREATE TABLE `wallet_transaction` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `account_id` BIGINT NOT NULL,
  `counselor_id` BIGINT NOT NULL,
  `biz_type` VARCHAR(32) NOT NULL,
  `balance_type` VARCHAR(16) NOT NULL,
  `amount_cent` BIGINT NOT NULL,
  `balance_after_cent` BIGINT NOT NULL,
  `order_id` BIGINT NULL,
  `withdrawal_id` BIGINT NULL,
  `remark` VARCHAR(255) NULL,
  `idempotency_key` VARCHAR(128) NOT NULL,
  `created_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_wallet_tx_idem` (`idempotency_key`),
  KEY `idx_wallet_tx_account_created` (`account_id`, `created_at`, `id`),
  KEY `idx_wallet_tx_order` (`order_id`),
  KEY `idx_wallet_tx_withdrawal` (`withdrawal_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 3. withdrawal：提现单（申请冻结 → 审核 / 复核 → 放款 / 驳回）
CREATE TABLE `withdrawal` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `withdraw_no` VARCHAR(40) NULL,
  `counselor_id` BIGINT NOT NULL,
  `account_id` BIGINT NOT NULL,
  `balance_type` VARCHAR(16) NOT NULL DEFAULT 'PLATFORM',
  `amount_cent` BIGINT NOT NULL,
  `fee_cent` BIGINT NOT NULL DEFAULT 0,
  `actual_amount_cent` BIGINT NOT NULL,
  `bank_info` JSON NOT NULL,
  `status` VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  `review_stage` VARCHAR(16) NOT NULL DEFAULT 'FIRST',
  `need_second_review` TINYINT(1) NOT NULL DEFAULT 0,
  `first_reviewer_id` BIGINT NULL,
  `second_reviewer_id` BIGINT NULL,
  `reject_reason` VARCHAR(500) NULL,
  `channel_txn_no` VARCHAR(64) NULL,
  `idempotency_key` VARCHAR(128) NULL,
  `created_at` DATETIME(3) NOT NULL,
  `reviewed_at` DATETIME(3) NULL,
  `paid_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_withdrawal_no` (`withdraw_no`),
  UNIQUE KEY `uk_withdrawal_idem` (`idempotency_key`),
  KEY `idx_withdrawal_counselor_created` (`counselor_id`, `created_at`, `id`),
  KEY `idx_withdrawal_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
