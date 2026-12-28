-- V10：通知中心与推送 / 确认短信事件占位（M8 · TK-038）
-- 1) outbox_event：通知/推送/短信统一事件出口（DATA-001 outbox_event；event_id 采用字符串 UUID 幂等键，DCF-012）
-- 2) notification：补充 (user_id, user_type, created_at, id) 列表查询索引
CREATE TABLE IF NOT EXISTS `outbox_event` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `event_id` VARCHAR(64) NOT NULL,
  `event_type` VARCHAR(64) NOT NULL,
  `aggregate_type` VARCHAR(64) NULL,
  `aggregate_id` BIGINT NULL,
  `payload` TEXT NULL,
  `status` VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  `retry_count` INT NOT NULL DEFAULT 0,
  `next_retry_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_outbox_event_event_id` (`event_id`),
  KEY `idx_outbox_event_status_next` (`status`, `next_retry_at`, `id`),
  KEY `idx_outbox_event_aggregate` (`aggregate_type`, `aggregate_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE `notification`
  ADD KEY `idx_notification_user_created` (`user_id`, `user_type`, `created_at`, `id`);
