-- M11-TK046 订单/退款/派单管理：退款单区分业务域 + 财务赋予退款复核权限
-- 1. refund_order 增加 order_type（SERVICE=咨询/倾听订单，ASSESSMENT=测评订单），避免两张订单表 id 撞号
ALTER TABLE `refund_order`
  ADD COLUMN `order_type` VARCHAR(32) NOT NULL DEFAULT 'SERVICE' AFTER `order_id`,
  ADD KEY `idx_refund_order_type` (`order_id`, `order_type`);

-- 2. 财务按 PRD 6.4/6.12 具备退款复核权限（原 V13 仅风控含 REFUND_REVIEW）
UPDATE `admin_role`
SET `permissions` = JSON_ARRAY_APPEND(`permissions`, '$', 'REFUND_REVIEW'),
    `updated_at` = NOW(3)
WHERE `code` = 'FINANCE' AND NOT JSON_CONTAINS(`permissions`, '"REFUND_REVIEW"');
