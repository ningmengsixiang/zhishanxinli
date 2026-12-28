package com.ruoyi.zhishan.order;

import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.enums.RefundResponsibility;
import com.ruoyi.zhishan.common.enums.RefundStatus;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.statemachine.StateMachine;
import com.ruoyi.zhishan.common.statemachine.StateMachineRegistry;
import com.ruoyi.zhishan.common.statemachine.TransitionContext;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.order.mapper.PaymentMapper;
import com.ruoyi.zhishan.order.mapper.RefundMapper;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 退款服务（TK-017 / TK-020）：拒单 / 确认超时 / 用户超 24h 自助取消 / 关单后到账 → 自动全额原路退款。
 * 幂等：同一 (orderId, 场景) 复用同一 idempotencyKey，不重复建单/重复退款。
 * 状态机：PENDING_REVIEW --APPROVE--> APPROVED --REFUND_SUCCESS--> REFUNDED / --REFUND_FAIL--> FAILED（SDD §4.4）。
 */
public class RefundService {
    public static final String TYPE_FULL = "FULL";
    public static final String STATUS_PENDING_REVIEW = RefundStatus.PENDING_REVIEW.name();
    public static final String STATUS_APPROVED = RefundStatus.APPROVED.name();
    public static final String STATUS_REFUNDED = RefundStatus.REFUNDED.name();
    public static final String STATUS_FAILED = RefundStatus.FAILED.name();
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final RefundMapper refunds;
    private final OrderMapper orders;
    private final PaymentMapper payments;
    private final RefundGateway gateway;

    public RefundService(RefundMapper refunds, OrderMapper orders, PaymentMapper payments, RefundGateway gateway) {
        this.refunds = refunds;
        this.orders = orders;
        this.payments = payments;
        this.gateway = gateway;
    }

    /**
     * 自动全额退款（同步受理）：建退款单 → 自动审核通过（APPROVED）→ 调渠道 → REFUNDED / FAILED。
     * 同步更新 service_order.refund_status 并写退款单状态流水。
     */
    public RefundOrderRow fullRefund(OrderRow order, String refundType, RefundResponsibility responsibility,
                                     String reasonCode, String reasonText, String idempotencyKey, LocalDateTime now) {
        RefundOrderRow existing = refunds.findByIdempotencyKey(idempotencyKey);
        if (existing != null) return existing;

        PaymentRecordRow paid = payments.findSuccessByOrder(order.getId());
        long amount = order.paidAmountCent() > 0 ? order.paidAmountCent()
                : (paid != null && paid.getAmountCent() != null ? paid.getAmountCent() : 0L);
        if (amount <= 0) throw new ApiException(ErrorCode.REFUND_STATE_CONFLICT, "订单无成功支付，无法发起退款");

        RefundOrderRow row = new RefundOrderRow();
        row.setOrderId(order.getId());
        row.setPaymentId(paid == null ? null : paid.getId());
        row.setAmountCent(amount);
        row.setRefundType(refundType);
        row.setResponsibility(responsibility.name());
        row.setReasonCode(reasonCode);
        row.setReasonText(reasonText == null ? "" : reasonText);
        row.setStatus(STATUS_PENDING_REVIEW);
        row.setReviewStage("AUTO");
        row.setNeedSecondReview(false);
        row.setIdempotencyKey(idempotencyKey);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("orderId", order.getId());
        snap.put("orderNo", order.getOrderNo());
        snap.put("amountCent", amount);
        snap.put("reasonCode", reasonCode);
        snap.put("responsibility", responsibility.name());
        snap.put("at", now.toString());
        row.setSnapshot(JsonUtil.toJson(snap));
        refunds.insert(row);

        String refundNo = "RF" + now.format(DAY) + String.format("%06d", row.getId());
        row.setRefundNo(refundNo);
        refunds.updateRefundNo(row.getId(), refundNo, now);

        // 自动审核：PENDING_REVIEW --APPROVE--> APPROVED（M2 场景均为责任明确的全额退款，无需人工复核；大额双人复核见后续售后）
        StateMachine<RefundStatus, StateMachineRegistry.RefundEvent> machine = StateMachineRegistry.refundOrder();
        StateMachine.Result<RefundStatus> approve = machine.fire(RefundStatus.PENDING_REVIEW,
                StateMachineRegistry.RefundEvent.APPROVE, TransitionContext.of("SYSTEM").withReason("AUTO:" + reasonCode));
        if (approve.moved()) {
            refunds.moveStatus(row.getId(), STATUS_PENDING_REVIEW, STATUS_APPROVED, null, "DONE", now);
            log(row.getId(), STATUS_PENDING_REVIEW, STATUS_APPROVED, "AUTO_APPROVE:" + reasonCode, now);
            row.setStatus(STATUS_APPROVED);
        }

        RefundGateway.RefundResult result;
        try {
            String channel = paid == null || paid.getChannel() == null ? "WECHAT" : paid.getChannel();
            result = gateway.refund(refundNo, channel, amount);
        } catch (RuntimeException e) {
            result = RefundGateway.RefundResult.fail(e.getMessage());
        }
        if (result != null && result.success()) {
            StateMachine.Result<RefundStatus> ok = machine.fire(RefundStatus.APPROVED,
                    StateMachineRegistry.RefundEvent.REFUND_SUCCESS, TransitionContext.of("SYSTEM"));
            if (ok.moved()) {
                refunds.moveStatus(row.getId(), STATUS_APPROVED, STATUS_REFUNDED, result.channelRefundNo(), "DONE", now);
                log(row.getId(), STATUS_APPROVED, STATUS_REFUNDED, "REFUND_SUCCESS", now);
                row.setStatus(STATUS_REFUNDED);
                row.setChannelRefundNo(result.channelRefundNo());
                orders.updateRefundStatus(order.getId(), OrderRow.REFUND_REFUNDED, now);
                order.setRefundStatus(OrderRow.REFUND_REFUNDED);
            }
        } else {
            StateMachine.Result<RefundStatus> fail = machine.fire(RefundStatus.APPROVED,
                    StateMachineRegistry.RefundEvent.REFUND_FAIL, TransitionContext.of("SYSTEM"));
            if (fail.moved()) {
                refunds.moveStatus(row.getId(), STATUS_APPROVED, STATUS_FAILED, null, "DONE", now);
                log(row.getId(), STATUS_APPROVED, STATUS_FAILED, "REFUND_FAIL:" + (result == null ? "null" : result.message()), now);
                row.setStatus(STATUS_FAILED);
                orders.updateRefundStatus(order.getId(), OrderRow.REFUND_FAILED, now);
                order.setRefundStatus(OrderRow.REFUND_FAILED);
            }
        }
        row.setUpdatedAt(now);
        return row;
    }

    private void log(long refundId, String from, String to, String reason, LocalDateTime now) {
        orders.insertTransitionLog("REFUND_ORDER", refundId, from, to, 0L, "SYSTEM", reason, now);
    }

    /** 退款单对外视图（列表 / 详情 / 响应复用）。 */
    public static Map<String, Object> view(RefundOrderRow r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("refundOrderId", r.getId());
        m.put("refundNo", r.getRefundNo());
        m.put("orderId", r.getOrderId());
        m.put("amountCent", r.getAmountCent());
        m.put("refundType", r.getRefundType());
        m.put("responsibility", r.getResponsibility());
        m.put("reasonCode", r.getReasonCode());
        m.put("reasonText", r.getReasonText());
        m.put("status", r.getStatus());
        m.put("statusLabel", refundStatusLabel(r.getStatus()));
        m.put("needSecondReview", Boolean.TRUE.equals(r.getNeedSecondReview()));
        m.put("channelRefundNo", r.getChannelRefundNo());
        m.put("createdAt", OrderService.iso(r.getCreatedAt()));
        m.put("updatedAt", OrderService.iso(r.getUpdatedAt()));
        return m;
    }

    public static String refundStatusLabel(String status) {
        if (status == null) return null;
        return switch (status) {
            case "PENDING_REVIEW" -> "待审核";
            case "APPROVED" -> "已通过待退款";
            case "REJECTED" -> "已驳回";
            case "REFUNDED" -> "已退款";
            case "FAILED" -> "退款失败";
            default -> status;
        };
    }
}