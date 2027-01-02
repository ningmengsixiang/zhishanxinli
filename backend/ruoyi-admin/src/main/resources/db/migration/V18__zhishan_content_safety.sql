-- M11-TK055 内容安全与消息留存：内容安全事件（危机干预 / 站外导流 / 敏感词），供人工复核。
-- 口径：PRD 7.8 / 8.6、BDD-001-f-im-03（SC-041 / SC-042）、TC-041 / TC-042、API-SESSION-13。
-- 说明：DATA-001（1.0.0 冻结）无本表，本迁移为运行期补充，差异见 DCF-029；仅新增表，不改既有表结构。

CREATE TABLE `content_safety_event` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `session_id` BIGINT NOT NULL,
  `message_id` BIGINT NULL,
  `order_id` BIGINT NULL,
  `sender_id` BIGINT NULL,
  `sender_role` VARCHAR(16) NULL,
  `target_user_id` BIGINT NULL,
  `event_type` VARCHAR(16) NOT NULL,
  `rule_code` VARCHAR(64) NOT NULL,
  `matched_text` VARCHAR(128) NULL,
  `action` VARCHAR(24) NOT NULL,
  `content_excerpt` VARCHAR(255) NULL,
  `detail` TEXT NULL,
  `status` VARCHAR(16) NOT NULL DEFAULT 'OPEN',
  `reviewed_by` BIGINT NULL,
  `reviewed_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_safety_session_type` (`session_id`, `event_type`, `id`),
  KEY `idx_safety_status_created` (`status`, `created_at`),
  KEY `idx_safety_message` (`message_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;