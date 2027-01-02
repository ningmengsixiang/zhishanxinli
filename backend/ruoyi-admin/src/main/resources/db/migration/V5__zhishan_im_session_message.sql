-- =====================================================================
-- V5__zhishan_im_session_message.sql
-- M3-IM（TK-022 ~ TK-025）：IM 会话与消息持久化补齐
--   · message.client_msg_id 字符串化（API 传 "c-123" 一类字符串）+ 唯一键 (session_id, client_msg_id) 保证重发幂等
--   · message_read：会话成员已读位点（唯一 session_id + user_id），用于未读数与「标记已读」
--   · 撤回审计：沿用 state_transition_log（entity_type='MESSAGE'，from_state='SENT'，to_state='RECALLED'）
-- 说明：DATA-001（1.0.0 冻结）已定义 message_read；message.client_msg_id 类型按 API 实际口径由 BIGINT 调整为 VARCHAR，
--       冻结文档不改，差异登记见 docs/execution/decisions.md DCF-007。
-- =====================================================================

ALTER TABLE `message`
  MODIFY COLUMN `client_msg_id` VARCHAR(128) NULL COMMENT '客户端消息 ID（重发幂等键）',
  ADD UNIQUE KEY `uq_message_client` (`session_id`, `client_msg_id`);

CREATE TABLE `message_read` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `session_id` BIGINT NOT NULL,
  `user_id` BIGINT NOT NULL,
  `last_read_seq` INT NOT NULL DEFAULT 0,
  `updated_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_message_read_session_user` (`session_id`, `user_id`),
  KEY `idx_message_read_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;