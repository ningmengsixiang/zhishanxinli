-- 咨询师聊天设置（首次私聊回复 / 离线自动回复）与消息提醒细项（DCF-044）
ALTER TABLE counselor
  ADD COLUMN first_reply VARCHAR(500) NULL AFTER message_notify,
  ADD COLUMN offline_reply VARCHAR(500) NULL AFTER first_reply,
  ADD COLUMN notify_show_detail VARCHAR(16) NULL DEFAULT 'true' AFTER offline_reply,
  ADD COLUMN notify_visitor_remind VARCHAR(16) NULL DEFAULT 'true' AFTER notify_show_detail,
  ADD COLUMN notify_sound VARCHAR(16) NULL DEFAULT 'true' AFTER notify_visitor_remind,
  ADD COLUMN notify_vibrate VARCHAR(16) NULL DEFAULT 'true' AFTER notify_sound;
