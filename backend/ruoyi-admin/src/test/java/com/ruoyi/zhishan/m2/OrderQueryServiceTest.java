package com.ruoyi.zhishan.m2;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.schedule.ScheduleSlotRow;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M2 L1：订单列表（tab / 二级 subTab / 数量 / 游标分页）与详情（五步进度、取消策略、会话入口、权限）（TC-093、TC-094）。 */
class OrderQueryServiceTest {
    private static final LocalDateTime SLOT1 = LocalDateTime.of(2026, 12, 29, 10, 0);

    private M2TestStack stack;
    private long user;
    private long otherUser;
    private CounselorAccount counselor;
    private long productId;

    @BeforeEach void setUp() {
        stack = new M2TestStack();
        user = stack.newUser("13800000301");
        otherUser = stack.newUser("13800000302");
        counselor = stack.newCounselor("13900000301", "林知远");
        productId = stack.onSaleProduct(counselor.id(), "50分钟视频心理咨询", "VIDEO", 30000, 50);
    }

    private long newOrder(int offsetDays, String phoneUser) {
        ScheduleSlotRow slot = stack.seedSlot(counselor.id(), SLOT1.plusDays(offsetDays), 50);
        long uid = user;
        if (phoneUser != null) uid = stack.newUser(phoneUser);
        return stack.createOrder(uid, productId, "VIDEO", 1, slot.getId());
    }

    private void pay(long orderId, long uid) {
        Map<String, Object> pay = stack.payments.payParams(uid, orderId, "WECHAT");
        String paymentNo = (String) pay.get("paymentNo");
        long amount = ((Number) pay.get("amountCent")).longValue();
        Map<String, Object> cb = stack.callbackBody("WECHAT", paymentNo, "WX-" + orderId, "SUCCESS", amount);
        assertEquals("SUCCESS", stack.payments.callback("WECHAT", cb).get("result"));
    }

    @Test void userList_tabsCountsAndSubCounts() {
        long unpaid = newOrder(0, null);                 // PENDING_PAY
        long paid = newOrder(1, null);                    // PENDING_CONFIRM
        pay(paid, user);
        long confirmed = newOrder(3, null);               // PENDING_CONSULT / PENDING_SERVE
        pay(confirmed, user);
        stack.orders.confirm(counselor.userId(), confirmed);
        long canceled = newOrder(4, null);
        stack.orders.cancel(user, canceled, "不想要了");   // CANCELED

        Map<String, Object> all = stack.queries.list(user, null, null, null, null, null);
        assertEquals("USER", all.get("role"));
        assertEquals(4, all.get("total"));
        @SuppressWarnings("unchecked")
        Map<String, Integer> counts = (Map<String, Integer>) all.get("counts");
        assertEquals(4, counts.get("ALL"));
        assertEquals(1, counts.get("PENDING_PAY"));
        assertEquals(1, counts.get("PENDING_CONFIRM"));
        assertEquals(1, counts.get("PENDING_CONSULT"));
        assertEquals(1, counts.get("CANCELED"));
        assertEquals(0, counts.get("COMPLETED"));
        @SuppressWarnings("unchecked")
        Map<String, Integer> subCounts = (Map<String, Integer>) all.get("subCounts");
        assertEquals(0, subCounts.get("PENDING_APPOINTMENT"));
        assertEquals(1, subCounts.get("PENDING_SERVE"));
        // 二级 tab「待确认」含已支付待咨询师确认（PENDING_CONFIRM）订单
        assertEquals(1, subCounts.get("PENDING_CONFIRM"));

        // 各 tab 过滤
        Map<String, Object> payTab = stack.queries.list(user, "USER", "CONSULT", "PENDING_PAY", null, null);
        assertEquals(1, payTab.get("total"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> payItems = (List<Map<String, Object>>) payTab.get("items");
        assertEquals(unpaid, ((Number) payItems.get(0).get("orderId")).longValue());
        assertEquals("待付款", payItems.get(0).get("statusLabel"));
        assertEquals(true, payItems.get(0).get("canPay"));

        // 中文 tab 别名 + 二级 tab
        Map<String, Object> consultTab = stack.queries.list(user, null, null, "待咨询", "待服务", null);
        assertEquals(1, consultTab.get("total"));
        assertEquals("PENDING_CONSULT", consultTab.get("tab"));
        assertEquals("PENDING_SERVE", consultTab.get("subTab"));
        Map<String, Object> emptySub = stack.queries.list(user, null, null, "PENDING_CONSULT", "PENDING_APPOINTMENT", null);
        assertEquals(0, emptySub.get("total"));

        // 非法 tab / subTab / cursor
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(),
                expectApiError(() -> stack.queries.list(user, null, null, "NOT_A_TAB", null, null)).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(),
                expectApiError(() -> stack.queries.list(user, null, null, "PENDING_CONSULT", "BAD_SUB", null)).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(),
                expectApiError(() -> stack.queries.list(user, null, null, null, null, "x:1")).errorCode());
    }

    @Test void counselorList_roleCounselor_returnsOwnOrdersWithUserNicknameAndFields() {
        long orderId = newOrder(0, null);
        pay(orderId, user);

        Map<String, Object> list = stack.queries.list(counselor.userId(), "COUNSELOR", null, "PENDING_CONFIRM", null, null);
        assertEquals("COUNSELOR", list.get("role"));
        assertEquals(1, list.get("total"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) list.get("items");
        Map<String, Object> item = items.get(0);
        assertEquals(orderId, ((Number) item.get("orderId")).longValue());
        assertTrue(String.valueOf(item.get("orderNo")).startsWith("CS20261227"));
        assertEquals("PENDING_CONFIRM", item.get("status"));
        assertEquals("待确认", item.get("statusLabel"));
        assertEquals("用户0301", item.get("userNickname"));
        assertEquals("VIDEO", item.get("serviceMode"));
        assertEquals("视频", item.get("serviceModeLabel"));
        assertEquals(30000L, item.get("paidAmountCent"));
        assertEquals("林知远", item.get("counselorName"));
        assertEquals("50分钟视频心理咨询", item.get("productTitle"));
        assertEquals(true, item.get("canConfirm"));
        assertEquals(true, item.get("canReject"));
        assertEquals(false, item.get("canPay"));
        assertNotNull(item.get("appointment"));
        // 二级 tab 数量：待确认 1
        @SuppressWarnings("unchecked")
        Map<String, Integer> subCounts = (Map<String, Integer>) list.get("subCounts");
        assertEquals(1, subCounts.get("PENDING_CONFIRM"));

        // 其他咨询师看不到
        CounselorAccount other = stack.newCounselor("13900000302", "陈默");
        Map<String, Object> otherList = stack.queries.list(other.userId(), "COUNSELOR", null, null, null, null);
        assertEquals(0, otherList.get("total"));

        // 普通用户（未注册咨询师）切换咨询师视角 → AUTH_FORBIDDEN
        ApiException forbidden = expectApiError(() -> stack.queries.list(otherUser, "COUNSELOR", null, null, null, null));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), forbidden.errorCode());
    }

    @Test void list_cursorPagination_pageSize10() {
        for (int i = 0; i < 12; i++) newOrder(i, null);
        Map<String, Object> page1 = stack.queries.list(user, null, null, null, null, null);
        assertEquals(12, page1.get("total"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items1 = (List<Map<String, Object>>) page1.get("items");
        assertEquals(10, items1.size());
        assertEquals("o:10", page1.get("nextCursor"));

        Map<String, Object> page2 = stack.queries.list(user, null, null, null, null, "o:10");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items2 = (List<Map<String, Object>>) page2.get("items");
        assertEquals(2, items2.size());
        assertNull(page2.get("nextCursor"));
        // 分页不重不漏（id 降序）
        long firstPageMin = items1.stream().mapToLong(m -> ((Number) m.get("orderId")).longValue()).min().orElseThrow();
        long secondPageMax = items2.stream().mapToLong(m -> ((Number) m.get("orderId")).longValue()).max().orElseThrow();
        assertTrue(firstPageMin > secondPageMax);
    }

    @Test void detail_progressPermissionsAndSnapshot_forUserAndCounselor() {
        long orderId = newOrder(0, null);
        // 待付款：用户可支付可取消，咨询师无操作权限
        Map<String, Object> detail0 = stack.queries.detail(user, orderId);
        assertEquals("USER", detail0.get("viewerRole"));
        @SuppressWarnings("unchecked")
        Map<String, Object> prog0 = (Map<String, Object>) detail0.get("progress");
        assertEquals("PENDING_PAY", prog0.get("currentStep"));
        @SuppressWarnings("unchecked")
        Map<String, Object> perms0 = (Map<String, Object>) detail0.get("permissions");
        assertEquals(true, perms0.get("canPay"));
        assertEquals(true, perms0.get("canCancel"));
        assertEquals(false, perms0.get("canConfirm"));
        assertEquals(false, perms0.get("canEnterSession"));
        @SuppressWarnings("unchecked")
        Map<String, Object> snap = (Map<String, Object>) detail0.get("snapshot");
        assertEquals(30000L, snap.get("priceCent"));
        assertEquals(2000, snap.get("commissionRateBp"));
        assertNotNull(snap.get("sha256"));
        @SuppressWarnings("unchecked")
        Map<String, Object> policy0 = (Map<String, Object>) detail0.get("cancelPolicy");
        assertEquals(24, policy0.get("freeHours"));
        assertEquals(true, policy0.get("selfCancelAllowed"));
        assertNull(detail0.get("conversation"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> steps = (List<Map<String, Object>>) ((Map<String, Object>) detail0.get("progress")).get("steps");
        assertEquals(5, steps.size());
        assertEquals("PENDING_PAY", steps.get(0).get("key"));
        assertEquals(true, steps.get(0).get("current"));
        assertEquals("COMPLETED", steps.get(4).get("key"));

        pay(orderId, user);
        // 咨询师视角：可确认 / 可拒单，含用户昵称、预约信息、金额
        Map<String, Object> cDetail = stack.queries.detail(counselor.userId(), orderId);
        assertEquals("COUNSELOR", cDetail.get("viewerRole"));
        assertEquals("待确认", cDetail.get("statusLabel"));
        assertEquals("用户0301", cDetail.get("userNickname"));
        assertEquals("PENDING_CONFIRM", ((Map<?, ?>) cDetail.get("progress")).get("currentStep"));
        @SuppressWarnings("unchecked")
        Map<String, Object> cPerms = (Map<String, Object>) cDetail.get("permissions");
        assertEquals(true, cPerms.get("canConfirm"));
        assertEquals(true, cPerms.get("canReject"));
        assertEquals(false, cPerms.get("canCancel"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> appts = (List<Map<String, Object>>) cDetail.get("appointments");
        assertEquals(1, appts.size());
        assertEquals("2026-12-29T10:00:00+08:00", appts.get(0).get("startAt"));
        assertEquals("2026-12-29T10:50:00+08:00", appts.get(0).get("endAt"));

        // 确认后：待咨询/待服务，会话入口可见
        stack.orders.confirm(counselor.userId(), orderId);
        Map<String, Object> uDetail = stack.queries.detail(user, orderId);
        assertEquals("PENDING_CONSULT", uDetail.get("status"));
        assertEquals("PENDING_SERVE", uDetail.get("subStatus"));
        assertEquals("待咨询", ((Map<?, ?>) uDetail.get("progress")).get("currentStepLabel"));
        @SuppressWarnings("unchecked")
        Map<String, Object> conv = (Map<String, Object>) uDetail.get("conversation");
        assertNotNull(conv);
        assertEquals(false, conv.get("readOnly"));
        assertEquals("PENDING", conv.get("status"));
        @SuppressWarnings("unchecked")
        Map<String, Object> perms1 = (Map<String, Object>) uDetail.get("permissions");
        assertEquals(false, perms1.get("canPay"));
        assertEquals(true, perms1.get("canCancel"));
        assertEquals(false, perms1.get("canAddAppointment")); // 1 次订单已约满
        assertEquals(true, perms1.get("canEnterSession"));
        @SuppressWarnings("unchecked")
        Map<String, Object> cPerms1 = (Map<String, Object>) stack.queries.detail(counselor.userId(), orderId).get("permissions");
        assertEquals(false, cPerms1.get("canConfirm"));
        assertEquals(false, cPerms1.get("canReject"));

        // 非订单相关方 → AUTH_FORBIDDEN；不存在订单 → COMMON_PARAM_INVALID
        ApiException forbidden = expectApiError(() -> stack.queries.detail(otherUser, orderId));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), forbidden.errorCode());
        ApiException missing = expectApiError(() -> stack.queries.detail(user, 999999L));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), missing.errorCode());
    }

    @Test void detail_within24h_cancelPolicyBlocksSelfCancel() {
        long orderId = newOrder(0, null);
        pay(orderId, user);
        stack.orders.confirm(counselor.userId(), orderId);
        stack.s4.clock.advanceSeconds(25 * 3600);

        Map<String, Object> detail = stack.queries.detail(user, orderId);
        @SuppressWarnings("unchecked")
        Map<String, Object> policy = (Map<String, Object>) detail.get("cancelPolicy");
        assertEquals(false, policy.get("selfCancelAllowed"));
        assertTrue(String.valueOf(policy.get("message")).contains("不足 24 小时"));
        assertTrue(String.valueOf(policy.get("message")).contains("客服"));
        @SuppressWarnings("unchecked")
        Map<String, Object> perms = (Map<String, Object>) detail.get("permissions");
        assertEquals(false, perms.get("canCancel"));
    }

    @Test void detail_afterCancel_showsRefundAndReadOnlyConversation() {
        long orderId = newOrder(0, null);
        pay(orderId, user);
        stack.orders.confirm(counselor.userId(), orderId);
        stack.orders.cancel(user, orderId, "行程有变");

        Map<String, Object> detail = stack.queries.detail(user, orderId);
        assertEquals("CANCELED", detail.get("status"));
        assertEquals("CANCELED", ((Map<?, ?>) detail.get("progress")).get("currentStep"));
        assertEquals("REFUNDED", detail.get("refundStatus"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> refunds = (List<Map<String, Object>>) detail.get("refunds");
        assertEquals(1, refunds.size());
        assertEquals("REFUNDED", refunds.get(0).get("status"));
        assertEquals(30000L, refunds.get(0).get("amountCent"));
        @SuppressWarnings("unchecked")
        Map<String, Object> conv = (Map<String, Object>) detail.get("conversation");
        assertEquals(true, conv.get("readOnly"));
        @SuppressWarnings("unchecked")
        Map<String, Object> perms = (Map<String, Object>) detail.get("permissions");
        assertEquals(false, perms.get("canCancel"));
        assertEquals(false, perms.get("canPay"));
        assertEquals(false, perms.get("canEnterSession"));
    }

    @Test void subStatus_pendingAppointment_forMultiSessionOrder() {
        ScheduleSlotRow slot = stack.seedSlot(counselor.id(), SLOT1.plusDays(10), 50);
        long multi = stack.createOrder(user, productId, "VIDEO", 2, slot.getId());
        pay(multi, user);
        stack.orders.confirm(counselor.userId(), multi);
        // 确认后已含 1 个 CONFIRMED 预约 → 待服务（TC-093 二级 tab）
        Map<String, Object> d = stack.queries.detail(user, multi);
        assertEquals("PENDING_SERVE", d.get("subStatus"));
        OrderRow row = stack.orderMapper.findById(multi);
        assertEquals("待服务", com.ruoyi.zhishan.order.OrderService.subStatusLabel(row.getSubStatus()));
    }

    private static ApiException expectApiError(org.junit.jupiter.api.function.Executable action) {
        return com.ruoyi.zhishan.s4.S4TestStack.expectApiError(action);
    }
}