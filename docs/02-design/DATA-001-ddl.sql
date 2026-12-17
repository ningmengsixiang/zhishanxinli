-- DATA-001 类型化 DDL（WP-2 机械初稿，未经人类评审）
-- 来源：DATA-001-schema.json 48 表 490 字段；类型由字段名启发式推导；不得当作终审 DDL
-- dialect: MySQL 8 / InnoDB / utf8mb4
SET NAMES utf8mb4;

CREATE TABLE `user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `phone_cipher` VARCHAR(255) NULL,
  `phone_hash` VARCHAR(255) NULL,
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
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `user_login_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NULL,
  `phone_hash` VARCHAR(255) NULL,
  `login_type` VARCHAR(255) NULL,
  `ip` VARCHAR(255) NULL,
  `ua` VARCHAR(255) NULL,
  `result` TEXT NULL,
  `reason` TEXT NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `consent_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NULL,
  `doc_type` VARCHAR(255) NULL,
  `version` INT NOT NULL DEFAULT 0,
  `agreed_at` DATETIME(3) NULL,
  `ip` VARCHAR(255) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `counselor_cert` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NULL,
  `type` VARCHAR(255) NULL,
  `status` VARCHAR(255) NULL,
  `payload` JSON NULL,
  `reject_reason` TEXT NULL,
  `submitted_at` DATETIME(3) NULL,
  `approved_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `counselor_profile_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NULL,
  `category` VARCHAR(255) NULL,
  `payload` JSON NULL,
  `audit_status` VARCHAR(255) NULL,
  `sort` INT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `counselor_special_rule` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NULL,
  `rule_type` VARCHAR(255) NULL,
  `title` VARCHAR(255) NULL,
  `content` TEXT NULL,
  `enabled` TINYINT(1) NOT NULL DEFAULT 0,
  `min_sessions` VARCHAR(255) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `listening_package` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NULL,
  `name` VARCHAR(255) NULL,
  `price_cent` BIGINT NOT NULL DEFAULT 0,
  `duration_min` INT NOT NULL DEFAULT 0,
  `is_welfare` TINYINT(1) NOT NULL DEFAULT 0,
  `status` VARCHAR(255) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `order_snapshot` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_id` BIGINT NULL,
  `product_name` VARCHAR(255) NULL,
  `price_cent` BIGINT NOT NULL DEFAULT 0,
  `duration_min` INT NOT NULL DEFAULT 0,
  `modes` JSON NULL,
  `commission_rate_bp` INT NOT NULL DEFAULT 0,
  `refund_rule` VARCHAR(255) NULL,
  `special_rules` VARCHAR(255) NULL,
  `appointment_json` JSON NULL,
  `sha256` VARCHAR(255) NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `order_appointment` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_id` BIGINT NULL,
  `seq` INT NOT NULL DEFAULT 0,
  `slot_id` BIGINT NULL,
  `start_at` DATETIME(3) NULL,
  `end_at` DATETIME(3) NULL,
  `status` VARCHAR(255) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `payment_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `payment_no` VARCHAR(255) NULL,
  `order_id` BIGINT NULL,
  `channel` VARCHAR(64) NULL,
  `amount_cent` BIGINT NOT NULL DEFAULT 0,
  `status` VARCHAR(255) NULL,
  `channel_trade_no` VARCHAR(255) NULL,
  `paid_at` DATETIME(3) NULL,
  `idempotency_key` VARCHAR(255) NULL,
  PRIMARY KEY (`id`)
,
  UNIQUE KEY `uq_payment_idem` (`idempotency_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `payment_callback_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `channel` VARCHAR(64) NULL,
  `callback_no` VARCHAR(255) NULL,
  `payload` JSON NULL,
  `verify_result` VARCHAR(255) NULL,
  `process_result` VARCHAR(255) NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)
,
  UNIQUE KEY `uq_callback` (`channel`,`callback_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `refund_order` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `refund_no` VARCHAR(255) NULL,
  `order_id` BIGINT NULL,
  `payment_id` BIGINT NULL,
  `amount_cent` BIGINT NOT NULL DEFAULT 0,
  `refund_type` VARCHAR(255) NULL,
  `responsibility` VARCHAR(255) NULL,
  `reason_code` TEXT NULL,
  `reason_text` TEXT NULL,
  `status` VARCHAR(255) NULL,
  `review_stage` VARCHAR(255) NULL,
  `need_second_review` TINYINT(1) NOT NULL DEFAULT 0,
  `first_reviewer_id` BIGINT NULL,
  `second_reviewer_id` BIGINT NULL,
  `channel_refund_no` VARCHAR(255) NULL,
  `snapshot` JSON NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `dispatch_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_id` BIGINT NULL,
  `counselor_id` BIGINT NULL,
  `status` VARCHAR(255) NULL,
  `timeout_at` DATETIME(3) NULL,
  `accepted_at` DATETIME(3) NULL,
  `fail_reason` TEXT NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `conversation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `type` VARCHAR(255) NULL,
  `order_id` BIGINT NULL,
  `user_id` BIGINT NULL,
  `counselor_id` BIGINT NULL,
  `status` VARCHAR(255) NULL,
  `read_only` TINYINT(1) NOT NULL DEFAULT 0,
  `started_at` DATETIME(3) NULL,
  `ended_at` DATETIME(3) NULL,
  `end_reason` VARCHAR(255) NULL,
  `base_duration_sec` VARCHAR(255) NULL,
  `extra_duration_sec` VARCHAR(255) NULL,
  `version` INT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `message` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `session_id` BIGINT NULL,
  `seq` INT NOT NULL DEFAULT 0,
  `sender_id` BIGINT NULL,
  `sender_role` VARCHAR(255) NULL,
  `type` VARCHAR(255) NULL,
  `content` TEXT NULL,
  `client_msg_id` BIGINT NULL,
  `created_at` DATETIME(3) NULL,
  `recalled_at` DATETIME(3) NULL,
  `risk_flag` VARCHAR(255) NULL,
  PRIMARY KEY (`id`)
,
  UNIQUE KEY `uq_session_seq` (`session_id`,`seq`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `message_read` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `session_id` BIGINT NULL,
  `user_id` BIGINT NULL,
  `last_read_seq` VARCHAR(255) NULL,
  `updated_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `call_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `session_id` BIGINT NULL,
  `order_id` BIGINT NULL,
  `initiator_id` BIGINT NULL,
  `call_type` VARCHAR(255) NULL,
  `status` VARCHAR(255) NULL,
  `started_at` DATETIME(3) NULL,
  `answered_at` DATETIME(3) NULL,
  `ended_at` DATETIME(3) NULL,
  `duration_sec` VARCHAR(255) NULL,
  `billable_sec` VARCHAR(255) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `extra_time_request` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `session_id` BIGINT NULL,
  `order_id` BIGINT NULL,
  `initiator_id` BIGINT NULL,
  `minutes` VARCHAR(255) NULL,
  `amount_cent` BIGINT NOT NULL DEFAULT 0,
  `status` VARCHAR(255) NULL,
  `expires_at` DATETIME(3) NULL,
  `responded_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `counseling_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_id` BIGINT NULL,
  `appointment_id` BIGINT NULL,
  `counselor_id` BIGINT NULL,
  `payload` JSON NULL,
  `submitted_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `evaluation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_id` BIGINT NULL,
  `user_id` BIGINT NULL,
  `counselor_id` BIGINT NULL,
  `rating` VARCHAR(255) NULL,
  `tags` JSON NULL,
  `content` TEXT NULL,
  `anonymous` TINYINT(1) NOT NULL DEFAULT 0,
  `reply_content` TEXT NULL,
  `replied_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `content_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `type` VARCHAR(255) NULL,
  `title` VARCHAR(255) NULL,
  `summary` TEXT NULL,
  `cover_url` VARCHAR(1024) NULL,
  `body_url` TEXT NULL,
  `duration_min` INT NOT NULL DEFAULT 0,
  `category` VARCHAR(255) NULL,
  `status` VARCHAR(255) NULL,
  `sort` INT NOT NULL DEFAULT 0,
  `published_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `home_slot` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `slot_code` VARCHAR(255) NULL,
  `title` VARCHAR(255) NULL,
  `image_url` VARCHAR(1024) NULL,
  `link_type` VARCHAR(255) NULL,
  `link_value` VARCHAR(255) NULL,
  `start_at` DATETIME(3) NULL,
  `end_at` DATETIME(3) NULL,
  `status` VARCHAR(255) NULL,
  `sort` INT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `assessment_definition` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `title` VARCHAR(255) NULL,
  `description` TEXT NULL,
  `price_cent` BIGINT NOT NULL DEFAULT 0,
  `question_count` VARCHAR(255) NULL,
  `status` VARCHAR(255) NULL,
  `disclaimer` VARCHAR(255) NULL,
  `result_template` JSON NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `assessment_question` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `assessment_id` BIGINT NULL,
  `seq` INT NOT NULL DEFAULT 0,
  `type` VARCHAR(255) NULL,
  `title` VARCHAR(255) NULL,
  `options` JSON NULL,
  `score_rule` VARCHAR(255) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `assessment_order` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_id` BIGINT NULL,
  `user_id` BIGINT NULL,
  `assessment_id` BIGINT NULL,
  `status` VARCHAR(255) NULL,
  `answers` JSON NULL,
  `report` JSON NULL,
  `paid_at` DATETIME(3) NULL,
  `submitted_at` DATETIME(3) NULL,
  `progress` VARCHAR(255) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `wallet_account` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NULL,
  `platform_balance_cent` BIGINT NOT NULL DEFAULT 0,
  `wechat_balance_cent` BIGINT NOT NULL DEFAULT 0,
  `frozen_cent` BIGINT NOT NULL DEFAULT 0,
  `version` INT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `wallet_transaction` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `account_id` BIGINT NULL,
  `biz_type` VARCHAR(255) NULL,
  `balance_type` VARCHAR(255) NULL,
  `amount_cent` BIGINT NOT NULL DEFAULT 0,
  `balance_after_cent` BIGINT NOT NULL DEFAULT 0,
  `order_id` BIGINT NULL,
  `idempotency_key` VARCHAR(255) NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)
,
  UNIQUE KEY `uq_wallet_idem` (`idempotency_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `withdrawal` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NULL,
  `account_id` BIGINT NULL,
  `amount_cent` BIGINT NOT NULL DEFAULT 0,
  `fee_cent` BIGINT NOT NULL DEFAULT 0,
  `actual_amount_cent` BIGINT NOT NULL DEFAULT 0,
  `bank_info` JSON NULL,
  `status` VARCHAR(255) NULL,
  `review_stage` VARCHAR(255) NULL,
  `need_second_review` TINYINT(1) NOT NULL DEFAULT 0,
  `first_reviewer_id` BIGINT NULL,
  `second_reviewer_id` BIGINT NULL,
  `reject_reason` TEXT NULL,
  `channel_txn_no` VARCHAR(255) NULL,
  `created_at` DATETIME(3) NULL,
  `reviewed_at` DATETIME(3) NULL,
  `paid_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `bank_card` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NULL,
  `bank_name` VARCHAR(255) NULL,
  `branch_name` VARCHAR(255) NULL,
  `account_name_cipher` VARCHAR(255) NULL,
  `card_no_cipher` VARCHAR(255) NULL,
  `card_no_tail` VARCHAR(255) NULL,
  `is_default` TINYINT(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `reconciliation_batch` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `batch_no` VARCHAR(255) NULL,
  `channel` VARCHAR(64) NULL,
  `biz_date` VARCHAR(255) NULL,
  `total_count` VARCHAR(255) NULL,
  `total_amount_cent` BIGINT NOT NULL DEFAULT 0,
  `diff_count` VARCHAR(255) NULL,
  `status` VARCHAR(255) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `reconciliation_diff` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `batch_id` BIGINT NULL,
  `ref_type` VARCHAR(255) NULL,
  `ref_no` VARCHAR(255) NULL,
  `expected_amount_cent` BIGINT NOT NULL DEFAULT 0,
  `actual_amount_cent` BIGINT NOT NULL DEFAULT 0,
  `diff_type` VARCHAR(255) NULL,
  `status` VARCHAR(255) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `review_task` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `task_no` VARCHAR(255) NULL,
  `biz_type` VARCHAR(255) NULL,
  `biz_id` BIGINT NULL,
  `submitter_id` BIGINT NULL,
  `status` VARCHAR(255) NULL,
  `assignee_admin_id` BIGINT NULL,
  `reason_code` TEXT NULL,
  `reason_text` TEXT NULL,
  `snapshot` JSON NULL,
  `reviewed_at` DATETIME(3) NULL,
  `version` INT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `review_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `task_id` BIGINT NULL,
  `action` VARCHAR(255) NULL,
  `admin_id` BIGINT NULL,
  `reason_code` TEXT NULL,
  `reason_text` TEXT NULL,
  `before_snapshot` JSON NULL,
  `after_snapshot` JSON NULL,
  `trace_id` BIGINT NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `complaint_ticket` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `ticket_no` VARCHAR(255) NULL,
  `user_id` BIGINT NULL,
  `source_type` VARCHAR(255) NULL,
  `order_id` BIGINT NULL,
  `session_id` BIGINT NULL,
  `type` VARCHAR(255) NULL,
  `title` VARCHAR(255) NULL,
  `content` TEXT NULL,
  `attachments` JSON NULL,
  `status` VARCHAR(255) NULL,
  `handler_admin_id` BIGINT NULL,
  `conclusion` TEXT NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `ticket_event` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `ticket_id` BIGINT NULL,
  `action` VARCHAR(255) NULL,
  `operator_type` VARCHAR(255) NULL,
  `operator_id` BIGINT NULL,
  `content` TEXT NULL,
  `attachments` JSON NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `conversation_access_request` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `request_no` VARCHAR(255) NULL,
  `ticket_id` BIGINT NULL,
  `order_id` BIGINT NULL,
  `session_id` BIGINT NULL,
  `applicant_id` BIGINT NULL,
  `reason` TEXT NULL,
  `scope` VARCHAR(255) NULL,
  `status` VARCHAR(255) NULL,
  `approver_id` BIGINT NULL,
  `approved_at` DATETIME(3) NULL,
  `expires_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `conversation_access_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `request_id` BIGINT NULL,
  `admin_id` BIGINT NULL,
  `session_id` BIGINT NULL,
  `action` VARCHAR(255) NULL,
  `viewed_seq_from` VARCHAR(255) NULL,
  `viewed_seq_to` VARCHAR(255) NULL,
  `ip` VARCHAR(255) NULL,
  `ua` VARCHAR(255) NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `config_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `config_key` VARCHAR(255) NULL,
  `config_group` VARCHAR(255) NULL,
  `config_name` VARCHAR(255) NULL,
  `value` VARCHAR(255) NULL,
  `value_type` VARCHAR(255) NULL,
  `need_review` VARCHAR(255) NULL,
  `current_version` VARCHAR(255) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `config_version` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `config_key` VARCHAR(255) NULL,
  `version_no` VARCHAR(255) NULL,
  `value` VARCHAR(255) NULL,
  `status` VARCHAR(255) NULL,
  `approval_status` VARCHAR(255) NULL,
  `submitted_by` VARCHAR(255) NULL,
  `reviewed_by` VARCHAR(255) NULL,
  `published_by` VARCHAR(255) NULL,
  `published_at` DATETIME(3) NULL,
  `change_reason` VARCHAR(255) NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `admin_audit_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `admin_id` BIGINT NULL,
  `admin_name` VARCHAR(255) NULL,
  `role_codes` VARCHAR(255) NULL,
  `module` VARCHAR(255) NULL,
  `action` VARCHAR(255) NULL,
  `biz_type` VARCHAR(255) NULL,
  `biz_id` BIGINT NULL,
  `reason_code` TEXT NULL,
  `reason_text` TEXT NULL,
  `before_data` VARCHAR(255) NULL,
  `after_data` VARCHAR(255) NULL,
  `ip` VARCHAR(255) NULL,
  `ua` VARCHAR(255) NULL,
  `trace_id` BIGINT NULL,
  `result` TEXT NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `notification` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NULL,
  `user_type` VARCHAR(255) NULL,
  `type` VARCHAR(255) NULL,
  `title` VARCHAR(255) NULL,
  `body` TEXT NULL,
  `ref_type` VARCHAR(255) NULL,
  `ref_id` BIGINT NULL,
  `read_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `file_object` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `object_key` VARCHAR(255) NULL,
  `mime` VARCHAR(255) NULL,
  `size` INT NOT NULL DEFAULT 0,
  `sha256` VARCHAR(255) NULL,
  `uploader_type` VARCHAR(255) NULL,
  `uploader_id` BIGINT NULL,
  `biz_type` VARCHAR(255) NULL,
  `biz_id` BIGINT NULL,
  `private_flag` VARCHAR(255) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `outbox_event` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `event_id` BIGINT NULL,
  `event_type` VARCHAR(255) NULL,
  `aggregate_type` VARCHAR(255) NULL,
  `aggregate_id` BIGINT NULL,
  `payload` JSON NULL,
  `status` VARCHAR(255) NULL,
  `retry_count` INT NOT NULL DEFAULT 0,
  `next_retry_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

