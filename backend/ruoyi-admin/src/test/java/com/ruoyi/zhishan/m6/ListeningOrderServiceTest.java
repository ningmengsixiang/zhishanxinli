package com.ruoyi.zhishan.m6;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.listen.DispatchRecordRow;
import com.ruoyi.zhishan.order.NotificationRow;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.order.RefundOrderRow;
import com.ruoyi.zhishan.s4.S4TestStack;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M6 L1 订单/派单/接单/超时/结束评价（TK-033 / TK-034 / TK-035；TC-026 ~ TC-030）。 */
class ListeningOrderServiceTest {
    private M6TestStack s;
    private long user;
    private CounselorAccount counselor;
    private long welfarePkg;
    private long paidPkg;

    @BeforeEach void setUp() {
        s = new M6TestStack();
        user = s.newUser("13800006201");
        counselor = s.newListeningCounselor("13900006201", "苏清和");
        welfarePkg = s.seedPackage(counselor.id(), "公益倾听 25 分钟", 0L, 25, true);
        paidPkg = s.seedPackage(counselor.id(), "深度倾诉 25 分钟", 5000L, 25, false);
    }

    private static Map<String, Object> createBody(long packageId, String mode) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("packageId", packageId);
        b.put("serviceMode", mode);
        return b;
    }

    private OrderRow orderOf(Map<String, Object> out) {
        return s.m4.im3.m2.orderMapper.findById(((Number) out.get("orderId")).longValue());
    }

    private DispatchRecordRow dispatchOf(long orderId) {
        return s.listenMapper.findLatestDispatchByOrder(orderId);
    }

    private List<NotificationRow> notifications(long userId, String type) {
        return s.m4.im3.m2.orderMapper.notifications.stream()
                .filter(n -> n.getUserId() != null && n.getUserId() == userId && type.equals(n.getType())).toList();
    }

    @Test void freePackage_createsPendingServeOrderAndWaitingDispatch_withTimeoutAndCounselorNotice() {
        Map<String, Object> out = s.orders.createOrder(user, createBody(welfarePkg, "TEXT"), null);
        assertEquals("PENDING_SERVE", out.get("status"));
        assertEquals("待服务", out.get("statusLabel"));
        assertEquals("LISTENING", out.get("type"));
        assertEquals(false, out.get("needPay"));
        assertNull(out.get("payExpireAt"));
        assertTrue(String.valueOf(out.get("orderNo")).startsWith("LS"));

        OrderRow o = orderOf(out);
        assertEquals("LISTENING", o.getType());
        assertEquals("PENDING_SERVE", o.getStatus());
        assertEquals(welfarePkg, o.getPackageId());
        assertEquals(counselor.id(), o.getCounselorId());
        assertEquals(0L, o.getPaidAmountCent());
        assertEquals(0L, o.getUnitPriceCent());
        assertEquals(2000, o.getCommissionRateBp());
        assertEquals("TEXT", o.getServiceMode());
        assertEquals(25, s.m4.im3.m2.orderMapper.findSnapshot(o.getId()).getDurationMin());
        assertEquals("公益倾听 25 分钟", s.m4.im3.m2.orderMapper.findSnapshot(o.getId()).getProductName());

        DispatchRecordRow d = dispatchOf(o.getId());
        assertNotNull(d);
        assertEquals("WAITING", d.getStatus());
        assertEquals("等待接单", DispatchRecordRow.statusLabel(d.getStatus()));
        assertNotNull(out.get("dispatch"));
        assertEquals(d.getId(), ((Number) ((Map<?, ?>) out.get("dispatch")).get("dispatchId")).longValue());
        assertEquals(s.nowLocal().plusSeconds(60), d.getTimeoutAt());
        assertEquals(1, notifications(counselor.userId(), "LISTENING_DISPATCH").size());
        assertTrue(s.m4.im3.m2.orderMapper.logsOf("LISTENING_ORDER").stream()
                .anyMatch(l -> "NEW".equals(l[2]) && "PENDING_SERVE".equals(l[3]) && "CREATE_FREE".equals(l[6])));

        // 幂等键重复提交返回同一订单，不重复建单/派单/通知
        long orderCount = s.m4.im3.m2.orderMapper.orders.size();
        Map<String, Object> dup = s.orders.createOrder(user, createBody(welfarePkg, "TEXT"), "idem-free-1");
        Map<String, Object> dup2 = s.orders.createOrder(user, createBody(welfarePkg, "TEXT"), "idem-free-1");
        assertEquals(dup.get("orderId"), dup2.get("orderId"));
        assertEquals(orderCount + 1, s.m4.im3.m2.orderMapper.orders.size());
    }

    @Test void paidPackage_createsPendingPay_thenCallbackCreatesDispatch_andIsIdempotent() {
        Map<String, Object> out = s.orders.createOrder(user, createBody(paidPkg, "VOICE"), null);
        assertEquals("PENDING_PAY", out.get("status"));
        assertEquals(true, out.get("needPay"));
        assertEquals(5000L, ((Number) out.get("priceCent")).longValue());
        assertEquals(s.nowLocal().plusMinutes(15).toString().substring(0, 16), String.valueOf(out.get("payExpireAt")).substring(0, 16));
        OrderRow o = orderOf(out);
        assertNull(dispatchOf(o.getId()), "付费包未支付前不派单");
        assertEquals(0, notifications(counselor.userId(), "LISTENING_DISPATCH").size());

        Map<String, Object> pay = s.payments.payParams(user, o.getId(), "WECHAT");
        String paymentNo = String.valueOf(pay.get("paymentNo"));
        Map<String, Object> cb = s.callbackBody("WECHAT", paymentNo, "WX-LS-001", "SUCCESS", 5000);
        Map<String, Object> res = s.payments.callback("wechat", cb);
        assertEquals("SUCCESS", res.get("result"));
        assertEquals(true, res.get("accepted"));
        assertEquals("PENDING_SERVE", orderOf(out).getStatus());
        DispatchRecordRow d = dispatchOf(o.getId());
        assertNotNull(d);
        assertEquals("WAITING", d.getStatus());
        assertEquals(s.nowLocal().plusSeconds(60), d.getTimeoutAt());
        assertEquals(1, notifications(counselor.userId(), "LISTENING_DISPATCH").size());
        assertTrue(s.m4.im3.m2.orderMapper.logsOf("LISTENING_ORDER").stream()
                .anyMatch(l -> "PENDING_PAY".equals(l[2]) && "PENDING_SERVE".equals(l[3]) && "PAY_SUCCESS".equals(l[6])));

        // 重复回调：幂等成功，不重复建派单/通知
        Map<String, Object> dup = s.payments.callback("wechat", cb);
        assertEquals("SUCCESS", dup.get("result"));
        assertEquals(true, dup.get("duplicate"));
        assertEquals(1, notifications(counselor.userId(), "LISTENING_DISPATCH").size());
        assertEquals(1, s.listenMapper.dispatches.values().stream().filter(x -> x.getOrderId() == o.getId()).count());
    }

    @Test void create_rejectsBusyOfflineUnqualifiedAndInvalidParams() {
        s.setWorkStatus(counselor.id(), "BUSY");
        ApiException busy = S4TestStack.expectApiError(() -> s.orders.createOrder(user, createBody(welfarePkg, "TEXT"), null));
        assertEquals("ORDER_STATE_CONFLICT", busy.errorCode());
        assertTrue(busy.getMessage().contains("忙碌中"));

        s.setWorkStatus(counselor.id(), "OFFLINE");
        ApiException off = S4TestStack.expectApiError(() -> s.orders.createOrder(user, createBody(welfarePkg, "TEXT"), null));
        assertEquals("ORDER_STATE_CONFLICT", off.errorCode());
        assertTrue(off.getMessage().contains("不在线"));

        // 非倾听师（未认证 LISTENER）的服务包同样不可发起
        CounselorAccount normal = s.m4.newCounselor("13900006202", "普通咨询师");
        long normalPkg = s.seedPackage(normal.id(), "普通服务包", 1000L, 25, false);
        ApiException unq = S4TestStack.expectApiError(() -> s.orders.createOrder(user, createBody(normalPkg, "TEXT"), null));
        assertEquals("ORDER_STATE_CONFLICT", unq.errorCode());

        s.setWorkStatus(counselor.id(), "ONLINE");
        ApiException noSuchPkg = S4TestStack.expectApiError(() -> s.orders.createOrder(user, createBody(999999L, "TEXT"), null));
        assertEquals("ORDER_PRODUCT_UNAVAILABLE", noSuchPkg.errorCode());
        s.listenMapper.packages.get(paidPkg).setStatus("OFF_SHELF");
        ApiException offShelf = S4TestStack.expectApiError(() -> s.orders.createOrder(user, createBody(paidPkg, "TEXT"), null));
        assertEquals("ORDER_PRODUCT_UNAVAILABLE", offShelf.errorCode());

        ApiException badMode = S4TestStack.expectApiError(() -> s.orders.createOrder(user, createBody(welfarePkg, "ONSITE"), null));
        assertEquals("COMMON_PARAM_INVALID", badMode.errorCode());
        assertEquals("倾诉方式仅支持 TEXT / VOICE / VIDEO", badMode.getMessage());
        ApiException noMode = S4TestStack.expectApiError(() -> s.orders.createOrder(user, createBody(welfarePkg, null), null));
        assertEquals("COMMON_PARAM_INVALID", noMode.errorCode());
        ApiException noPkg = S4TestStack.expectApiError(() -> s.orders.createOrder(user, Map.of("serviceMode", "TEXT"), null));
        assertEquals("COMMON_PARAM_INVALID", noPkg.errorCode());
        assertEquals(0, s.m4.im3.m2.orderMapper.orders.size());
    }

    @Test void accept_createsServingConversationWithTimer_andNotifiesUser_andBlocksRepeatOrOutsider() {
        Map<String, Object> created = s.orders.createOrder(user, createBody(welfarePkg, "VIDEO"), null);
        long orderId = ((Number) created.get("orderId")).longValue();
        long dispatchId = dispatchOf(orderId).getId();
        CounselorAccount other = s.newListeningCounselor("13900006203", "周予安");

        ApiException wrong = S4TestStack.expectApiError(() -> s.orders.accept(other.userId(), dispatchId));
        assertEquals("AUTH_FORBIDDEN", wrong.errorCode());
        assertEquals("无权接单该派单", wrong.getMessage());
        ApiException missing = S4TestStack.expectApiError(() -> s.orders.accept(counselor.userId(), 999999L));
        assertEquals("COMMON_PARAM_INVALID", missing.errorCode());

        Map<String, Object> out = s.orders.accept(counselor.userId(), dispatchId);
        assertEquals("SERVING", out.get("orderStatus"));
        assertEquals("服务中", out.get("orderStatusLabel"));
        assertEquals("ACCEPTED", out.get("dispatchStatus"));
        assertEquals("接单成功", out.get("dispatchStatusLabel"));
        assertEquals(1500, ((Number) out.get("baseDurationSec")).intValue());
        assertEquals(25, ((Number) out.get("durationMin")).intValue());
        long convId = ((Number) out.get("conversationId")).longValue();
        assertEquals(convId, ((Number) out.get("sessionId")).longValue());
        assertEquals(true, out.get("canEnterSession"));

        OrderRow o = s.m4.im3.m2.orderMapper.findById(orderId);
        assertEquals("SERVING", o.getStatus());
        assertEquals(s.nowLocal(), o.getConfirmedAt());
        DispatchRecordRow d = s.listenMapper.findDispatchById(dispatchId);
        assertEquals("ACCEPTED", d.getStatus());
        assertEquals(s.nowLocal(), d.getAcceptedAt());
        ImConversationRow conv = s.m4.im3.imMapper.conversation(convId);
        assertEquals("ORDER", conv.getType());
        assertEquals(orderId, conv.getOrderId());
        assertEquals("SERVING", conv.getStatus());
        assertEquals(false, conv.getReadOnly());
        assertEquals(s.nowLocal(), conv.getStartedAt());
        assertEquals("1500", conv.getBaseDurationSec());
        assertEquals("0", conv.getExtraDurationSec());
        assertEquals("VIDEO", o.getServiceMode());
        assertEquals(1, notifications(user, "LISTENING_ACCEPTED").size());
        assertTrue(s.m4.im3.m2.orderMapper.logsOf("LISTENING_ORDER").stream()
                .anyMatch(l -> "PENDING_SERVE".equals(l[2]) && "SERVING".equals(l[3]) && "ACCEPT_DISPATCH".equals(l[6])));
        assertTrue(s.m4.im3.m2.orderMapper.logsOf("DISPATCH_RECORD").stream()
                .anyMatch(l -> "WAITING".equals(l[2]) && "ACCEPTED".equals(l[3]) && "ACCEPT".equals(l[6])));

        ApiException again = S4TestStack.expectApiError(() -> s.orders.accept(counselor.userId(), dispatchId));
        assertEquals("ORDER_STATE_CONFLICT", again.errorCode());
        assertEquals("该派单已接单", again.getMessage());
    }

    @Test void acceptAfterTimeout_failsDispatchAndCancelsFreeOrder() {
        Map<String, Object> created = s.orders.createOrder(user, createBody(welfarePkg, "TEXT"), null);
        long orderId = ((Number) created.get("orderId")).longValue();
        long dispatchId = dispatchOf(orderId).getId();
        s.advanceSeconds(61);

        ApiException late = S4TestStack.expectApiError(() -> s.orders.accept(counselor.userId(), dispatchId));
        assertEquals("ORDER_STATE_CONFLICT", late.errorCode());
        assertEquals("派单已超时失败", late.getMessage());
        DispatchRecordRow d = s.listenMapper.findDispatchById(dispatchId);
        assertEquals("FAILED_TIMEOUT", d.getStatus());
        assertEquals("TIMEOUT", d.getFailReason());
        OrderRow o = s.m4.im3.m2.orderMapper.findById(orderId);
        assertEquals("CANCELED", o.getStatus());
        assertEquals("DISPATCH_TIMEOUT", o.getCancelReasonCode());
        assertEquals(1, notifications(user, "LISTENING_DISPATCH_TIMEOUT").size());
        assertTrue(notifications(user, "LISTENING_DISPATCH_TIMEOUT").get(0).getBody().contains("重新发起"));
        assertTrue(s.m4.im3.imMapper.conversations.isEmpty());

        ApiException again = S4TestStack.expectApiError(() -> s.orders.accept(counselor.userId(), dispatchId));
        assertEquals("派单已超时失败", again.getMessage());
    }

    @Test void dispatchTimeoutScan_paidOrderRefundsAutomatically_andFreeOrderCancels() {
        // 付费订单：支付成功 → 派单超时 → 自动全额退款 → REFUNDED
        Map<String, Object> paid = s.orders.createOrder(user, createBody(paidPkg, "VOICE"), null);
        long paidOrderId = ((Number) paid.get("orderId")).longValue();
        String paymentNo = String.valueOf(s.payments.payParams(user, paidOrderId, "ALIPAY").get("paymentNo"));
        s.payments.callback("alipay", s.callbackBody("ALIPAY", paymentNo, "ALI-LS-001", "SUCCESS", 5000));
        long paidDispatch = dispatchOf(paidOrderId).getId();

        // 0 元订单
        Map<String, Object> free = s.orders.createOrder(user, createBody(welfarePkg, "TEXT"), null);
        long freeOrderId = ((Number) free.get("orderId")).longValue();
        long freeDispatch = dispatchOf(freeOrderId).getId();

        // 未到时不处理
        assertEquals(0, s.orders.scanDispatchTimeouts());
        s.advanceSeconds(61);
        assertEquals(2, s.orders.scanDispatchTimeouts());

        OrderRow po = s.m4.im3.m2.orderMapper.findById(paidOrderId);
        assertEquals("REFUNDED", po.getStatus());
        assertEquals("REFUNDED", po.getRefundStatus());
        assertEquals("DISPATCH_TIMEOUT", po.getCancelReasonCode());
        assertEquals("FAILED_TIMEOUT", s.listenMapper.findDispatchById(paidDispatch).getStatus());
        RefundOrderRow refund = s.m4.im3.m2.refundMapper.listByOrder(paidOrderId).get(0);
        assertEquals("REFUNDED", refund.getStatus());
        assertEquals(5000L, refund.getAmountCent());
        assertTrue(notifications(user, "LISTENING_DISPATCH_TIMEOUT").stream()
                .anyMatch(n -> (n.getTitle().contains("自动退款") || n.getBody().contains("自动退款"))
                        && n.getBody().contains("全额退款")));
        assertTrue(s.m4.im3.m2.orderMapper.logsOf("LISTENING_ORDER").stream()
                .anyMatch(l -> "PENDING_SERVE".equals(l[2]) && "REFUNDED".equals(l[3]) && "DISPATCH_TIMEOUT_REFUND".equals(l[6])));

        OrderRow fo = s.m4.im3.m2.orderMapper.findById(freeOrderId);
        assertEquals("CANCELED", fo.getStatus());
        assertEquals("DISPATCH_TIMEOUT", fo.getCancelReasonCode());
        assertEquals("FAILED_TIMEOUT", s.listenMapper.findDispatchById(freeDispatch).getStatus());
        assertTrue(notifications(user, "LISTENING_DISPATCH_TIMEOUT").stream()
                .anyMatch(n -> n.getBody().contains("重新发起")));

        // 幂等：再次扫描不重复处理
        assertEquals(0, s.orders.scanDispatchTimeouts());
        assertEquals(2, notifications(user, "LISTENING_DISPATCH_TIMEOUT").size());
    }

    @Test void payTimeoutAndUserCancel_closePendingPayListeningOrder() {
        Map<String, Object> created = s.orders.createOrder(user, createBody(paidPkg, "TEXT"), null);
        long orderId = ((Number) created.get("orderId")).longValue();
        s.advanceSeconds(15 * 60 + 1);
        assertEquals(1, s.m4.im3.m2.orders.scanPayTimeouts());
        OrderRow o = s.m4.im3.m2.orderMapper.findById(orderId);
        assertEquals("CANCELED", o.getStatus());
        assertEquals("PAY_TIMEOUT", o.getCancelReasonCode());
        assertTrue(s.m4.im3.m2.orderMapper.logsOf("LISTENING_ORDER").stream()
                .anyMatch(l -> "PENDING_PAY".equals(l[2]) && "CANCELED".equals(l[3]) && "PAY_TIMEOUT".equals(l[6])));
        assertTrue(s.listenMapper.dispatches.isEmpty());

        // 另一笔待付款：用户主动取消
        Map<String, Object> c2 = s.orders.createOrder(user, createBody(paidPkg, "TEXT"), null);
        long id2 = ((Number) c2.get("orderId")).longValue();
        Map<String, Object> cancel = s.m4.im3.m2.orders.cancel(user, id2, "不想咨询了");
        assertEquals("CANCELED", cancel.get("status"));
        assertEquals("CANCELED", s.m4.im3.m2.orderMapper.findById(id2).getStatus());
        // 已关闭订单不可再接单/取消
        ApiException again = S4TestStack.expectApiError(() -> s.m4.im3.m2.orders.cancel(user, id2, "再取消"));
        assertEquals("ORDER_STATE_CONFLICT", again.errorCode());
    }

    @Test void dispatchRecords_listFilterAndPagination() {
        Map<String, Object> o1 = s.orders.createOrder(user, createBody(welfarePkg, "TEXT"), null);
        Map<String, Object> o2 = s.orders.createOrder(user, createBody(paidPkg, "VOICE"), null);
        long id2 = ((Number) o2.get("orderId")).longValue();
        String payNo = String.valueOf(s.payments.payParams(user, id2, "WECHAT").get("paymentNo"));
        s.payments.callback("wechat", s.callbackBody("WECHAT", payNo, "WX-LS-REC", "SUCCESS", 5000));
        long d1 = dispatchOf(((Number) o1.get("orderId")).longValue()).getId();
        long d2 = dispatchOf(id2).getId();
        s.orders.accept(counselor.userId(), d1);

        Map<String, Object> all = s.orders.dispatchRecords(counselor.userId(), null, null);
        assertEquals(2L, all.get("total"));
        assertEquals("ALL", all.get("status"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) all.get("items");
        // 最新派单在前
        assertEquals(d2, ((Number) items.get(0).get("dispatchId")).longValue());
        assertEquals("WAITING", items.get(0).get("status"));
        assertEquals("等待接单", items.get(0).get("statusLabel"));
        assertEquals(true, items.get(0).get("canAccept"));
        assertTrue(String.valueOf(items.get(0).get("userNickname")).startsWith("用户"));
        assertEquals("深度倾诉 25 分钟", items.get(0).get("packageName"));
        assertEquals("语音", items.get(0).get("serviceModeLabel"));
        assertEquals("PENDING_SERVE", items.get(0).get("orderStatus"));
        assertEquals(5000L, ((Number) items.get(0).get("priceCent")).longValue());
        assertEquals(25, ((Number) items.get(0).get("durationMin")).intValue());

        assertEquals(d1, ((Number) items.get(1).get("dispatchId")).longValue());
        assertEquals("ACCEPTED", items.get(1).get("status"));
        assertEquals("接单成功", items.get(1).get("statusLabel"));
        assertEquals(false, items.get(1).get("canAccept"));
        assertEquals("SERVING", items.get(1).get("orderStatus"));
        assertNotNull(items.get(1).get("acceptedAt"));

        // 状态筛选：中文与英文
        assertEquals(1L, s.orders.dispatchRecords(counselor.userId(), "等待接单", null).get("total"));
        assertEquals(1L, s.orders.dispatchRecords(counselor.userId(), "ACCEPTED", null).get("total"));
        assertEquals(0L, s.orders.dispatchRecords(counselor.userId(), "FAILED_TIMEOUT", null).get("total"));
        ApiException badStatus = S4TestStack.expectApiError(() -> s.orders.dispatchRecords(counselor.userId(), "UNKNOWN", null));
        assertEquals("COMMON_PARAM_INVALID", badStatus.errorCode());
        ApiException badCursor = S4TestStack.expectApiError(() -> s.orders.dispatchRecords(counselor.userId(), null, "d:x"));
        assertEquals("cursor 不合法", badCursor.getMessage());

        // 非倾听师不可查看派单记录
        ApiException forbidden = S4TestStack.expectApiError(() -> s.orders.dispatchRecords(user, null, null));
        assertEquals("AUTH_FORBIDDEN", forbidden.errorCode());
        assertEquals("当前账号不是倾听师", forbidden.getMessage());
    }

    @Test void endAndEvaluationReuse_listeningOrderCompletesWithEvaluationReplyAndTimeout() {
        // 场景 A：用户结束 → 待评价 → 评价 → 咨询师回复 → 已完成
        Map<String, Object> created = s.orders.createOrder(user, createBody(welfarePkg, "TEXT"), null);
        long orderId = ((Number) created.get("orderId")).longValue();
        long dispatchId = dispatchOf(orderId).getId();
        long convId = ((Number) s.orders.accept(counselor.userId(), dispatchId).get("conversationId")).longValue();

        Map<String, Object> ended = s.m4.endService.end(user, convId);
        assertEquals("ENDED", ended.get("status"));
        assertEquals(true, ended.get("readOnly"));
        assertEquals("USER_ENDED", ended.get("endReason"));
        assertEquals("PENDING_EVALUATE", ended.get("orderStatus"));
        assertEquals("PENDING_EVALUATE", s.m4.im3.m2.orderMapper.findById(orderId).getStatus());
        ImConversationRow conv = s.m4.im3.imMapper.conversation(convId);
        assertEquals("ENDED", conv.getStatus());
        assertEquals(true, conv.getReadOnly());
        // 用户结束倾听服务 → 倾听师收到结束通知
        assertEquals(1, notifications(counselor.userId(), "SERVICE_ENDED_BY_USER").size());

        Map<String, Object> ev = s.m5.service.submit(user, orderId, Map.of("rating", 5, "tags", List.of("耐心倾听"),
                "content", "倾诉后轻松很多", "anonymous", false));
        long evaluationId = ((Number) ev.get("evaluationId")).longValue();
        assertEquals("COMPLETED", s.m4.im3.m2.orderMapper.findById(orderId).getStatus());
        assertEquals(1, notifications(counselor.userId(), "EVALUATION_RECEIVED").size());
        assertEquals("LISTENING_ORDER", notifications(counselor.userId(), "EVALUATION_RECEIVED").get(0).getRefType());
        Map<String, Object> reply = s.m5.service.reply(counselor.userId(), evaluationId, Map.of("content", "谢谢信任，照顾好自己"));
        assertEquals("谢谢信任，照顾好自己", reply.get("replyContent"));

        // 场景 B：接单后计时到期自动结束 → 待评价 → 评价期超时自动完成
        Map<String, Object> created2 = s.orders.createOrder(user, createBody(paidPkg, "VOICE"), null);
        long orderId2 = ((Number) created2.get("orderId")).longValue();
        String payNo = String.valueOf(s.payments.payParams(user, orderId2, "WECHAT").get("paymentNo"));
        s.payments.callback("wechat", s.callbackBody("WECHAT", payNo, "WX-LS-END2", "SUCCESS", 5000));
        long d2 = dispatchOf(orderId2).getId();
        long convId2 = ((Number) s.orders.accept(counselor.userId(), d2).get("conversationId")).longValue();
        s.advanceSeconds(25 * 60 + 6);
        ImConversationRow refreshed = s.m4.timer.refresh(s.m4.im3.imMapper.conversation(convId2));
        assertEquals("ENDED", refreshed.getStatus());
        assertEquals(true, refreshed.getReadOnly());
        assertEquals("TIME_EXHAUSTED", refreshed.getEndReason());
        OrderRow o2 = s.m4.im3.m2.orderMapper.findById(orderId2);
        assertEquals("PENDING_EVALUATE", o2.getStatus());
        assertEquals(2, notifications(user, "SERVICE_ENDED").size());

        s.advanceSeconds(8L * 24 * 3600);
        assertEquals(1, s.m5.service.scanEvaluationTimeouts());
        assertEquals("COMPLETED", s.m4.im3.m2.orderMapper.findById(orderId2).getStatus());
        assertTrue(s.m4.im3.m2.orderMapper.logsOf("LISTENING_ORDER").stream()
                .anyMatch(l -> "PENDING_EVALUATE".equals(l[2]) && "COMPLETED".equals(l[3]) && "EVALUATION_TIMEOUT".equals(l[6])));
        assertEquals(1, notifications(counselor.userId(), "EVALUATION_TIMEOUT").size());
        assertEquals("LISTENING_ORDER", notifications(counselor.userId(), "EVALUATION_TIMEOUT").get(0).getRefType());
    }

    @Test void orderListForListening_supportsTabsAndDetailSteps() {
        Map<String, Object> free = s.orders.createOrder(user, createBody(welfarePkg, "TEXT"), null);
        long freeId = ((Number) free.get("orderId")).longValue();

        Map<String, Object> paid = s.orders.createOrder(user, createBody(paidPkg, "VOICE"), null);

        Map<String, Object> all = s.m4.im3.m2.queries.list(user, "USER", "LISTENING", null, null, null);
        assertEquals(2, ((Number) all.get("total")).intValue());
        assertEquals(0, ((Number) ((Map<?, ?>) all.get("counts")).get("SERVING")).intValue());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) all.get("items");
        assertEquals(freeId, ((Number) items.get(1).get("orderId")).longValue());
        assertEquals("待服务", items.get(1).get("statusLabel"));
        Map<String, Object> pendingPay = s.m4.im3.m2.queries.list(user, "USER", "LISTENING", "待付款", null, null);
        assertEquals(1, ((Number) pendingPay.get("total")).intValue());
        assertEquals(paid.get("orderId"), ((List<Map<String, Object>>) pendingPay.get("items")).get(0).get("orderId"));

        Map<String, Object> detail = s.m4.im3.m2.queries.detail(user, freeId);
        @SuppressWarnings("unchecked")
        Map<String, Object> progress = (Map<String, Object>) detail.get("progress");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> steps = (List<Map<String, Object>>) progress.get("steps");
        assertEquals(5, steps.size());
        assertEquals("待服务", steps.get(1).get("label"));
        assertEquals("待付款", steps.get(0).get("label"));
        assertEquals("服务中", steps.get(2).get("label"));
    }
}