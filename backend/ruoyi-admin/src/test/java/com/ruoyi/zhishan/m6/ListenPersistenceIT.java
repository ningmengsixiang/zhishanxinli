package com.ruoyi.zhishan.m6;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.auth.MockSmsSender;
import com.ruoyi.zhishan.auth.SmsSender;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.counselor.CounselorAccountService;
import com.ruoyi.zhishan.counselor.CounselorCertificationService;
import com.ruoyi.zhishan.evaluation.OrderEvaluationService;
import com.ruoyi.zhishan.listen.DispatchRecordRow;
import com.ruoyi.zhishan.listen.ListeningOrderService;
import com.ruoyi.zhishan.listen.ListeningPackageRow;
import com.ruoyi.zhishan.listen.mapper.ListenMapper;
import com.ruoyi.zhishan.order.PaymentSigner;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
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
 * M6 倾听集成验收（TK-032 ~ TK-035；真实 MySQL + Redis + Flyway V1→V8 + Spring 全上下文 + 真实 HTTP）：
 * Flyway V8 / listening_package / dispatch_record / counselor 扩展列断言 → 倾诉师认证与筛选列表/详情 → 忙碌拦截 →
 * 0 元公益包建单（幂等）→ 派单记录 → 接单（会话 SERVING + started_at + base_duration_sec=1500）→ 重复接单 409 →
 * 用户结束倾听（通知倾听师 SERVICE_ENDED_BY_USER）→ 评价 → 回复 → 咨询师评分 5.00 → 订单列表/详情 →
 * 付费包支付回调→派单超时自动全额退款（REFUNDED）→ 0 元包派单超时取消（CANCELED）→ 评价期超时自动完成。
 * 运行：scripts/verify-l3.sh 或 ZHISHAN_S1_IT=true mvn -q -pl ruoyi-admin -am -Dtest=ListenPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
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
class ListenPersistenceIT {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    @LocalServerPort int port;
    @Autowired DataSource dataSource;
    @Autowired SmsSender smsSender;
    @Autowired CounselorCertificationService certService;
    @Autowired CounselorAccountService accountService;
    @Autowired PaymentSigner signer;
    @Autowired OrderEvaluationService evaluationService;
    @Autowired ListeningOrderService listeningService;
    @Autowired ListenMapper listenMapper;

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

    /** 认证倾听师：REAL_NAME + LISTENER 审核通过、switch_listen=true、ONLINE、画像字段齐全。 */
    private long certifyListeningCounselor(Session s, String name, String gender, String ageRange, String education) throws Exception {
        Map<String, Object> realPayload = new LinkedHashMap<>();
        realPayload.put("realName", "张三");
        realPayload.put("idNumber", validIdNumber());
        realPayload.put("idFrontUrl", "https://cdn.example.com/id-front.jpg");
        realPayload.put("idBackUrl", "https://cdn.example.com/id-back.jpg");
        assertEquals(200, send("POST", "/api/v1/app/counselor/certifications",
                body(Map.of("type", "REAL_NAME", "payload", realPayload)), s.token()).statusCode());
        Map<String, Object> proPayload = new LinkedHashMap<>();
        proPayload.put("certName", "倾听师培训证书");
        proPayload.put("certNo", "LISTEN-2026-001");
        proPayload.put("certImages", List.of("https://cdn.example.com/l1.jpg"));
        assertEquals(200, send("POST", "/api/v1/app/counselor/certifications",
                body(Map.of("type", "LISTENER", "payload", proPayload)), s.token()).statusCode());

        JdbcTemplate j = jdbc();
        CounselorAccount account = accountService.ensureForUser(s.userId());
        long counselorId = account.id();
        long realCertId = j.queryForObject("SELECT id FROM counselor_cert WHERE counselor_id = ? AND type = 'REAL_NAME' ORDER BY id DESC LIMIT 1", Long.class, counselorId);
        long listenerCertId = j.queryForObject("SELECT id FROM counselor_cert WHERE counselor_id = ? AND type = 'LISTENER' ORDER BY id DESC LIMIT 1", Long.class, counselorId);
        certService.approve(realCertId, 9001);
        certService.approve(listenerCertId, 9001);
        accountService.updateSpecialties(counselorId, List.of("情绪压力", "亲子教育"));
        accountService.updateBasics(counselorId, name, "https://cdn.example.com/avatar-" + counselorId + ".png", "温柔倾听每一份情绪");
        accountService.updateWorkStatus(counselorId, "ONLINE", true, true, false);
        accountService.updateChatSettings(counselorId, true, true);
        j.update("UPDATE counselor SET city = ?, gender = ?, age_range = ?, education = ?, rating = '4.9', service_count = '120', years_exp = '8年', audit_badge_year = '2022' WHERE id = ?",
                "杭州", gender, ageRange, education, counselorId);
        return counselorId;
    }

    private long seedPackage(long counselorId, String name, long priceCent, int durationMin, boolean welfare) {
        ListeningPackageRow p = new ListeningPackageRow();
        p.setCounselorId(counselorId);
        p.setName(name);
        p.setPriceCent(priceCent);
        p.setDurationMin(durationMin);
        p.setIsWelfare(welfare);
        p.setStatus(ListeningPackageRow.STATUS_ON_SALE);
        listenMapper.insertPackage(p);
        return p.getId();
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

    private static Map<String, Object> listenOrderReq(long packageId, String mode) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("packageId", packageId);
        b.put("serviceMode", mode);
        return b;
    }

    @Test
    void listeningFlow_catalogCreateAcceptEndEvaluateTimeout_persistOverRealMysql() throws Exception {
        JdbcTemplate j = jdbc();
        // Flyway V8 + 表/列/索引断言
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE success = 1 AND version = '8'", Integer.class),
                "Flyway V8 迁移应已成功应用");
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'listening_package'", Integer.class));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dispatch_record'", Integer.class));
        assertEquals(2, j.queryForObject("SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'counselor' AND COLUMN_NAME IN ('age_range', 'education')", Integer.class));
        assertEquals(3, j.queryForObject("SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dispatch_record' AND INDEX_NAME = 'idx_dispatch_counselor_status'", Integer.class));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dispatch_record' AND INDEX_NAME = 'uk_dispatch_waiting_order' AND NON_UNIQUE = 0", Integer.class));
        assertEquals(2, j.queryForObject("SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dispatch_record' AND INDEX_NAME = 'idx_dispatch_status_timeout'", Integer.class));

        Session user = loginNewUser(uniquePhone("135"));
        Session counselor = loginNewUser(uniquePhone("133"));
        Session otherCounselor = loginNewUser(uniquePhone("132"));
        long counselorId = certifyListeningCounselor(counselor, "苏清和", "FEMALE", "AGE_26_35", "硕士");
        long otherCounselorId = certifyListeningCounselor(otherCounselor, "周予安", "MALE", "AGE_36_45", "本科");
        long welfarePkg = seedPackage(counselorId, "公益倾听 25 分钟", 0L, 25, true);
        long paidPkg = seedPackage(counselorId, "深度倾诉 25 分钟", 5000L, 25, false);
        seedPackage(otherCounselorId, "暖心倾听 25 分钟", 3000L, 25, false);

        // 倾诉列表与筛选（在线 + 倾听开关 + REAL_NAME/LISTENER 认证）
        HttpResponse<String> list = send("GET", "/api/v1/app/listening/counselors?gender=FEMALE&ageRange=AGE_26_35&specialties=情绪压力&sort=PRICE_ASC", null, user.token());
        assertEquals(200, list.statusCode(), list.body());
        assertEquals(1, ((Number) JsonPath.read(list.body(), "$.data.total")).intValue(), list.body());
        assertEquals(counselorId, ((Number) JsonPath.read(list.body(), "$.data.items[0].counselorId")).longValue());
        assertEquals("苏清和", JsonPath.read(list.body(), "$.data.items[0].name"));
        assertEquals("在线", JsonPath.read(list.body(), "$.data.items[0].workStatusLabel"));
        assertEquals(true, JsonPath.read(list.body(), "$.data.items[0].canInitiate"));
        assertEquals(0, ((Number) JsonPath.read(list.body(), "$.data.items[0].priceCent")).intValue());
        assertEquals(2, ((Number) JsonPath.read(list.body(), "$.data.items[0].packageCount")).intValue());

        // 详情：服务包 / 资质 / 评价
        HttpResponse<String> detail = send("GET", "/api/v1/app/listening/counselors/" + counselorId, null, user.token());
        assertEquals(200, detail.statusCode(), detail.body());
        assertEquals(2, ((List<?>) JsonPath.read(detail.body(), "$.data.packages")).size());
        assertEquals(0, ((Number) JsonPath.read(detail.body(), "$.data.packages[0].priceCent")).intValue());
        assertEquals(true, JsonPath.read(detail.body(), "$.data.packages[0].isWelfare"), detail.body());
        assertEquals(5000, ((Number) JsonPath.read(detail.body(), "$.data.packages[1].priceCent")).intValue());
        List<String> certTypes = JsonPath.read(detail.body(), "$.data.certificates[*].type");
        assertTrue(certTypes.contains("LISTENER"));
        assertEquals(0, ((Number) JsonPath.read(detail.body(), "$.data.evaluations.total")).intValue());

        // 忙碌拦截
        accountService.updateWorkStatus(counselorId, "BUSY", null, null, null);
        HttpResponse<String> busy = send("POST", "/api/v1/app/listening-orders", body(listenOrderReq(welfarePkg, "TEXT")), user.token());
        assertEquals(409, busy.statusCode(), busy.body());
        assertEquals("ORDER_STATE_CONFLICT", JsonPath.read(busy.body(), "$.code"));
        assertEquals("倾听师忙碌中，请稍后再试或选择其他倾听师", JsonPath.read(busy.body(), "$.msg"));
        accountService.updateWorkStatus(counselorId, "ONLINE", null, null, null);

        // 0 元公益包：直接待服务 + 派单记录 WAITING + 通知倾听师；幂等键复用同一订单
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Idempotency-Key", "it-free-" + System.nanoTime());
        HttpResponse<String> created = send("POST", "/api/v1/app/listening-orders", body(listenOrderReq(welfarePkg, "TEXT")), user.token(), headers);
        assertEquals(200, created.statusCode(), created.body());
        long orderId = ((Number) JsonPath.read(created.body(), "$.data.orderId")).longValue();
        long dispatchId = ((Number) JsonPath.read(created.body(), "$.data.dispatch.dispatchId")).longValue();
        assertEquals("PENDING_SERVE", JsonPath.read(created.body(), "$.data.status"));
        assertEquals("待服务", JsonPath.read(created.body(), "$.data.statusLabel"));
        assertEquals(false, JsonPath.read(created.body(), "$.data.needPay"));
        assertTrue(((String) JsonPath.read(created.body(), "$.data.orderNo")).startsWith("LS"));
        HttpResponse<String> dupCreate = send("POST", "/api/v1/app/listening-orders", body(listenOrderReq(welfarePkg, "TEXT")), user.token(), headers);
        assertEquals(200, dupCreate.statusCode(), dupCreate.body());
        assertEquals(orderId, ((Number) JsonPath.read(dupCreate.body(), "$.data.orderId")).longValue());
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM service_order WHERE id = ? AND idempotency_key IS NOT NULL", Integer.class, orderId));

        Map<String, Object> orderRow = j.queryForMap("SELECT type, status, package_id, paid_amount_cent, unit_price_cent, commission_rate_bp, service_mode FROM service_order WHERE id = ?", orderId);
        assertEquals("LISTENING", orderRow.get("type"));
        assertEquals("PENDING_SERVE", orderRow.get("status"));
        assertEquals(welfarePkg, ((Number) orderRow.get("package_id")).longValue());
        assertEquals(0L, ((Number) orderRow.get("paid_amount_cent")).longValue());
        assertEquals(0L, ((Number) orderRow.get("unit_price_cent")).longValue());
        assertEquals(2000, ((Number) orderRow.get("commission_rate_bp")).intValue());
        assertEquals("TEXT", orderRow.get("service_mode"));
        Map<String, Object> snap = j.queryForMap("SELECT product_name, duration_min, price_cent FROM order_snapshot WHERE order_id = ?", orderId);
        assertEquals("公益倾听 25 分钟", snap.get("product_name"));
        assertEquals(25, ((Number) snap.get("duration_min")).intValue());

        Map<String, Object> dispatchRow = j.queryForMap("SELECT order_id, counselor_id, status, timeout_at, accepted_at, fail_reason, created_at FROM dispatch_record WHERE id = ?", dispatchId);
        assertEquals("WAITING", dispatchRow.get("status"));
        assertEquals(counselorId, ((Number) dispatchRow.get("counselor_id")).longValue());
        assertNotNull(dispatchRow.get("timeout_at"));
        assertNotNull(dispatchRow.get("created_at"));
        assertNull(dispatchRow.get("accepted_at"));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'COUNSELOR' AND type = 'LISTENING_DISPATCH' AND ref_type = 'LISTENING_ORDER' AND ref_id = ?", Integer.class, counselor.userId(), orderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'LISTENING_ORDER' AND entity_id = ? AND from_state = 'NEW' AND to_state = 'PENDING_SERVE' AND reason = 'CREATE_FREE'", Integer.class, orderId));

        // 派单记录列表
        HttpResponse<String> records = send("GET", "/api/v1/app/counselor/dispatch-records?status=WAITING", null, counselor.token());
        assertEquals(200, records.statusCode(), records.body());
        List<Number> dispatchIds = JsonPath.read(records.body(), "$.data.items[*].dispatchId");
        assertTrue(dispatchIds.stream().anyMatch(n -> n.longValue() == dispatchId), records.body());
        assertEquals(true, JsonPath.read(records.body(), "$.data.items[0].canAccept"));
        HttpResponse<String> nonCounselorRecords = send("GET", "/api/v1/app/counselor/dispatch-records", null, user.token());
        assertEquals(403, nonCounselorRecords.statusCode(), nonCounselorRecords.body());

        // 接单：他人在 403 → 本人接单成功创建 SERVING 会话并开始计时
        assertEquals(403, send("POST", "/api/v1/app/dispatch/" + dispatchId + "/accept", null, otherCounselor.token()).statusCode());
        HttpResponse<String> accept = send("POST", "/api/v1/app/dispatch/" + dispatchId + "/accept", null, counselor.token());
        assertEquals(200, accept.statusCode(), accept.body());
        long convId = ((Number) JsonPath.read(accept.body(), "$.data.conversationId")).longValue();
        assertEquals("SERVING", JsonPath.read(accept.body(), "$.data.orderStatus"));
        assertEquals("ACCEPTED", JsonPath.read(accept.body(), "$.data.dispatchStatus"));
        assertEquals(1500, ((Number) JsonPath.read(accept.body(), "$.data.baseDurationSec")).intValue());
        Map<String, Object> conv = j.queryForMap("SELECT type, order_id, user_id, counselor_id, status, read_only + 0 AS ro, started_at, base_duration_sec, extra_duration_sec FROM conversation WHERE id = ?", convId);
        assertEquals("ORDER", conv.get("type"));
        assertEquals(orderId, ((Number) conv.get("order_id")).longValue());
        assertEquals("SERVING", conv.get("status"));
        assertEquals(0, ((Number) conv.get("ro")).intValue());
        assertNotNull(conv.get("started_at"));
        assertEquals("1500", conv.get("base_duration_sec"));
        assertEquals("0", conv.get("extra_duration_sec"));
        assertEquals("SERVING", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, orderId));
        assertEquals("ACCEPTED", j.queryForObject("SELECT status FROM dispatch_record WHERE id = ?", String.class, dispatchId));
        assertNotNull(j.queryForObject("SELECT accepted_at FROM dispatch_record WHERE id = ?", Object.class, dispatchId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'USER' AND type = 'LISTENING_ACCEPTED' AND ref_id = ?", Integer.class, user.userId(), orderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'LISTENING_ORDER' AND entity_id = ? AND from_state = 'PENDING_SERVE' AND to_state = 'SERVING' AND reason = 'ACCEPT_DISPATCH'", Integer.class, orderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'DISPATCH_RECORD' AND entity_id = ? AND from_state = 'WAITING' AND to_state = 'ACCEPTED' AND reason = 'ACCEPT'", Integer.class, dispatchId));
        assertEquals(409, send("POST", "/api/v1/app/dispatch/" + dispatchId + "/accept", null, counselor.token()).statusCode());

        // 会话可用（M3/M4），用户结束倾听（M4 EndService 支持倾听用户侧结束）→ 订单待评价 + 通知倾听师
        HttpResponse<String> session = send("GET", "/api/v1/app/sessions/" + convId, null, user.token());
        assertEquals(200, session.statusCode(), session.body());
        assertEquals("SERVING", JsonPath.read(session.body(), "$.data.status"));
        HttpResponse<String> end = send("POST", "/api/v1/app/sessions/" + convId + "/end", null, user.token());
        assertEquals(200, end.statusCode(), end.body());
        assertEquals("USER_ENDED", JsonPath.read(end.body(), "$.data.endReason"));
        assertEquals("PENDING_EVALUATE", JsonPath.read(end.body(), "$.data.orderStatus"));
        Map<String, Object> convEnd = j.queryForMap("SELECT status, read_only + 0 AS ro, end_reason FROM conversation WHERE id = ?", convId);
        assertEquals("ENDED", convEnd.get("status"));
        assertEquals(1, ((Number) convEnd.get("ro")).intValue());
        assertEquals("USER_ENDED", convEnd.get("end_reason"));
        assertEquals("PENDING_EVALUATE", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, orderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'COUNSELOR' AND type = 'SERVICE_ENDED_BY_USER' AND ref_id = ?", Integer.class, counselor.userId(), orderId));

        // 评价（复用 M5，LISTENING 分支）→ 已完成、评分 5.00、通知咨询师；咨询师回复
        HttpResponse<String> ev = send("POST", "/api/v1/app/orders/" + orderId + "/evaluation",
                body(Map.of("rating", 5, "tags", List.of("耐心倾听"), "content", "倾诉完轻松很多", "anonymous", false)), user.token());
        assertEquals(200, ev.statusCode(), ev.body());
        long evaluationId = ((Number) JsonPath.read(ev.body(), "$.data.evaluationId")).longValue();
        assertEquals("COMPLETED", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, orderId));
        assertNotNull(j.queryForObject("SELECT completed_at FROM service_order WHERE id = ?", Object.class, orderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM evaluation WHERE id = ? AND order_id = ? AND rating = 5", Integer.class, evaluationId, orderId));
        assertEquals("5.00", j.queryForObject("SELECT rating FROM counselor WHERE id = ?", String.class, counselorId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'COUNSELOR' AND type = 'EVALUATION_RECEIVED' AND ref_type = 'LISTENING_ORDER' AND ref_id = ?", Integer.class, counselor.userId(), orderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'LISTENING_ORDER' AND entity_id = ? AND from_state = 'PENDING_EVALUATE' AND to_state = 'COMPLETED' AND reason = 'EVALUATE' AND actor_role = 'USER'", Integer.class, orderId));
        HttpResponse<String> reply = send("POST", "/api/v1/app/evaluations/" + evaluationId + "/reply", body(Map.of("content", "谢谢信任，照顾好自己")), counselor.token());
        assertEquals(200, reply.statusCode(), reply.body());
        assertEquals("谢谢信任，照顾好自己", j.queryForObject("SELECT reply_content FROM evaluation WHERE id = ?", String.class, evaluationId));
        assertEquals(409, send("POST", "/api/v1/app/evaluations/" + evaluationId + "/reply", body(Map.of("content", "再回复")), counselor.token()).statusCode());

        // 倾听订单列表 / 详情（复用 API-ORDER-03/04 的 LISTENING 分支）
        HttpResponse<String> myOrders = send("GET", "/api/v1/app/orders?type=LISTENING&tab=已完成", null, user.token());
        assertEquals(200, myOrders.statusCode(), myOrders.body());
        assertEquals(1, ((Number) JsonPath.read(myOrders.body(), "$.data.total")).intValue());
        assertEquals(orderId, ((Number) JsonPath.read(myOrders.body(), "$.data.items[0].orderId")).longValue());
        assertEquals("已完成", JsonPath.read(myOrders.body(), "$.data.items[0].statusLabel"));
        HttpResponse<String> orderDetail = send("GET", "/api/v1/app/orders/" + orderId, null, user.token());
        assertEquals(200, orderDetail.statusCode(), orderDetail.body());
        assertEquals("LISTENING", JsonPath.read(orderDetail.body(), "$.data.type"));
        assertEquals("待服务", JsonPath.read(orderDetail.body(), "$.data.progress.steps[1].label"));
        assertEquals("服务中", JsonPath.read(orderDetail.body(), "$.data.progress.steps[2].label"));
        assertEquals("COMPLETED", JsonPath.read(orderDetail.body(), "$.data.progress.currentStep"));

        // 付费包：待付款 → 支付回调 → 待服务/派单 → 派单超时自动全额退款 → REFUNDED
        HttpResponse<String> paidCreated = send("POST", "/api/v1/app/listening-orders", body(listenOrderReq(paidPkg, "VOICE")), user.token());
        assertEquals(200, paidCreated.statusCode(), paidCreated.body());
        long paidOrderId = ((Number) JsonPath.read(paidCreated.body(), "$.data.orderId")).longValue();
        assertEquals("PENDING_PAY", JsonPath.read(paidCreated.body(), "$.data.status"));
        assertEquals(true, JsonPath.read(paidCreated.body(), "$.data.needPay"));
        HttpResponse<String> pay = send("POST", "/api/v1/app/orders/" + paidOrderId + "/pay", body(Map.of("channel", "WECHAT")), user.token());
        assertEquals(200, pay.statusCode(), pay.body());
        String paymentNo = JsonPath.read(pay.body(), "$.data.paymentNo");
        HttpResponse<String> cb = send("POST", "/api/v1/payments/callback/wechat",
                body(callbackBody("WECHAT", paymentNo, "WX-LS-IT-" + System.nanoTime(), "SUCCESS", 5000)), null);
        assertEquals(200, cb.statusCode(), cb.body());
        assertEquals("SUCCESS", JsonPath.read(cb.body(), "$.data.result"));
        assertEquals("PENDING_SERVE", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, paidOrderId));
        long paidDispatchId = j.queryForObject("SELECT id FROM dispatch_record WHERE order_id = ? AND status = 'WAITING' ORDER BY id DESC LIMIT 1", Long.class, paidOrderId);
        assertNotNull(paidDispatchId);
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'COUNSELOR' AND type = 'LISTENING_DISPATCH' AND ref_id = ?", Integer.class, counselor.userId(), paidOrderId));

        j.update("UPDATE dispatch_record SET timeout_at = DATE_SUB(NOW(3), INTERVAL 5 SECOND) WHERE id = ?", paidDispatchId);
        assertEquals(1, listeningService.scanDispatchTimeouts());
        assertEquals("REFUNDED", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, paidOrderId));
        assertEquals("REFUNDED", j.queryForObject("SELECT refund_status FROM service_order WHERE id = ?", String.class, paidOrderId));
        assertEquals("DISPATCH_TIMEOUT", j.queryForObject("SELECT cancel_reason_code FROM service_order WHERE id = ?", String.class, paidOrderId));
        assertEquals("FAILED_TIMEOUT", j.queryForObject("SELECT status FROM dispatch_record WHERE id = ?", String.class, paidDispatchId));
        assertEquals("TIMEOUT", j.queryForObject("SELECT fail_reason FROM dispatch_record WHERE id = ?", String.class, paidDispatchId));
        Map<String, Object> refund = j.queryForMap("SELECT status, amount_cent, reason_code FROM refund_order WHERE order_id = ? ORDER BY id DESC LIMIT 1", paidOrderId);
        assertEquals("REFUNDED", refund.get("status"));
        assertEquals(5000L, ((Number) refund.get("amount_cent")).longValue());
        assertEquals("DISPATCH_TIMEOUT", refund.get("reason_code"));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'USER' AND type = 'LISTENING_DISPATCH_TIMEOUT' AND ref_id = ? AND body LIKE '%全额退款%'", Integer.class, user.userId(), paidOrderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'LISTENING_ORDER' AND entity_id = ? AND from_state = 'PENDING_SERVE' AND to_state = 'REFUNDED' AND reason = 'DISPATCH_TIMEOUT_REFUND'", Integer.class, paidOrderId));
        assertEquals(0, listeningService.scanDispatchTimeouts());

        // 0 元包派单超时 → CANCELED（引导重新发起）
        HttpResponse<String> free2 = send("POST", "/api/v1/app/listening-orders", body(listenOrderReq(welfarePkg, "VOICE")), user.token());
        assertEquals(200, free2.statusCode(), free2.body());
        long free2Id = ((Number) JsonPath.read(free2.body(), "$.data.orderId")).longValue();
        long free2Dispatch = j.queryForObject("SELECT id FROM dispatch_record WHERE order_id = ? AND status = 'WAITING' ORDER BY id DESC LIMIT 1", Long.class, free2Id);
        j.update("UPDATE dispatch_record SET timeout_at = DATE_SUB(NOW(3), INTERVAL 5 SECOND) WHERE id = ?", free2Dispatch);
        assertEquals(1, listeningService.scanDispatchTimeouts());
        assertEquals("CANCELED", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, free2Id));
        assertEquals("DISPATCH_TIMEOUT", j.queryForObject("SELECT cancel_reason_code FROM service_order WHERE id = ?", String.class, free2Id));
        assertEquals("FAILED_TIMEOUT", j.queryForObject("SELECT status FROM dispatch_record WHERE id = ?", String.class, free2Dispatch));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'USER' AND type = 'LISTENING_DISPATCH_TIMEOUT' AND ref_id = ? AND body LIKE '%重新发起%'", Integer.class, user.userId(), free2Id));

        // 接单 → 用户结束 → 待评价 → 评价期超时（8 天前 updated_at）→ COMPLETED + EVALUATION_TIMEOUT 流水
        HttpResponse<String> free3 = send("POST", "/api/v1/app/listening-orders", body(listenOrderReq(welfarePkg, "TEXT")), user.token());
        assertEquals(200, free3.statusCode(), free3.body());
        long free3Id = ((Number) JsonPath.read(free3.body(), "$.data.orderId")).longValue();
        long free3Dispatch = ((Number) JsonPath.read(free3.body(), "$.data.dispatch.dispatchId")).longValue();
        HttpResponse<String> accept3 = send("POST", "/api/v1/app/dispatch/" + free3Dispatch + "/accept", null, counselor.token());
        assertEquals(200, accept3.statusCode(), accept3.body());
        long conv3 = ((Number) JsonPath.read(accept3.body(), "$.data.conversationId")).longValue();
        assertEquals(200, send("POST", "/api/v1/app/sessions/" + conv3 + "/end", null, user.token()).statusCode());
        j.update("UPDATE service_order SET updated_at = DATE_SUB(NOW(3), INTERVAL 8 DAY) WHERE id = ?", free3Id);
        int timedOut = evaluationService.scanEvaluationTimeouts();
        assertTrue(timedOut >= 1, "评价期超时应自动完成倾听订单");
        assertEquals("COMPLETED", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, free3Id));
        assertNotNull(j.queryForObject("SELECT completed_at FROM service_order WHERE id = ?", Object.class, free3Id));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'LISTENING_ORDER' AND entity_id = ? AND from_state = 'PENDING_EVALUATE' AND to_state = 'COMPLETED' AND reason = 'EVALUATION_TIMEOUT' AND actor_role = 'SYSTEM'", Integer.class, free3Id));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'COUNSELOR' AND type = 'EVALUATION_TIMEOUT' AND ref_type = 'LISTENING_ORDER' AND ref_id = ?", Integer.class, counselor.userId(), free3Id));

        // 评价汇总回读
        HttpResponse<String> detailAfter = send("GET", "/api/v1/app/listening/counselors/" + counselorId, null, user.token());
        assertEquals(200, detailAfter.statusCode(), detailAfter.body());
        assertEquals(1, ((Number) JsonPath.read(detailAfter.body(), "$.data.evaluations.total")).intValue());
        assertEquals(2, ((Number) JsonPath.read(detailAfter.body(), "$.data.welfareCount")).intValue());
        assertEquals(50, ((Number) JsonPath.read(detailAfter.body(), "$.data.responseRate")).intValue());

        // 本 IT 结束清理自建评价，避免与同库后续 EvaluationPersistenceIT 的「干净库起始无评价数据」断言相互影响
        j.update("DELETE FROM evaluation WHERE id = ?", evaluationId);
    }
}