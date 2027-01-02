package com.ruoyi.zhishan.m9;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.assessment.AssessmentDefinitionRow;
import com.ruoyi.zhishan.assessment.AssessmentOrderRow;
import com.ruoyi.zhishan.assessment.OnlineAssessmentService;
import com.ruoyi.zhishan.common.ApiException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M9 L1 在线测评服务：列表/详情、购买支付、断点保存与恢复、提交报告（免责声明/求助入口）、归属与参数校验。 */
class OnlineAssessmentServiceTest {
    private M9TestStack s;
    private OnlineAssessmentService svc;
    private long user;
    private long other;

    @BeforeEach void setUp() {
        s = new M9TestStack();
        svc = s.assessments;
        user = s.newUser("13800009001");
        other = s.newUser("13800009002");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) { return (Map<String, Object>) o; }

    @Test void listPaginatesPublishedAssessments() {
        for (int i = 1; i <= 21; i++) s.seedAssessment("测评" + i, 990, "PUBLISHED", 1);
        s.seedAssessment("草稿测评", 0, "DRAFT", 1);
        Map<String, Object> p1 = svc.list(null);
        assertEquals(21, p1.get("total"));
        assertEquals(20, ((List<?>) p1.get("items")).size());
        assertEquals(true, p1.get("hasMore"));
        assertEquals("n:20", p1.get("nextCursor"));
        Map<String, Object> p2 = svc.list("n:20");
        assertEquals(1, ((List<?>) p2.get("items")).size());
        assertEquals(false, p2.get("hasMore"));
        ApiException bad = assertThrows(ApiException.class, () -> svc.list("x:1"));
        assertEquals("COMMON_PARAM_INVALID", bad.errorCode());
    }

    @Test void detailReturnsQuestionsWithoutScoreAndDisclaimer() {
        AssessmentDefinitionRow d = s.seedAssessment("情绪测评", 990, "PUBLISHED", 2);
        Map<String, Object> out = svc.detail(user, d.getId());
        assertEquals("情绪测评", out.get("title"));
        assertEquals(2, out.get("questionCount"));
        assertTrue(String.valueOf(out.get("disclaimer")).contains("不替代专业医疗诊断"));
        assertNull(out.get("myOrder"));
        List<?> qs = (List<?>) out.get("questions");
        assertEquals(2, qs.size());
        Map<String, Object> q1 = map(qs.get(0));
        assertEquals(1, q1.get("seq"));
        Map<String, Object> option = map(((List<?>) q1.get("options")).get(0));
        assertEquals("A", option.get("key"));
        assertNotNull(option.get("label"));
        assertFalse(option.containsKey("score"));
        assertThrows(ApiException.class, () -> svc.detail(user, 99999));
    }

    @Test void createOrderPaysAndReusesIncompleteOrder() {
        AssessmentDefinitionRow d = s.seedAssessment("情绪测评", 990, "PUBLISHED", 30);
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("assessmentId", String.valueOf(d.getId()));
        req.put("channel", "wechat");
        Map<String, Object> out = svc.createOrder(user, req);
        assertEquals("IN_PROGRESS", out.get("status"));
        assertEquals("未完成", out.get("statusText"));
        assertEquals(true, out.get("paid"));
        assertEquals(990L, out.get("amountCent"));
        assertEquals("WECHAT", out.get("payChannel"));
        assertTrue(String.valueOf(out.get("orderNo")).startsWith("ASM"));
        assertNotNull(out.get("paidAt"));
        assertEquals(false, out.get("reused"));
        Map<String, Object> progress = map(out.get("progress"));
        assertEquals(0, progress.get("answeredCount"));
        assertEquals(1, progress.get("currentQuestion"));
        assertEquals(30, progress.get("questionCount"));

        AssessmentOrderRow row = s.assessmentMapper.orders.get(0);
        assertEquals("IN_PROGRESS", row.getStatus());
        assertNotNull(row.getPaidAt());
        assertEquals(1, s.assessmentMapper.orders.size());

        Map<String, Object> again = svc.createOrder(user, req);
        assertEquals(true, again.get("reused"));
        assertEquals(out.get("assessmentOrderId"), again.get("assessmentOrderId"));
        assertEquals(1, s.assessmentMapper.orders.size());

        req.put("channel", "PAYPAL");
        assertEquals("COMMON_PARAM_INVALID", assertThrows(ApiException.class, () -> svc.createOrder(user, req)).errorCode());
        AssessmentDefinitionRow offline = s.seedAssessment("已下架", 100, "OFFLINE", 1);
        Map<String, Object> req2 = new LinkedHashMap<>();
        req2.put("assessmentId", offline.getId());
        req2.put("channel", "WECHAT");
        assertEquals("COMMON_PARAM_INVALID", assertThrows(ApiException.class, () -> svc.createOrder(user, req2)).errorCode());
    }

    @Test void submitPartialSavesBreakpointAndResumesAt21ThenCompletesWithReport() {
        AssessmentDefinitionRow d = s.seedAssessment("长测评", 990, "PUBLISHED", 30);
        long orderId = createPaidOrder(d.getId());

        Map<String, Object> first = new LinkedHashMap<>();
        Map<String, Object> part = new LinkedHashMap<>();
        for (int i = 1; i <= 20; i++) part.put(String.valueOf(i), "A");
        first.put("answers", part);
        Map<String, Object> saved = svc.submit(user, orderId, first);
        assertEquals(false, saved.get("completed"));
        assertEquals("IN_PROGRESS", saved.get("status"));
        Map<String, Object> progress = map(saved.get("progress"));
        assertEquals(20, progress.get("answeredCount"));
        assertEquals(21, progress.get("currentQuestion"));
        assertEquals(66, progress.get("percent"));
        assertEquals("A", map(progress.get("answers")).get("1"));
        assertEquals(20, s.assessmentMapper.findOrderById(orderId).getProgress());

        Map<String, Object> detail = svc.detail(user, d.getId());
        Map<String, Object> myOrder = map(detail.get("myOrder"));
        assertEquals(21, map(myOrder.get("progress")).get("currentQuestion"));
        assertEquals("A", map(map(myOrder.get("progress")).get("answers")).get("20"));
        assertNull(svc.detail(other, d.getId()).get("myOrder"));
        ApiException forbidden = assertThrows(ApiException.class, () -> svc.submit(other, orderId, first));
        assertEquals("AUTH_FORBIDDEN", forbidden.errorCode());

        Map<String, Object> rest = new LinkedHashMap<>();
        Map<String, Object> tail = new LinkedHashMap<>();
        for (int i = 21; i <= 30; i++) tail.put(String.valueOf(i), "B");
        rest.put("answers", tail);
        Map<String, Object> done = svc.submit(user, orderId, rest);
        assertEquals(true, done.get("completed"));
        assertEquals("COMPLETED", done.get("status"));
        assertEquals("已完成", done.get("statusText"));
        assertEquals(30, map(done.get("progress")).get("answeredCount"));
        assertEquals(30, map(done.get("progress")).get("currentQuestion"));
        Map<String, Object> report = map(done.get("report"));
        assertEquals(10, report.get("totalScore"));
        assertEquals(90, report.get("maxScore"));
        assertEquals("压力偏高", report.get("level"));
        assertNotNull(report.get("interpretation"));
        assertFalse(((List<?>) report.get("suggestions")).isEmpty());
        assertTrue(String.valueOf(report.get("disclaimer")).contains("不替代专业医疗诊断"));
        Map<String, Object> help = map(report.get("helpEntry"));
        assertTrue(String.valueOf(help.get("hotline")).contains("12356"));
        assertTrue(String.valueOf(help.get("emergency")).contains("120"));
        AssessmentOrderRow row = s.assessmentMapper.findOrderById(orderId);
        assertEquals("COMPLETED", row.getStatus());
        assertNotNull(row.getSubmittedAt());
        assertEquals(30, row.getProgress());
        assertTrue(row.getReport().contains("不替代专业医疗诊断"));

        Map<String, Object> again = svc.submit(user, orderId, rest);
        assertEquals(true, again.get("alreadyCompleted"));
        assertEquals(report.get("totalScore"), map(again.get("report")).get("totalScore"));
        Map<String, Object> after = svc.detail(user, d.getId());
        assertEquals("COMPLETED", map(after.get("myOrder")).get("status"));
        assertNotNull(map(after.get("myOrder")).get("report"));
    }

    @Test void submitAcceptsArrayAnswersAndComputesHighScore() {
        AssessmentDefinitionRow d = s.seedAssessment("短测评", 990, "PUBLISHED", 3);
        long orderId = createPaidOrder(d.getId());
        List<Map<String, Object>> answers = new ArrayList<>();
        answers.add(Map.of("seq", 1, "option", "D"));
        answers.add(Map.of("seq", 2, "answer", "d"));
        answers.add(Map.of("seq", 3, "optionKey", "D"));
        Map<String, Object> out = svc.submit(user, orderId, Map.of("answers", answers));
        assertEquals(true, out.get("completed"));
        Map<String, Object> report = map(out.get("report"));
        assertEquals(9, report.get("totalScore"));
        assertEquals(9, report.get("maxScore"));
        assertEquals("压力偏高", report.get("level"));
    }

    @Test void submitListOfOptionKeysWorksAndValidationRejectsBadAnswers() {
        AssessmentDefinitionRow d = s.seedAssessment("短测评", 990, "PUBLISHED", 3);
        long orderId = createPaidOrder(d.getId());
        assertEquals("COMMON_PARAM_INVALID", assertThrows(ApiException.class,
                () -> svc.submit(user, orderId, Map.of("answers", Map.of("99", "A")))).errorCode());
        assertEquals("COMMON_PARAM_INVALID", assertThrows(ApiException.class,
                () -> svc.submit(user, orderId, Map.of("answers", Map.of("1", "Z")))).errorCode());
        assertEquals("COMMON_PARAM_INVALID", assertThrows(ApiException.class,
                () -> svc.submit(user, orderId, Map.of())).errorCode());
        Map<String, Object> out = svc.submit(user, orderId, Map.of("answers", List.of("B", "A", "B")));
        assertEquals(true, out.get("completed"));
        assertEquals(2, map(out.get("report")).get("totalScore"));
        assertEquals("状态平稳", map(out.get("report")).get("level"));
    }

    private long createPaidOrder(long assessmentId) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("assessmentId", assessmentId);
        req.put("channel", "ALIPAY");
        Map<String, Object> out = svc.createOrder(user, req);
        return ((Number) out.get("assessmentOrderId")).longValue();
    }
}
