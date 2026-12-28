-- =====================================================================
-- V7__zhishan_evaluation.sql
-- M5 评价（TK-031）：evaluation 表（评价提交 / 咨询师回复一次 / 评价列表 / 评价期到期自动完成）
--   · evaluation：order_id 唯一（一单一评）；rating 1–5；tags JSON 数组；content ≤500 字；anonymous；
--     reply_content / replied_at（仅一次回复）；created_at
--   · service_order 增索引 (status, updated_at)：evaluationTimeoutJob 按进入待评价时间（updated_at）扫描到期订单
-- 说明：字段与 DATA-001 / SDD §3.2 对齐；DATA-001 中 rating 为 VARCHAR(255)、本迁移按 SDD「rating 1–5」用 TINYINT
--       并补 NOT NULL / 唯一键 / 索引；冻结文档不改，差异登记见 docs/execution/decisions.md DCF-009。
-- =====================================================================

CREATE TABLE `evaluation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_id` BIGINT NOT NULL COMMENT '订单 ID（一单一评）',
  `user_id` BIGINT NOT NULL COMMENT '评价用户 ID',
  `counselor_id` BIGINT NOT NULL COMMENT '被评价咨询师 ID',
  `rating` TINYINT NOT NULL COMMENT '星级评分 1-5',
  `tags` JSON NULL COMMENT '满意度标签（字符串数组）',
  `content` TEXT NULL COMMENT '文字评价（≤500 字）',
  `anonymous` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否匿名',
  `reply_content` TEXT NULL COMMENT '咨询师回复（≤500 字，仅一次）',
  `replied_at` DATETIME(3) NULL COMMENT '回复时间',
  `created_at` DATETIME(3) NOT NULL COMMENT '评价时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_evaluation_order` (`order_id`),
  KEY `idx_evaluation_counselor_created` (`counselor_id`, `created_at`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `service_order`
  ADD KEY `idx_service_order_status_updated` (`status`, `updated_at`);