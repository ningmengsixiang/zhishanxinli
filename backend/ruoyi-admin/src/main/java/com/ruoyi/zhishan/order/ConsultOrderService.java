package com.ruoyi.zhishan.order;

import java.util.*;

/** TC-009..012 domain slice: create order, lock slot, pay callback idempotency, payment timeout. */
public final class ConsultOrderService {
    public static final String PENDING_PAY = "待付款";
    public static final String PENDING_CONFIRM = "待确认";
    public static final String CANCELED = "已取消";
    public static final String DUPLICATE_MESSAGE = "请求重复，请勿重复提交";

    public record Order(String id, long slotId, String state, long priceCent, int commissionRateBp, int durationMin) {}
    public record CreateResult(Order order, String message) {}

    private final Map<Long, String> slotState = new HashMap<>();
    private final Map<String, Order> orders = new LinkedHashMap<>();
    private final List<String> paymentLedger = new ArrayList<>();
    private int seq = 0;
    private int timeoutTasks = 0;

    public synchronized CreateResult createOrder(long slotId, int durationMin, long priceCent, int commissionRateBp) {
        if ("LOCKED".equals(slotState.get(slotId))) return new CreateResult(null, DUPLICATE_MESSAGE);
        String id = "order-" + (++seq);
        var order = new Order(id, slotId, PENDING_PAY, priceCent, commissionRateBp, durationMin);
        orders.put(id, order);
        slotState.put(slotId, "LOCKED");
        timeoutTasks++;
        return new CreateResult(order, null);
    }

    public synchronized String payCallback(String orderId, boolean validSignature) { if (!validSignature) return "INVALID_SIGNATURE"; return payCallback(orderId); }

    public synchronized String payCallback(String orderId) {
        var o = orders.get(orderId);
        if (o.state().equals(PENDING_CONFIRM)) return "SUCCESS"; // duplicate callback: no new ledger
        if (o.state().equals(PENDING_PAY)) {
            orders.put(orderId, new Order(o.id(), o.slotId(), PENDING_CONFIRM, o.priceCent(), o.commissionRateBp(), o.durationMin()));
            paymentLedger.add(orderId);
            slotState.put(o.slotId(), "BOOKED");
        }
        return "SUCCESS";
    }

    public synchronized void expirePayment(String orderId) {
        var o = orders.get(orderId);
        if (o.state().equals(PENDING_PAY)) {
            orders.put(orderId, new Order(o.id(), o.slotId(), CANCELED, o.priceCent(), o.commissionRateBp(), o.durationMin()));
            slotState.remove(o.slotId());
        }
    }

    public Order order(String id) { return orders.get(id); }
    public int ledgerCount() { return paymentLedger.size(); }
    public int timeoutTaskCount() { return timeoutTasks; }
    public boolean isSlotVisibleToUser(long slotId) { String s = slotState.get(slotId); return !("LOCKED".equals(s) || "BOOKED".equals(s)); }
    public List<Order> allOrders() { return List.copyOf(orders.values()); }

    public static final String PENDING_CONSULT = "待咨询";
    private final Set<String> refunds = new LinkedHashSet<>();
    private boolean conversationCreated;
    private int userNotices, counselorNotices, confirmTimeoutCancelled;

    public synchronized boolean confirm(String orderId) {
        var o = orders.get(orderId);
        if (o == null || !PENDING_CONFIRM.equals(o.state())) return false;
        orders.put(orderId, new Order(o.id(), o.slotId(), PENDING_CONSULT, o.priceCent(), o.commissionRateBp(), o.durationMin()));
        conversationCreated = true; userNotices++; confirmTimeoutCancelled++;
        return true;
    }
    public synchronized boolean reject(String orderId, String reason) {
        var o = orders.get(orderId);
        if (o == null || !PENDING_CONFIRM.equals(o.state()) || reason == null || reason.isBlank()) return false;
        orders.put(orderId, new Order(o.id(), o.slotId(), CANCELED, o.priceCent(), o.commissionRateBp(), o.durationMin()));
        refunds.add(orderId); slotState.remove(o.slotId()); userNotices++; counselorNotices++;
        return true;
    }
    public synchronized void expireConfirm(String orderId) {
        var o = orders.get(orderId);
        if (o != null && PENDING_CONFIRM.equals(o.state())) {
            orders.put(orderId, new Order(o.id(), o.slotId(), CANCELED, o.priceCent(), o.commissionRateBp(), o.durationMin()));
            refunds.add(orderId); slotState.remove(o.slotId()); userNotices++; confirmTimeoutCancelled++;
        }
    }
    public boolean hasRefund(String orderId) { return refunds.contains(orderId); }
    public boolean isConversationCreated() { return conversationCreated; }
    public int userNoticeCount() { return userNotices; }
    public int counselorNoticeCount() { return counselorNotices; }
    public int confirmTimeoutCancelledCount() { return confirmTimeoutCancelled; }
}