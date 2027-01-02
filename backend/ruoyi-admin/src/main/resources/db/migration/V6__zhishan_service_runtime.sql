-- =====================================================================
-- V6__zhishan_service_runtime.sql
-- M4 在线服务运行时（TK-026 ~ TK-030）：RTC 通话记录、加时申请、咨询记录、剩余时长提醒标记
--   · conversation.remaining_notified：remainingNotifyJob 剩余 5 分钟提醒的会话级防重标记
--   · call_record：通话状态机 RINGING→ACCEPTED→ENDED / REJECTED / MISSED / CANCELED（SDD §4.3）
--   · extra_time_request：PENDING→ACCEPTED / REJECTED / EXPIRED / CANCELED
--   · counseling_record：咨询师提交的咨询记录（payload JSON）
-- 说明：字段与 DATA-001（1.0.0 冻结）对齐，补充 session_id/order_id 索引与 NOT NULL 约束，
--       conversation.remaining_notified 为新增列；冻结文档不改，差异登记见 docs/execution/decisions.md DCF-008。
-- =====================================================================

ALTER TABLE `conversation`
  ADD COLUMN `remaining_notified` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '剩余 5 分钟提醒已发（会话级防重）';

CREATE TABLE `call_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `session_id` BIGINT NOT NULL,
  `order_id` BIGINT NOT NULL,
  `initiator_id` BIGINT NOT NULL,
  `call_type` VARCHAR(16) NOT NULL COMMENT 'VOICE / VIDEO',
  `status` VARCHAR(32) NOT NULL COMMENT 'RINGING / ACCEPTED / REJECTED / MISSED / CANCELED / ENDED',
  `started_at` DATETIME(3) NOT NULL COMMENT '呼叫发起时间',
  `answered_at` DATETIME(3) NULL COMMENT '接听时间',
  `ended_at` DATETIME(3) NULL COMMENT '结束 / 拒绝 / 取消 / 超时时间',
  `duration_sec` VARCHAR(255) NULL COMMENT '呼叫时长（发起至结束秒数）',
  `billable_sec` VARCHAR(255) NULL COMMENT '计费时长（接通至挂断秒数，仅 ACCEPTED→ENDED 写入）',
  PRIMARY KEY (`id`),
  KEY `idx_call_session` (`session_id`, `id`),
  KEY `idx_call_order_status` (`order_id`, `status`),
  KEY `idx_call_ring` (`status`, `started_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `extra_time_request` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `session_id` BIGINT NOT NULL,
  `order_id` BIGINT NOT NULL,
  `initiator_id` BIGINT NOT NULL,
  `minutes` VARCHAR(16) NOT NULL COMMENT '15 / 30',
  `amount_cent` BIGINT NOT NULL DEFAULT 0 COMMENT '加时费用（分）',
  `status` VARCHAR(32) NOT NULL COMMENT 'PENDING / ACCEPTED / REJECTED / EXPIRED / CANCELED',
  `expires_at` DATETIME(3) NOT NULL COMMENT '响应截止时间',
  `responded_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_extra_session` (`session_id`, `status`),
  KEY `idx_extra_expire` (`status`, `expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `counseling_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_id` BIGINT NOT NULL,
  `appointment_id` BIGINT NULL,
  `counselor_id` BIGINT NOT NULL,
  `payload` JSON NULL,
  `submitted_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_record_order` (`order_id`),
  KEY `idx_record_appointment` (`order_id`, `appointment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;