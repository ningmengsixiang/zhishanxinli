package com.ruoyi.zhishan.m9;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.auth.MockSmsSender;
import com.ruoyi.zhishan.auth.SmsSender;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * M9 在线测评集成验收（TK-039；真实 MySQL + Redis + Flyway V1→V11 + Spring 全上下文 + 真实 HTTP）：
 * Flyway V11 表/唯一索引 → 预置测评列表/详情（题目不泄露分值、免责声明）→ 登录用户创建并支付测评订单（IN_PROGRESS/paid_at）
 * → 提交 20 题断点保存 → GET 详情恢复第 21 题与前 20 题答案 → 提交剩余 10 题完成并生成报告（总分/等级/解读/建议/免责声明/求助入口）
 * → 再次提交幂等 alreadyCompleted → 其他用户不可见/不可提交（403）。
 * 运行：scripts/verify-l3.sh 或 ZHISHAN_S1_IT=true mvn -q -pl ruoyi-admin -am -Dtest=AssessmentPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
 */
@EnabledIfEnvironmentVariable(named = "ZHISHAN_S1_IT", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.druid.master.url=${S1_IT_DB_URL:jdbc:mysql://127.0.0.1:3307/zhishanxinli?useUnicode=true&characterEncoding=utf8&zeroDateTimeBehavior=convertToNull&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai}",
        "spring.datasource.druid.master.username=${S1_IT_DB_USER:root}",
        "spring.datasource.druid.master.password=${S1_IT_DB_PASSWORD:}",
        "spring.data.redis.host=${S1_IT_REDIS_HOST:127.0.0.1}",
        "spring.data.redis.port=${S1_IT_REDIS_PORT:6380}",
        "spring.data.redis.database=0",
        "spring.data.redis.password=",
        "token.secret=s1-it-token-secret-0123456789abcdef",
        "spring.quartz.auto-startup=false",
        "zhishan.payment.callback-secret=s1-it-pay-secret"
})
class AssessmentPersistenceIT {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final long CUSTOM_ASSESSMENT_ID = 9001L;

    @LocalServerPort int port;
    @Autowired DataSource dataSource;
    @Autowired SmsSender smsSender;

    private final HttpClient http = HttpClient.newHttpClient();
    private JdbcTemplate jdbc;

    private JdbcTemplate j() {
        if (jdbc == null) jdbc = new JdbcTemplate(dataSource);
        return jdbc;
    }

    private static String body(Object v) {
        try { return JSON.writeValueAsString(v); } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private HttpResponse<String> send(String method, String path, String json, String bearer) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (json != null) b.header("Content-Type", "application/json");
        if (bearer != null) b.header("Authorization", "Bearer " + bearer);
        b.method(method, json == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private record Session(long userId, String token) { }

    private Session loginNewUser(String phone) throws Exception {
        HttpResponse<String> sent = send("POST", "/api/v1/app/auth/sms/send", body(Map.of("phone", phone, "agreed", true)), null);
        assertEquals(200, sent.statusCode(), sent.body());
        String code = ((MockSmsSender) smsSender).lastCode(phone).orElseThrow();
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("phone", phone);
        req.put("code", code);
        req.put("agreed", true);
        req.put("privacyVersion", "2026-12");
        HttpResponse<String> res = send("POST", "/api/v1/app/auth/login/sms", body(req), null);
        assertEquals(200, res.statusCode(), res.body());
        long userId = ((Number) JsonPath.read(res.body(), "$.data.user.id")).longValue();
        return new Session(userId, JsonPath.read(res.body(), "$.data.token"));
    }

    private static String str(String json, String path) {
        Object v = JsonPath.read(json, path);
        return String.valueOf(v);
    }

    private static String uniquePhone(String prefix) {
        return prefix + String.format("%08d", System.nanoTime() % 100_000_000L);
    }

    private void seedCustomAssessment() {
        j().update("DELETE FROM assessment_order WHERE assessment_id = ?", CUSTOM_ASSESSMENT_ID);
        j().update("DELETE FROM assessment_question WHERE assessment_id = ?", CUSTOM_ASSESSMENT_ID);
        j().update("DELETE FROM assessment_definition WHERE id = ?", CUSTOM_ASSESSMENT_ID);
        j().update("INSERT INTO assessment_definition (id, title, description, price_cent, question_count, estimated_minutes, "
                        + "status, disclaimer, result_template, sort, created_at, updated_at) VALUES (?, ?, ?, 990, 30, 10, 'PUBLISHED', ?, ?, 99, NOW(3), NOW(3))",
                CUSTOM_ASSESSMENT_ID, "M9 集成测试长测评", "30 题断点恢复测试",
                "本测评不替代专业医疗诊断，如有需要请寻求专业医生或心理咨询师帮助",
                "{\"levels\":[{\"minScore\":0,\"maxScore\":20,\"level\":\"状态平稳\",\"interpretation\":\"近期状态平稳。\",\"suggestions\":[\"规律作息\"]},"
                        + "{\"minScore\":21,\"maxScore\":60,\"level\":\"有一定压力\",\"interpretation\":\"近期存在一定压力。\",\"suggestions\":[\"放松练习\"]},"
                        + "{\"minScore\":61,\"maxScore\":90,\"level\":\"压力偏高\",\"interpretation\":\"近期压力偏高。\",\"suggestions\":[\"寻求专业支持\"]}]}");
        String opts = "[{\"key\":\"A\",\"label\":\"完全没有\",\"score\":0},{\"key\":\"B\",\"label\":\"偶尔\",\"score\":1},"
                + "{\"key\":\"C\",\"label\":\"经常\",\"score\":2},{\"key\":\"D\",\"label\":\"几乎每天\",\"score\":3}]";
        for (int i = 1; i <= 30; i++) {
            j().update("INSERT INTO assessment_question (assessment_id, seq, type, title, options, score_rule, created_at) "
                    + "VALUES (?, ?, 'SINGLE', ?, ?, 'SUM', NOW(3))", CUSTOM_ASSESSMENT_ID, i, "第" + i + "题：最近两周的感受？", opts);
        }
    }

    @Test void assessment_listDetailPayResumeCompleteAndIsolationEndToEnd() throws Exception {
        // 1. Flyway V11 表与索引断言
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                + "AND table_name = 'assessment_definition'", Integer.class));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                + "AND table_name = 'assessment_question'", Integer.class));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                + "AND table_name = 'assessment_order'", Integer.class));
        assertEquals("assessment_id,seq", j().queryForObject(
                "SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index) FROM information_schema.statistics "
                        + "WHERE table_schema = DATABASE() AND table_name = 'assessment_question' "
                        + "AND index_name = 'uk_assessment_question_seq'", String.class));
        assertEquals(2, j().queryForObject("SELECT COUNT(*) FROM assessment_definition WHERE id IN (1, 2) AND status = 'PUBLISHED'",
                Integer.class));
        seedCustomAssessment();

        Session user = loginNewUser(uniquePhone("138"));
        Session other = loginNewUser(uniquePhone("137"));

        // 未登录不可访问
        HttpResponse<String> anon = send("GET", "/api/v1/app/assessments", null, null);
        assertEquals(403, anon.statusCode(), anon.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(anon.body(), "$.code"));

        // 2. 列表（含预置 2 个测评）与详情（不泄露分值，含免责声明）
        HttpResponse<String> list = send("GET", "/api/v1/app/assessments", null, user.token());
        assertEquals(200, list.statusCode(), list.body());
        assertTrue(((Number) JsonPath.read(list.body(), "$.data.total")).intValue() >= 3);
        assertTrue(((java.util.List<String>) JsonPath.read(list.body(), "$.data.items[*].title")).contains("情绪状态快速自评"));

        HttpResponse<String> preset = send("GET", "/api/v1/app/assessments/1", null, user.token());
        assertEquals(200, preset.statusCode(), preset.body());
        assertEquals(3, ((Number) JsonPath.read(preset.body(), "$.data.questionCount")).intValue());
        assertTrue(str(preset.body(), "$.data.disclaimer").contains("不替代专业医疗诊断"));
        assertTrue(((java.util.List<?>) JsonPath.read(preset.body(), "$.data.questions[0].options")).size() == 4);
        assertFalse(preset.body().contains("\"score\""));

        HttpResponse<String> detail = send("GET", "/api/v1/app/assessments/" + CUSTOM_ASSESSMENT_ID, null, user.token());
        assertEquals(200, detail.statusCode(), detail.body());
        assertEquals(30, ((Number) JsonPath.read(detail.body(), "$.data.questionCount")).intValue());
        assertEquals(30, ((java.util.List<?>) JsonPath.read(detail.body(), "$.data.questions")).size());
        assertNull(JsonPath.read(detail.body(), "$.data.myOrder"));

        // 3. 创建测评订单并支付（本地直接受理）：PENDING_PAY → IN_PROGRESS，paid_at 落库
        HttpResponse<String> created = send("POST", "/api/v1/app/assessment-orders",
                body(Map.of("assessmentId", CUSTOM_ASSESSMENT_ID, "channel", "WECHAT")), user.token());
        assertEquals(200, created.statusCode(), created.body());
        assertEquals("IN_PROGRESS", JsonPath.read(created.body(), "$.data.status"));
        assertEquals("未完成", JsonPath.read(created.body(), "$.data.statusText"));
        assertEquals(true, JsonPath.read(created.body(), "$.data.paid"));
        assertEquals(990, ((Number) JsonPath.read(created.body(), "$.data.amountCent")).intValue());
        String orderNo = JsonPath.read(created.body(), "$.data.orderNo");
        assertTrue(orderNo.startsWith("ASM"));
        long orderId = ((Number) JsonPath.read(created.body(), "$.data.assessmentOrderId")).longValue();
        Map<String, Object> orderRow = j().queryForMap("SELECT status, progress, amount_cent, pay_channel, paid_at, "
                + "submitted_at FROM assessment_order WHERE id = ?", orderId);
        assertEquals("IN_PROGRESS", orderRow.get("status"));
        assertEquals(0, ((Number) orderRow.get("progress")).intValue());
        assertEquals(990L, ((Number) orderRow.get("amount_cent")).longValue());
        assertEquals("WECHAT", orderRow.get("pay_channel"));
        assertNotNull(orderRow.get("paid_at"));
        assertNull(orderRow.get("submitted_at"));

        // 重复创建复用未完成订单，不重复收费
        HttpResponse<String> reused = send("POST", "/api/v1/app/assessment-orders",
                body(Map.of("assessmentId", CUSTOM_ASSESSMENT_ID, "channel", "WECHAT")), user.token());
        assertEquals(200, reused.statusCode(), reused.body());
        assertEquals(true, JsonPath.read(reused.body(), "$.data.reused"));
        assertEquals(orderId, ((Number) JsonPath.read(reused.body(), "$.data.assessmentOrderId")).longValue());
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM assessment_order WHERE user_id = ? AND assessment_id = ?",
                Integer.class, user.userId(), CUSTOM_ASSESSMENT_ID));

        // 4. 答题断点：提交 20 题 → IN_PROGRESS（progress=20，落库 answers），详情恢复第 21 题与前 20 题答案
        Map<String, Object> part = new LinkedHashMap<>();
        for (int i = 1; i <= 20; i++) part.put(String.valueOf(i), "A");
        HttpResponse<String> draft = send("POST", "/api/v1/app/assessment-orders/" + orderId + "/submit",
                body(Map.of("answers", part)), user.token());
        assertEquals(200, draft.statusCode(), draft.body());
        assertEquals(false, JsonPath.read(draft.body(), "$.data.completed"));
        assertEquals("IN_PROGRESS", JsonPath.read(draft.body(), "$.data.status"));
        assertEquals(20, ((Number) JsonPath.read(draft.body(), "$.data.progress.answeredCount")).intValue());
        assertEquals(21, ((Number) JsonPath.read(draft.body(), "$.data.progress.currentQuestion")).intValue());
        assertEquals("A", JsonPath.read(draft.body(), "$.data.progress.answers.1"));
        Map<String, Object> draftRow = j().queryForMap("SELECT status, progress, answers, submitted_at FROM assessment_order WHERE id = ?", orderId);
        assertEquals("IN_PROGRESS", draftRow.get("status"));
        assertEquals(20, ((Number) draftRow.get("progress")).intValue());
        assertTrue(String.valueOf(draftRow.get("answers")).replace(" ", "").contains("\"20\":\"A\""));
        assertNull(draftRow.get("submitted_at"));

        HttpResponse<String> resumed = send("GET", "/api/v1/app/assessments/" + CUSTOM_ASSESSMENT_ID, null, user.token());
        assertEquals(200, resumed.statusCode(), resumed.body());
        assertEquals("IN_PROGRESS", JsonPath.read(resumed.body(), "$.data.myOrder.status"));
        assertEquals(21, ((Number) JsonPath.read(resumed.body(), "$.data.myOrder.progress.currentQuestion")).intValue());
        assertEquals(20, ((Number) JsonPath.read(resumed.body(), "$.data.myOrder.progress.answeredCount")).intValue());
        assertEquals("A", JsonPath.read(resumed.body(), "$.data.myOrder.progress.answers.20"));
        HttpResponse<String> otherDetail = send("GET", "/api/v1/app/assessments/" + CUSTOM_ASSESSMENT_ID, null, other.token());
        assertEquals(200, otherDetail.statusCode(), otherDetail.body());
        assertNull(JsonPath.read(otherDetail.body(), "$.data.myOrder"));
        HttpResponse<String> forbidden = send("POST", "/api/v1/app/assessment-orders/" + orderId + "/submit",
                body(Map.of("answers", Map.of("1", "B"))), other.token());
        assertEquals(403, forbidden.statusCode(), forbidden.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(forbidden.body(), "$.code"));

        // 5. 提交剩余 10 题：COMPLETED + 报告（总分/等级/解读/建议/免责声明/求助入口）落库
        Map<String, Object> tail = new LinkedHashMap<>();
        for (int i = 21; i <= 30; i++) tail.put(String.valueOf(i), "D");
        HttpResponse<String> done = send("POST", "/api/v1/app/assessment-orders/" + orderId + "/submit",
                body(Map.of("answers", tail)), user.token());
        assertEquals(200, done.statusCode(), done.body());
        assertEquals(true, JsonPath.read(done.body(), "$.data.completed"));
        assertEquals(false, JsonPath.read(done.body(), "$.data.alreadyCompleted"));
        assertEquals("COMPLETED", JsonPath.read(done.body(), "$.data.status"));
        assertEquals("已完成", JsonPath.read(done.body(), "$.data.statusText"));
        assertEquals(30, ((Number) JsonPath.read(done.body(), "$.data.progress.answeredCount")).intValue());
        assertEquals(30, ((Number) JsonPath.read(done.body(), "$.data.report.totalScore")).intValue());
        assertEquals(90, ((Number) JsonPath.read(done.body(), "$.data.report.maxScore")).intValue());
        assertNotNull(JsonPath.read(done.body(), "$.data.report.level"));
        assertNotNull(JsonPath.read(done.body(), "$.data.report.interpretation"));
        assertTrue(((java.util.List<?>) JsonPath.read(done.body(), "$.data.report.suggestions")).size() >= 1);
        assertTrue(str(done.body(), "$.data.report.disclaimer").contains("不替代专业医疗诊断"));
        assertTrue(str(done.body(), "$.data.report.helpEntry.hotline").contains("12356"));
        assertTrue(str(done.body(), "$.data.report.helpEntry.emergency").contains("120"));
        Map<String, Object> doneRow = j().queryForMap("SELECT status, progress, answers, report, submitted_at "
                + "FROM assessment_order WHERE id = ?", orderId);
        assertEquals("COMPLETED", doneRow.get("status"));
        assertEquals(30, ((Number) doneRow.get("progress")).intValue());
        assertNotNull(doneRow.get("submitted_at"));
        assertTrue(String.valueOf(doneRow.get("report")).contains("不替代专业医疗诊断"));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM assessment_order WHERE order_no = ? AND payment_no IS NOT NULL",
                Integer.class, orderNo));

        // 6. 再次提交幂等：alreadyCompleted=true，不重复改库
        HttpResponse<String> again = send("POST", "/api/v1/app/assessment-orders/" + orderId + "/submit",
                body(Map.of("answers", tail)), user.token());
        assertEquals(200, again.statusCode(), again.body());
        assertEquals(true, JsonPath.read(again.body(), "$.data.alreadyCompleted"));
        assertEquals("COMPLETED", JsonPath.read(again.body(), "$.data.status"));

        // 7. 参数校验：未知测评 / 非法 answers
        HttpResponse<String> notFound = send("GET", "/api/v1/app/assessments/99999", null, user.token());
        assertEquals(400, notFound.statusCode(), notFound.body());
        assertEquals("COMMON_PARAM_INVALID", JsonPath.read(notFound.body(), "$.code"));
        HttpResponse<String> badAnswer = send("POST", "/api/v1/app/assessment-orders/" + orderId + "/submit",
                body(Map.of("answers", Map.of("1", "Z"))), user.token());
        assertEquals(200, badAnswer.statusCode(), badAnswer.body()); // 已完成订单幂等返回，不重新校验
        assertEquals(true, JsonPath.read(badAnswer.body(), "$.data.alreadyCompleted"));
    }
}
