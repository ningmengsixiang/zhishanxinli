-- =====================================================================
-- V8__zhishan_listening.sql
-- M6 在线倾听（TK-032 ~ TK-035）：倾诉师服务包、派单记录、咨询师画像字段扩展
--   · listening_package：服务包（0 元公益包 price_cent=0 / is_welfare=1；status ON_SALE / OFF_SHELF）
--   · dispatch_record：派单记录 WAITING → ACCEPTED / FAILED_TIMEOUT / CANCELED；唯一活跃派单由生成列唯一键保障
--     （waiting_order_id = IF(status='WAITING', order_id, NULL)），timeout_at 供 dispatchTimeoutJob 扫描
--   · counselor 增加 age_range / education：PRD 4.4 倾诉列表卡片与详情展示「城市 / 年龄段 / 学历」与筛选，
--     DATA-001 counselor 未含该两列（S3 尚无写入入口，暂为 NULL，后续资料维护接口写入）
-- 说明：字段与 DATA-001 / SDD §3.2 / §4.2 / §9 对齐；created_at（dispatch_record）与 counselor 扩展列为新增列；
--       冻结文档不改，差异登记见 docs/execution/decisions.md DCF-010。
-- =====================================================================

ALTER TABLE `counselor`
  ADD COLUMN `age_range` VARCHAR(32) NULL COMMENT '年龄段（BELOW_18 / AGE_18_25 / AGE_26_35 / AGE_36_45 / AGE_46_55 / ABOVE_55）' AFTER `gender`,
  ADD COLUMN `education` VARCHAR(64) NULL COMMENT '学历' AFTER `age_range`;

CREATE TABLE `listening_package` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `counselor_id` BIGINT NOT NULL,
  `name` VARCHAR(64) NOT NULL COMMENT '服务包名称（如 公益倾诉 25 分钟 / 深度倾诉 25 分钟）',
  `price_cent` BIGINT NOT NULL DEFAULT 0 COMMENT '价格（分）；0 元公益包允许为 0',
  `duration_min` INT NOT NULL DEFAULT 0 COMMENT '时长（分钟，如 25）',
  `is_welfare` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否公益包',
  `status` VARCHAR(16) NOT NULL DEFAULT 'ON_SALE' COMMENT 'ON_SALE / OFF_SHELF',
  PRIMARY KEY (`id`),
  KEY `idx_listening_package_counselor_status` (`counselor_id`, `status`, `price_cent`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `dispatch_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_id` BIGINT NOT NULL COMMENT '倾听订单 ID',
  `counselor_id` BIGINT NOT NULL COMMENT '被派单倾听师 ID',
  `status` VARCHAR(32) NOT NULL COMMENT 'WAITING / ACCEPTED / FAILED_TIMEOUT / CANCELED',
  `timeout_at` DATETIME(3) NOT NULL COMMENT '接单截止时间',
  `accepted_at` DATETIME(3) NULL COMMENT '接单时间',
  `fail_reason` TEXT NULL COMMENT '失败原因（超时 TIMEOUT 等）',
  `created_at` DATETIME(3) NOT NULL COMMENT '派单时间',
  `waiting_order_id` BIGINT GENERATED ALWAYS AS (IF(`status` = 'WAITING', `order_id`, NULL)) STORED COMMENT '唯一活跃派单辅助列',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dispatch_waiting_order` (`waiting_order_id`),
  KEY `idx_dispatch_order_status` (`order_id`, `status`),
  KEY `idx_dispatch_counselor_status` (`counselor_id`, `status`, `id`),
  KEY `idx_dispatch_status_timeout` (`status`, `timeout_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;