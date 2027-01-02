package com.ruoyi.zhishan.safety;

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
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneId;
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
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

/**
 * TK-055 内容安全与消息留存集成验收（TC-041 / TC-042 / API-SESSION-13 / NFR-010；真实 MySQL + Redis + Flyway V1→V18 + Spring + 真实 HTTP）：
 * 危机词消息放行 + 危机干预卡片（12356/求助入口）+ 内容安全事件（CRISIS/OPEN）→ 会话刷新消息列表仍带 crisisCard →
 * 咨询师发手机号/微信号被拦截 400 + 违规事件（OFF_SITE/BLOCK，原文脱敏）→ 敏感词拦截 →
 * 投诉/举报落 complaint_ticket + ticket_event（参与方校验 404 / 参数校验 400）→
 * 默认开关（text=true、image_ocr=false、voice_asr=false、retention=6）→ 留存清理删除超期 message/call_record、保留近期消息。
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
class ContentSafetyPersistenceIT {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    @LocalServerPort int port;
    @Autowired DataSource dataSource;
    @Autowired SmsSender smsSender;
    @Autowired SmsCodeService smsCodeService;
    @Autowired ContentSafetyService safety;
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

    private long insertCounselor(long userId, String name) {
        KeyHolder kh = new GeneratedKeyHolder();
        j().update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO counselor (user_id, name, gender, city, work_status, account_status, switch_consult, switch_listen, switch_dispatch, presale_enabled, message_notify) "
                            + "VALUES (?, ?, 'FEMALE', '济宁', 'ONLINE', 'APPROVED', 'ON', 'ON', 'ON', 'OFF', 'true')", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, userId);
            ps.setString(2, name);
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    private long insertServingConversation(long orderId, long userId, long counselorId) {
        KeyHolder kh = new GeneratedKeyHolder();
        LocalDateTime now = LocalDateTime.now(SHANGHAI);
        j().update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO conversation (type, order_id, user_id, counselor_id, status, read_only, started_at, base_duration_sec, extra_duration_sec, remaining_notified, version, created_at, updated_at) "
                            + "VALUES ('ORDER', ?, ?, ?, 'SERVING', 0, ?, '3000', '0', 0, 0, ?, ?)", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, orderId);
            ps.setLong(2, userId);
            ps.setLong(3, counselorId);
            ps.setTimestamp(4, Timestamp.valueOf(now.minusMinutes(5)));
            ps.setTimestamp(5, Timestamp.valueOf(now.minusMinutes(5)));
            ps.setTimestamp(6, Timestamp.valueOf(now));
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    private static Map<String, Object> textBody(String clientMsgId, String content) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("clientMsgId", clientMsgId);
        b.put("type", "TEXT");
        b.put("content", content);
        return b;
    }

    private static String str(String json, String path) {
        Object v = JsonPath.read(json, path);
        return v == null ? null : String.valueOf(v);
    }

    @Test void tc041_tc042_complaintAndRetentionEndToEnd() throws Exception {
        String suffix = String.valueOf(System.nanoTime() % 1_000_000);
        Session user = loginNewUser(uniquePhone("137"));
        Session counselor = loginNewUser(uniquePhone("139"));
        Session outsider = loginNewUser(uniquePhone("136"));
        long counselorId = insertCounselor(counselor.userId(), "内容安全测试咨询师" + suffix);
        long orderId = 770001L + (System.nanoTime() % 10000);
        long convId = insertServingConversation(orderId, user.userId(), counselorId);
        try {
            // 默认配置开关口径（PRD 7.3 / NFR-010）
            Map<String, Object> sw = safety.moderationSwitches();
            assertEquals(true, sw.get("moderation.text"));
            assertEquals(false, sw.get("moderation.image_ocr"));
            assertEquals(false, sw.get("moderation.voice_asr"));
            assertEquals(6, sw.get("retention.months"));

            // TC-041：用户发送自伤高风险词 → 消息放行 + 危机干预卡片与求助入口 + 记录内容安全事件
            HttpResponse<String> crisis = send("POST", "/api/v1/app/sessions/" + convId + "/messages",
                    body(textBody("s-crisis-1", "我最近总想自杀，真的撑不下去了")), user.token());
            assertEquals(200, crisis.statusCode(), crisis.body());
            long messageId = ((Number) JsonPath.read(crisis.body(), "$.data.messageId")).longValue();
            assertEquals("我最近总想自杀，真的撑不下去了", str(crisis.body(), "$.data.displayText"));
            assertEquals("CRISIS", str(crisis.body(), "$.data.safety.type"));
            assertEquals("ALLOW_WITH_CRISIS_CARD", str(crisis.body(), "$.data.safety.action"));
            assertEquals("CRISIS_INTERVENTION", str(crisis.body(), "$.data.crisisCard.type"));
            assertTrue(str(crisis.body(), "$.data.crisisCard.hotlines[0].phone").contains("12356"));
            assertEquals("OPEN_HELP", str(crisis.body(), "$.data.crisisCard.helpEntry.action"));

            Map<String, Object> ev = j().queryForMap("SELECT event_type, rule_code, action, status, message_id, sender_role, order_id, target_user_id FROM content_safety_event WHERE session_id = ?", convId);
            assertEquals("CRISIS", ev.get("event_type"));
            assertEquals("CRISIS_KEYWORD", ev.get("rule_code"));
            assertEquals("ALLOW_WITH_CRISIS_CARD", ev.get("action"));
            assertEquals("OPEN", ev.get("status"));
            assertEquals(messageId, ((Number) ev.get("message_id")).longValue());
            assertEquals("USER", ev.get("sender_role"));
            assertEquals(orderId, ((Number) ev.get("order_id")).longValue());
            assertEquals(user.userId(), ((Number) ev.get("target_user_id")).longValue());

            // 会话内展示：咨询师拉取消息列表仍带危机干预卡片，消息可达
            HttpResponse<String> list = send("GET", "/api/v1/app/sessions/" + convId + "/messages", null, counselor.token());
            assertEquals(200, list.statusCode(), list.body());
            assertEquals("CRISIS_INTERVENTION", str(list.body(), "$.data.crisisCard.type"));
            assertTrue(str(list.body(), "$.data.crisisCard.hotlines[0].phone").contains("12356"));
            assertEquals(1, ((Number) JsonPath.read(list.body(), "$.data.total")).intValue());

            // TC-042：咨询师发送手机号 / 微信号 → 拦截（400）+ 记录违规事件（原文脱敏、消息不落库）
            HttpResponse<String> blockedPhone = send("POST", "/api/v1/app/sessions/" + convId + "/messages",
                    body(textBody("s-offsite-1", "私下联系吧，加我微信 abc_12345 或打我电话 13800001234")), counselor.token());
            assertEquals(400, blockedPhone.statusCode(), blockedPhone.body());
            assertEquals("COMMON_PARAM_INVALID", str(blockedPhone.body(), "$.code"));
            assertTrue(str(blockedPhone.body(), "$.msg").contains("站外联系方式"));
            assertEquals(1, ((Number) JsonPath.read(list.body(), "$.data.total")).intValue(), "被拦截消息不得入库");

            HttpResponse<String> blockedWx = send("POST", "/api/v1/app/sessions/" + convId + "/messages",
                    body(textBody("s-offsite-2", "加我微信聊")), counselor.token());
            assertEquals(400, blockedWx.statusCode(), blockedWx.body());

            HttpResponse<String> blockedSensitive = send("POST", "/api/v1/app/sessions/" + convId + "/messages",
                    body(textBody("s-sensitive-1", "这里可以玩网络赌博")), user.token());
            assertEquals(400, blockedSensitive.statusCode(), blockedSensitive.body());
            assertTrue(str(blockedSensitive.body(), "$.msg").contains("不当内容"));

            List<Map<String, Object>> offsite = j().queryForList("SELECT event_type, rule_code, action, status, message_id, sender_role, content_excerpt FROM content_safety_event WHERE session_id = ? AND event_type = 'OFF_SITE' ORDER BY id ASC", convId);
            assertFalse(offsite.isEmpty());
            Map<String, Object> off = offsite.get(0);
            assertEquals("OFF_SITE_PHONE", off.get("rule_code"));
            assertEquals("BLOCK", off.get("action"));
            assertEquals("OPEN", off.get("status"));
            assertNull(off.get("message_id"));
            assertEquals("COUNSELOR", off.get("sender_role"));
            String excerpt = String.valueOf(off.get("content_excerpt"));
            assertFalse(excerpt.contains("13800001234"), "事件摘要不得留存明文手机号");
            assertFalse(excerpt.contains("abc_12345"), "事件摘要不得留存明文微信号");
            assertTrue(excerpt.contains("手机号已脱敏"));
            assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM content_safety_event WHERE session_id = ? AND event_type = 'SENSITIVE' AND action = 'BLOCK'", Integer.class, convId));
            assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ?", Integer.class, convId));

            // API-SESSION-13：投诉 / 举报（参与方提交成功、落 complaint_ticket + ticket_event）
            Map<String, Object> complaintBody = new LinkedHashMap<>();
            complaintBody.put("reason", "咨询师在会话中引导站外联系方式，疑似站外交易");
            complaintBody.put("evidence", List.of("会话 seq 1", "截图 1"));
            HttpResponse<String> complaint = send("POST", "/api/v1/app/sessions/" + convId + "/complaints", body(complaintBody), user.token());
            assertEquals(200, complaint.statusCode(), complaint.body());
            long ticketId = ((Number) JsonPath.read(complaint.body(), "$.data.ticketId")).longValue();
            String ticketNo = str(complaint.body(), "$.data.ticketNo");
            assertTrue(ticketNo.startsWith("TC"));
            assertEquals("USER_COMPLAINT", str(complaint.body(), "$.data.sourceType"));
            assertEquals("CONTENT_VIOLATION", str(complaint.body(), "$.data.type"));
            assertEquals("OPEN", str(complaint.body(), "$.data.status"));
            assertEquals(orderId, ((Number) JsonPath.read(complaint.body(), "$.data.orderId")).longValue());
            assertEquals("会话投诉", str(complaint.body(), "$.data.title"));
            assertEquals("待处理", str(complaint.body(), "$.data.progress[0].label"));

            Map<String, Object> ticket = j().queryForMap("SELECT ticket_no, user_id, source_type, order_id, session_id, type, title, content, attachments, status, sla_first_response_at FROM complaint_ticket WHERE id = ?", ticketId);
            assertEquals(ticketNo, ticket.get("ticket_no"));
            assertEquals(user.userId(), ((Number) ticket.get("user_id")).longValue());
            assertEquals("USER_COMPLAINT", ticket.get("source_type"));
            assertEquals(convId, ((Number) ticket.get("session_id")).longValue());
            assertEquals(orderId, ((Number) ticket.get("order_id")).longValue());
            assertEquals("CONTENT_VIOLATION", ticket.get("type"));
            assertEquals("OPEN", ticket.get("status"));
            assertTrue(String.valueOf(ticket.get("attachments")).contains("截图 1"));
            assertNotNull(ticket.get("sla_first_response_at"));
            Map<String, Object> te = j().queryForMap("SELECT action, operator_type, operator_id, content FROM ticket_event WHERE ticket_id = ?", ticketId);
            assertEquals("SUBMIT", te.get("action"));
            assertEquals("USER", te.get("operator_type"));
            assertEquals(user.userId(), ((Number) te.get("operator_id")).longValue());

            // 举报（sourceType=USER_REPORT + type=OTHER）同样可用；非法参数 400；非参与方 404 不泄露；未登录 403
            Map<String, Object> reportBody = new LinkedHashMap<>();
            reportBody.put("reason", "咨询师态度不好");
            reportBody.put("sourceType", "USER_REPORT");
            reportBody.put("type", "SERVICE_ATTITUDE");
            HttpResponse<String> report = send("POST", "/api/v1/app/sessions/" + convId + "/complaints", body(reportBody), counselor.token());
            assertEquals(200, report.statusCode(), report.body());
            assertEquals("USER_REPORT", str(report.body(), "$.data.sourceType"));
            assertEquals("用户举报", str(report.body(), "$.data.sourceTypeLabel"));
            assertEquals("SERVICE_ATTITUDE", str(report.body(), "$.data.type"));

            HttpResponse<String> missingReason = send("POST", "/api/v1/app/sessions/" + convId + "/complaints", body(Map.of("evidence", "x")), user.token());
            assertEquals(400, missingReason.statusCode());
            assertEquals("COMMON_PARAM_INVALID", str(missingReason.body(), "$.code"));
            HttpResponse<String> badType = send("POST", "/api/v1/app/sessions/" + convId + "/complaints", body(Map.of("reason", "测试", "type", "BAD")), user.token());
            assertEquals(400, badType.statusCode());
            HttpResponse<String> out = send("POST", "/api/v1/app/sessions/" + convId + "/complaints", body(Map.of("reason", "越权")), outsider.token());
            assertEquals(404, out.statusCode(), out.body());
            HttpResponse<String> anon = send("POST", "/api/v1/app/sessions/" + convId + "/complaints", body(Map.of("reason", "未登录")), null);
            assertEquals(403, anon.statusCode());
            assertEquals(2, j().queryForObject("SELECT COUNT(*) FROM complaint_ticket WHERE session_id = ?", Integer.class, convId));

            // 留存清理：超期 message / call_record 被删，近期消息保留（retention.months 至少 6）
            LocalDateTime old = LocalDateTime.now(SHANGHAI).minusMonths(7);
            j().update("INSERT INTO message (session_id, seq, sender_id, sender_role, type, content, client_msg_id, created_at) VALUES (?, 999, ?, 'USER', 'TEXT', '超期消息', 'old-msg', ?)",
                    convId, user.userId(), Timestamp.valueOf(old));
            KeyHolder ck = new GeneratedKeyHolder();
            j().update(con -> {
                PreparedStatement ps = con.prepareStatement("INSERT INTO call_record (session_id, order_id, initiator_id, call_type, status, started_at) VALUES (?, ?, ?, 'VOICE', 'ENDED', ?)", Statement.RETURN_GENERATED_KEYS);
                ps.setLong(1, convId); ps.setLong(2, orderId); ps.setLong(3, user.userId()); ps.setTimestamp(4, Timestamp.valueOf(old));
                return ps;
            }, ck);
            long oldCallId = ck.getKey().longValue();
            Map<String, Object> cleanup = safety.cleanupRetention();
            assertEquals(6, cleanup.get("retentionMonths"));
            assertTrue(((Number) cleanup.get("messagesDeleted")).intValue() >= 1);
            assertTrue(((Number) cleanup.get("callRecordsDeleted")).intValue() >= 1);
            assertEquals(0, j().queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ? AND seq = 999", Integer.class, convId));
            assertEquals(0, j().queryForObject("SELECT COUNT(*) FROM call_record WHERE id = ?", Integer.class, oldCallId));
            assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ? AND id = ?", Integer.class, convId, messageId), "留存期内的消息保留");
        } finally {
            j().update("DELETE FROM ticket_event WHERE ticket_id IN (SELECT id FROM complaint_ticket WHERE session_id = ?)", convId);
            j().update("DELETE FROM complaint_ticket WHERE session_id = ?", convId);
            j().update("DELETE FROM content_safety_event WHERE session_id = ?", convId);
            j().update("DELETE FROM message_read WHERE session_id = ?", convId);
            j().update("DELETE FROM message WHERE session_id = ?", convId);
            j().update("DELETE FROM call_record WHERE session_id = ?", convId);
            j().update("DELETE FROM conversation WHERE id = ?", convId);
            j().update("DELETE FROM counselor WHERE id = ?", counselorId);
            for (long uid : new long[]{user.userId(), counselor.userId(), outsider.userId()}) {
                j().update("DELETE FROM user_login_log WHERE user_id = ?", uid);
                j().update("DELETE FROM consent_record WHERE user_id = ?", uid);
                j().update("DELETE FROM `user` WHERE id = ?", uid);
            }
        }
    }
}