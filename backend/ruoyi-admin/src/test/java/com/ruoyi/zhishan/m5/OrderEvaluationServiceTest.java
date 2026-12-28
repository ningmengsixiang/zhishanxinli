package com.ruoyi.zhishan.m5;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.evaluation.EvaluationRow;
import com.ruoyi.zhishan.order.OrderRow;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M5 评价服务层单测（TK-031）：提交 / 重复评价 / 参数校验 / 回复一次 / 列表分页与聚合 / 匿名 / 评价期到期。 */
class OrderEvaluationServiceTest {
    private M5TestStack s;
    private long user;
    private long otherUser;
    private CounselorAccount counselor;
    private long orderId;

    @BeforeEach void setUp() {
        s = new M5TestStack();
        user = s.newUser("13800005501");
        otherUser = s.newUser("13800005502");
        counselor = s.newCounselor("13900005501", "温知远");
        orderId = s.seedPendingEvaluate(user, counselor);
    }

    private static Map<String, Object> evalBody(Object rating, Object tags, Object content, Object anonymous) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("rating", rating);
        if (tags != null) b.put("tags", tags);
        if (content != null) b.put("content", content);
        if (anonymous != null) b.put("anonymous", anonymous);
        return b;
    }

    private Map<String, Object> submitOk(long uid, long oid, int rating, boolean anonymous) {
        return s.service.submit(uid, oid, evalBody(rating, List.of("专业耐心"), "咨询后情绪稳定很多", anonymous));
    }

    @Test void submit_success_completesOrder_logs_notifies_andUpdatesCounselorRating() {
        Map<String, Object> out = s.service.submit(user, orderId,
                evalBody(5, List.of("专业耐心", "很有帮助"), "  咨询后情绪稳定很多  ", false));
        Number id = (Number) out.get("evaluationId");
        assertNotNull(id);
        assertEquals(5, out.get("rating"));
        assertEquals(List.of("专业耐心", "很有帮助"), out.get("tags"));
        assertEquals("咨询后情绪稳定很多", out.get("content"));
        assertEquals(false, out.get("anonymous"));
        assertEquals("匿名用户".equals(out.get("userName")), false);
        assertTrue(String.valueOf(out.get("userName")).startsWith("用户"));
        assertNull(out.get("replyContent"));
        assertNotNull(out.get("createdAt"));

        OrderRow order = s.m4.im3.m2.orderMapper.findById(orderId);
        assertEquals("COMPLETED", order.getStatus());
        assertEquals(s.nowLocal(), order.getCompletedAt());
        assertEquals(1, order.getVersion());
        EvaluationRow row = s.evaluations.findByOrderId(orderId);
        assertEquals(5, row.getRating());
        assertEquals(user, row.getUserId());
        assertEquals(counselor.id(), row.getCounselorId());
        assertEquals(false, row.getAnonymous());

        // 状态流水 CONSULT_ORDER PENDING_EVALUATE → COMPLETED / EVALUATE / USER
        boolean hasLog = s.m4.im3.m2.orderMapper.transitionLogs.stream().anyMatch(l ->
                "CONSULT_ORDER".equals(l[0]) && String.valueOf(orderId).equals(l[1])
                        && "PENDING_EVALUATE".equals(l[2]) && "COMPLETED".equals(l[3])
                        && "USER".equals(l[5]) && "EVALUATE".equals(l[6]));
        assertTrue(hasLog, "应写 EVALUATE 状态流水");
        // 通知咨询师
        boolean notified = s.m4.im3.m2.orderMapper.notifications.stream().anyMatch(n ->
                n.getUserId() == counselor.userId() && "COUNSELOR".equals(n.getUserType())
                        && "EVALUATION_RECEIVED".equals(n.getType()) && String.valueOf(orderId).equals(String.valueOf(n.getRefId())));
        assertTrue(notified, "应通知咨询师收到新评价");
        assertEquals("5.00", s.evaluations.counselorRatings.get(counselor.id()));
    }

    @Test void submit_anonymous_masksAuthorInList() {
        Map<String, Object> out = submitOk(user, orderId, 4, true);
        assertEquals(true, out.get("anonymous"));
        Map<String, Object> list = s.service.list(counselor.id(), null);
        @SuppressWarnings("unchecked") List<Map<String, Object>> items = (List<Map<String, Object>>) list.get("items");
        assertEquals(1, items.size());
        assertEquals("匿名用户", items.get(0).get("userName"));
        assertNull(items.get(0).get("userAvatar"));
        assertEquals(true, items.get(0).get("anonymous"));
    }

    @Test void submit_nonOwner_forbidden() {
        ApiException e = assertThrows(ApiException.class, () -> submitOk(otherUser, orderId, 5, false));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), e.errorCode());
        assertEquals("PENDING_EVALUATE", s.m4.im3.m2.orderMapper.findById(orderId).getStatus());
        assertTrue(s.evaluations.rows.isEmpty());
    }

    @Test void submit_missingOrder_andWrongStatus_rejected() {
        ApiException missing = assertThrows(ApiException.class, () -> submitOk(user, 99999L, 5, false));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), missing.errorCode());

        long canceled = s.seedOrder(user, counselor, "CANCELED", s.nowLocal());
        ApiException conflict = assertThrows(ApiException.class, () -> submitOk(user, canceled, 5, false));
        assertEquals(ErrorCode.ORDER_STATE_CONFLICT.name(), conflict.errorCode());
        assertEquals("订单当前不可评价", conflict.getMessage());
    }

    @Test void submit_duplicate_rejectedWithAlreadyEvaluatedMessage() {
        submitOk(user, orderId, 5, false);
        ApiException dup = assertThrows(ApiException.class, () -> submitOk(user, orderId, 4, false));
        assertEquals(ErrorCode.ORDER_STATE_CONFLICT.name(), dup.errorCode());
        assertEquals("该订单已评价", dup.getMessage());
        assertEquals(1, s.evaluations.rows.size());
    }

    @Test void submit_validatesRatingContentTagsAndAnonymous() {
        for (Object bad : Arrays.<Object>asList(0, 6, "abc", 4.5, null)) {
            ApiException e = assertThrows(ApiException.class,
                    () -> s.service.submit(user, orderId, evalBody(bad, null, "内容", null)));
            assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), e.errorCode(), "rating=" + bad);
        }
        String tooLong = "字".repeat(501);
        ApiException e1 = assertThrows(ApiException.class,
                () -> s.service.submit(user, orderId, evalBody(5, null, tooLong, null)));
        assertEquals("评价内容不超过 500 字", e1.getMessage());

        List<String> tenTags = new ArrayList<>();
        for (int i = 0; i < 10; i++) tenTags.add("标签" + i);
        ApiException e2 = assertThrows(ApiException.class,
                () -> s.service.submit(user, orderId, evalBody(5, tenTags, "内容", null)));
        assertEquals("标签最多 9 个", e2.getMessage());

        ApiException e3 = assertThrows(ApiException.class,
                () -> s.service.submit(user, orderId, evalBody(5, List.of("超".repeat(21)), "内容", null)));
        assertEquals("单个标签不超过 20 字", e3.getMessage());

        ApiException e4 = assertThrows(ApiException.class,
                () -> s.service.submit(user, orderId, evalBody(5, null, "内容", "yes")));
        assertEquals("匿名选项格式不合法", e4.getMessage());

        // 全部校验失败后订单仍可正常评价
        assertEquals("PENDING_EVALUATE", s.m4.im3.m2.orderMapper.findById(orderId).getStatus());
        assertTrue(s.evaluations.rows.isEmpty());
    }

    @Test void reply_onceByCounselor_thenConflict() {
        long evalId = ((Number) submitOk(user, orderId, 5, false).get("evaluationId")).longValue();
        Map<String, Object> out = s.service.reply(counselor.userId(), evalId, Map.of("content", " 感谢您的认可，期待再次为您服务 "));
        assertEquals("感谢您的认可，期待再次为您服务", out.get("replyContent"));
        assertNotNull(out.get("repliedAt"));
        EvaluationRow row = s.evaluations.findById(evalId);
        assertEquals("感谢您的认可，期待再次为您服务", row.getReplyContent());
        assertNotNull(row.getRepliedAt());

        ApiException again = assertThrows(ApiException.class,
                () -> s.service.reply(counselor.userId(), evalId, Map.of("content", "再回复一次")));
        assertEquals(ErrorCode.ORDER_STATE_CONFLICT.name(), again.errorCode());
        assertEquals("该评价已回复", again.getMessage());
    }

    @Test void reply_rejectsNonCounselor_otherCounselor_missing_andInvalidContent() {
        long evalId = ((Number) submitOk(user, orderId, 5, false).get("evaluationId")).longValue();
        ApiException notCounselor = assertThrows(ApiException.class,
                () -> s.service.reply(user, evalId, Map.of("content", "用户不能回复")));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), notCounselor.errorCode());

        CounselorAccount other = s.newCounselor("13900005502", "另一位咨询师");
        ApiException wrongCounselor = assertThrows(ApiException.class,
                () -> s.service.reply(other.userId(), evalId, Map.of("content", "越权回复")));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), wrongCounselor.errorCode());

        ApiException missing = assertThrows(ApiException.class,
                () -> s.service.reply(counselor.userId(), 99999L, Map.of("content", "回复")));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), missing.errorCode());

        ApiException blank = assertThrows(ApiException.class,
                () -> s.service.reply(counselor.userId(), evalId, Map.of("content", "   ")));
        assertEquals("回复内容不能为空", blank.getMessage());
        ApiException tooLong = assertThrows(ApiException.class,
                () -> s.service.reply(counselor.userId(), evalId, Map.of("content", "字".repeat(501))));
        assertEquals("回复内容不超过 500 字", tooLong.getMessage());
        assertNull(s.evaluations.findById(evalId).getReplyContent());
        // 恰好 500 字可回复
        Map<String, Object> ok = s.service.reply(counselor.userId(), evalId, Map.of("content", "字".repeat(500)));
        assertEquals(500, String.valueOf(ok.get("replyContent")).length());
    }

    @Test void list_paginates_masksAndAggregates() {
        int[] ratings = {5, 4, 4, 3, 2, 1, 5, 5, 4, 3, 5, 4};
        long evalFirst = -1;
        for (int i = 0; i < ratings.length; i++) {
            long oid = i == 0 ? orderId : s.seedPendingEvaluate(user, counselor);
            Map<String, Object> out = s.service.submit(user, oid, evalBody(ratings[i], List.of("标签" + i), "内容" + i, i == 0));
            if (i == 0) evalFirst = ((Number) out.get("evaluationId")).longValue();
        }
        Map<String, Object> p1 = s.service.list(counselor.id(), null);
        assertEquals(12, p1.get("total"));
        assertEquals(10, p1.get("pageSize"));
        assertEquals("e:10", p1.get("nextCursor"));
        assertEquals(3.75, (Double) p1.get("averageRating"), 0.0001);
        @SuppressWarnings("unchecked") Map<String, Object> counts = (Map<String, Object>) p1.get("counts");
        assertEquals(12, counts.get("ALL"));
        assertEquals(8, counts.get("GOOD"));   // 5×4 + 4×4
        assertEquals(2, counts.get("MEDIUM")); // 3×2
        assertEquals(2, counts.get("BAD"));    // 2×1 + 1×1
        @SuppressWarnings("unchecked") List<Map<String, Object>> items = (List<Map<String, Object>>) p1.get("items");
        assertEquals(10, items.size());
        // 最新一条（最后提交）在前；最早一条 anonymous=true 在第二页末尾
        assertEquals(4, items.get(0).get("rating"));
        Map<String, Object> p2 = s.service.list(counselor.id(), "e:10");
        @SuppressWarnings("unchecked") List<Map<String, Object>> items2 = (List<Map<String, Object>>) p2.get("items");
        assertEquals(2, items2.size());
        assertNull(p2.get("nextCursor"));
        Map<String, Object> oldest = items2.get(1);
        assertEquals(evalFirst, ((Number) oldest.get("evaluationId")).longValue());
        assertEquals("匿名用户", oldest.get("userName"));

        assertThrows(ApiException.class, () -> s.service.list(counselor.id(), "o:0"));
        ApiException badCursor = assertThrows(ApiException.class, () -> s.service.list(counselor.id(), "e:-1"));
        assertEquals("cursor 不合法", badCursor.getMessage());
        ApiException noCounselor = assertThrows(ApiException.class, () -> s.service.list(88888L, null));
        assertEquals("咨询师不存在", noCounselor.getMessage());
    }

    @Test void scanEvaluationTimeouts_completesOnlyExpiredPendingEvaluateOrders() {
        long fresh = s.seedOrder(user, counselor, "PENDING_EVALUATE", s.nowLocal().minusDays(6));
        long expired = s.seedOrder(user, counselor, "PENDING_EVALUATE", s.nowLocal().minusDays(8));
        long alreadyDone = s.seedOrder(user, counselor, "COMPLETED", s.nowLocal().minusDays(9));
        int n = s.service.scanEvaluationTimeouts();
        assertEquals(1, n);
        OrderRow done = s.m4.im3.m2.orderMapper.findById(expired);
        assertEquals("COMPLETED", done.getStatus());
        assertEquals(s.nowLocal(), done.getCompletedAt());
        assertEquals("PENDING_EVALUATE", s.m4.im3.m2.orderMapper.findById(fresh).getStatus());
        assertEquals("COMPLETED", s.m4.im3.m2.orderMapper.findById(alreadyDone).getStatus());
        assertTrue(s.m4.im3.m2.orderMapper.transitionLogs.stream().anyMatch(l ->
                "CONSULT_ORDER".equals(l[0]) && String.valueOf(expired).equals(l[1])
                        && "PENDING_EVALUATE".equals(l[2]) && "COMPLETED".equals(l[3])
                        && "SYSTEM".equals(l[5]) && "EVALUATION_TIMEOUT".equals(l[6])));
        assertTrue(s.m4.im3.m2.orderMapper.notifications.stream().anyMatch(nf ->
                nf.getUserId() == counselor.userId() && "EVALUATION_TIMEOUT".equals(nf.getType())));
        assertEquals(0, s.service.scanEvaluationTimeouts(), "重复扫描幂等为 0");
        // 自动完成后用户不能再评价
        ApiException e = assertThrows(ApiException.class, () -> submitOk(user, expired, 5, false));
        assertEquals(ErrorCode.ORDER_STATE_CONFLICT.name(), e.errorCode());
    }
}