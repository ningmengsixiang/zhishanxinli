package com.ruoyi.zhishan.m2;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.order.NotificationRow;
import com.ruoyi.zhishan.order.OrderAppointmentRow;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.order.OrderSnapshotRow;
import com.ruoyi.zhishan.order.RefundOrderRow;
import com.ruoyi.zhishan.presale.ConversationRow;
import com.ruoyi.zhishan.schedule.ScheduleSlotRow;
import com.ruoyi.zhishan.schedule.SpecialRuleRow;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M2 L1：建单锁时段 / 幂等 / 支付超时 / 确认 / 拒单 / 取消（>24h 自助、<24h 协商）/ 确认超时 / 追加预约 / 退款失败（TC-009~015、TC-021、TC-022）。 */
class OrderServiceTest {
    private static final LocalDateTime SLOT1 = LocalDateTime.of(2026, 12, 29, 10, 0); // 距 DEFAULT_NOW 48h

    private M2TestStack stack;
    private long user;
    private long otherUser;
    private CounselorAccount counselor;
    private long productId;

    @BeforeEach void setUp() {
        stack = new M2TestStack();
        user = stack.newUser("13800000101");
        otherUser = stack.newUser("13800000102");
        counselor = stack.newCounselor("13900000101", "林知远");
        productId = stack.onSaleProduct(counselor.id(), "50分钟视频心理咨询", "VIDEO", 30000, 50);
    }

    private ScheduleSlotRow slot1() { return stack.seedSlot(counselor.id(), SLOT1, 50); }

    // ---------------------------------------------------------------- 建单（API-ORDER-01 / TC-009 / TC-010）

    @Test void createOrder_locksSlot_andSnapshotsPriceAndRule() {
        ScheduleSlotRow slot = slot1();
        SpecialRuleRow rule = new SpecialRuleRow();
        rule.setCounselorId(counselor.id());
        rule.setRuleType("CUSTOM");
        rule.setTitle("改期规则");
        rule.setContent("需提前 48 小时改期");
        rule.setEnabled(true);
        stack.s4.scheduleMapper.insertRule(rule);

        Map<String, Object> out = stack.orders.createOrder(user, M2TestStack.createBody(productId, "VIDEO", 2, slot.getId()), null);

        long orderId = ((Number) out.get("orderId")).longValue();
        String orderNo = (String) out.get("orderNo");
        assertEquals("PENDING_PAY", out.get("status"));
        assertEquals("待付款", out.get("statusLabel"));
        assertEquals(30000L, out.get("unitPriceCent"));
        assertEquals(60000L, out.get("totalAmountCent"));
        assertEquals(60000L, out.get("paidAmountCent"));
        assertEquals(2000, out.get("commissionRateBp"));
        assertEquals("2026-12-27T10:15:00+08:00", out.get("payExpireAt"));
        assertNotNull(orderNo);
        assertTrue(orderNo.startsWith("CS20261227"));

        OrderRow row = stack.orderMapper.findById(orderId);
        assertEquals("CONSULT", row.getType());
        assertEquals("2", row.getQuantity());
        assertEquals("0", row.getUsedCount());
        assertEquals("张三", row.getContactName());
        assertEquals("NONE", row.getRefundStatus());
        assertEquals(LocalDateTime.of(2026, 12, 27, 10, 15), row.getPayExpireAt());

        // 快照：价格 / 佣金 / 时长 / 规则 / 预约 JSON / sha256
        OrderSnapshotRow snap = stack.orderMapper.findSnapshot(orderId);
        assertEquals("50分钟视频心理咨询", snap.getProductName());
        assertEquals(30000L, snap.getPriceCent());
        assertEquals(50, snap.getDurationMin());
        assertEquals("VIDEO", snap.getServiceMode());
        assertEquals(2000, snap.getCommissionRateBp());
        assertEquals(64, snap.getSha256().length());
        assertTrue(snap.getRefundRule().contains("24 小时"));
        assertTrue(snap.getSpecialRules().contains("改期规则：需提前 48 小时改期"));
        assertTrue(snap.getAppointmentJson().contains("\"slotId\":" + slot.getId()));

        // 时段已锁定（LOCKED）并挂 orderId/appointmentId，对用户端隐藏
        ScheduleSlotRow locked = stack.s4.scheduleMapper.findById(slot.getId());
        assertEquals(ScheduleSlotRow.LOCKED, locked.getStatus());
        assertEquals(orderId, locked.getOrderId());
        List<OrderAppointmentRow> appts = stack.orderMapper.listAppointments(orderId);
        assertEquals(1, appts.size());
        assertEquals("PENDING_CONFIRM", appts.get(0).getStatus());
        assertEquals(locked.getAppointmentId(), appts.get(0).getId());
        // 用户可约时段列表不再返回该时段
        Map<String, Object> visible = stack.s4.schedules.userSlots(counselor.id(), "2026-12-29", "2026-12-30");
        assertTrue(((List<?>) visible.get("slots")).isEmpty());
    }

    @Test void createOrder_duplicateReplay_sameUserSameSlot_rejectedAndOnlyOneOrder() {
        ScheduleSlotRow slot = slot1();
        Map<String, Object> body = M2TestStack.createBody(productId, "VIDEO", 1, slot.getId());
        stack.orders.createOrder(user, body, "idem-key-001");

        ApiException byIdem = expectApiError(() -> stack.orders.createOrder(user, body, "idem-key-001"));
        assertEquals(ErrorCode.ORDER_IDEMPOTENT_REPLAY.name(), byIdem.errorCode());
        assertEquals("请求重复，请勿重复提交", byIdem.getMessage());

        // 换一个 Idempotency-Key 但同一用户同时段：时段被其活跃订单占用 → 仍是重复提交
        ApiException bySlot = expectApiError(() -> stack.orders.createOrder(user, body, "idem-key-002"));
        assertEquals(ErrorCode.ORDER_IDEMPOTENT_REPLAY.name(), bySlot.errorCode());
        assertEquals("请求重复，请勿重复提交", bySlot.getMessage());

        assertEquals(1, stack.orderMapper.orders.size());
        assertEquals(1, stack.orderMapper.appointments.size());
        assertEquals(1, stack.orderMapper.activeSlotCount(counselor.id()));

        // 另一用户抢同一时段 → 时段不可用
        ApiException other = expectApiError(() -> stack.orders.createOrder(otherUser, body, null));
        assertEquals(ErrorCode.ORDER_SLOT_UNAVAILABLE.name(), other.errorCode());
        assertEquals(1, stack.orderMapper.orders.size());
    }

    @Test void createOrder_validations_productModeSlotMinSessions() {
        ScheduleSlotRow slot = slot1();
        // 不支持的咨询方式（商品仅 VIDEO）
        ApiException badMode = expectApiError(() -> stack.orders.createOrder(user,
                M2TestStack.createBody(productId, "TEXT", 1, slot.getId()), null));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), badMode.errorCode());

        // 商品下架 → ORDER_PRODUCT_UNAVAILABLE
        stack.s4.productMapper.byId.get(productId).setStatus("OFF_SHELF");
        ApiException offShelf = expectApiError(() -> stack.orders.createOrder(user,
                M2TestStack.createBody(productId, "VIDEO", 1, slot.getId()), null));
        assertEquals(ErrorCode.ORDER_PRODUCT_UNAVAILABLE.name(), offShelf.errorCode());
        stack.s4.productMapper.byId.get(productId).setStatus("ON_SALE");

        // 最少预约节数（特殊约定 minSessions=2）
        SpecialRuleRow rule = new SpecialRuleRow();
        rule.setCounselorId(counselor.id());
        rule.setTitle("家庭咨询需预约 2 节以上");
        rule.setContent("至少预约 2 节");
        rule.setEnabled(true);
        rule.setMinSessions(2);
        stack.s4.scheduleMapper.insertRule(rule);
        ApiException minSessions = expectApiError(() -> stack.orders.createOrder(user,
                M2TestStack.createBody(productId, "VIDEO", 1, slot.getId()), null));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), minSessions.errorCode());
        assertTrue(minSessions.getMessage().contains("2"));

        // 必填校验
        Map<String, Object> missing = M2TestStack.createBody(productId, "VIDEO", 2, slot.getId());
        missing.remove("consultationPerson");
        ApiException noContact = expectApiError(() -> stack.orders.createOrder(user, missing, null));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), noContact.errorCode());

        // 时段不属于该咨询师 → ORDER_SLOT_UNAVAILABLE
        CounselorAccount other = stack.newCounselor("13900000102", "陈默");
        ScheduleSlotRow otherSlot = stack.seedSlot(other.id(), SLOT1, 50);
        ApiException wrongSlot = expectApiError(() -> stack.orders.createOrder(user,
                M2TestStack.createBody(productId, "VIDEO", 2, otherSlot.getId()), null));
        assertEquals(ErrorCode.ORDER_SLOT_UNAVAILABLE.name(), wrongSlot.errorCode());
        assertEquals(0, stack.orderMapper.orders.size());
    }

    // ---------------------------------------------------------------- 支付超时（TC-011）

    @Test void scanPayTimeouts_cancelsOrder_releasesSlot_withoutMoneyFlow() {
        ScheduleSlotRow slot = slot1();
        long orderId = stack.createOrder(user, productId, "VIDEO", 1, slot.getId());
        stack.s4.clock.advanceSeconds(15 * 60 + 1);

        int closed = stack.orders.scanPayTimeouts();
        assertEquals(1, closed);

        OrderRow row = stack.orderMapper.findById(orderId);
        assertEquals("CANCELED", row.getStatus());
        assertEquals("PAY_TIMEOUT", row.getCancelReasonCode());
        assertEquals("支付超时自动关闭", row.getCancelReason());
        assertEquals("NONE", row.getRefundStatus());
        assertEquals("CANCELED", stack.orderMapper.listAppointments(orderId).get(0).getStatus());
        ScheduleSlotRow slotAfter = stack.s4.scheduleMapper.findById(slot.getId());
        assertEquals(ScheduleSlotRow.AVAILABLE, slotAfter.getStatus());
        assertNull(slotAfter.getOrderId());
        assertNull(slotAfter.getAppointmentId());
        assertTrue(stack.refundMapper.refunds.isEmpty(), "支付超时无资金流水");
        assertTrue(stack.paymentMapper.payments.isEmpty());
        assertTrue(stack.orderMapper.notifications.isEmpty());
        // 再次扫描不重复处理
        assertEquals(0, stack.orders.scanPayTimeouts());
        // 已超时关闭后可重新被其他用户预约
        long order2 = stack.createOrder(otherUser, productId, "VIDEO", 1, slot.getId());
        assertEquals("PENDING_PAY", stack.orderMapper.findById(order2).getStatus());
    }

    // ---------------------------------------------------------------- 确认接单（TC-013）

    @Test void confirm_booksSlot_createsConversation_notifiesUser() {
        ScheduleSlotRow slot = slot1();
        long orderId = paidOrder(slot);
        String orderNo = stack.orderMapper.findById(orderId).getOrderNo();

        // 非该单咨询师不可确认
        ApiException forbidden = expectApiError(() -> stack.orders.confirm(user, orderId));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), forbidden.errorCode());
        CounselorAccount other = stack.newCounselor("13900000103", "陈默");
        ApiException otherCounselor = expectApiError(() -> stack.orders.confirm(other.userId(), orderId));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), otherCounselor.errorCode());

        Map<String, Object> out = stack.orders.confirm(counselor.userId(), orderId);
        assertEquals("PENDING_CONSULT", out.get("status"));
        assertEquals("待咨询", out.get("statusLabel"));
        assertEquals("PENDING_SERVE", out.get("subStatus"));
        assertEquals("待服务", out.get("subStatusLabel"));
        assertNotNull(out.get("conversationId"));

        OrderRow row = stack.orderMapper.findById(orderId);
        assertEquals("PENDING_CONSULT", row.getStatus());
        assertEquals("PENDING_SERVE", row.getSubStatus());
        assertNotNull(row.getConfirmedAt());
        assertEquals("CONFIRMED", stack.orderMapper.listAppointments(orderId).get(0).getStatus());
        assertEquals(ScheduleSlotRow.BOOKED, stack.s4.scheduleMapper.findById(slot.getId()).getStatus());

        ConversationRow conv = stack.orderMapper.findOrderConversation(orderId);
        assertNotNull(conv);
        assertEquals("ORDER", conv.getType());
        assertEquals("PENDING", conv.getStatus());
        assertEquals(user, conv.getUserId());
        assertEquals(counselor.id(), conv.getCounselorId());
        assertEquals(false, conv.getReadOnly());

        NotificationRow n = stack.orderMapper.notifications.stream()
                .filter(x -> "ORDER_CONFIRMED".equals(x.getType())).findFirst().orElseThrow();
        assertEquals(user, n.getUserId());
        assertEquals("USER", n.getUserType());
        assertTrue(n.getBody().contains(orderNo));
        assertTrue(stack.orderMapper.notifications.stream()
                .anyMatch(x -> x.getUserId() == counselor.userId() && "ORDER_PAID".equals(x.getType())));
        assertTrue(stack.orderMapper.logsOf("CONSULT_ORDER").stream()
                .anyMatch(l -> "PENDING_CONFIRM".equals(l[2]) && "PENDING_CONSULT".equals(l[3]) && "COUNSELOR_CONFIRM".equals(l[6])));

        // 重复确认 → 409 状态冲突
        ApiException again = expectApiError(() -> stack.orders.confirm(counselor.userId(), orderId));
        assertEquals(ErrorCode.ORDER_STATE_CONFLICT.name(), again.errorCode());
    }

    // ---------------------------------------------------------------- 拒单（TC-014）

    @Test void reject_requiresReason_thenCancels_releasesSlot_refundsBothSidesNotified() {
        ScheduleSlotRow slot = slot1();
        long orderId = paidOrder(slot);

        ApiException noReason = expectApiError(() -> stack.orders.reject(counselor.userId(), orderId, "SCHEDULE_CONFLICT", " "));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), noReason.errorCode());
        ApiException forbidden = expectApiError(() -> stack.orders.reject(user, orderId, "R1", "临时有事"));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), forbidden.errorCode());

        Map<String, Object> out = stack.orders.reject(counselor.userId(), orderId, "SCHEDULE_CONFLICT", "临时有急诊");
        assertEquals("CANCELED", out.get("status"));
        assertEquals("REFUNDED", out.get("refundStatus"));
        @SuppressWarnings("unchecked")
        Map<String, Object> refund = (Map<String, Object>) out.get("refund");
        assertEquals("REFUNDED", refund.get("status"));
        assertEquals("已退款", refund.get("statusLabel"));
        assertEquals(30000L, refund.get("amountCent"));
        assertEquals("COUNSELOR", refund.get("responsibility"));
        assertTrue(String.valueOf(refund.get("refundNo")).startsWith("RF20261227"));

        OrderRow row = stack.orderMapper.findById(orderId);
        assertEquals("CANCELED", row.getStatus());
        assertEquals("SCHEDULE_CONFLICT", row.getCancelReasonCode());
        assertEquals("临时有急诊", row.getCancelReason());
        assertEquals("REFUNDED", row.getRefundStatus());
        assertEquals("CANCELED", stack.orderMapper.listAppointments(orderId).get(0).getStatus());
        ScheduleSlotRow released = stack.s4.scheduleMapper.findById(slot.getId());
        assertEquals(ScheduleSlotRow.AVAILABLE, released.getStatus());
        assertNull(released.getOrderId());

        // 通知双方（用户 + 咨询师）：支付成功 1 条 ORDER_PAID + 拒单用户 1 条 + 拒单咨询师 1 条
        assertEquals(3, stack.orderMapper.notifications.size());
        assertEquals(2, stack.orderMapper.notifications.stream().filter(n -> "ORDER_REJECTED".equals(n.getType())).count());
        assertTrue(stack.orderMapper.notifications.stream().anyMatch(n -> n.getUserId() == user && "ORDER_REJECTED".equals(n.getType())));
        assertTrue(stack.orderMapper.notifications.stream().anyMatch(n -> n.getUserId() == counselor.userId() && "COUNSELOR".equals(n.getUserType())));
        // 退款流水：REFUND_ORDER PENDING_REVIEW→APPROVED→REFUNDED
        List<String[]> refundLogs = stack.orderMapper.logsOf("REFUND_ORDER");
        assertEquals(2, refundLogs.size());
        assertEquals("REFUNDED", refundLogs.get(1)[3]);
        assertEquals(1, stack.gateway.calls.size());
        assertTrue(stack.gateway.calls.get(0).contains("|WECHAT|30000"));

        // 已取消订单不可再确认
        ApiException confirmAfter = expectApiError(() -> stack.orders.confirm(counselor.userId(), orderId));
        assertEquals(ErrorCode.ORDER_STATE_CONFLICT.name(), confirmAfter.errorCode());
    }

    @Test void reject_refundGatewayFailure_marksRefundFailed() {
        ScheduleSlotRow slot = slot1();
        long orderId = paidOrder(slot);
        stack.gateway.success = false;
        Map<String, Object> out = stack.orders.reject(counselor.userId(), orderId, "R1", "临时有事");
        assertEquals("FAILED", out.get("refundStatus"));
        @SuppressWarnings("unchecked")
        Map<String, Object> refund = (Map<String, Object>) out.get("refund");
        assertEquals("FAILED", refund.get("status"));
        assertEquals("退款失败", refund.get("statusLabel"));
        assertEquals("FAILED", stack.orderMapper.findById(orderId).getRefundStatus());
        List<String[]> refundLogs = stack.orderMapper.logsOf("REFUND_ORDER");
        assertEquals("APPROVED", refundLogs.get(0)[3]);
        assertEquals("FAILED", refundLogs.get(1)[3]);
    }

    // ---------------------------------------------------------------- 用户取消（TC-021 / TC-022）

    @Test void cancel_pendingPay_cancelsWithoutRefund() {
        ScheduleSlotRow slot = slot1();
        long orderId = stack.createOrder(user, productId, "VIDEO", 1, slot.getId());

        ApiException noReason = expectApiError(() -> stack.orders.cancel(user, orderId, ""));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), noReason.errorCode());
        ApiException notOwner = expectApiError(() -> stack.orders.cancel(otherUser, orderId, "不想要了"));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), notOwner.errorCode());

        Map<String, Object> out = stack.orders.cancel(user, orderId, "暂时不需要了");
        assertEquals("CANCELED", out.get("status"));
        assertNull(out.get("refund"));
        assertEquals("NONE", out.get("refundStatus"));
        OrderRow row = stack.orderMapper.findById(orderId);
        assertEquals("CANCELED", row.getStatus());
        assertEquals("USER_CANCEL", row.getCancelReasonCode());
        assertEquals("暂时不需要了", row.getCancelReason());
        assertEquals("NONE", row.getRefundStatus());
        assertEquals(ScheduleSlotRow.AVAILABLE, stack.s4.scheduleMapper.findById(slot.getId()).getStatus());
        assertTrue(stack.refundMapper.refunds.isEmpty());
    }

    @Test void cancel_pendingConsult_moreThan24h_selfCancel_refunds_andConversationReadOnly() {
        ScheduleSlotRow slot = slot1(); // 12-29 10:00，now 12-27 10:00 → 48h
        long orderId = paidOrder(slot);
        stack.orders.confirm(counselor.userId(), orderId);

        Map<String, Object> out = stack.orders.cancel(user, orderId, "行程有变");
        assertEquals("CANCELED", out.get("status"));
        assertEquals("REFUNDED", out.get("refundStatus"));
        assertEquals(true, out.get("conversationReadOnly"));

        OrderRow row = stack.orderMapper.findById(orderId);
        assertEquals("CANCELED", row.getStatus());
        assertEquals("REFUNDED", row.getRefundStatus());
        assertEquals("CANCELED", stack.orderMapper.listAppointments(orderId).get(0).getStatus());
        ScheduleSlotRow released = stack.s4.scheduleMapper.findById(slot.getId());
        assertEquals(ScheduleSlotRow.AVAILABLE, released.getStatus());
        ConversationRow conv = stack.orderMapper.findOrderConversation(orderId);
        assertEquals("ENDED", conv.getStatus());
        assertEquals(true, conv.getReadOnly());
        assertEquals("ORDER_CANCELED", conv.getEndReason());
        RefundOrderRow refund = stack.refundMapper.listByOrder(orderId).get(0);
        assertEquals("REFUNDED", refund.getStatus());
        assertEquals("PLATFORM", refund.getResponsibility());
        assertEquals("USER_CANCEL", refund.getReasonCode());
        assertEquals(30000L, refund.getAmountCent());
        assertTrue(stack.orderMapper.notifications.stream().anyMatch(n -> n.getUserId() == counselor.userId() && "ORDER_CANCELED".equals(n.getType())));
    }

    @Test void cancel_pendingConsult_within24h_requiresNegotiation_notCanceled() {
        ScheduleSlotRow slot = slot1();
        long orderId = paidOrder(slot);
        stack.orders.confirm(counselor.userId(), orderId);
        stack.s4.clock.advanceSeconds(25 * 3600); // now 12-28 11:00，距 12-29 10:00 仅 23h

        ApiException ex = expectApiError(() -> stack.orders.cancel(user, orderId, "临时有事"));
        assertEquals(ErrorCode.ORDER_STATE_CONFLICT.name(), ex.errorCode());
        assertTrue(ex.getMessage().contains("24 小时"), ex.getMessage());
        assertTrue(ex.getMessage().contains("协商"), ex.getMessage());

        OrderRow row = stack.orderMapper.findById(orderId);
        assertEquals("PENDING_CONSULT", row.getStatus());
        assertEquals(ScheduleSlotRow.BOOKED, stack.s4.scheduleMapper.findById(slot.getId()).getStatus());
        assertTrue(stack.refundMapper.refunds.isEmpty());
        assertFalse(stack.orderMapper.findOrderConversation(orderId).getReadOnly());
    }

    @Test void cancel_pendingConfirm_notAllowedByUser_requiresCounselorOrTimeout() {
        // SDD §4.1：待确认阶段（已支付待咨询师确认）用户不可自助取消，需等待确认/拒单/超时
        ScheduleSlotRow slot = slot1();
        long orderId = paidOrder(slot); // PENDING_CONFIRM，未确认
        ApiException ex = expectApiError(() -> stack.orders.cancel(user, orderId, "不需要了"));
        assertEquals(ErrorCode.ORDER_STATE_CONFLICT.name(), ex.errorCode());
        assertTrue(ex.getMessage().contains("客服"), ex.getMessage());
        assertEquals("PENDING_CONFIRM", stack.orderMapper.findById(orderId).getStatus());
        assertEquals(ScheduleSlotRow.LOCKED, stack.s4.scheduleMapper.findById(slot.getId()).getStatus());
        assertTrue(stack.refundMapper.refunds.isEmpty());
        // 详情取消策略一致
        Map<String, Object> detail = stack.queries.detail(user, orderId);
        @SuppressWarnings("unchecked")
        Map<String, Object> policy = (Map<String, Object>) detail.get("cancelPolicy");
        assertEquals(false, policy.get("selfCancelAllowed"));
        @SuppressWarnings("unchecked")
        Map<String, Object> perms = (Map<String, Object>) detail.get("permissions");
        assertEquals(false, perms.get("canCancel"));
    }

    // ---------------------------------------------------------------- 确认超时（TC-015）

    @Test void scanConfirmTimeouts_autoCancels_refunds_releasesSlot_notifiesUser() {
        ScheduleSlotRow slot = slot1();
        long orderId = paidOrder(slot); // paid_at = 12-27 10:00
        stack.s4.clock.advanceSeconds(24 * 3600 + 60); // 12-28 10:01

        assertEquals(0, stack.orders.scanPayTimeouts());
        assertEquals(1, stack.orders.scanConfirmTimeouts());

        OrderRow row = stack.orderMapper.findById(orderId);
        assertEquals("CANCELED", row.getStatus());
        assertEquals("CONFIRM_TIMEOUT", row.getCancelReasonCode());
        assertEquals("REFUNDED", row.getRefundStatus());
        assertEquals("CANCELED", stack.orderMapper.listAppointments(orderId).get(0).getStatus());
        assertEquals(ScheduleSlotRow.AVAILABLE, stack.s4.scheduleMapper.findById(slot.getId()).getStatus());
        RefundOrderRow refund = stack.refundMapper.listByOrder(orderId).get(0);
        assertEquals("REFUNDED", refund.getStatus());
        assertEquals("COUNSELOR", refund.getResponsibility());
        assertEquals("CONFIRM_TIMEOUT", refund.getReasonCode());
        assertEquals("refund:" + orderId + ":CONFIRM_TIMEOUT", refund.getIdempotencyKey());
        assertTrue(stack.orderMapper.notifications.stream().anyMatch(n -> n.getUserId() == user && "ORDER_CONFIRM_TIMEOUT".equals(n.getType())));
        // 再次扫描不重复处理
        assertEquals(0, stack.orders.scanConfirmTimeouts());
        assertEquals(1, stack.refundMapper.refunds.size());
    }

    @Test void confirm_afterTimeout_expiresOrderAndRefunds() {
        ScheduleSlotRow slot = slot1();
        long orderId = paidOrder(slot);
        stack.s4.clock.advanceSeconds(24 * 3600 + 60);
        ApiException ex = expectApiError(() -> stack.orders.confirm(counselor.userId(), orderId));
        assertEquals(ErrorCode.ORDER_STATE_CONFLICT.name(), ex.errorCode());
        assertTrue(ex.getMessage().contains("超时"));
        assertEquals("CANCELED", stack.orderMapper.findById(orderId).getStatus());
        assertEquals("REFUNDED", stack.orderMapper.findById(orderId).getRefundStatus());
    }

    // ---------------------------------------------------------------- 追加预约（API-ORDER-08）

    @Test void addAppointment_booksExtraSlot_andRespectsQuantityAndOwnership() {
        ScheduleSlotRow slotA = slot1();
        long orderId = paidOrder(slotA);
        stack.orders.confirm(counselor.userId(), orderId);
        // 修正为 2 次订单：直接以 quantity=2 重建
        ScheduleSlotRow slotB = stack.seedSlot(counselor.id(), SLOT1.plusDays(1), 50);
        long multi = stack.createOrder(user, productId, "VIDEO", 2, slotB.getId());
        payAndCallback(multi, "VIDEO");
        stack.orders.confirm(counselor.userId(), multi);
        // multi 订单已含 1 个已确认预约 → 再追加 1 次
        ScheduleSlotRow slotC = stack.seedSlot(counselor.id(), SLOT1.plusDays(2), 50);
        Map<String, Object> added = stack.orders.addAppointment(user, multi, slotC.getId());
        assertEquals(2, added.get("seq"));
        @SuppressWarnings("unchecked")
        Map<String, Object> av = (Map<String, Object>) added.get("appointment");
        assertEquals("CONFIRMED", av.get("status"));
        assertEquals(ScheduleSlotRow.BOOKED, stack.s4.scheduleMapper.findById(slotC.getId()).getStatus());
        assertEquals(2, stack.orderMapper.listAppointments(multi).size());

        // 次数用完 → ORDER_STATE_CONFLICT
        ScheduleSlotRow slotD = stack.seedSlot(counselor.id(), SLOT1.plusDays(3), 50);
        ApiException usedUp = expectApiError(() -> stack.orders.addAppointment(user, multi, slotD.getId()));
        assertEquals(ErrorCode.ORDER_STATE_CONFLICT.name(), usedUp.errorCode());
        assertTrue(usedUp.getMessage().contains("次数"));

        // 非本人 → AUTH_FORBIDDEN
        ApiException notOwner = expectApiError(() -> stack.orders.addAppointment(otherUser, multi, slotD.getId()));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), notOwner.errorCode());

        // 未确认（PENDING_PAY）订单不可预约
        ScheduleSlotRow slotE = stack.seedSlot(counselor.id(), SLOT1.plusDays(4), 50);
        long unpaid = stack.createOrder(user, productId, "VIDEO", 1, slotE.getId());
        ApiException notConfirmed = expectApiError(() -> stack.orders.addAppointment(user, unpaid, slotD.getId()));
        assertEquals(ErrorCode.ORDER_STATE_CONFLICT.name(), notConfirmed.errorCode());

        // 已被其他订单占用的时段 → ORDER_SLOT_UNAVAILABLE
        ScheduleSlotRow slotH = stack.seedSlot(counselor.id(), SLOT1.plusDays(5), 50);
        long second = stack.createOrder(user, productId, "VIDEO", 2, slotH.getId());
        payAndCallback(second, "VIDEO");
        stack.orders.confirm(counselor.userId(), second);
        ApiException booked = expectApiError(() -> stack.orders.addAppointment(user, second, slotC.getId()));
        assertEquals(ErrorCode.ORDER_SLOT_UNAVAILABLE.name(), booked.errorCode());
    }

    // ---------------------------------------------------------------- 工具

    private long paidOrder(ScheduleSlotRow slot) {
        long orderId = stack.createOrder(user, productId, "VIDEO", 1, slot.getId());
        payAndCallback(orderId, "VIDEO");
        return orderId;
    }

    private void payAndCallback(long orderId, String mode) {
        Map<String, Object> pay = stack.payments.payParams(user, orderId, "wechat");
        String paymentNo = (String) pay.get("paymentNo");
        long amount = ((Number) pay.get("amountCent")).longValue();
        String tradeNo = "WX" + orderId + "T" + System.nanoTime();
        Map<String, Object> cb = stack.callbackBody("WECHAT", paymentNo, tradeNo, "SUCCESS", amount);
        Map<String, Object> res = stack.payments.callback("wechat", cb);
        assertEquals("SUCCESS", res.get("code"));
    }

    private static ApiException expectApiError(org.junit.jupiter.api.function.Executable action) {
        return com.ruoyi.zhishan.s4.S4TestStack.expectApiError(action);
    }
}