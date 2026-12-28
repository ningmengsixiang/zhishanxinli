package com.ruoyi.zhishan.order;

import com.ruoyi.zhishan.notify.NotifyEventPublisher;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.enums.ConsultOrderStatus;
import com.ruoyi.zhishan.common.enums.RefundResponsibility;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.order.mapper.PaymentMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.transaction.annotation.Transactional;

/**
 * 支付服务（TK-016 支付参数 API-ORDER-02；TK-017 支付回调 API-PAY-01）。
 * 渠道：WECHAT / ALIPAY；验签见 {@link PaymentSigner}；回调按 callback_no（默认 channelTradeNo）幂等重放；
 * 支付成功：payment_record SUCCESS → service_order PENDING_PAY→PENDING_CONFIRM → 通知咨询师；
 * 关单后到账：自动全额退款（refund:{orderId}:PAID_AFTER_CLOSE）。
 */
@Transactional
public class PaymentService {
    public static final Set<String> CHANNELS = Set.of("WECHAT", "ALIPAY");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final OrderMapper orders;
    private final PaymentMapper payments;
    private final CounselorMapper counselors;
    private final OrderService orderService;
    private final RefundService refunds;
    private final PaymentSigner signer;
    private final Clock clock;
    /** 回调日志独立事务（验签失败/金额不符抛异常时外层回滚，但原始回调日志必须保留；单元测试传 null 走直写）。 */
    private final org.springframework.transaction.support.TransactionTemplate logTx;
    /** 倾听支付成功钩子（创建派单记录 + 通知倾听师）；为 null 时仅完成订单状态迁移（M2 既有场景）。 */
    private final OrderPaidHook paidHook;
    /** M8 推送占位：支付成功 → PAYMENT_SUCCESS；默认 noop 兼容旧装配。 */
    private final NotifyEventPublisher events;

    public PaymentService(OrderMapper orders, PaymentMapper payments, CounselorMapper counselors,
                          OrderService orderService, RefundService refunds, PaymentSigner signer, Clock clock) {
        this(orders, payments, counselors, orderService, refunds, signer, clock, null, null);
    }

    public PaymentService(OrderMapper orders, PaymentMapper payments, CounselorMapper counselors,
                          OrderService orderService, RefundService refunds, PaymentSigner signer, Clock clock,
                          org.springframework.transaction.support.TransactionTemplate logTx) {
        this(orders, payments, counselors, orderService, refunds, signer, clock, logTx, null);
    }

    public PaymentService(OrderMapper orders, PaymentMapper payments, CounselorMapper counselors,
                          OrderService orderService, RefundService refunds, PaymentSigner signer, Clock clock,
                          org.springframework.transaction.support.TransactionTemplate logTx, OrderPaidHook paidHook) {
        this(orders, payments, counselors, orderService, refunds, signer, clock, logTx, paidHook, NotifyEventPublisher.noop());
    }

    public PaymentService(OrderMapper orders, PaymentMapper payments, CounselorMapper counselors,
                          OrderService orderService, RefundService refunds, PaymentSigner signer, Clock clock,
                          org.springframework.transaction.support.TransactionTemplate logTx, OrderPaidHook paidHook,
                          NotifyEventPublisher events) {
        this.orders = orders;
        this.payments = payments;
        this.counselors = counselors;
        this.orderService = orderService;
        this.refunds = refunds;
        this.signer = signer;
        this.clock = clock;
        this.logTx = logTx;
        this.paidHook = paidHook;
        this.events = events == null ? NotifyEventPublisher.noop() : events;
    }

    /** 发起支付：校验订单本人 / 支付时效 / 渠道 → 复用或新建 PENDING 支付单 → 返回支付参数串。 */
    public Map<String, Object> payParams(long userId, long orderId, String channelRaw) {
        LocalDateTime now = nowLocal();
        String ch = up(channelRaw);
        if (ch == null || !CHANNELS.contains(ch)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "暂不支持该支付渠道");
        OrderRow order = orders.findById(orderId);
        if (order == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单不存在");
        if (!Objects.equals(order.getUserId(), userId)) throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权操作该订单");
        String status = order.getStatus();
        if (ConsultOrderStatus.PENDING_PAY.name().equals(status)) {
            if (order.getPayExpireAt() == null || !order.getPayExpireAt().isAfter(now)) {
                orderService.expirePayOrderIfNeeded(order, now);
                throw new ApiException(ErrorCode.ORDER_PAY_EXPIRED, "订单已超时关闭");
            }
        } else if (ConsultOrderStatus.CANCELED.name().equals(status)
                && OrderService.REASON_PAY_TIMEOUT.equals(order.getCancelReasonCode())) {
            throw new ApiException(ErrorCode.ORDER_PAY_EXPIRED, "订单已超时关闭");
        } else {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前订单状态不可支付，请刷新后重试");
        }

        PaymentRecordRow pay = payments.findPendingByOrderAndChannel(orderId, ch);
        if (pay == null) {
            String key = "pay:" + orderId + ":" + ch;
            pay = payments.findByIdempotencyKey(key);
            if (pay == null) {
                pay = new PaymentRecordRow();
                pay.setOrderId(orderId);
                pay.setChannel(ch);
                pay.setAmountCent(order.paidAmountCent());
                pay.setStatus(PaymentRecordRow.STATUS_PENDING);
                pay.setIdempotencyKey(key);
                pay.setCreatedAt(now);
                pay.setUpdatedAt(now);
                payments.insert(pay);
                String paymentNo = "PAY" + now.format(DAY) + String.format("%06d", pay.getId());
                pay.setPaymentNo(paymentNo);
                payments.updatePaymentNo(pay.getId(), paymentNo, now);
            }
            if (PaymentRecordRow.STATUS_PENDING.equals(pay.getStatus()) && pay.getPaymentNo() == null) {
                String paymentNo = "PAY" + now.format(DAY) + String.format("%06d", pay.getId());
                pay.setPaymentNo(paymentNo);
                payments.updatePaymentNo(pay.getId(), paymentNo, now);
            }
        } else if (pay.getPaymentNo() == null) {
            String paymentNo = "PAY" + now.format(DAY) + String.format("%06d", pay.getId());
            pay.setPaymentNo(paymentNo);
            payments.updatePaymentNo(pay.getId(), paymentNo, now);
        }
        if (!PaymentRecordRow.STATUS_PENDING.equals(pay.getStatus())) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前订单状态不可支付，请刷新后重试");
        }
        String expireAt = OrderService.iso(order.getPayExpireAt());
        long amount = pay.getAmountCent() == null ? 0L : pay.getAmountCent();
        String payParams = ch.toLowerCase(Locale.ROOT) + "://pay?paymentNo=" + pay.getPaymentNo()
                + "&orderNo=" + order.getOrderNo() + "&amountCent=" + amount + "&expireAt=" + expireAt;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderId", orderId);
        out.put("orderNo", order.getOrderNo());
        out.put("paymentNo", pay.getPaymentNo());
        out.put("channel", ch);
        out.put("amountCent", amount);
        out.put("payParams", payParams);
        out.put("expireAt", expireAt);
        return out;
    }

    /**
     * 支付回调：验签 → 幂等（同 callback_no 只处理一次）→ 金额核对 → 交易状态判断 → 记账（markPaid）+ 通知。
     * 返回 code=SUCCESS 表示渠道应答成功（重复到达同样应答成功且不重复记流水）。
     */
    public Map<String, Object> callback(String channelRaw, Map<String, Object> body) {
        LocalDateTime now = nowLocal();
        String ch = up(channelRaw);
        if (ch == null || !CHANNELS.contains(ch)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "暂不支持该支付渠道");
        Map<String, Object> b = body == null ? Map.of() : body;
        String paymentNo = pick(b, "paymentNo", "payment_no", "out_trade_no");
        String channelTradeNo = pick(b, "channelTradeNo", "channel_trade_no", "transaction_id");
        String tradeState = up(pick(b, "tradeState", "trade_state", "tradeStatus"));
        Long amountCent = pickAmount(b);
        String sign = pick(b, "sign");
        if (paymentNo == null || channelTradeNo == null || tradeState == null || amountCent == null) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "回调报文缺少必要字段");
        }
        String callbackNo = pick(b, "callbackNo", "callback_no");
        if (callbackNo == null) callbackNo = channelTradeNo;
        String payloadJson = safeJson(b);

        String prior = payments.findCallbackResult(ch, callbackNo);
        if (prior != null) {
            if ("VERIFY_FAILED".equals(prior)) throw new ApiException(ErrorCode.PAYMENT_VERIFY_FAILED, "支付回调验签失败");
            if ("AMOUNT_MISMATCH".equals(prior)) throw new ApiException(ErrorCode.ORDER_AMOUNT_MISMATCH, "订单金额已变化，请重新确认");
            return ack(paymentNo, true, prior);
        }

        if (!signer.verify(ch, paymentNo, channelTradeNo, tradeState, amountCent, sign)) {
            logCallback(ch, callbackNo, payloadJson, "FAILED", "VERIFY_FAILED", now);
            throw new ApiException(ErrorCode.PAYMENT_VERIFY_FAILED, "支付回调验签失败");
        }

        PaymentRecordRow payment = payments.findByPaymentNo(paymentNo);
        if (payment == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "支付单不存在");
        if (payment.getAmountCent() == null || payment.getAmountCent().longValue() != amountCent.longValue()) {
            logCallback(ch, callbackNo, payloadJson, "OK", "AMOUNT_MISMATCH", now);
            throw new ApiException(ErrorCode.ORDER_AMOUNT_MISMATCH, "订单金额已变化，请重新确认");
        }
        if (!"SUCCESS".equals(tradeState)) {
            logCallback(ch, callbackNo, payloadJson, "OK", "TRADE_" + tradeState, now);
            return ack(paymentNo, false, "TRADE_" + tradeState);
        }

        payments.markSuccess(payment.getId(), channelTradeNo, now);
        OrderRow order = orders.findById(payment.getOrderId());
        String process;
        boolean accepted = false;
        if (order == null) {
            process = "ORDER_MISSING";
        } else if (OrderRow.TYPE_LISTENING.equals(order.getType())) {
            if (orders.markListeningPaid(order.getId(), ch, now) == 1) {
                orders.insertTransitionLog("LISTENING_ORDER", order.getId(), "PENDING_PAY", "PENDING_SERVE",
                        0L, "SYSTEM", "PAY_SUCCESS", now);
                if (paidHook != null) paidHook.afterPaid(order, now);
                process = "SUCCESS";
                accepted = true;
            } else {
                OrderRow latest = orders.findById(order.getId());
                String latestStatus = latest == null ? null : latest.getStatus();
                if ("PENDING_SERVE".equals(latestStatus) || "SERVING".equals(latestStatus)
                        || "PENDING_EVALUATE".equals(latestStatus) || "COMPLETED".equals(latestStatus)
                        || "REFUNDED".equals(latestStatus)) {
                    process = "ALREADY_PAID";
                    accepted = true;
                } else {
                    RefundOrderRow refund = refunds.fullRefund(latest == null ? order : latest, RefundService.TYPE_FULL,
                            RefundResponsibility.PLATFORM, "PAID_AFTER_CLOSE", "订单已关闭后收到支付，自动全额退款",
                            "refund:" + order.getId() + ":PAID_AFTER_CLOSE", now);
                    process = "ORDER_CLOSED_REFUND";
                    accepted = true;
                    Map<String, Object> out = ack(paymentNo, false, process);
                    out.put("refund", RefundService.view(refund));
                    logCallback(ch, callbackNo, payloadJson, "OK", process, now);
                    return out;
                }
            }
        } else if (orders.markPaid(order.getId(), ch, now) == 1) {
            orders.insertTransitionLog("CONSULT_ORDER", order.getId(), ConsultOrderStatus.PENDING_PAY.name(),
                    ConsultOrderStatus.PENDING_CONFIRM.name(), 0L, "SYSTEM", "PAY_SUCCESS", now);
            notifyCounselor(order, "ORDER_PAID", "收到新订单",
                    "订单 " + order.getOrderNo() + " 已支付，请在 24 小时内确认接单", now);
            process = "SUCCESS";
            accepted = true;
        } else {
            OrderRow latest = orders.findById(order.getId());
            String latestStatus = latest == null ? null : latest.getStatus();
            if (ConsultOrderStatus.PENDING_CONFIRM.name().equals(latestStatus)
                    || ConsultOrderStatus.PENDING_CONSULT.name().equals(latestStatus)
                    || ConsultOrderStatus.PENDING_EVALUATE.name().equals(latestStatus)
                    || ConsultOrderStatus.COMPLETED.name().equals(latestStatus)) {
                process = "ALREADY_PAID";
                accepted = true;
            } else {
                RefundOrderRow refund = refunds.fullRefund(latest == null ? order : latest, RefundService.TYPE_FULL,
                        RefundResponsibility.PLATFORM, "PAID_AFTER_CLOSE", "订单已关闭后收到支付，自动全额退款",
                        "refund:" + order.getId() + ":PAID_AFTER_CLOSE", now);
                process = "ORDER_CLOSED_REFUND";
                accepted = true;
                Map<String, Object> out = ack(paymentNo, false, process);
                out.put("refund", RefundService.view(refund));
                logCallback(ch, callbackNo, payloadJson, "OK", process, now);
                return out;
            }
        }
        logCallback(ch, callbackNo, payloadJson, "OK", process, now);
        Map<String, Object> out = ack(paymentNo, false, process);
        out.put("accepted", accepted);
        return out;
    }

    private void notifyCounselor(OrderRow order, String type, String title, String body, LocalDateTime now) {
        if (order.getCounselorId() == null) return;
        CounselorRow c = counselors.findById(order.getCounselorId());
        if (c == null || c.getUserId() == null) return;
        NotificationRow n = new NotificationRow();
        n.setUserId(c.getUserId());
        n.setUserType(NotificationRow.USER_TYPE_COUNSELOR);
        n.setType(type);
        n.setTitle(title);
        n.setBody(body);
        n.setRefType("CONSULT_ORDER");
        n.setRefId(order.getId());
        n.setCreatedAt(now);
        orders.insertNotification(n);
        events.publish("PAYMENT_SUCCESS", "CONSULT_ORDER", order.getId(),
                "{\"counselorUserId\":" + c.getUserId() + ",\"orderId\":" + order.getId()
                        + ",\"orderNo\":\"" + order.getOrderNo() + "\",\"notificationType\":\"ORDER_PAID\"}");
    }

    private void logCallback(String channel, String callbackNo, String payload, String verifyResult,
                             String processResult, LocalDateTime now) {
        Runnable write = () -> {
            try {
                payments.insertCallbackLog(channel, callbackNo, payload, verifyResult, processResult, now);
            } catch (RuntimeException ignored) {
                // 同 (channel, callback_no) 已落日志（重复回调/重复验签失败）时不阻断应答
            }
        };
        if (logTx == null) {
            write.run();
        } else {
            // 独立新事务落库：验签失败/金额不符会抛 ApiException 回滚外层事务，审计日志不能被一起回滚
            logTx.executeWithoutResult(status -> write.run());
        }
    }

    private static Map<String, Object> ack(String paymentNo, boolean duplicate, String result) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", "SUCCESS");
        m.put("message", "OK");
        m.put("paymentNo", paymentNo);
        m.put("duplicate", duplicate);
        m.put("result", result);
        return m;
    }

    private static String pick(Map<String, Object> b, String... keys) {
        for (String k : keys) {
            Object v = b.get(k);
            if (v != null) {
                String s = String.valueOf(v).trim();
                if (!s.isEmpty()) return s;
            }
        }
        return null;
    }

    private static Long pickAmount(Map<String, Object> b) {
        String direct = pick(b, "amountCent", "amount_cent", "total_fee", "totalFee");
        if (direct != null) return parseLong(direct);
        Object amount = b.get("amount");
        if (amount instanceof Map<?, ?> m) {
            Object total = m.get("total") != null ? m.get("total") : m.get("totalCent");
            if (total != null) return parseLong(String.valueOf(total));
        } else if (amount instanceof Number n) {
            return n.longValue();
        } else if (amount instanceof String s && !s.isBlank()) {
            return parseLong(s);
        }
        return null;
    }

    private static Long parseLong(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String safeJson(Map<String, Object> body) {
        try {
            return JsonUtil.toJson(body);
        } catch (RuntimeException e) {
            return "{}";
        }
    }

    private LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), OrderService.SHANGHAI);
    }

    private static String up(String s) {
        return s == null ? null : s.trim().toUpperCase(Locale.ROOT);
    }
}