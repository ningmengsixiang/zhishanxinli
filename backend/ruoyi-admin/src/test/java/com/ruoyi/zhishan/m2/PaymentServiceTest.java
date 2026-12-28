package com.ruoyi.zhishan.m2;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.order.PaymentRecordRow;
import com.ruoyi.zhishan.schedule.ScheduleSlotRow;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M2 L1：支付参数 / 回调验签 / 金额核对 / 重复回调幂等 / 关单后到账自动退款 / 支付超时（TC-011、TC-012）。 */
class PaymentServiceTest {
    private static final LocalDateTime SLOT1 = LocalDateTime.of(2026, 12, 29, 10, 0);

    private M2TestStack stack;
    private long user;
    private long otherUser;
    private CounselorAccount counselor;
    private long productId;

    @BeforeEach void setUp() {
        stack = new M2TestStack();
        user = stack.newUser("13800000201");
        otherUser = stack.newUser("13800000202");
        counselor = stack.newCounselor("13900000201", "林知远");
        productId = stack.onSaleProduct(counselor.id(), "50分钟视频心理咨询", "VIDEO", 30000, 50);
    }

    private long newOrder() {
        ScheduleSlotRow slot = stack.seedSlot(counselor.id(),
                SLOT1.plusDays(stack.orderMapper.orders.size()), 50);
        return stack.createOrder(user, productId, "VIDEO", 1, slot.getId());
    }

    @Test void payParams_createsPendingPayment_idempotentPerChannel_andValidates() {
        long orderId = newOrder();

        ApiException badChannel = expectApiError(() -> stack.payments.payParams(user, orderId, "PAYPAL"));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), badChannel.errorCode());
        ApiException notOwner = expectApiError(() -> stack.payments.payParams(otherUser, orderId, "WECHAT"));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), notOwner.errorCode());

        Map<String, Object> out = stack.payments.payParams(user, orderId, "wechat");
        String paymentNo = (String) out.get("paymentNo");
        assertTrue(paymentNo.startsWith("PAY20261227"), paymentNo);
        assertEquals("WECHAT", out.get("channel"));
        assertEquals(30000L, out.get("amountCent"));
        assertEquals("2026-12-27T10:15:00+08:00", out.get("expireAt"));
        String payParams = (String) out.get("payParams");
        assertTrue(payParams.startsWith("wechat://pay?paymentNo=" + paymentNo), payParams);
        assertTrue(payParams.contains("amountCent=30000"));
        assertEquals(1, stack.paymentMapper.payments.size());
        PaymentRecordRow pay = stack.paymentMapper.findByIdempotencyKey("pay:" + orderId + ":WECHAT");
        assertEquals("PENDING", pay.getStatus());
        assertEquals(30000L, pay.getAmountCent());

        // 同渠道再次发起：复用同一支付单，不重复建单
        Map<String, Object> again = stack.payments.payParams(user, orderId, "WECHAT");
        assertEquals(paymentNo, again.get("paymentNo"));
        assertEquals(1, stack.paymentMapper.payments.size());

        // 换渠道：新建另一渠道支付单
        Map<String, Object> alipay = stack.payments.payParams(user, orderId, "alipay");
        assertTrue(((String) alipay.get("paymentNo")).startsWith("PAY"));
        assertNotEquals(paymentNo, alipay.get("paymentNo"));
        assertEquals(2, stack.paymentMapper.payments.size());
        assertTrue(((String) alipay.get("payParams")).startsWith("alipay://pay?"));
    }

    @Test void payParams_afterExpired_returnsOrderPayExpired_andClosesOrder() {
        long orderId = newOrder();
        stack.s4.clock.advanceSeconds(16 * 60);
        ApiException ex = expectApiError(() -> stack.payments.payParams(user, orderId, "WECHAT"));
        assertEquals(ErrorCode.ORDER_PAY_EXPIRED.name(), ex.errorCode());
        assertEquals(410, ex.httpStatus());
        OrderRow row = stack.orderMapper.findById(orderId);
        assertEquals("CANCELED", row.getStatus());
        assertEquals("PAY_TIMEOUT", row.getCancelReasonCode());
        assertEquals(ScheduleSlotRow.AVAILABLE, stack.s4.scheduleMapper.findById(
                stack.orderMapper.listAppointments(orderId).get(0).getSlotId()).getStatus());
        // 已关闭订单再次发起支付：同样是 ORDER_PAY_EXPIRED（不产生支付单）
        ApiException again = expectApiError(() -> stack.payments.payParams(user, orderId, "WECHAT"));
        assertEquals(ErrorCode.ORDER_PAY_EXPIRED.name(), again.errorCode());
        assertTrue(stack.paymentMapper.payments.isEmpty());
    }

    @Test void payParams_afterPaid_returnsStateConflict() {
        long orderId = newOrder();
        paySuccess(orderId);
        ApiException ex = expectApiError(() -> stack.payments.payParams(user, orderId, "WECHAT"));
        assertEquals(ErrorCode.ORDER_STATE_CONFLICT.name(), ex.errorCode());
    }

    @Test void callback_success_marksPaid_notifiesCounselor_andDuplicateIsIdempotent() {
        long orderId = newOrder();
        String paymentNo = (String) stack.payments.payParams(user, orderId, "WECHAT").get("paymentNo");
        Map<String, Object> cb = stack.callbackBody("WECHAT", paymentNo, "WX-TRADE-001", "SUCCESS", 30000);

        Map<String, Object> res = stack.payments.callback("wechat", cb);
        assertEquals("SUCCESS", res.get("code"));
        assertEquals("SUCCESS", res.get("result"));
        assertEquals(false, res.get("duplicate"));
        assertEquals(true, res.get("accepted"));

        OrderRow row = stack.orderMapper.findById(orderId);
        assertEquals("PENDING_CONFIRM", row.getStatus());
        assertEquals("WECHAT", row.getPayChannel());
        assertEquals(LocalDateTime.of(2026, 12, 27, 10, 0), row.getPaidAt());
        assertEquals(0, row.usedCountInt());
        PaymentRecordRow pay = stack.paymentMapper.findByPaymentNo(paymentNo);
        assertEquals("SUCCESS", pay.getStatus());
        assertEquals("WX-TRADE-001", pay.getChannelTradeNo());
        // 通知咨询师（用户账号收到 ORDER_PAID 通知）
        assertTrue(stack.orderMapper.notifications.stream()
                .anyMatch(n -> n.getUserId() == counselor.userId() && "ORDER_PAID".equals(n.getType())));
        assertTrue(stack.orderMapper.logsOf("CONSULT_ORDER").stream()
                .anyMatch(l -> "PENDING_PAY".equals(l[2]) && "PENDING_CONFIRM".equals(l[3]) && "PAY_SUCCESS".equals(l[6])));

        // TC-012：同一回调重复到达 → 幂等应答成功，不重复记流水/不重复通知
        int logsBefore = stack.orderMapper.transitionLogs.size();
        int notifBefore = stack.orderMapper.notifications.size();
        Map<String, Object> dup = stack.payments.callback("WECHAT", cb);
        assertEquals("SUCCESS", dup.get("code"));
        assertEquals(true, dup.get("duplicate"));
        assertEquals(logsBefore, stack.orderMapper.transitionLogs.size());
        assertEquals(notifBefore, stack.orderMapper.notifications.size());
        assertEquals("PENDING_CONFIRM", stack.orderMapper.findById(orderId).getStatus());
        assertEquals(1, stack.orderMapper.logsOf("CONSULT_ORDER").size());
    }

    @Test void callback_badSignature_returnsPaymentVerifyFailed_andLogsFailure() {
        long orderId = newOrder();
        String paymentNo = (String) stack.payments.payParams(user, orderId, "WECHAT").get("paymentNo");
        Map<String, Object> cb = stack.callbackBody("WECHAT", paymentNo, "WX-BAD-SIGN", "SUCCESS", 30000);
        cb.put("sign", "deadbeef");

        ApiException ex = expectApiError(() -> stack.payments.callback("WECHAT", cb));
        assertEquals(ErrorCode.PAYMENT_VERIFY_FAILED.name(), ex.errorCode());
        assertEquals(401, ex.httpStatus());
        assertEquals("PENDING_PAY", stack.orderMapper.findById(orderId).getStatus());
        assertEquals("PENDING", stack.paymentMapper.findByPaymentNo(paymentNo).getStatus());
        assertEquals("VERIFY_FAILED", stack.paymentMapper.findCallbackResult("WECHAT", "WX-BAD-SIGN"));

        // 缺 sign 同样验签失败
        Map<String, Object> noSign = new LinkedHashMap<>(cb);
        noSign.remove("sign");
        noSign.put("channelTradeNo", "WX-NO-SIGN");
        ApiException ex2 = expectApiError(() -> stack.payments.callback("WECHAT", noSign));
        assertEquals(ErrorCode.PAYMENT_VERIFY_FAILED.name(), ex2.errorCode());
    }

    @Test void callback_amountMismatch_returnsOrderAmountMismatch() {
        long orderId = newOrder();
        String paymentNo = (String) stack.payments.payParams(user, orderId, "WECHAT").get("paymentNo");
        Map<String, Object> cb = stack.callbackBody("WECHAT", paymentNo, "WX-AMT-001", "SUCCESS", 29999);
        ApiException ex = expectApiError(() -> stack.payments.callback("WECHAT", cb));
        assertEquals(ErrorCode.ORDER_AMOUNT_MISMATCH.name(), ex.errorCode());
        assertEquals("PENDING_PAY", stack.orderMapper.findById(orderId).getStatus());
        assertEquals("PENDING", stack.paymentMapper.findByPaymentNo(paymentNo).getStatus());
    }

    @Test void callback_nonSuccessTradeState_acksWithoutMarkingPaid() {
        long orderId = newOrder();
        String paymentNo = (String) stack.payments.payParams(user, orderId, "WECHAT").get("paymentNo");
        Map<String, Object> cb = stack.callbackBody("WECHAT", paymentNo, "WX-CLOSED-001", "CLOSED", 30000);
        Map<String, Object> res = stack.payments.callback("WECHAT", cb);
        assertEquals("SUCCESS", res.get("code"));
        assertEquals("TRADE_CLOSED", res.get("result"));
        assertEquals("PENDING_PAY", stack.orderMapper.findById(orderId).getStatus());
        assertEquals("PENDING", stack.paymentMapper.findByPaymentNo(paymentNo).getStatus());
        assertEquals("TRADE_CLOSED", stack.paymentMapper.findCallbackResult("WECHAT", "WX-CLOSED-001"));
    }

    @Test void callback_supportsSnakeCaseAndNestedAmount() {
        long orderId = newOrder();
        String paymentNo = (String) stack.payments.payParams(user, orderId, "ALIPAY").get("paymentNo");
        String tradeNo = "ALI-TRADE-001";
        Map<String, Object> cb = new LinkedHashMap<>();
        cb.put("out_trade_no", paymentNo);
        cb.put("transaction_id", tradeNo);
        cb.put("trade_state", "SUCCESS");
        cb.put("amount", Map.of("total", 30000));
        cb.put("sign", stack.signer.sign("ALIPAY", paymentNo, tradeNo, "SUCCESS", 30000));
        Map<String, Object> res = stack.payments.callback("alipay", cb);
        assertEquals("SUCCESS", res.get("result"));
        OrderRow row = stack.orderMapper.findById(orderId);
        assertEquals("PENDING_CONFIRM", row.getStatus());
        assertEquals("ALIPAY", row.getPayChannel());
    }

    @Test void callback_afterOrderClosed_refundsAutomatically() {
        long orderId = newOrder();
        // 先发起支付再超时关单（时段释放）
        String paymentNo = (String) stack.payments.payParams(user, orderId, "WECHAT").get("paymentNo");
        stack.s4.clock.advanceSeconds(16 * 60);
        assertEquals(1, stack.orders.scanPayTimeouts());
        assertEquals("CANCELED", stack.orderMapper.findById(orderId).getStatus());

        Map<String, Object> cb = stack.callbackBody("WECHAT", paymentNo, "WX-LATE-001", "SUCCESS", 30000);
        Map<String, Object> res = stack.payments.callback("WECHAT", cb);
        assertEquals("SUCCESS", res.get("code"));
        assertEquals("ORDER_CLOSED_REFUND", res.get("result"));

        OrderRow row = stack.orderMapper.findById(orderId);
        assertEquals("CANCELED", row.getStatus());
        assertEquals("REFUNDED", row.getRefundStatus());
        assertEquals(1, stack.refundMapper.refunds.size());
        var refund = stack.refundMapper.listByOrder(orderId).get(0);
        assertEquals("REFUNDED", refund.getStatus());
        assertEquals("PAID_AFTER_CLOSE", refund.getReasonCode());
        assertEquals("refund:" + orderId + ":PAID_AFTER_CLOSE", refund.getIdempotencyKey());
        assertEquals(1, stack.gateway.calls.size());
        assertEquals("SUCCESS", stack.paymentMapper.findByPaymentNo(paymentNo).getStatus());
    }

    @Test void callback_duplicateArrival_doesNotDoubleRefund_forClosedOrder() {
        long orderId = newOrder();
        String paymentNo = (String) stack.payments.payParams(user, orderId, "WECHAT").get("paymentNo");
        stack.s4.clock.advanceSeconds(16 * 60);
        stack.orders.scanPayTimeouts();
        Map<String, Object> cb = stack.callbackBody("WECHAT", paymentNo, "WX-LATE-002", "SUCCESS", 30000);
        stack.payments.callback("WECHAT", cb);
        Map<String, Object> dup = stack.payments.callback("WECHAT", cb);
        assertEquals(true, dup.get("duplicate"));
        assertEquals(1, stack.refundMapper.refunds.size());
        assertEquals(1, stack.gateway.calls.size());
    }

    private void paySuccess(long orderId) {
        String paymentNo = (String) stack.payments.payParams(user, orderId, "WECHAT").get("paymentNo");
        Map<String, Object> cb = stack.callbackBody("WECHAT", paymentNo, "WX-" + orderId, "SUCCESS", 30000);
        assertEquals("SUCCESS", stack.payments.callback("WECHAT", cb).get("result"));
    }

    private static ApiException expectApiError(org.junit.jupiter.api.function.Executable action) {
        return com.ruoyi.zhishan.s4.S4TestStack.expectApiError(action);
    }
}