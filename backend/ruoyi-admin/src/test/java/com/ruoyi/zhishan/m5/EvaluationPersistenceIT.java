package com.ruoyi.zhishan.m5;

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
import com.ruoyi.zhishan.evaluation.OrderEvaluationService;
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
 * M5 评价集成验收（TK-031；真实 MySQL + Redis + Flyway V1→V7 + Spring 全上下文 + 真实 HTTP）：
 * Flyway V7 / evaluation 表结构断言 → 建单→支付回调→确认→到点懒开始→咨询师提交咨询记录（订单 PENDING_EVALUATE）→
 * 外人评价 403 → 用户提交评价（rating/tags/content → evaluation 落库、订单 COMPLETED + completed_at、状态流水 EVALUATE、
 * 咨询师通知 EVALUATION_RECEIVED、咨询师评分回写 5.00）→ 重复评价 409「该订单已评价」→
 * 用户/他人回复 403 → 咨询师回复 200（reply_content/replied_at 落库）→ 再次回复 409「该评价已回复」→
 * 评价列表（total/averageRating/counts/items/匿名脱敏/非法 cursor 400）→ evaluationTimeoutJob 扫描到期订单自动完成（EVALUATION_TIMEOUT）。
 * 运行：scripts/verify-l3.sh 或 ZHISHAN_S1_IT=true mvn -q -pl ruoyi-admin -am -Dtest=EvaluationPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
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
class EvaluationPersistenceIT {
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
    @Autowired OrderEvaluationService evaluationService;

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
                body(callbackBody("WECHAT", paymentNo, "WX-EVA-IT-" + System.nanoTime(), "SUCCESS", priceCent)), null);
        assertEquals(200, cb.statusCode(), cb.body());
        HttpResponse<String> confirm = send("POST", "/api/v1/app/consult-orders/" + orderId + "/confirm", null, counselor.token());
        assertEquals(200, confirm.statusCode(), confirm.body());
        return orderId;
    }

    @Test
    void evaluationFlow_submitDuplicateReplyListMaskAndTimeout_persistOverRealMysql() throws Exception {
        JdbcTemplate j = jdbc();
        // Flyway V7 + 表结构断言
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE success = 1 AND version = '7'", Integer.class),
                "Flyway V7 迁移应已成功应用");
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'evaluation'", Integer.class));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'evaluation' AND INDEX_NAME = 'uk_evaluation_order' AND NON_UNIQUE = 0", Integer.class));
        assertEquals(2, j.queryForObject("SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'service_order' AND INDEX_NAME = 'idx_service_order_status_updated'", Integer.class));
        assertEquals(0, j.queryForObject("SELECT COUNT(*) FROM evaluation", Integer.class), "干净库起始无评价数据");

        Session user = loginNewUser(uniquePhone("135"));
        Session counselor = loginNewUser(uniquePhone("133"));
        Session outsider = loginNewUser(uniquePhone("134"));
        long counselorId = certifyCounselor(counselor, "温知远", "杭州", List.of("情绪压力"));
        long productId = createOnSaleProduct(counselor, "30分钟视频咨询", "VIDEO", 10000, 30);
        LocalDate base = LocalDate.now(SHANGHAI).plusDays(5);
        addSlots(counselor, base, "09:00-10:00", "14:00-15:00");

        // 建单→支付→确认→到点懒开始→咨询师提交咨询记录 → 订单 PENDING_EVALUATE
        long orderId = confirmedVideoOrder(user, counselor, productId, slotId(counselorId, base, 9), 10000);
        Map<String, Object> conv = j.queryForMap("SELECT id FROM conversation WHERE order_id = ? AND type = 'ORDER'", orderId);
        long sessionId = ((Number) conv.get("id")).longValue();
        LocalDateTime startedAt = LocalDateTime.now(SHANGHAI).minusSeconds(60);
        j.update("UPDATE order_appointment SET start_at = ?, end_at = ? WHERE order_id = ?", startedAt, startedAt.plusMinutes(30), orderId);
        HttpResponse<String> detail = send("GET", "/api/v1/app/sessions/" + sessionId, null, user.token());
        assertEquals(200, detail.statusCode(), detail.body());
        assertEquals("SERVING", JsonPath.read(detail.body(), "$.data.status"));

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
        HttpResponse<String> record = send("POST", "/api/v1/app/consult-orders/" + orderId + "/records",
                body(Map.of("payload", payload)), counselor.token());
        assertEquals(200, record.statusCode(), record.body());
        assertEquals("PENDING_EVALUATE", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, orderId));

        // 1) 提交评价：外人 404（TC-PERM-01 越权对象）；用户成功
        Map<String, Object> evalReq = new LinkedHashMap<>();
        evalReq.put("rating", 5);
        evalReq.put("tags", List.of("专业耐心", "很有帮助"));
        evalReq.put("content", "咨询后情绪稳定很多，谢谢温老师");
        evalReq.put("anonymous", false);
        HttpResponse<String> outsiderSubmit = send("POST", "/api/v1/app/orders/" + orderId + "/evaluation", body(evalReq), outsider.token());
        assertEquals(404, outsiderSubmit.statusCode(), outsiderSubmit.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(outsiderSubmit.body(), "$.code"));

        HttpResponse<String> submitted = send("POST", "/api/v1/app/orders/" + orderId + "/evaluation", body(evalReq), user.token());
        assertEquals(200, submitted.statusCode(), submitted.body());
        long evalId = ((Number) JsonPath.read(submitted.body(), "$.data.evaluationId")).longValue();
        assertEquals(5, ((Number) JsonPath.read(submitted.body(), "$.data.rating")).intValue());
        assertEquals("专业耐心", JsonPath.read(submitted.body(), "$.data.tags[0]"));
        assertEquals("咨询后情绪稳定很多，谢谢温老师", JsonPath.read(submitted.body(), "$.data.content"));
        assertEquals(false, JsonPath.read(submitted.body(), "$.data.anonymous"));

        Map<String, Object> evalRow = j.queryForMap("SELECT * FROM evaluation WHERE id = ?", evalId);
        assertEquals(orderId, ((Number) evalRow.get("order_id")).longValue());
        assertEquals(user.userId(), ((Number) evalRow.get("user_id")).longValue());
        assertEquals(counselorId, ((Number) evalRow.get("counselor_id")).longValue());
        assertEquals(5, ((Number) evalRow.get("rating")).intValue());
        assertTrue(String.valueOf(evalRow.get("tags")).contains("专业耐心"));
        assertEquals("咨询后情绪稳定很多，谢谢温老师", evalRow.get("content"));
        assertEquals(Boolean.FALSE, evalRow.get("anonymous"));
        assertNull(evalRow.get("reply_content"));
        assertNull(evalRow.get("replied_at"));
        assertNotNull(evalRow.get("created_at"));

        Map<String, Object> orderRow = j.queryForMap("SELECT status, completed_at, version FROM service_order WHERE id = ?", orderId);
        assertEquals("COMPLETED", orderRow.get("status"));
        assertNotNull(orderRow.get("completed_at"));
        assertTrue(((Number) orderRow.get("version")).intValue() >= 1);
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'CONSULT_ORDER' AND entity_id = ? "
                + "AND from_state = 'PENDING_EVALUATE' AND to_state = 'COMPLETED' AND actor_role = 'USER' AND reason = 'EVALUATE'", Integer.class, orderId));
        Map<String, Object> note = j.queryForMap("SELECT * FROM notification WHERE ref_type = 'CONSULT_ORDER' AND ref_id = ? "
                + "AND type = 'EVALUATION_RECEIVED' ORDER BY id DESC LIMIT 1", orderId);
        assertEquals(counselor.userId(), ((Number) note.get("user_id")).longValue());
        assertEquals("COUNSELOR", note.get("user_type"));
        assertTrue(String.valueOf(note.get("body")).contains("评价"));
        assertEquals("5.00", j.queryForObject("SELECT rating FROM counselor WHERE id = ?", String.class, counselorId));

        // 2) 重复评价 → 409「该订单已评价」，不新增记录
        HttpResponse<String> dup = send("POST", "/api/v1/app/orders/" + orderId + "/evaluation", body(evalReq), user.token());
        assertEquals(409, dup.statusCode(), dup.body());
        assertEquals("ORDER_STATE_CONFLICT", JsonPath.read(dup.body(), "$.code"));
        assertEquals("该订单已评价", JsonPath.read(dup.body(), "$.msg"));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM evaluation WHERE order_id = ?", Integer.class, orderId));

        // 3) 回复评价：用户/外人 403；咨询师成功且仅一次
        Map<String, Object> replyReq = Map.of("content", "感谢您的认可，期待再次为您服务");
        HttpResponse<String> userReply = send("POST", "/api/v1/app/evaluations/" + evalId + "/reply", body(replyReq), user.token());
        assertEquals(403, userReply.statusCode(), userReply.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(userReply.body(), "$.code"));
        HttpResponse<String> outsiderReply = send("POST", "/api/v1/app/evaluations/" + evalId + "/reply", body(replyReq), outsider.token());
        assertEquals(403, outsiderReply.statusCode(), outsiderReply.body());

        HttpResponse<String> replied = send("POST", "/api/v1/app/evaluations/" + evalId + "/reply", body(replyReq), counselor.token());
        assertEquals(200, replied.statusCode(), replied.body());
        assertEquals("感谢您的认可，期待再次为您服务", JsonPath.read(replied.body(), "$.data.replyContent"));
        assertNotNull(JsonPath.read(replied.body(), "$.data.repliedAt"));
        Map<String, Object> repliedRow = j.queryForMap("SELECT reply_content, replied_at FROM evaluation WHERE id = ?", evalId);
        assertEquals("感谢您的认可，期待再次为您服务", repliedRow.get("reply_content"));
        assertNotNull(repliedRow.get("replied_at"));

        HttpResponse<String> repliedAgain = send("POST", "/api/v1/app/evaluations/" + evalId + "/reply",
                body(Map.of("content", "再次回复")), counselor.token());
        assertEquals(409, repliedAgain.statusCode(), repliedAgain.body());
        assertEquals("ORDER_STATE_CONFLICT", JsonPath.read(repliedAgain.body(), "$.code"));
        assertEquals("该评价已回复", JsonPath.read(repliedAgain.body(), "$.msg"));

        // 4) 评价列表：汇总 + 明细 + 匿名脱敏 + 非法 cursor
        HttpResponse<String> list = send("GET", "/api/v1/app/counselors/" + counselorId + "/evaluations", null, user.token());
        assertEquals(200, list.statusCode(), list.body());
        assertEquals(1, ((Number) JsonPath.read(list.body(), "$.data.total")).intValue());
        assertEquals(5.0, ((Number) JsonPath.read(list.body(), "$.data.averageRating")).doubleValue(), 0.0001);
        assertEquals(1, ((Number) JsonPath.read(list.body(), "$.data.counts.GOOD")).intValue());
        assertEquals(0, ((Number) JsonPath.read(list.body(), "$.data.counts.BAD")).intValue());
        assertEquals(5, ((Number) JsonPath.read(list.body(), "$.data.items[0].rating")).intValue());
        assertEquals("感谢您的认可，期待再次为您服务", JsonPath.read(list.body(), "$.data.items[0].replyContent"));
        assertNotNull(JsonPath.read(list.body(), "$.data.items[0].userName"));
        assertTrue(!String.valueOf((Object) JsonPath.read(list.body(), "$.data.items[0].userName")).isBlank());

        j.update("UPDATE evaluation SET anonymous = 1 WHERE id = ?", evalId);
        HttpResponse<String> masked = send("GET", "/api/v1/app/counselors/" + counselorId + "/evaluations", null, user.token());
        assertEquals(200, masked.statusCode(), masked.body());
        assertEquals("匿名用户", JsonPath.read(masked.body(), "$.data.items[0].userName"));
        assertEquals(true, JsonPath.read(masked.body(), "$.data.items[0].anonymous"));
        assertNull(JsonPath.read(masked.body(), "$.data.items[0].userAvatar"));

        HttpResponse<String> badCursor = send("GET", "/api/v1/app/counselors/" + counselorId + "/evaluations?cursor=x:1", null, user.token());
        assertEquals(400, badCursor.statusCode(), badCursor.body());
        assertEquals("COMMON_PARAM_INVALID", JsonPath.read(badCursor.body(), "$.code"));

        // 5) evaluationTimeoutJob：到期订单自动完成（EVALUATION_TIMEOUT），未到期保持 PENDING_EVALUATE
        LocalDateTime old = LocalDateTime.now(SHANGHAI).minusDays(8);
        j.update("INSERT INTO service_order (type, order_no, user_id, counselor_id, service_mode, quantity, used_count, status, created_at, updated_at) "
                + "VALUES ('CONSULT', ?, ?, ?, 'VIDEO', '1', '1', 'PENDING_EVALUATE', ?, ?)",
                "ZC-EVA-OLD-" + System.nanoTime(), user.userId(), counselorId, old, old);
        long expiredOrderId = j.queryForObject("SELECT MAX(id) FROM service_order", Long.class);
        LocalDateTime fresh = LocalDateTime.now(SHANGHAI).minusDays(1);
        j.update("INSERT INTO service_order (type, order_no, user_id, counselor_id, service_mode, quantity, used_count, status, created_at, updated_at) "
                + "VALUES ('CONSULT', ?, ?, ?, 'VIDEO', '1', '1', 'PENDING_EVALUATE', ?, ?)",
                "ZC-EVA-NEW-" + System.nanoTime(), user.userId(), counselorId, fresh, fresh);
        long freshOrderId = j.queryForObject("SELECT MAX(id) FROM service_order", Long.class);

        assertEquals(1, evaluationService.scanEvaluationTimeouts());
        Map<String, Object> expiredRow = j.queryForMap("SELECT status, completed_at FROM service_order WHERE id = ?", expiredOrderId);
        assertEquals("COMPLETED", expiredRow.get("status"));
        assertNotNull(expiredRow.get("completed_at"));
        assertEquals("PENDING_EVALUATE", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, freshOrderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'CONSULT_ORDER' AND entity_id = ? "
                + "AND from_state = 'PENDING_EVALUATE' AND to_state = 'COMPLETED' AND actor_role = 'SYSTEM' AND reason = 'EVALUATION_TIMEOUT'", Integer.class, expiredOrderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE ref_type = 'CONSULT_ORDER' AND ref_id = ? "
                + "AND type = 'EVALUATION_TIMEOUT' AND user_type = 'COUNSELOR'", Integer.class, expiredOrderId));
        assertEquals(0, evaluationService.scanEvaluationTimeouts(), "重复扫描幂等为 0");

        // 自动完成后的订单不能再评价
        HttpResponse<String> expiredEval = send("POST", "/api/v1/app/orders/" + expiredOrderId + "/evaluation",
                body(evalReq), user.token());
        assertEquals(409, expiredEval.statusCode(), expiredEval.body());
        assertEquals("ORDER_STATE_CONFLICT", JsonPath.read(expiredEval.body(), "$.code"));
    }
}