-- =====================================================================
-- V12__zhishan_content.sql
-- M10 心理百科与首页运营位（TK-040）持久化
-- 口径来源：API-001（API-CONTENT-01 GET /meditations；API-ADMIN-13/14 服务层）
--           + PRD 4.2 首页 / 4.6 心理百科 + PDD 5.1 + TC-086/087/089
-- 说明：DATA-001（1.0.0 冻结）content_item / home_slot 按运行期需要补充
--       created_at / updated_at 与组合索引；冻结文档不改，差异见 DCF-014。
-- =====================================================================

CREATE TABLE `content_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `type` VARCHAR(16) NOT NULL,
  `title` VARCHAR(255) NOT NULL,
  `summary` TEXT NULL,
  `cover_url` VARCHAR(1024) NULL,
  `body_url` TEXT NULL,
  `duration_min` INT NOT NULL DEFAULT 0,
  `category` VARCHAR(64) NULL,
  `status` VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  `sort` INT NOT NULL DEFAULT 0,
  `published_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL,
  `updated_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_content_status_type_sort` (`status`, `type`, `sort`, `id`),
  KEY `idx_content_status_category_sort` (`status`, `category`, `sort`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `home_slot` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `slot_code` VARCHAR(32) NOT NULL,
  `title` VARCHAR(255) NOT NULL,
  `image_url` VARCHAR(1024) NULL,
  `link_type` VARCHAR(32) NULL,
  `link_value` VARCHAR(255) NULL,
  `start_at` DATETIME(3) NULL,
  `end_at` DATETIME(3) NULL,
  `status` VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  `sort` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME(3) NOT NULL,
  `updated_at` DATETIME(3) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_home_slot_code_status` (`slot_code`, `status`),
  KEY `idx_home_slot_status_sort` (`status`, `sort`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 首页运营位预置（BANNER / SERVICE_ENTRY / GUIDE / RECOMMEND；后续管理端 TK-045 可编辑/上下线/定时）
INSERT INTO `home_slot`
  (`slot_code`, `title`, `image_url`, `link_type`, `link_value`, `start_at`, `end_at`, `status`, `sort`, `created_at`, `updated_at`)
VALUES
  ('BANNER', '你的专属心理咨询室 从这里开始', 'https://cdn.zhishan.example/home/banner-counseling.png', 'PAGE', '/counselors', NULL, NULL, 'PUBLISHED', 1, NOW(3), NOW(3)),
  ('BANNER', '心理百科 · 解锁心理密码', 'https://cdn.zhishan.example/home/banner-content.png', 'PAGE', '/meditations', NULL, NULL, 'PUBLISHED', 2, NOW(3), NOW(3)),
  ('SERVICE_ENTRY', '心理咨询', 'https://cdn.zhishan.example/home/icon-counseling.png', 'PAGE', '/counselors', NULL, NULL, 'PUBLISHED', 1, NOW(3), NOW(3)),
  ('SERVICE_ENTRY', '情绪自测', 'https://cdn.zhishan.example/home/icon-assessment.png', 'PAGE', '/assessments', NULL, NULL, 'PUBLISHED', 2, NOW(3), NOW(3)),
  ('SERVICE_ENTRY', '倾诉热线', 'https://cdn.zhishan.example/home/icon-listen.png', 'PAGE', '/listen', NULL, NULL, 'PUBLISHED', 3, NOW(3), NOW(3)),
  ('SERVICE_ENTRY', '心理百科', 'https://cdn.zhishan.example/home/icon-content.png', 'PAGE', '/meditations', NULL, NULL, 'PUBLISHED', 4, NOW(3), NOW(3)),
  ('GUIDE', '什么样的咨询师适合我？', 'https://cdn.zhishan.example/home/guide-counselor.png', 'PAGE', '/content/guide-counselor', NULL, NULL, 'PUBLISHED', 1, NOW(3), NOW(3)),
  ('RECOMMEND', '如何与焦虑相处', 'https://cdn.zhishan.example/content/article-anxiety.png', 'CONTENT', '1', NULL, NULL, 'PUBLISHED', 1, NOW(3), NOW(3)),
  ('RECOMMEND', '睡前深度放松冥想', 'https://cdn.zhishan.example/content/meditation-sleep.png', 'CONTENT', '10', NULL, NULL, 'PUBLISHED', 2, NOW(3), NOW(3));

-- 心理百科预置内容（ARTICLE 4 / VIDEO 2 / COURSE 2 / MEDITATION 3 已发布，另 1 草稿 + 1 下架用于过滤验证）
INSERT INTO `content_item`
  (`type`, `title`, `summary`, `cover_url`, `body_url`, `duration_min`, `category`, `status`, `sort`, `published_at`, `created_at`, `updated_at`)
VALUES
  ('ARTICLE', '如何与焦虑相处', '理解焦虑的信号，学会与不确定共处。', 'https://cdn.zhishan.example/content/article-anxiety.png', 'https://cdn.zhishan.example/content/article-anxiety.html', 8, '情绪压力', 'PUBLISHED', 1, NOW(3), NOW(3), NOW(3)),
  ('ARTICLE', '恋爱中的沟通艺术', '把指责换成表达，让亲密关系更轻松。', 'https://cdn.zhishan.example/content/article-love.png', 'https://cdn.zhishan.example/content/article-love.html', 6, '恋爱情感', 'PUBLISHED', 2, NOW(3), NOW(3), NOW(3)),
  ('ARTICLE', '如何建立高质量人际关系', '从边界感与倾听开始，建立可持续的连接。', 'https://cdn.zhishan.example/content/article-relation.png', 'https://cdn.zhishan.example/content/article-relation.html', 7, '人际关系', 'PUBLISHED', 3, NOW(3), NOW(3), NOW(3)),
  ('VIDEO', '5分钟正念呼吸', '跟随引导完成一次短时正念呼吸练习。', 'https://cdn.zhishan.example/content/video-breath.png', 'https://cdn.zhishan.example/content/video-breath.mp4', 5, '情绪压力', 'PUBLISHED', 4, NOW(3), NOW(3), NOW(3)),
  ('VIDEO', '睡前放松引导', '睡前十分钟，逐步放松身体与思绪。', 'https://cdn.zhishan.example/content/video-sleep.png', 'https://cdn.zhishan.example/content/video-sleep.mp4', 12, '情绪压力', 'PUBLISHED', 5, NOW(3), NOW(3), NOW(3)),
  ('COURSE', '情绪管理7天入门课', '7 天系统学习识别与调节情绪的方法。', 'https://cdn.zhishan.example/content/course-emotion.png', 'https://cdn.zhishan.example/content/course-emotion.html', 70, '个人成长', 'PUBLISHED', 6, NOW(3), NOW(3), NOW(3)),
  ('COURSE', '亲密关系成长课', '理解依恋模式，改善亲密关系中的互动。', 'https://cdn.zhishan.example/content/course-love.png', 'https://cdn.zhishan.example/content/course-love.html', 90, '婚姻家庭', 'PUBLISHED', 7, NOW(3), NOW(3), NOW(3)),
  ('MEDITATION', '晨间唤醒冥想', '轻柔唤醒身体，开启专注的一天。', 'https://cdn.zhishan.example/content/meditation-morning.png', 'https://cdn.zhishan.example/audio/meditation-morning.mp3', 8, '情绪压力', 'PUBLISHED', 8, NOW(3), NOW(3), NOW(3)),
  ('MEDITATION', '午间能量补充冥想', '午间短休，恢复专注与能量。', 'https://cdn.zhishan.example/content/meditation-noon.png', 'https://cdn.zhishan.example/audio/meditation-noon.mp3', 10, '职场发展', 'PUBLISHED', 9, NOW(3), NOW(3), NOW(3)),
  ('MEDITATION', '睡前深度放松冥想', '逐步放松全身，帮助进入安稳睡眠。', 'https://cdn.zhishan.example/content/meditation-sleep.png', 'https://cdn.zhishan.example/audio/meditation-sleep.mp3', 15, '情绪压力', 'PUBLISHED', 10, NOW(3), NOW(3), NOW(3)),
  ('ARTICLE', '职场压力调节指南', '识别职场压力源，建立可持续的工作节奏。', 'https://cdn.zhishan.example/content/article-work.png', 'https://cdn.zhishan.example/content/article-work.html', 5, '职场发展', 'PUBLISHED', 11, NOW(3), NOW(3), NOW(3)),
  ('ARTICLE', '草稿内容（未发布）', '不应出现在用户端列表。', NULL, NULL, 0, '个人成长', 'DRAFT', 12, NULL, NOW(3), NOW(3)),
  ('MEDITATION', '已下架冥想', '不应出现在用户端列表。', NULL, NULL, 0, '情绪压力', 'OFFLINE', 13, NULL, NOW(3), NOW(3));