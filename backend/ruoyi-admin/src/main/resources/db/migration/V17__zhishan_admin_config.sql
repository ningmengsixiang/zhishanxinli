-- M11-TK049 系统配置分组、草稿 / 发布 / 双人复核 / 版本 / 回滚 + 优惠券占位
-- 口径：PRD 6.9 / 6.12；SDD 3.2（config_item / config_version）、§9 关键配置默认值；API-ADMIN-28~29
-- 说明：DATA-001（1.0.0 冻结）无 config_item / config_version 运行期表，本迁移按 SDD 3.2 字段清单落地，差异见 DCF-023。

CREATE TABLE `config_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `config_key` VARCHAR(128) NOT NULL,
  `config_group` VARCHAR(32) NOT NULL,
  `config_name` VARCHAR(128) NOT NULL,
  `value` VARCHAR(1000) NOT NULL,
  `default_value` VARCHAR(1000) NOT NULL,
  `value_type` VARCHAR(16) NOT NULL DEFAULT 'STRING',
  `need_review` TINYINT(1) NOT NULL DEFAULT 0,
  `scope` VARCHAR(128) NOT NULL DEFAULT '全局',
  `current_version` INT NOT NULL DEFAULT 1,
  `updated_by` BIGINT NULL,
  `updated_by_name` VARCHAR(128) NULL,
  `published_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL,
  `updated_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_config_item_key` (`config_key`),
  KEY `idx_config_item_group` (`config_group`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `config_version` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `config_key` VARCHAR(128) NOT NULL,
  `version_no` INT NOT NULL,
  `value` VARCHAR(1000) NOT NULL,
  `status` VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  `approval_status` VARCHAR(24) NOT NULL DEFAULT 'NONE',
  `submitted_by` BIGINT NULL,
  `submitted_by_name` VARCHAR(128) NULL,
  `submitted_at` DATETIME(3) NULL,
  `reviewed_by` BIGINT NULL,
  `reviewed_by_name` VARCHAR(128) NULL,
  `reviewed_at` DATETIME(3) NULL,
  `review_note` VARCHAR(500) NULL,
  `published_by` BIGINT NULL,
  `published_by_name` VARCHAR(128) NULL,
  `published_at` DATETIME(3) NULL,
  `change_reason` VARCHAR(500) NULL,
  `rollback_from_version` INT NULL,
  `created_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_config_version_no` (`config_key`, `version_no`),
  KEY `idx_config_version_status` (`config_key`, `status`),
  KEY `idx_config_version_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 按 PRD 6.9 分组（交易 / 服务计时 / 消息 / 派单 / 评价 / 结算与提现 / 留存与内容审核 / 营销占位 / 管理后台）
-- 与 SDD §9 默认值表覆盖：超时、开关、阈值；need_review=1 表示涉及资金 / 计时 / 留存 / 审核开关（发布需风控合规复核）。
INSERT INTO `config_item`
  (`config_key`, `config_group`, `config_name`, `value`, `default_value`, `value_type`, `need_review`, `scope`,
   `current_version`, `updated_by`, `updated_by_name`, `published_at`, `created_at`, `updated_at`)
VALUES
  ('consult.pay_timeout_minutes', 'trade', '待付款支付有效期（分钟）', '15', '15', 'INT', 0, '新创建订单', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('consult.confirm_timeout_hours', 'trade', '待确认超时自动退款（小时）', '24', '24', 'INT', 1, '新创建订单', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('order.cancel_free_hours', 'trade', '免费取消提前时长（小时）', '24', '24', 'INT', 1, '新创建订单', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('admin.refund.dual_review_cent', 'trade', '大额退款双人复核阈值（分）', '50000', '50000', 'INT', 1, '退款申请', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('admin.refund.dual_review_ratio', 'trade', '大额退款双人复核比例', '0.5', '0.5', 'STRING', 1, '退款申请', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('service.grace_seconds', 'service', '到时结束宽限（秒）', '5', '5', 'INT', 0, '服务计时', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('call.ring_timeout_seconds', 'service', '通话无人接听超时（秒）', '60', '60', 'INT', 0, '服务计时', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('extra_time.response_timeout_seconds', 'service', '加时响应超时（秒）', '120', '120', 'INT', 0, '服务计时', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('extra_time.supported_minutes', 'service', '可选加时时长（分钟）', '[15,30]', '[15,30]', 'JSON', 1, '服务计时', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('extra_time.price_per_15min_cent', 'service', '加时单价（分/15分钟）', '1500', '1500', 'INT', 1, '服务计时', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('message.recall_minutes', 'message', '消息可撤回时长（分钟）', '2', '2', 'INT', 0, '消息', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('dispatch.timeout_seconds', 'dispatch', '派单等待接单超时（秒）', '60', '60', 'INT', 0, '派单', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('evaluation.period_days', 'evaluation', '评价期（天）', '7', '7', 'INT', 0, '评价', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('withdrawal.min_amount_cent', 'settlement', '最低提现金额（分）', '1000', '1000', 'INT', 1, '结算与提现', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('withdrawal.second_review_threshold_cent', 'settlement', '大额提现双人复核阈值（分）', '50000', '50000', 'INT', 1, '结算与提现', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('refund.second_review_threshold_cent', 'settlement', '退款二次复核阈值（分）', '50000', '50000', 'INT', 1, '退款申请', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('admin.export.max_rows', 'settlement', '单次导出上限（行）', '10000', '10000', 'INT', 1, '结算与提现', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('retention.months', 'retention', '会话与通话最低留存月数', '6', '6', 'INT', 1, '留存与内容审核', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('admin.audit.retention_months', 'retention', '审计日志留存月数', '12', '12', 'INT', 1, '留存与内容审核', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('access.expire_hours', 'retention', '调阅授权最长有效期（小时）', '24', '24', 'INT', 1, '留存与内容审核', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('moderation.text', 'retention', '文本敏感词过滤开关', 'true', 'true', 'BOOL', 1, '留存与内容审核', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('moderation.image_ocr', 'retention', '图片审核开关', 'false', 'false', 'BOOL', 1, '留存与内容审核', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('moderation.voice_asr', 'retention', '语音审核开关', 'false', 'false', 'BOOL', 1, '留存与内容审核', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('promotion.enabled', 'promotion', '优惠券 / 红包功能开关（占位）', 'false', 'false', 'BOOL', 1, '营销（占位，不参与本期结算）', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('admin.login.max_failures', 'admin', '登录失败锁定阈值', '5', '5', 'INT', 0, '管理后台', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('admin.login.lock_minutes', 'admin', '登录锁定分钟数', '15', '15', 'INT', 0, '管理后台', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('admin.idle_timeout_minutes', 'admin', '运营后台空闲退出（分钟）', '30', '30', 'INT', 0, '管理后台', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3)),
  ('admin.config.dual_review', 'admin', '系统配置发布双人复核开关', 'true', 'true', 'BOOL', 1, '管理后台', 1, 1, '系统初始化', NOW(3), NOW(3), NOW(3));

-- 每个默认配置生成 V1 已发布基线版本（历史版本永久保留）
INSERT INTO `config_version`
  (`config_key`, `version_no`, `value`, `status`, `approval_status`,
   `submitted_by`, `submitted_by_name`, `submitted_at`,
   `reviewed_by`, `reviewed_by_name`, `reviewed_at`,
   `published_by`, `published_by_name`, `published_at`, `change_reason`, `created_at`)
SELECT `config_key`, 1, `value`, 'PUBLISHED', 'APPROVED',
       1, '系统初始化', NOW(3),
       1, '系统初始化', NOW(3),
       1, '系统初始化', NOW(3), '系统初始化默认配置', NOW(3)
FROM `config_item`;

-- 风控合规：可查看配置、可复核配置发布（不可修改配置值，不授予 CONFIG_WRITE / CONFIG_PUBLISH）
UPDATE `admin_role`
SET `permissions` = JSON_ARRAY_APPEND(`permissions`, '$', 'CONFIG_READ'),
    `updated_at` = NOW(3)
WHERE `code` = 'RISK' AND NOT JSON_CONTAINS(`permissions`, '"CONFIG_READ"');

UPDATE `admin_role`
SET `permissions` = JSON_ARRAY_APPEND(`permissions`, '$', 'CONFIG_REVIEW'),
    `updated_at` = NOW(3)
WHERE `code` = 'RISK' AND NOT JSON_CONTAINS(`permissions`, '"CONFIG_REVIEW"');