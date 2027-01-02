package com.ruoyi.zhishan.feedback;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.auth.MockSmsSender;
import com.ruoyi.zhishan.auth.SmsCodeService;
import com.ruoyi.zhishan.auth.SmsSender;
import java.lang.reflect.Field;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * TK-056 意见反馈与关于我们集成验收（TC-099；真实 MySQL + Redis + Flyway V1→V19 + Spring + 真实 HTTP）：
 * 提交意见反馈/投诉建议落 complaint_ticket（USER_FEEDBACK / USER_SUGGESTION、联系人字段）+ ticket_event（SUBMIT）→
 * 反馈记录仅本人可见且含状态/时间线、联系方式脱敏 → 他人查看 404 不泄露 → 参数非法 400 / 未登录 403 →
 * 关于我们返回品牌介绍、客服电话、工作日、版本号、logo、注销账号入口与帮助入口。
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
class FeedbackPersistenceIT {
    private static final ObjectMapper JSON = new ObjectMapper();
    @LocalServerPort int port;
    @Autowired DataSource dataSource;
    @Autowired SmsSender smsSender;
    @Autowired SmsCodeService smsCodeService;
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

    private record Session(long userId, String token, String phone) {}

    private void clearSmsCooldown() throws Exception {
        Field f = SmsCodeService.class.getDeclaredField("entries");
        f.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, ?> entries = (Map<String, ?>) f.get(smsCodeService);
        entries.clear();
    }

    private Session loginNewUser(String phone) throws Exception {
        clearSmsCooldown();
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
        return new Session(userId, JsonPath.read(res.body(), "$.data.token"), phone);
    }

    private static String uniquePhone(String prefix) {
        return prefix + String.format("%08d", System.nanoTime() % 100_000_000L);
    }

    @Test
    void feedbackSubmitRecordsAboutAndAccessControl() throws Exception {
        Session alice = loginNewUser(uniquePhone("178"));
        Session bob = loginNewUser(uniquePhone("177"));
        try {
            // 1) 提交意见反馈：内容/图片/姓名/联系方式；响应成功 + 联系方式脱敏
            Map<String, Object> feedback = new LinkedHashMap<>();
            feedback.put("type", "FEEDBACK");
            feedback.put("content", "希望增加夜间模式与反馈进度提醒");
            feedback.put("images", List.of("https://cdn.example.com/f1.png", "https://cdn.example.com/f2.png"));
            feedback.put("name", "张女士");
            feedback.put("contact", "13800001234");
            HttpResponse<String> submitted = send("POST", "/api/v1/app/feedback", body(feedback), alice.token());
            assertEquals(200, submitted.statusCode(), submitted.body());
            assertEquals(true, JsonPath.read(submitted.body(), "$.data.success"));
            assertEquals("提交成功", JsonPath.read(submitted.body(), "$.data.message"));
            assertEquals("FEEDBACK", JsonPath.read(submitted.body(), "$.data.type"));
            assertEquals("意见反馈", JsonPath.read(submitted.body(), "$.data.typeLabel"));
            assertEquals("OPEN", JsonPath.read(submitted.body(), "$.data.status"));
            assertEquals("待处理", JsonPath.read(submitted.body(), "$.data.statusLabel"));
            assertEquals("138****1234", JsonPath.read(submitted.body(), "$.data.contactMasked"));
            assertFalse(submitted.body().contains("13800001234"), "响应不得返回明文联系方式");
            long feedbackId = ((Number) JsonPath.read(submitted.body(), "$.data.feedbackId")).longValue();
            String ticketNo = JsonPath.read(submitted.body(), "$.data.ticketNo");
            assertTrue(ticketNo.startsWith("FB"));
            assertEquals(2, ((List<?>) JsonPath.read(submitted.body(), "$.data.images")).size());
            assertEquals(1, ((List<?>) JsonPath.read(submitted.body(), "$.data.timeline")).size());

            Map<String, Object> stored = j().queryForMap(
                    "SELECT source_type, type, title, content, attachments, contact_name, contact_contact, status, order_id, session_id "
                            + "FROM complaint_ticket WHERE id = ?", feedbackId);
            assertEquals("USER_FEEDBACK", stored.get("source_type"));
            assertEquals("OTHER", stored.get("type"));
            assertEquals("意见反馈", stored.get("title"));
            assertEquals("希望增加夜间模式与反馈进度提醒", stored.get("content"));
            assertEquals("张女士", stored.get("contact_name"));
            assertEquals("13800001234", stored.get("contact_contact"));
            assertEquals("OPEN", stored.get("status"));
            assertNull(stored.get("order_id"));
            assertNull(stored.get("session_id"));
            assertTrue(String.valueOf(stored.get("attachments")).contains("f1.png"));
            Integer events = j().queryForObject(
                    "SELECT COUNT(*) FROM ticket_event WHERE ticket_id = ? AND action = 'SUBMIT' AND operator_type = 'USER' AND operator_id = ?",
                    Integer.class, feedbackId, alice.userId());
            assertEquals(1, events);

            // 2) 提交投诉建议（类型切换）
            Map<String, Object> suggestion = new LinkedHashMap<>();
            suggestion.put("type", "COMPLAINT_SUGGESTION");
            suggestion.put("content", "客服排队提示不够清晰，建议显示预计等待时间");
            HttpResponse<String> second = send("POST", "/api/v1/app/feedback", body(suggestion), alice.token());
            assertEquals(200, second.statusCode(), second.body());
            assertEquals("COMPLAINT_SUGGESTION", JsonPath.read(second.body(), "$.data.type"));
            assertEquals("投诉建议", JsonPath.read(second.body(), "$.data.typeLabel"));
            assertNotNull(JsonPath.read(second.body(), "$.data.name"));
            assertNotNull(JsonPath.read(second.body(), "$.data.createdAt"));
            assertEquals(1, j().queryForObject(
                    "SELECT COUNT(*) FROM complaint_ticket WHERE user_id = ? AND source_type = 'USER_SUGGESTION'",
                    Integer.class, alice.userId()));

            // 3) 反馈记录：仅本人可见，按时间倒序，含状态/SLA/时间线/脱敏联系方式
            HttpResponse<String> list = send("GET", "/api/v1/app/feedback", null, alice.token());
            assertEquals(200, list.statusCode(), list.body());
            assertEquals(2, ((Number) JsonPath.read(list.body(), "$.data.total")).intValue());
            assertEquals(20, ((Number) JsonPath.read(list.body(), "$.data.pageSize")).intValue());
            assertEquals(false, JsonPath.read(list.body(), "$.data.hasMore"));
            assertFalse(list.body().contains("13800001234"), "列表不得返回明文联系方式");
            assertEquals("投诉建议", JsonPath.read(list.body(), "$.data.items[0].typeLabel"));
            assertEquals("FB", String.valueOf((String) JsonPath.read(list.body(), "$.data.items[1].ticketNo")).substring(0, 2));

            HttpResponse<String> detail = send("GET", "/api/v1/app/feedback/" + feedbackId, null, alice.token());
            assertEquals(200, detail.statusCode(), detail.body());
            assertEquals("希望增加夜间模式与反馈进度提醒", JsonPath.read(detail.body(), "$.data.content"));
            assertEquals("张女士", JsonPath.read(detail.body(), "$.data.name"));
            assertEquals("138****1234", JsonPath.read(detail.body(), "$.data.contactMasked"));
            assertNotNull(JsonPath.read(detail.body(), "$.data.slaFirstResponseAt"));
            assertNotNull(JsonPath.read(detail.body(), "$.data.slaResolveAt"));
            assertFalse(detail.body().contains("13800001234"));

            // 4) 他人越权：详情 404 不泄露；B 的记录为空
            HttpResponse<String> forbidden = send("GET", "/api/v1/app/feedback/" + feedbackId, null, bob.token());
            assertEquals(404, forbidden.statusCode(), forbidden.body());
            assertEquals("资源不存在", JsonPath.read(forbidden.body(), "$.msg"));
            assertFalse(forbidden.body().contains("夜间模式"));
            HttpResponse<String> bobList = send("GET", "/api/v1/app/feedback", null, bob.token());
            assertEquals(200, bobList.statusCode(), bobList.body());
            assertEquals(0, ((Number) JsonPath.read(bobList.body(), "$.data.total")).intValue());

            // 5) 参数校验 400 / 未登录 403
            assertEquals(400, send("POST", "/api/v1/app/feedback", body(Map.of("content", " ")), alice.token()).statusCode());
            assertEquals(400, send("POST", "/api/v1/app/feedback", body(Map.of("content", "ok", "type", "BAD")), alice.token()).statusCode());
            Map<String, Object> tooMany = new LinkedHashMap<>();
            tooMany.put("content", "ok");
            tooMany.put("images", List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10"));
            assertEquals(400, send("POST", "/api/v1/app/feedback", body(tooMany), alice.token()).statusCode());
            assertEquals(400, send("GET", "/api/v1/app/feedback?page=0", null, alice.token()).statusCode());
            assertEquals(400, send("GET", "/api/v1/app/feedback/abc", null, alice.token()).statusCode());
            assertEquals(403, send("GET", "/api/v1/app/feedback", null, null).statusCode());
            assertEquals(403, send("POST", "/api/v1/app/feedback", body(Map.of("content", "匿名")), null).statusCode());
            assertEquals(403, send("GET", "/api/v1/app/about", null, null).statusCode());

            // 6) 关于我们：品牌 logo / 版本 / 介绍 / 客服电话 / 工作日 / 注销账号入口 / 帮助入口
            HttpResponse<String> about = send("GET", "/api/v1/app/about", null, alice.token());
            assertEquals(200, about.statusCode(), about.body());
            assertEquals("智善心理", JsonPath.read(about.body(), "$.data.brandName"));
            assertEquals("心理咨询 V1.0", JsonPath.read(about.body(), "$.data.version"));
            assertEquals("0537-2215666", JsonPath.read(about.body(), "$.data.servicePhone"));
            assertEquals("工作日 9:00–17:00", JsonPath.read(about.body(), "$.data.workdays"));
            assertFalse(((String) JsonPath.read(about.body(), "$.data.logoUrl")).isBlank());
            assertTrue(((String) JsonPath.read(about.body(), "$.data.brandIntro")).contains("心理咨询"));
            assertEquals("注销您的账号", JsonPath.read(about.body(), "$.data.cancelAccountEntry.label"));
            assertEquals("POST /api/v1/app/users/me/cancel", JsonPath.read(about.body(), "$.data.cancelAccountEntry.endpoint"));
            List<Object> help = JsonPath.read(about.body(), "$.data.helpEntries");
            assertTrue(help.size() >= 4);
            assertTrue(about.body().contains("帮助中心"));
            assertTrue(about.body().contains("联系客服"));
        } finally {
            for (Session s : new Session[]{alice, bob}) {
                j().update("DELETE FROM ticket_event WHERE ticket_id IN (SELECT id FROM complaint_ticket WHERE user_id = ?)", s.userId());
                j().update("DELETE FROM complaint_ticket WHERE user_id = ?", s.userId());
                j().update("DELETE FROM user_login_log WHERE user_id = ?", s.userId());
                j().update("DELETE FROM consent_record WHERE user_id = ?", s.userId());
                j().update("DELETE FROM `user` WHERE id = ?", s.userId());
            }
        }
    }
}