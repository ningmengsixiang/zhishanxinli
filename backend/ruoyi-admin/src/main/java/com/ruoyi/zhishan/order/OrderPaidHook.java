package com.ruoyi.zhishan.order;

import java.time.LocalDateTime;

/**
 * 订单支付成功后的扩展钩子（M6 倾听）：支付服务完成 PENDING_PAY → PENDING_SERVE 状态迁移与流水后回调，
 * 由倾听模块创建派单记录与通知；咨询订单不触发。实现方不得抛业务异常（同事务内异常会回滚支付入账）。
 */
@FunctionalInterface
public interface OrderPaidHook {
    void afterPaid(OrderRow order, LocalDateTime now);
}