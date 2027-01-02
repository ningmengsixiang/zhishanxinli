package com.ruoyi.zhishan.m4;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.auth.MockSmsSender;
import com.ruoyi.zhishan.auth.SmsSender;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.counselor.CounselorAccountService;
import com.ruoyi.zhishan.counselor.CounselorCertificationService;
import com.ruoyi.zhishan.counselor.CounselorProfileService;
import com.ruoyi.zhishan.order.PaymentSigner;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * M4 在线服务运行时集成验收（TK-026 ~ TK-030；真实 MySQL + Redis + Flyway V1→V6 + Spring 全上下文 + 真实 HTTP）：
 * 确认订单 → 预约到点懒开始服务（V6：conversation.remaining_notified / call_record / extra_time_request / counseling_record）→
 * 发起通话（RINGING、mock rtcToken）→ 同订单活跃唯一（429）→ 接听 → 挂断（billable_sec + CALL_RECORD 消息）→
 * 加时申请（15 分钟 / 1500 分）→ 发起人不能响应 → 对方同意（extra_duration_sec=900 + 系统提示）→
 * 咨询师提交咨询记录（订单 PENDING_EVALUATE、会话只读、预约 DONE、通知 SERVICE_ENDED、状态流水）→ 记录查看（双方可见、外人 403）→
 * 第二单: 用户结束咨询订单 403、咨询师调用 /sessions/{id}/end 成功；V6 表结构断言。
 * 运行：scripts/verify-l3.sh 或 ZHISHAN_S1_IT=true mvn -q -pl ruoyi-admin -am -Dtest=ServingPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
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
class ServingPersistenceIT {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    @LocalServerPort int port;
    @Autowired DataSource dataSource;
    @Autowired SmsSender smsSender;
    @Autowired CounselorCertificationService certService;
    @Autowired CounselorProfileService profileService;
    @Autowired CounselorAccountService accountService;
    @Autowired com.ruoyi.zhishan.catalog.CounselorProductService productService;
    @Autowired PaymentSigner signer;

    private final HttpClient http = HttpClient.newHttpClient();
    private JdbcTemplate jdbc;

    private JdbcTemplate jdbc() {
        if (jdbc == null) jdbc = new JdbcTemplate(dataSource);
        return jdbc;
    }

    private static String body(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private HttpResponse<String> send(String method, String path, String json, String bearer, Map<String, String> headers)
            throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (json != null) b.header("Content-Type", "application/json");
        if (bearer != null) b.header("Authorization", "Bearer " + bearer);
        if (headers != null) headers.forEach(b::header);
        b.method(method, json == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> send(String method, String path, String json, String bearer) throws Exception {
        return send(method, path, json, bearer, null);
    }

    private record Session(long userId, String token, String phone) {}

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
        return new Session(userId, JsonPath.read(res.body(), "$.data.token"), phone);
    }

    private static String uniquePhone(String prefix) {
        return prefix + String.format("%08d", System.nanoTime() % 100_000_000L);
    }

    private static String validIdNumber() {
        String prefix = "37080219900101123";
        int[] weights = {7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2};
        char[] check = {'1', '0', 'X', '9', '8', '7', '6', '5', '4', '3', '2'};
        int sum = 0;
        for (int i = 0; i < 17; i++) sum += (prefix.charAt(i) - '0') * weights[i];
        return prefix + check[sum % 11];
    }

    private long certifyCounselor(Session s, String name, String city, List<String> specialties) throws Exception {
        Map<String, Object> realPayload = new LinkedHashMap<>();
        realPayload.put("realName", "张三");
        realPayload.put("idNumber", validIdNumber());
        realPayload.put("idFrontUrl", "https://cdn.example.com/id-front.jpg");
        realPayload.put("idBackUrl", "https://cdn.example.com/id-back.jpg");
        assertEquals(200, send("POST", "/api/v1/app/counselor/certifications",
                body(Map.of("type", "REAL_NAME", "payload", realPayload)), s.token()).statusCode());
        Map<String, Object> proPayload = new LinkedHashMap<>();
        proPayload.put("certName", "心理咨询师证书");
        proPayload.put("certNo", "CERT-2026-001");
        proPayload.put("certImages", List.of("https://cdn.example.com/c1.jpg", "https://cdn.example.com/c2.jpg"));
        assertEquals(200, send("POST", "/api/v1/app/counselor/certifications",
                body(Map.of("type", "COUNSELOR", "payload", proPayload)), s.token()).statusCode());

        JdbcTemplate j = jdbc();
        CounselorAccount account = accountService.ensureForUser(s.userId());
        long counselorId = account.id();
        long realCertId = j.queryForObject("SELECT id FROM counselor_cert WHERE counselor_id = ? AND type = 'REAL_NAME' ORDER BY id DESC LIMIT 1", Long.class, counselorId);
        long proCertId = j.queryForObject("SELECT id FROM counselor_cert WHERE counselor_id = ? AND type = 'COUNSELOR' ORDER BY id DESC LIMIT 1", Long.class, counselorId);
        certService.approve(realCertId, 9001);
        certService.approve(proCertId, 9001);
        Map<String, Object> specReq = new LinkedHashMap<>();
        specReq.put("category", "SPECIALTY");
        specReq.put("payload", Map.of("specialties", specialties));
        profileService.save(new AuthContext(s.userId(), "USER", s.token()), specReq);
        accountService.updateBasics(counselorId, name, "https://cdn.example.com/avatar-" + counselorId + ".png", "专注心理咨询多年");
        accountService.updateWorkStatus(counselorId, "ONLINE", true, false, false);
        accountService.updateChatSettings(counselorId, true, true);
        j.update("UPDATE counselor SET city = ?, district = ?, rating = '4.9', service_count = '320', years_exp = '10年', audit_badge_year = '2021' WHERE id = ?",
                city, "西湖区", counselorId);
        return counselorId;
    }

    private long createOnSaleProduct(Session counselor, String title, String mode, int priceCent, int duration) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("title", title);
        req.put("category", "情绪压力");
        req.put("description", "一对一视频心理咨询，聚焦情绪调节与压力管理。");
        req.put("modes", List.of(Map.of("mode", mode, "priceCent", priceCent)));
        req.put("durationOptions", List.of(duration));
        req.put("topicTags", List.of("情绪压力"));
        HttpResponse<String> created = send("POST", "/api/v1/app/counselor/products", body(req), counselor.token());
        assertEquals(200, created.statusCode(), created.body());
        long productId = ((Number) JsonPath.read(created.body(), "$.data.id")).longValue();
        assertEquals(200, send("PATCH", "/api/v1/app/counselor/products", body(Map.of("id", productId, "action", "SUBMIT")), counselor.token()).statusCode());
        productService.approve(productId, 9001L);
        return productId;
    }

    private void addSlots(Session counselor, LocalDate date, String... ranges) throws Exception {
        List<Map<String, Object>> slots = new java.util.ArrayList<>();
        for (String r : ranges) {
            String[] p = r.split("-");
            slots.add(Map.of("start", p[0], "end", p[1]));
        }
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("date", date.toString());
        req.put("slots", slots);
        HttpResponse<String> res = send("POST", "/api/v1/app/counselor/slots", body(req), counselor.token());
        assertEquals(200, res.statusCode(), res.body());
    }

    private long slotId(long counselorId, LocalDate date, int hour) {
        return jdbc().queryForObject("SELECT id FROM schedule_slot WHERE counselor_id = ? AND date = ? AND start_at = ?",
                Long.class, counselorId, date.toString(), date.atTime(hour, 0));
    }

    private Map<String, Object> callbackBody(String channel, String paymentNo, String tradeNo, String tradeState, long amount) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("paymentNo", paymentNo);
        b.put("channelTradeNo", tradeNo);
        b.put("tradeState", tradeState);
        b.put("amountCent", amount);
        b.put("sign", signer.sign(channel.toUpperCase(Locale.ROOT), paymentNo, tradeNo, tradeState, amount));
        return b;
    }

    /** 建单（VIDEO 模式）→ 支付回调 → 咨询师确认，返回 orderId。 */
    private long confirmedVideoOrder(Session user, Session counselor, long productId, long slot, int priceCent) throws Exception {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("productId", productId);
        b.put("serviceMode", "VIDEO");
        b.put("quantity", 1);
        b.put("appointmentSlotId", slot);
        b.put("consultationPerson", "张三");
        b.put("questionDesc", "最近压力较大，希望得到专业疏导。");
        HttpResponse<String> created = send("POST", "/api/v1/app/consult-orders", body(b), user.token());
        assertEquals(200, created.statusCode(), created.body());
        long orderId = ((Number) JsonPath.read(created.body(), "$.data.orderId")).longValue();
        HttpResponse<String> pay = send("POST", "/api/v1/app/orders/" + orderId + "/pay", body(Map.of("channel", "WECHAT")), user.token());
        assertEquals(200, pay.statusCode(), pay.body());
        String paymentNo = JsonPath.read(pay.body(), "$.data.paymentNo");
        HttpResponse<String> cb = send("POST", "/api/v1/payments/callback/wechat",
                body(callbackBody("WECHAT", paymentNo, "WX-SRV-IT-" + System.nanoTime(), "SUCCESS", priceCent)), null);
        assertEquals(200, cb.statusCode(), cb.body());
        HttpResponse<String> confirm = send("POST", "/api/v1/app/consult-orders/" + orderId + "/confirm", null, counselor.token());
        assertEquals(200, confirm.statusCode(), confirm.body());
        return orderId;
    }

    @Test
    void servingRuntimeFlow_call_extra_record_end_persistOverRealMysql() throws Exception {
        JdbcTemplate j = jdbc();
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE success = 1 AND version = '6'", Integer.class),
                "Flyway V6 迁移应已成功应用");
        // V6 结构断言
        assertEquals(3, j.queryForObject("SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME IN ('call_record', 'extra_time_request', 'counseling_record')", Integer.class));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'conversation' AND COLUMN_NAME = 'remaining_notified'", Integer.class));

        Session user = loginNewUser(uniquePhone("132"));
        Session counselor = loginNewUser(uniquePhone("131"));
        Session outsider = loginNewUser(uniquePhone("130"));
        long counselorId = certifyCounselor(counselor, "温知远", "杭州", List.of("情绪压力"));
        long productId = createOnSaleProduct(counselor, "30分钟视频咨询", "VIDEO", 10000, 30);
        LocalDate base = LocalDate.now(SHANGHAI).plusDays(4);
        addSlots(counselor, base, "09:00-10:00", "14:00-15:00");

        // ---------- 订单 1：服务开始 → 通话 → 加时 → 提交咨询记录 ----------
        long orderId = confirmedVideoOrder(user, counselor, productId, slotId(counselorId, base, 9), 10000);
        Map<String, Object> conv = j.queryForMap("SELECT * FROM conversation WHERE order_id = ? AND type = 'ORDER'", orderId);
        long sessionId = ((Number) conv.get("id")).longValue();
        assertEquals("PENDING", conv.get("status"));

        // 预约到点：把预约开始时间改到 60 秒前 → GET 会话详情懒开始服务（serviceStartJob 等价逻辑）
        LocalDateTime startedAt = LocalDateTime.now(SHANGHAI).minusSeconds(60);
        j.update("UPDATE order_appointment SET start_at = ?, end_at = ? WHERE order_id = ?", startedAt, startedAt.plusMinutes(30), orderId);
        HttpResponse<String> detail0 = send("GET", "/api/v1/app/sessions/" + sessionId, null, user.token());
        assertEquals(200, detail0.statusCode(), detail0.body());
        assertEquals("SERVING", JsonPath.read(detail0.body(), "$.data.status"));
        Map<String, Object> convAfterStart = j.queryForMap("SELECT status, read_only + 0 AS ro, started_at, base_duration_sec, extra_duration_sec FROM conversation WHERE id = ?", sessionId);
        assertEquals("SERVING", convAfterStart.get("status"));
        assertEquals("1800", convAfterStart.get("base_duration_sec"));
        assertEquals("0", convAfterStart.get("extra_duration_sec"));
        assertNotNull(convAfterStart.get("started_at"));
        assertEquals("SERVING", j.queryForObject("SELECT status FROM order_appointment WHERE order_id = ?", String.class, orderId));
        assertEquals("PENDING_CONSULT", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, orderId),
                "服务中订单仍归属待咨询-待服务");
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ? AND type = 'SYSTEM_TIP' AND content LIKE '服务已开始%'", Integer.class, sessionId));
        int remaining0 = ((Number) JsonPath.read(detail0.body(), "$.data.remainingSec")).intValue();
        assertTrue(remaining0 > 1680 && remaining0 <= 1740, "remainingSec 应 ≈ 1800-60，实际 " + remaining0);

        // 1) 发起通话（VOICE）：RINGING + mock rtcToken
        HttpResponse<String> callResp = send("POST", "/api/v1/app/sessions/" + sessionId + "/calls", body(Map.of("callType", "VOICE")), user.token());
        assertEquals(200, callResp.statusCode(), callResp.body());
        String callId = JsonPath.read(callResp.body(), "$.data.callId");
        assertTrue(String.valueOf((Object) JsonPath.read(callResp.body(), "$.data.rtcToken")).startsWith("mock-rtc-" + callId + "-" + user.userId()));
        assertEquals("RINGING", JsonPath.read(callResp.body(), "$.data.status"));
        Map<String, Object> callRow = j.queryForMap("SELECT * FROM call_record WHERE id = ?", Long.parseLong(callId));
        assertEquals(sessionId, ((Number) callRow.get("session_id")).longValue());
        assertEquals(orderId, ((Number) callRow.get("order_id")).longValue());
        assertEquals("VOICE", callRow.get("call_type"));
        assertEquals("RINGING", callRow.get("status"));

        // 同订单并发第二通 → 429 COMMON_RATE_LIMITED
        HttpResponse<String> busy = send("POST", "/api/v1/app/sessions/" + sessionId + "/calls", body(Map.of("callType", "VIDEO")), counselor.token());
        assertEquals(429, busy.statusCode(), busy.body());
        assertEquals("COMMON_RATE_LIMITED", JsonPath.read(busy.body(), "$.code"));

        // 2) 被叫接听 → ACCEPTED；主叫挂断 → ENDED（billable_sec 写入；CALL_RECORD 消息落库）
        HttpResponse<String> accept = send("POST", "/api/v1/app/hangup", body(Map.of("callId", callId, "action", "ACCEPT")), counselor.token());
        assertEquals(200, accept.statusCode(), accept.body());
        assertEquals("ACCEPTED", JsonPath.read(accept.body(), "$.data.status"));
        Map<String, Object> accepted = j.queryForMap("SELECT status, answered_at, ended_at FROM call_record WHERE id = ?", Long.parseLong(callId));
        assertEquals("ACCEPTED", accepted.get("status"));
        assertNotNull(accepted.get("answered_at"));
        assertNull(accepted.get("ended_at"));
        HttpResponse<String> hangup = send("POST", "/api/v1/app/hangup", body(Map.of("callId", callId, "action", "HANGUP")), user.token());
        assertEquals(200, hangup.statusCode(), hangup.body());
        assertEquals("ENDED", JsonPath.read(hangup.body(), "$.data.status"));
        Map<String, Object> endedCall = j.queryForMap("SELECT status, ended_at, duration_sec, billable_sec FROM call_record WHERE id = ?", Long.parseLong(callId));
        assertEquals("ENDED", endedCall.get("status"));
        assertNotNull(endedCall.get("ended_at"));
        assertNotNull(endedCall.get("billable_sec"));
        assertTrue(Integer.parseInt(String.valueOf(endedCall.get("billable_sec"))) >= 0);
        Map<String, Object> callMsg = j.queryForMap("SELECT * FROM message WHERE session_id = ? AND type = 'CALL_RECORD' ORDER BY id DESC LIMIT 1", sessionId);
        assertEquals("SYSTEM", callMsg.get("sender_role"));
        assertTrue(String.valueOf(callMsg.get("content")).contains("\"status\":\"ENDED\""));
        assertTrue(String.valueOf(callMsg.get("content")).contains("\"callId\":\"" + callId + "\""));
        HttpResponse<String> callsList = send("GET", "/api/v1/app/sessions/" + sessionId + "/calls", null, user.token());
        assertEquals(200, callsList.statusCode(), callsList.body());
        assertEquals(1, ((Number) JsonPath.read(callsList.body(), "$.data.total")).intValue());
        assertEquals("ENDED", JsonPath.read(callsList.body(), "$.data.items[0].status"));
        assertEquals("已结束", JsonPath.read(callsList.body(), "$.data.items[0].statusLabel"));
        // 外人拉通话记录 → 404（TC-PERM-01）
        assertEquals(404, send("GET", "/api/v1/app/sessions/" + sessionId + "/calls", null, outsider.token()).statusCode());

        // 3) 加时申请：15 分钟 / 1500 分 / PENDING / expires_at ≈ +120s
        HttpResponse<String> extraReq = send("POST", "/api/v1/app/sessions/" + sessionId + "/extra-time", body(Map.of("minutes", 15)), user.token());
        assertEquals(200, extraReq.statusCode(), extraReq.body());
        long requestId = ((Number) JsonPath.read(extraReq.body(), "$.data.requestId")).longValue();
        assertEquals("PENDING", JsonPath.read(extraReq.body(), "$.data.status"));
        assertEquals(1500, ((Number) JsonPath.read(extraReq.body(), "$.data.amountCent")).intValue());
        Map<String, Object> extraRow = j.queryForMap("SELECT * FROM extra_time_request WHERE id = ?", requestId);
        assertEquals("PENDING", extraRow.get("status"));
        assertEquals(1500L, ((Number) extraRow.get("amount_cent")).longValue());
        assertEquals("15", extraRow.get("minutes"));
        assertNotNull(extraRow.get("expires_at"));
        assertNull(extraRow.get("responded_at"));
        // 发起人不能响应自己的申请 → 403
        HttpResponse<String> selfRespond = send("POST", "/api/v1/app/extra-time/" + requestId + "/respond", body(Map.of("accept", true)), user.token());
        assertEquals(403, selfRespond.statusCode(), selfRespond.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(selfRespond.body(), "$.code"));
        // 对方同意 → ACCEPTED + 会话 extra_duration_sec=900 + 系统提示
        HttpResponse<String> respond = send("POST", "/api/v1/app/extra-time/" + requestId + "/respond", body(Map.of("accept", true)), counselor.token());
        assertEquals(200, respond.statusCode(), respond.body());
        assertEquals("ACCEPTED", JsonPath.read(respond.body(), "$.data.status"));
        Map<String, Object> extraAfter = j.queryForMap("SELECT status, responded_at FROM extra_time_request WHERE id = ?", requestId);
        assertEquals("ACCEPTED", extraAfter.get("status"));
        assertNotNull(extraAfter.get("responded_at"));
        assertEquals("900", j.queryForObject("SELECT extra_duration_sec FROM conversation WHERE id = ?", String.class, sessionId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ? AND type = 'SYSTEM_TIP' AND content LIKE '加时成功%15 分钟%'", Integer.class, sessionId));
        // 剩余时长顺延（1800 + 900 - 已用 ≈ 2640）
        HttpResponse<String> detail1 = send("GET", "/api/v1/app/sessions/" + sessionId, null, user.token());
        int remaining1 = ((Number) JsonPath.read(detail1.body(), "$.data.remainingSec")).intValue();
        assertTrue(remaining1 > 2560 && remaining1 <= 2640, "加时后 remainingSec 应 ≈ 2640，实际 " + remaining1);

        // 4) 提交咨询记录：用户 / 缺字段均被拒；咨询师成功 → 订单待评价、会话只读、预约 DONE、通知、流水
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("clientName", "张三");
        payload.put("gender", "男");
        payload.put("age", 28);
        payload.put("occupation", "工程师");
        payload.put("maritalStatus", "未婚");
        payload.put("familyBackground", "家庭关系和睦，近期工作压力较大");
        payload.put("topic", "职业压力");
        payload.put("problemDesc", "近一月入睡困难，工作焦虑");
        payload.put("summary", "本次咨询完成压力来源梳理与放松训练，来访者配合良好");
        HttpResponse<String> userSubmit = send("POST", "/api/v1/app/consult-orders/" + orderId + "/records", body(Map.of("payload", payload)), user.token());
        assertEquals(403, userSubmit.statusCode(), userSubmit.body());
        Map<String, Object> badPayload = new LinkedHashMap<>(payload);
        badPayload.remove("summary");
        HttpResponse<String> badSubmit = send("POST", "/api/v1/app/consult-orders/" + orderId + "/records", body(Map.of("payload", badPayload)), counselor.token());
        assertEquals(400, badSubmit.statusCode(), badSubmit.body());
        assertEquals("COMMON_PARAM_INVALID", JsonPath.read(badSubmit.body(), "$.code"));
        assertEquals(0, j.queryForObject("SELECT COUNT(*) FROM counseling_record WHERE order_id = ?", Integer.class, orderId));

        HttpResponse<String> submit = send("POST", "/api/v1/app/consult-orders/" + orderId + "/records", body(Map.of("payload", payload)), counselor.token());
        assertEquals(200, submit.statusCode(), submit.body());
        long recordId = ((Number) JsonPath.read(submit.body(), "$.data.recordId")).longValue();
        assertEquals("PENDING_EVALUATE", JsonPath.read(submit.body(), "$.data.orderStatus"));
        assertEquals(true, JsonPath.read(submit.body(), "$.data.evaluationAvailable"));
        Map<String, Object> recordRow = j.queryForMap("SELECT * FROM counseling_record WHERE id = ?", recordId);
        assertEquals(orderId, ((Number) recordRow.get("order_id")).longValue());
        assertEquals(counselorId, ((Number) recordRow.get("counselor_id")).longValue());
        assertTrue(String.valueOf(recordRow.get("payload")).contains("职业压力"));
        assertNotNull(recordRow.get("submitted_at"));

        Map<String, Object> convEnd = j.queryForMap("SELECT status, read_only + 0 AS ro, end_reason, ended_at, started_at FROM conversation WHERE id = ?", sessionId);
        assertEquals("ENDED", convEnd.get("status"));
        assertEquals(1, ((Number) convEnd.get("ro")).intValue());
        assertEquals("COUNSELOR_ENDED", convEnd.get("end_reason"));
        assertNotNull(convEnd.get("ended_at"));
        assertEquals("PENDING_EVALUATE", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, orderId));
        assertEquals("DONE", j.queryForObject("SELECT status FROM order_appointment WHERE order_id = ?", String.class, orderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ? AND type = 'SYSTEM_TIP' AND content = '服务已结束，会话已转为只读'", Integer.class, sessionId));
        Map<String, Object> note = j.queryForMap("SELECT * FROM notification WHERE ref_type = 'CONSULT_ORDER' AND ref_id = ? AND type = 'SERVICE_ENDED' ORDER BY id DESC LIMIT 1", orderId);
        assertEquals(user.userId(), ((Number) note.get("user_id")).longValue());
        assertEquals("USER", note.get("user_type"));
        assertTrue(String.valueOf(note.get("body")).contains("评价"));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'CONSULT_ORDER' AND entity_id = ? AND from_state = 'PENDING_CONSULT' AND to_state = 'PENDING_EVALUATE'", Integer.class, orderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'CONVERSATION' AND entity_id = ? AND from_state = 'SERVING' AND to_state = 'ENDED'", Integer.class, sessionId));

        // 结束后：结束服务 / 发消息 / 发起通话均 409 SESSION_READ_ONLY
        HttpResponse<String> endAgain = send("POST", "/api/v1/app/sessions/" + sessionId + "/end", null, counselor.token());
        assertEquals(409, endAgain.statusCode(), endAgain.body());
        assertEquals("SESSION_READ_ONLY", JsonPath.read(endAgain.body(), "$.code"));
        HttpResponse<String> callEnded = send("POST", "/api/v1/app/sessions/" + sessionId + "/calls", body(Map.of("callType", "VOICE")), user.token());
        assertEquals(409, callEnded.statusCode(), callEnded.body());
        assertEquals("SESSION_READ_ONLY", JsonPath.read(callEnded.body(), "$.code"));

        // 重复提交同一预约 → 409 ORDER_STATE_CONFLICT
        HttpResponse<String> dupRecord = send("POST", "/api/v1/app/consult-orders/" + orderId + "/records", body(Map.of("payload", payload)), counselor.token());
        assertEquals(409, dupRecord.statusCode(), dupRecord.body());
        assertEquals("ORDER_STATE_CONFLICT", JsonPath.read(dupRecord.body(), "$.code"));

        // 查看咨询记录：用户与咨询师可见；外人 403
        HttpResponse<String> records = send("GET", "/api/v1/app/orders/" + orderId + "/records", null, user.token());
        assertEquals(200, records.statusCode(), records.body());
        assertEquals(1, ((Number) JsonPath.read(records.body(), "$.data.total")).intValue());
        assertEquals("张三", JsonPath.read(records.body(), "$.data.items[0].payload.clientName"));
        assertEquals("职业压力", JsonPath.read(records.body(), "$.data.items[0].payload.topic"));
        assertEquals(200, send("GET", "/api/v1/app/orders/" + orderId + "/records", null, counselor.token()).statusCode());
        HttpResponse<String> outsiderRecords = send("GET", "/api/v1/app/orders/" + orderId + "/records", null, outsider.token());
        assertEquals(404, outsiderRecords.statusCode(), outsiderRecords.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(outsiderRecords.body(), "$.code"));

        // ---------- 订单 2：/sessions/{id}/end 手动结束（咨询订单仅咨询师） ----------
        long orderId2 = confirmedVideoOrder(user, counselor, productId, slotId(counselorId, base, 14), 10000);
        long sessionId2 = ((Number) j.queryForMap("SELECT id FROM conversation WHERE order_id = ? AND type = 'ORDER'", orderId2).get("id")).longValue();
        LocalDateTime startedAt2 = LocalDateTime.now(SHANGHAI).minusSeconds(30);
        j.update("UPDATE order_appointment SET start_at = ?, end_at = ? WHERE order_id = ?", startedAt2, startedAt2.plusMinutes(30), orderId2);
        assertEquals(200, send("GET", "/api/v1/app/sessions/" + sessionId2, null, user.token()).statusCode());
        assertEquals("SERVING", j.queryForObject("SELECT status FROM conversation WHERE id = ?", String.class, sessionId2));
        HttpResponse<String> userEnd = send("POST", "/api/v1/app/sessions/" + sessionId2 + "/end", null, user.token());
        assertEquals(403, userEnd.statusCode(), userEnd.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(userEnd.body(), "$.code"));
        HttpResponse<String> counselorEnd = send("POST", "/api/v1/app/sessions/" + sessionId2 + "/end", null, counselor.token());
        assertEquals(200, counselorEnd.statusCode(), counselorEnd.body());
        assertEquals("ENDED", JsonPath.read(counselorEnd.body(), "$.data.status"));
        assertEquals("COUNSELOR_ENDED", JsonPath.read(counselorEnd.body(), "$.data.endReason"));
        assertEquals("PENDING_EVALUATE", JsonPath.read(counselorEnd.body(), "$.data.orderStatus"));
        assertEquals("ENDED", j.queryForObject("SELECT status FROM conversation WHERE id = ?", String.class, sessionId2));
        assertEquals("PENDING_EVALUATE", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, orderId2));
        // 结束后再提交咨询记录（已转待评价仍可提交）→ 200，状态保持 PENDING_EVALUATE
        HttpResponse<String> lateRecord = send("POST", "/api/v1/app/consult-orders/" + orderId2 + "/records", body(Map.of("payload", payload)), counselor.token());
        assertEquals(200, lateRecord.statusCode(), lateRecord.body());
        assertEquals("PENDING_EVALUATE", JsonPath.read(lateRecord.body(), "$.data.orderStatus"));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM counseling_record WHERE order_id = ?", Integer.class, orderId2));
    }
}