-- =====================================================================
-- V11__zhishan_assessment.sql
-- M9 在线测评（TK-039）持久化
-- 口径来源：API-001（API-ASSESS-01 / API-ASSESS-02 / API-ASSESS-03）
--           + PRD 4.5 / PDD 5.5 / SDD §3.2 / §7 + TC-031 / TC-032 / TC-033
-- 说明：DATA-001（1.0.0 冻结）assessment_* 字段按运行期需要补充
--       order_no / payment_no / amount_cent / pay_channel / progress INT / 时间戳；
--       冻结文档不改，差异见 DCF-013。
-- =====================================================================

CREATE TABLE `assessment_definition` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `title` VARCHAR(255) NOT NULL,
  `description` TEXT NULL,
  `price_cent` BIGINT NOT NULL DEFAULT 0,
  `question_count` INT NOT NULL DEFAULT 0,
  `estimated_minutes` INT NOT NULL DEFAULT 5,
  `status` VARCHAR(16) NOT NULL DEFAULT 'PUBLISHED',
  `disclaimer` VARCHAR(255) NOT NULL DEFAULT '本测评不替代专业医疗诊断，如有需要请寻求专业医生或心理咨询师帮助',
  `result_template` JSON NULL,
  `sort` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME(3) NULL,
  `updated_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_assessment_def_status_sort` (`status`, `sort`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `assessment_question` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `assessment_id` BIGINT NOT NULL,
  `seq` INT NOT NULL,
  `type` VARCHAR(16) NOT NULL DEFAULT 'SINGLE',
  `title` VARCHAR(500) NOT NULL,
  `options` JSON NOT NULL,
  `score_rule` VARCHAR(32) NOT NULL DEFAULT 'SUM',
  `created_at` DATETIME(3) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_assessment_question_seq` (`assessment_id`, `seq`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `assessment_order` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_no` VARCHAR(40) NULL,
  `order_id` BIGINT NULL,
  `user_id` BIGINT NOT NULL,
  `assessment_id` BIGINT NOT NULL,
  `status` VARCHAR(16) NOT NULL DEFAULT 'PENDING_PAY',
  `answers` JSON NULL,
  `report` JSON NULL,
  `progress` INT NOT NULL DEFAULT 0,
  `amount_cent` BIGINT NOT NULL DEFAULT 0,
  `pay_channel` VARCHAR(16) NULL,
  `payment_no` VARCHAR(40) NULL,
  `paid_at` DATETIME(3) NULL,
  `submitted_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL,
  `updated_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_assessment_order_no` (`order_no`),
  UNIQUE KEY `uk_assessment_payment_no` (`payment_no`),
  KEY `idx_assessment_order_user_assessment` (`user_id`, `assessment_id`, `id`),
  KEY `idx_assessment_order_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 预置 2 个演示测评（P1 在线测评，可由后续运营端 TK-045 管理上下架）
INSERT INTO `assessment_definition`
  (`id`, `title`, `description`, `price_cent`, `question_count`, `estimated_minutes`, `status`, `disclaimer`, `result_template`, `sort`, `created_at`, `updated_at`)
VALUES
  (1, '情绪状态快速自评', '了解近两周的情绪起伏与压力水平，共 3 题，约 1 分钟。', 990, 3, 3, 'PUBLISHED',
   '本测评不替代专业医疗诊断，如有需要请寻求专业医生或心理咨询师帮助',
   '{"levels":[{"minScore":0,"maxScore":3,"level":"状态平稳","interpretation":"近期情绪整体平稳，压力处于可调节范围。","suggestions":["保持规律作息与适度运动","继续留出放松与社交时间"]},{"minScore":4,"maxScore":6,"level":"有一定情绪压力","interpretation":"近期存在一定情绪压力，建议主动调节并关注睡眠与精力变化。","suggestions":["每天安排 10 分钟放松呼吸或正念练习","与信任的人交流感受，减少独自承压","若持续两周以上，建议联系专业心理咨询师"]},{"minScore":7,"maxScore":9,"level":"压力偏高","interpretation":"测评结果显示近期情绪压力偏高，建议尽快寻求专业支持。","suggestions":["优先保证基本睡眠与饮食","尽快联系专业心理咨询师或医生进行评估","如出现明显痛苦或危机想法，请立即拨打求助热线"]}]}',
   1, NOW(3), NOW(3)),
  (2, '压力与睡眠自评', '关注近期压力感受与睡眠质量，共 3 题，约 1 分钟。', 1990, 3, 3, 'PUBLISHED',
   '本测评不替代专业医疗诊断，如有需要请寻求专业医生或心理咨询师帮助',
   '{"levels":[{"minScore":0,"maxScore":3,"level":"状态平稳","interpretation":"压力与睡眠状态总体良好。","suggestions":["保持固定作息时间","睡前减少屏幕使用"]},{"minScore":4,"maxScore":6,"level":"有一定压力","interpretation":"近期压力对睡眠产生一定影响，建议调整节奏。","suggestions":["睡前进行放松训练","把待办事项写下来，减少睡前反刍","必要时寻求专业支持"]},{"minScore":7,"maxScore":9,"level":"压力偏高","interpretation":"压力与睡眠困扰较明显，建议寻求专业帮助。","suggestions":["尽快联系专业心理咨询师或医生","避免自行长期依赖助眠药物","如出现危机想法请立即拨打求助热线"]}]}',
   2, NOW(3), NOW(3));

INSERT INTO `assessment_question` (`assessment_id`, `seq`, `type`, `title`, `options`, `score_rule`, `created_at`) VALUES
  (1, 1, 'SINGLE', '最近两周，你是否感到情绪低落或提不起兴趣？', '[{"key":"A","label":"完全没有","score":0},{"key":"B","label":"偶尔","score":1},{"key":"C","label":"经常","score":2},{"key":"D","label":"几乎每天","score":3}]', 'SUM', NOW(3)),
  (1, 2, 'SINGLE', '你是否容易感到紧张、焦虑或坐立不安？', '[{"key":"A","label":"完全没有","score":0},{"key":"B","label":"偶尔","score":1},{"key":"C","label":"经常","score":2},{"key":"D","label":"几乎每天","score":3}]', 'SUM', NOW(3)),
  (1, 3, 'SINGLE', '你是否出现入睡困难、睡不安稳或白天精力不足？', '[{"key":"A","label":"完全没有","score":0},{"key":"B","label":"偶尔","score":1},{"key":"C","label":"经常","score":2},{"key":"D","label":"几乎每天","score":3}]', 'SUM', NOW(3)),
  (2, 1, 'SINGLE', '最近两周，你感到压力超出自己承受范围吗？', '[{"key":"A","label":"完全没有","score":0},{"key":"B","label":"偶尔","score":1},{"key":"C","label":"经常","score":2},{"key":"D","label":"几乎每天","score":3}]', 'SUM', NOW(3)),
  (2, 2, 'SINGLE', '你是否因为担心或思绪不断而难以入睡？', '[{"key":"A","label":"完全没有","score":0},{"key":"B","label":"偶尔","score":1},{"key":"C","label":"经常","score":2},{"key":"D","label":"几乎每天","score":3}]', 'SUM', NOW(3)),
  (2, 3, 'SINGLE', '白天你是否感到疲倦、注意力难以集中？', '[{"key":"A","label":"完全没有","score":0},{"key":"B","label":"偶尔","score":1},{"key":"C","label":"经常","score":2},{"key":"D","label":"几乎每天","score":3}]', 'SUM', NOW(3));
