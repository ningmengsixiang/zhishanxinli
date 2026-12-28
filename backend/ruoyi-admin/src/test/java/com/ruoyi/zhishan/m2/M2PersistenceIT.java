package com.ruoyi.zhishan.m2;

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
import com.ruoyi.zhishan.order.OrderService;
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
 * M2 订单 / 支付 / 退款集成验收（TK-016 ~ TK-021；真实 MySQL + Redis + Flyway V1→V4 + Spring 全上下文 + 真实 HTTP）：
 * 建单（快照/预约/锁时段/幂等）→ 发起支付 → 回调验签失败 / 成功 / 重复幂等 → 咨询师确认（订单会话）→ 用户 >24h 自助取消全额退款 →
 * 拒单（完整落库）→ 多次订单追加预约 → 确认超时扫描（自动退款）→ 支付超时扫描 → 关单后到账自动退款。
 * 运行：scripts/verify-l3.sh 或 ZHISHAN_S1_IT=true mvn -q -pl ruoyi-admin -am -Dtest=M2PersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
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
class M2PersistenceIT {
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
    @Autowired OrderService orderService;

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
        HttpResponse<String> sent = send("POST", "/api/v1/app/auth/sms/send",
                body(Map.of("phone", phone, "agreed", true)), null);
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

    private static Map<String, Object> realNamePayload() {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("realName", "张三");
        p.put("idNumber", validIdNumber());
        p.put("idFrontUrl", "https://cdn.example.com/id-front.jpg");
        p.put("idBackUrl", "https://cdn.example.com/id-back.jpg");
        return p;
    }

    private static Map<String, Object> professionalPayload() {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("certName", "心理咨询师证书");
        p.put("certNo", "CERT-2026-001");
        p.put("certImages", List.of("https://cdn.example.com/c1.jpg", "https://cdn.example.com/c2.jpg"));
        return p;
    }

    private static Map<String, Object> submitReq(String type, Map<String, Object> payload) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("type", type);
        req.put("payload", payload);
        return req;
    }

    /** 走真实 HTTP 提交实名 + 职业认证，service 层审核通过，再补齐展示字段并开启售前私聊；返回 counselorId。 */
    private long certifyCounselor(Session s, String name, String city, List<String> specialties) throws Exception {
        HttpResponse<String> real = send("POST", "/api/v1/app/counselor/certifications",
                body(submitReq("REAL_NAME", realNamePayload())), s.token());
        assertEquals(200, real.statusCode(), real.body());
        HttpResponse<String> pro = send("POST", "/api/v1/app/counselor/certifications",
                body(submitReq("COUNSELOR", professionalPayload())), s.token());
        assertEquals(200, pro.statusCode(), pro.body());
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

    private static Map<String, Object> productReq(String title, String category, String mode, int priceCent, int duration) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("title", title);
        req.put("category", category);
        req.put("description", "一对一" + ("VIDEO".equals(mode) ? "视频" : "文字") + "心理咨询，聚焦情绪调节与压力管理。");
        req.put("modes", List.of(Map.of("mode", mode, "priceCent", priceCent)));
        req.put("durationOptions", List.of(duration));
        req.put("topicTags", List.of(category));
        return req;
    }

    private long createOnSaleProduct(Session counselor, Map<String, Object> req) throws Exception {
        HttpResponse<String> created = send("POST", "/api/v1/app/counselor/products", body(req), counselor.token());
        assertEquals(200, created.statusCode(), created.body());
        long productId = ((Number) JsonPath.read(created.body(), "$.data.id")).longValue();
        HttpResponse<String> submitted = send("PATCH", "/api/v1/app/counselor/products",
                body(Map.of("id", productId, "action", "SUBMIT")), counselor.token());
        assertEquals(200, submitted.statusCode(), submitted.body());
        productService.approve(productId, 9001L);
        assertEquals("ON_SALE", jdbc().queryForObject("SELECT status FROM counselor_product WHERE id = ?", String.class, productId));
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
        assertEquals(ranges.length, ((Number) JsonPath.read(res.body(), "$.data.added")).intValue());
    }

    private long slotId(long counselorId, LocalDate date, int hour) {
        return jdbc().queryForObject("SELECT id FROM schedule_slot WHERE counselor_id = ? AND date = ? AND start_at = ?",
                Long.class, counselorId, date.toString(), date.atTime(hour, 0));
    }

    private static Map<String, Object> orderBody(long productId, String mode, int quantity, long slotId) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("productId", productId);
        b.put("serviceMode", mode);
        b.put("quantity", quantity);
        b.put("appointmentSlotId", slotId);
        b.put("consultationPerson", "张三");
        b.put("questionDesc", "最近压力较大，希望得到专业疏导。");
        return b;
    }

    private HttpResponse<String> createOrderHttp(String userToken, long productId, int quantity, long slotId, String idemKey)
            throws Exception {
        Map<String, String> headers = idemKey == null ? null : Map.of("Idempotency-Key", idemKey);
        return send("POST", "/api/v1/app/consult-orders", body(orderBody(productId, "VIDEO", quantity, slotId)),
                userToken, headers);
    }

    private long createOrderOk(String userToken, long productId, int quantity, long slotId, String idemKey) throws Exception {
        HttpResponse<String> res = createOrderHttp(userToken, productId, quantity, slotId, idemKey);
        assertEquals(200, res.statusCode(), res.body());
        assertEquals("PENDING_PAY", JsonPath.read(res.body(), "$.data.status"));
        return ((Number) JsonPath.read(res.body(), "$.data.orderId")).longValue();
    }

    private String payOrderHttp(String userToken, long orderId, long expectedAmountCent) throws Exception {
        HttpResponse<String> res = send("POST", "/api/v1/app/orders/" + orderId + "/pay",
                body(Map.of("channel", "WECHAT")), userToken);
        assertEquals(200, res.statusCode(), res.body());
        assertEquals("WECHAT", JsonPath.read(res.body(), "$.data.channel"));
        assertEquals(expectedAmountCent, ((Number) JsonPath.read(res.body(), "$.data.amountCent")).longValue());
        assertTrue(String.valueOf((Object) JsonPath.read(res.body(), "$.data.payParams")).contains("wechat://pay"));
        return JsonPath.read(res.body(), "$.data.paymentNo");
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

    private HttpResponse<String> callbackHttp(String channelLower, Map<String, Object> cb) throws Exception {
        return send("POST", "/api/v1/payments/callback/" + channelLower, body(cb), null);
    }

    private void paySuccessHttp(String paymentNo, String tradeNo, long amount) throws Exception {
        HttpResponse<String> cb = callbackHttp("wechat", callbackBody("WECHAT", paymentNo, tradeNo, "SUCCESS", amount));
        assertEquals(200, cb.statusCode(), cb.body());
        assertEquals("SUCCESS", JsonPath.read(cb.body(), "$.data.code"));
        assertEquals("SUCCESS", JsonPath.read(cb.body(), "$.data.result"));
    }

    private static boolean isTruthy(Object v) {
        if (v instanceof Boolean b) return b;
        if (v instanceof Number n) return n.intValue() != 0;
        return false;
    }

    @Test
    void orderPayConfirmCancelRefundPersist() throws Exception {
        JdbcTemplate j = jdbc();
        // Flyway V4 已成功应用（本 IT 依赖的 M2 表/列存在）
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE success = 1 AND version = '4'", Integer.class),
                "Flyway V4 迁移应已成功应用");

        Session user = loginNewUser(uniquePhone("134"));
        Session counselor = loginNewUser(uniquePhone("133"));
        long counselorId = certifyCounselor(counselor, "顾清和", "杭州", List.of("情绪压力"));
        long productId = createOnSaleProduct(counselor, productReq("50分钟视频心理咨询", "情绪压力", "VIDEO", 30000, 50));
        LocalDate base = LocalDate.now(SHANGHAI).plusDays(3);
        addSlots(counselor, base, "09:00-10:00", "14:00-15:00", "16:00-17:00");
        long slot1 = slotId(counselorId, base, 9);

        // 1) 建单（带 Idempotency-Key）→ service_order / order_snapshot / order_appointment / schedule_slot LOCKED
        String idemKey = "it-m2-idem-" + System.nanoTime();
        long orderId = createOrderOk(user.token(), productId, 1, slot1, idemKey);
        Map<String, Object> order = j.queryForMap("SELECT * FROM service_order WHERE id = ?", orderId);
        assertTrue(String.valueOf(order.get("order_no")).startsWith("CS"), "orderNo 应形如 CS+yyyyMMdd+序号");
        assertEquals("CONSULT", order.get("type"));
        assertEquals(user.userId(), ((Number) order.get("user_id")).longValue());
        assertEquals(counselorId, ((Number) order.get("counselor_id")).longValue());
        assertEquals(productId, ((Number) order.get("product_id")).longValue());
        assertEquals("VIDEO", order.get("service_mode"));
        assertEquals("张三", order.get("contact_name"));
        assertTrue(String.valueOf(order.get("question_desc")).contains("压力较大"));
        assertEquals("1", String.valueOf(order.get("quantity")));
        assertEquals(30000L, ((Number) order.get("unit_price_cent")).longValue());
        assertEquals(30000L, ((Number) order.get("total_amount_cent")).longValue());
        assertEquals(0L, ((Number) order.get("discount_cent")).longValue());
        assertEquals(30000L, ((Number) order.get("paid_amount_cent")).longValue());
        assertEquals("PENDING_PAY", order.get("status"));
        assertEquals("NONE", order.get("refund_status"));
        assertEquals(2000, ((Number) order.get("commission_rate_bp")).intValue());
        assertEquals(idemKey, order.get("idempotency_key"));
        assertNotNull(order.get("pay_expire_at"));
        assertNotNull(order.get("created_at"));

        Map<String, Object> snap = j.queryForMap("SELECT * FROM order_snapshot WHERE order_id = ?", orderId);
        assertEquals("50分钟视频心理咨询", snap.get("product_name"));
        assertEquals(30000L, ((Number) snap.get("price_cent")).longValue());
        assertEquals(50, ((Number) snap.get("duration_min")).intValue());
        assertEquals(2000, ((Number) snap.get("commission_rate_bp")).intValue());
        assertTrue(String.valueOf(snap.get("modes")).contains("VIDEO"));
        assertNotNull(snap.get("sha256"));

        List<Map<String, Object>> appts = j.queryForList("SELECT * FROM order_appointment WHERE order_id = ? ORDER BY seq", orderId);
        assertEquals(1, appts.size());
        assertEquals(1, ((Number) appts.get(0).get("seq")).intValue());
        assertEquals(slot1, ((Number) appts.get(0).get("slot_id")).longValue());
        assertEquals("PENDING_CONFIRM", appts.get(0).get("status"));
        Map<String, Object> slotRow = j.queryForMap("SELECT status, order_id FROM schedule_slot WHERE id = ?", slot1);
        assertEquals("LOCKED", slotRow.get("status"));
        assertEquals(orderId, ((Number) slotRow.get("order_id")).longValue());

        // 同 Idempotency-Key 重复提交 → 409 ORDER_IDEMPOTENT_REPLAY，不产生第二单
        HttpResponse<String> replay = createOrderHttp(user.token(), productId, 1, slot1, idemKey);
        assertEquals(409, replay.statusCode(), replay.body());
        assertEquals("ORDER_IDEMPOTENT_REPLAY", JsonPath.read(replay.body(), "$.code"));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM service_order WHERE user_id = ?", Integer.class, user.userId()));

        // 2) 发起支付 → payment_record PENDING；验签失败回调 → 401 + 回调日志 VERIFY_FAILED
        String paymentNo = payOrderHttp(user.token(), orderId, 30000);
        assertTrue(paymentNo.startsWith("PAY"), "paymentNo 应形如 PAY+yyyyMMdd+序号");
        Map<String, Object> payRow = j.queryForMap("SELECT * FROM payment_record WHERE payment_no = ?", paymentNo);
        assertEquals(orderId, ((Number) payRow.get("order_id")).longValue());
        assertEquals("WECHAT", payRow.get("channel"));
        assertEquals(30000L, ((Number) payRow.get("amount_cent")).longValue());
        assertEquals("PENDING", payRow.get("status"));
        assertEquals("pay:" + orderId + ":WECHAT", payRow.get("idempotency_key"));

        String badTradeNo = "WX-IT-BAD-" + System.nanoTime();
        Map<String, Object> badCb = callbackBody("WECHAT", paymentNo, badTradeNo, "SUCCESS", 30000);
        badCb.put("sign", "deadbeef");
        HttpResponse<String> bad = callbackHttp("wechat", badCb);
        assertEquals(401, bad.statusCode(), bad.body());
        assertEquals("PAYMENT_VERIFY_FAILED", JsonPath.read(bad.body(), "$.code"));
        Map<String, Object> badLog = j.queryForMap("SELECT * FROM payment_callback_log WHERE channel = 'WECHAT' AND callback_no = ?", badTradeNo);
        assertEquals("FAILED", badLog.get("verify_result"));
        assertEquals("VERIFY_FAILED", badLog.get("process_result"));
        assertEquals("PENDING_PAY", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, orderId));

        // 3) 验签通过的成功回调 → 待确认 + 支付流水 + 状态流水 + 咨询师通知
        String tradeNo = "WX-IT-OK-" + System.nanoTime();
        Map<String, Object> goodCb = callbackBody("WECHAT", paymentNo, tradeNo, "SUCCESS", 30000);
        HttpResponse<String> good = callbackHttp("wechat", goodCb);
        assertEquals(200, good.statusCode(), good.body());
        assertEquals("SUCCESS", JsonPath.read(good.body(), "$.data.code"));
        assertEquals("SUCCESS", JsonPath.read(good.body(), "$.data.result"));
        assertEquals(true, JsonPath.read(good.body(), "$.data.accepted"));
        Map<String, Object> paid = j.queryForMap("SELECT status, paid_at, pay_channel FROM service_order WHERE id = ?", orderId);
        assertEquals("PENDING_CONFIRM", paid.get("status"));
        assertEquals("WECHAT", paid.get("pay_channel"));
        assertNotNull(paid.get("paid_at"));
        Map<String, Object> payAfter = j.queryForMap("SELECT status, channel_trade_no, paid_at FROM payment_record WHERE payment_no = ?", paymentNo);
        assertEquals("SUCCESS", payAfter.get("status"));
        assertEquals(tradeNo, payAfter.get("channel_trade_no"));
        assertNotNull(payAfter.get("paid_at"));
        Map<String, Object> okLog = j.queryForMap("SELECT verify_result, process_result FROM payment_callback_log WHERE channel = 'WECHAT' AND callback_no = ?", tradeNo);
        assertEquals("OK", okLog.get("verify_result"));
        assertEquals("SUCCESS", okLog.get("process_result"));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'CONSULT_ORDER' AND entity_id = ? AND from_state = 'PENDING_PAY' AND to_state = 'PENDING_CONFIRM' AND reason = 'PAY_SUCCESS'", Integer.class, orderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'COUNSELOR' AND type = 'ORDER_PAID' AND ref_id = ?", Integer.class, counselor.userId(), orderId));

        // 重复回调（同 callback_no）→ 幂等应答成功且不重复记账
        HttpResponse<String> dup = callbackHttp("wechat", goodCb);
        assertEquals(200, dup.statusCode(), dup.body());
        assertEquals(true, JsonPath.read(dup.body(), "$.data.duplicate"));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM payment_callback_log WHERE channel = 'WECHAT' AND callback_no = ?", Integer.class, tradeNo));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM payment_record WHERE order_id = ?", Integer.class, orderId));

        // 咨询师视角列表：待确认 tab + 二级 tab 统计
        HttpResponse<String> counselorList = send("GET", "/api/v1/app/orders?role=COUNSELOR&tab=PENDING_CONFIRM", null, counselor.token());
        assertEquals(200, counselorList.statusCode(), counselorList.body());
        assertEquals(1, ((Number) JsonPath.read(counselorList.body(), "$.data.total")).intValue());
        assertEquals(orderId, ((Number) JsonPath.read(counselorList.body(), "$.data.items[0].orderId")).longValue());
        assertEquals("用户", String.valueOf((Object) JsonPath.read(counselorList.body(), "$.data.items[0].userNickname")).substring(0, 2));
        assertEquals(1, ((Number) JsonPath.read(counselorList.body(), "$.data.subCounts.PENDING_CONFIRM")).intValue());

        // 用户详情：待确认阶段不可支付 / 不可取消（SDD §4.1 待确认仅咨询师确认/拒单/超时）
        HttpResponse<String> detailBefore = send("GET", "/api/v1/app/orders/" + orderId, null, user.token());
        assertEquals(200, detailBefore.statusCode(), detailBefore.body());
        assertEquals("USER", JsonPath.read(detailBefore.body(), "$.data.viewerRole"));
        assertEquals("PENDING_CONFIRM", JsonPath.read(detailBefore.body(), "$.data.status"));
        assertEquals("50分钟视频心理咨询", JsonPath.read(detailBefore.body(), "$.data.snapshot.productName"));
        assertEquals(1, ((List<?>) JsonPath.read(detailBefore.body(), "$.data.appointments")).size());
        assertEquals(5, ((List<?>) JsonPath.read(detailBefore.body(), "$.data.progress.steps")).size());
        assertEquals(false, JsonPath.read(detailBefore.body(), "$.data.permissions.canPay"));
        assertEquals(false, JsonPath.read(detailBefore.body(), "$.data.permissions.canCancel"));
        assertEquals(24, ((Number) JsonPath.read(detailBefore.body(), "$.data.cancelPolicy.freeHours")).intValue());
        assertNull(JsonPath.read(detailBefore.body(), "$.data.conversation"));

        // 4) 咨询师确认接单 → 待咨询 / 预约 CONFIRMED / 时段 BOOKED / 订单会话 PENDING / 用户通知 / 状态流水
        HttpResponse<String> confirm = send("POST", "/api/v1/app/consult-orders/" + orderId + "/confirm", null, counselor.token());
        assertEquals(200, confirm.statusCode(), confirm.body());
        assertEquals("PENDING_CONSULT", JsonPath.read(confirm.body(), "$.data.status"));
        assertEquals("PENDING_SERVE", JsonPath.read(confirm.body(), "$.data.subStatus"));
        long convId = ((Number) JsonPath.read(confirm.body(), "$.data.conversationId")).longValue();

        Map<String, Object> confirmed = j.queryForMap("SELECT status, sub_status, confirmed_at FROM service_order WHERE id = ?", orderId);
        assertEquals("PENDING_CONSULT", confirmed.get("status"));
        assertEquals("PENDING_SERVE", confirmed.get("sub_status"));
        assertNotNull(confirmed.get("confirmed_at"));
        Map<String, Object> conv = j.queryForMap("SELECT * FROM conversation WHERE id = ?", convId);
        assertEquals("ORDER", conv.get("type"));
        assertEquals(orderId, ((Number) conv.get("order_id")).longValue());
        assertEquals(user.userId(), ((Number) conv.get("user_id")).longValue());
        assertEquals(counselorId, ((Number) conv.get("counselor_id")).longValue());
        assertEquals("PENDING", conv.get("status"));
        assertFalse(isTruthy(conv.get("read_only")));
        assertEquals("BOOKED", j.queryForObject("SELECT status FROM schedule_slot WHERE id = ?", String.class, slot1));
        assertEquals(orderId, j.queryForObject("SELECT order_id FROM schedule_slot WHERE id = ?", Long.class, slot1));
        assertEquals("CONFIRMED", j.queryForObject("SELECT status FROM order_appointment WHERE order_id = ? AND seq = 1", String.class, orderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'USER' AND type = 'ORDER_CONFIRMED' AND ref_id = ?", Integer.class, user.userId(), orderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'CONSULT_ORDER' AND entity_id = ? AND from_state = 'PENDING_CONFIRM' AND to_state = 'PENDING_CONSULT' AND reason = 'COUNSELOR_CONFIRM'", Integer.class, orderId));

        // 详情：会话可用 + 距开始 >24h 可自助取消 + 可追加预约
        HttpResponse<String> detailAfter = send("GET", "/api/v1/app/orders/" + orderId, null, user.token());
        assertEquals(200, detailAfter.statusCode(), detailAfter.body());
        assertEquals(convId, ((Number) JsonPath.read(detailAfter.body(), "$.data.conversation.conversationId")).longValue());
        assertEquals(false, JsonPath.read(detailAfter.body(), "$.data.conversation.readOnly"));
        assertEquals(true, JsonPath.read(detailAfter.body(), "$.data.permissions.canEnterSession"));
        // 1 次订单已有 1 个有效预约 → 次数已满不可再追加
        assertEquals(false, JsonPath.read(detailAfter.body(), "$.data.permissions.canAddAppointment"));
        assertEquals(true, JsonPath.read(detailAfter.body(), "$.data.cancelPolicy.selfCancelAllowed"));

        // 5) 用户自助取消（距开始 >24h）→ 已取消 + 全额退款（PLATFORM）+ 会话只读 + 时段释放 + 咨询师通知
        HttpResponse<String> cancel = send("POST", "/api/v1/app/orders/" + orderId + "/cancel",
                body(Map.of("reason", "行程有变")), user.token());
        assertEquals(200, cancel.statusCode(), cancel.body());
        assertEquals("CANCELED", JsonPath.read(cancel.body(), "$.data.status"));
        assertEquals("REFUNDED", JsonPath.read(cancel.body(), "$.data.refundStatus"));
        assertEquals(true, JsonPath.read(cancel.body(), "$.data.conversationReadOnly"));
        assertEquals("RF", String.valueOf((Object) JsonPath.read(cancel.body(), "$.data.refund.refundNo")).substring(0, 2));

        Map<String, Object> canceled = j.queryForMap("SELECT status, sub_status, cancel_reason_code, cancel_reason, refund_status FROM service_order WHERE id = ?", orderId);
        assertEquals("CANCELED", canceled.get("status"));
        assertEquals("USER_CANCEL", canceled.get("cancel_reason_code"));
        assertEquals("行程有变", canceled.get("cancel_reason"));
        assertEquals("REFUNDED", canceled.get("refund_status"));
        Map<String, Object> refund = j.queryForMap("SELECT * FROM refund_order WHERE order_id = ?", orderId);
        assertTrue(String.valueOf(refund.get("refund_no")).startsWith("RF"));
        assertEquals(30000L, ((Number) refund.get("amount_cent")).longValue());
        assertEquals("FULL", refund.get("refund_type"));
        assertEquals("PLATFORM", refund.get("responsibility"));
        assertEquals("USER_CANCEL", refund.get("reason_code"));
        assertEquals("REFUNDED", refund.get("status"));
        assertEquals("CHNRF-" + refund.get("refund_no"), refund.get("channel_refund_no"));
        assertEquals("refund:" + orderId + ":CANCEL", refund.get("idempotency_key"));
        assertNotNull(refund.get("payment_id"));
        Map<String, Object> convAfter = j.queryForMap("SELECT status, read_only, end_reason FROM conversation WHERE id = ?", convId);
        assertEquals("ENDED", convAfter.get("status"));
        assertTrue(isTruthy(convAfter.get("read_only")), "取消后订单会话 read_only 应为 1");
        assertEquals("ORDER_CANCELED", convAfter.get("end_reason"));
        Map<String, Object> slotAfter = j.queryForMap("SELECT status, order_id FROM schedule_slot WHERE id = ?", slot1);
        assertEquals("AVAILABLE", slotAfter.get("status"));
        assertNull(slotAfter.get("order_id"));
        assertEquals("CANCELED", j.queryForObject("SELECT status FROM order_appointment WHERE order_id = ? AND seq = 1", String.class, orderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'COUNSELOR' AND type = 'ORDER_CANCELED' AND ref_id = ?", Integer.class, counselor.userId(), orderId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'CONSULT_ORDER' AND entity_id = ? AND to_state = 'CANCELED' AND reason = 'USER_CANCEL'", Integer.class, orderId));

        // 再次取消 → 409；退款单幂等不重复
        HttpResponse<String> again = send("POST", "/api/v1/app/orders/" + orderId + "/cancel",
                body(Map.of("reason", "再次取消")), user.token());
        assertEquals(409, again.statusCode(), again.body());
        assertEquals("ORDER_STATE_CONFLICT", JsonPath.read(again.body(), "$.code"));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM refund_order WHERE order_id = ?", Integer.class, orderId));

        // 用户列表：已取消 tab 命中本单
        HttpResponse<String> canceledList = send("GET", "/api/v1/app/orders?tab=CANCELED", null, user.token());
        assertEquals(200, canceledList.statusCode(), canceledList.body());
        assertEquals(1, ((Number) JsonPath.read(canceledList.body(), "$.data.total")).intValue());
        assertEquals(orderId, ((Number) JsonPath.read(canceledList.body(), "$.data.items[0].orderId")).longValue());
    }

    @Test
    void rejectAddAppointmentAndTimeoutScansPersist() throws Exception {
        JdbcTemplate j = jdbc();
        Session user = loginNewUser(uniquePhone("132"));
        Session counselor = loginNewUser(uniquePhone("131"));
        long counselorId = certifyCounselor(counselor, "苏晚晴", "杭州", List.of("情绪压力"));
        long productId = createOnSaleProduct(counselor, productReq("50分钟视频心理咨询", "情绪压力", "VIDEO", 30000, 50));
        LocalDate base = LocalDate.now(SHANGHAI).plusDays(5);
        addSlots(counselor, base, "09:00-10:00", "10:00-11:00", "11:00-12:00", "12:00-13:00",
                "13:00-14:00", "14:00-15:00", "15:00-16:00", "16:00-17:00");
        long s1 = slotId(counselorId, base, 9);
        long s2 = slotId(counselorId, base, 10);
        long s3 = slotId(counselorId, base, 11);
        long s4 = slotId(counselorId, base, 12);
        long s5 = slotId(counselorId, base, 13);
        long s6 = slotId(counselorId, base, 14);
        long s7 = slotId(counselorId, base, 15);

        // ---------- A. 多次订单（2 次，60000）确认后追加第二个时段 ----------
        long multi = createOrderOk(user.token(), productId, 2, s1, null);
        Map<String, Object> multiRow = j.queryForMap("SELECT quantity, unit_price_cent, total_amount_cent, paid_amount_cent FROM service_order WHERE id = ?", multi);
        assertEquals("2", String.valueOf(multiRow.get("quantity")));
        assertEquals(30000L, ((Number) multiRow.get("unit_price_cent")).longValue());
        assertEquals(60000L, ((Number) multiRow.get("total_amount_cent")).longValue());
        assertEquals(60000L, ((Number) multiRow.get("paid_amount_cent")).longValue());
        String multiPayNo = payOrderHttp(user.token(), multi, 60000);
        paySuccessHttp(multiPayNo, "WX-IT-MULTI-" + System.nanoTime(), 60000);
        HttpResponse<String> multiConfirm = send("POST", "/api/v1/app/consult-orders/" + multi + "/confirm", null, counselor.token());
        assertEquals(200, multiConfirm.statusCode(), multiConfirm.body());
        assertEquals("PENDING_CONSULT", JsonPath.read(multiConfirm.body(), "$.data.status"));
        assertEquals("PENDING_SERVE", JsonPath.read(multiConfirm.body(), "$.data.subStatus"));

        HttpResponse<String> addAppt = send("POST", "/api/v1/app/consult-orders/" + multi + "/appointments",
                body(Map.of("slotId", s2)), user.token());
        assertEquals(200, addAppt.statusCode(), addAppt.body());
        assertEquals(2, ((Number) JsonPath.read(addAppt.body(), "$.data.seq")).intValue());
        assertEquals("CONFIRMED", JsonPath.read(addAppt.body(), "$.data.appointment.status"));
        List<Map<String, Object>> multiAppts = j.queryForList("SELECT * FROM order_appointment WHERE order_id = ? ORDER BY seq", multi);
        assertEquals(2, multiAppts.size());
        assertEquals(1, ((Number) multiAppts.get(0).get("seq")).intValue());
        assertEquals(s1, ((Number) multiAppts.get(0).get("slot_id")).longValue());
        assertEquals(2, ((Number) multiAppts.get(1).get("seq")).intValue());
        assertEquals(s2, ((Number) multiAppts.get(1).get("slot_id")).longValue());
        assertEquals("BOOKED", j.queryForObject("SELECT status FROM schedule_slot WHERE id = ?", String.class, s2));
        assertEquals(multi, j.queryForObject("SELECT order_id FROM schedule_slot WHERE id = ?", Long.class, s2));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND type = 'ORDER_APPOINTMENT_ADDED' AND ref_id = ?", Integer.class, counselor.userId(), multi));
        // 次数已用完 → 409；后续时段未被占用
        HttpResponse<String> addAgain = send("POST", "/api/v1/app/consult-orders/" + multi + "/appointments",
                body(Map.of("slotId", s3)), user.token());
        assertEquals(409, addAgain.statusCode(), addAgain.body());
        assertEquals("ORDER_STATE_CONFLICT", JsonPath.read(addAgain.body(), "$.code"));
        assertEquals("AVAILABLE", j.queryForObject("SELECT status FROM schedule_slot WHERE id = ?", String.class, s3));
        // 咨询师待咨询列表：二级 tab 待服务命中该多次订单
        HttpResponse<String> serveList = send("GET", "/api/v1/app/orders?role=COUNSELOR&tab=PENDING_CONSULT&subTab=PENDING_SERVE", null, counselor.token());
        assertEquals(200, serveList.statusCode(), serveList.body());
        assertEquals(1, ((Number) JsonPath.read(serveList.body(), "$.data.total")).intValue());
        assertEquals(multi, ((Number) JsonPath.read(serveList.body(), "$.data.items[0].orderId")).longValue());
        assertEquals(1, ((Number) JsonPath.read(serveList.body(), "$.data.subCounts.PENDING_SERVE")).intValue());

        // ---------- B. 拒单：待确认阶段用户不可取消；咨询师必填原因拒单 → 已取消 + 全额退款（COUNSELOR）+ 释放时段 + 双方通知 ----------
        long rejectOrder = createOrderOk(user.token(), productId, 1, s4, null);
        String rejectPayNo = payOrderHttp(user.token(), rejectOrder, 30000);
        paySuccessHttp(rejectPayNo, "WX-IT-REJ-" + System.nanoTime(), 30000);
        HttpResponse<String> cancelPendingConfirm = send("POST", "/api/v1/app/orders/" + rejectOrder + "/cancel",
                body(Map.of("reason", "想取消")), user.token());
        assertEquals(409, cancelPendingConfirm.statusCode(), cancelPendingConfirm.body());
        assertEquals("ORDER_STATE_CONFLICT", JsonPath.read(cancelPendingConfirm.body(), "$.code"));
        HttpResponse<String> reject = send("POST", "/api/v1/app/consult-orders/" + rejectOrder + "/reject",
                body(Map.of("reasonCode", "SCHEDULE_CONFLICT", "reason", "临时有急诊")), counselor.token());
        assertEquals(200, reject.statusCode(), reject.body());
        assertEquals("CANCELED", JsonPath.read(reject.body(), "$.data.status"));
        assertEquals("REFUNDED", JsonPath.read(reject.body(), "$.data.refundStatus"));
        assertEquals("REFUNDED", JsonPath.read(reject.body(), "$.data.refund.status"));
        Map<String, Object> rejected = j.queryForMap("SELECT status, cancel_reason_code, refund_status FROM service_order WHERE id = ?", rejectOrder);
        assertEquals("CANCELED", rejected.get("status"));
        assertEquals("SCHEDULE_CONFLICT", rejected.get("cancel_reason_code"));
        assertEquals("REFUNDED", rejected.get("refund_status"));
        Map<String, Object> rejectRefund = j.queryForMap("SELECT * FROM refund_order WHERE order_id = ?", rejectOrder);
        assertEquals("COUNSELOR", rejectRefund.get("responsibility"));
        assertEquals("SCHEDULE_CONFLICT", rejectRefund.get("reason_code"));
        assertEquals("REFUNDED", rejectRefund.get("status"));
        assertEquals("refund:" + rejectOrder + ":REJECT", rejectRefund.get("idempotency_key"));
        assertEquals("CHNRF-" + rejectRefund.get("refund_no"), rejectRefund.get("channel_refund_no"));
        Map<String, Object> s4After = j.queryForMap("SELECT status, order_id FROM schedule_slot WHERE id = ?", s4);
        assertEquals("AVAILABLE", s4After.get("status"));
        assertNull(s4After.get("order_id"));
        assertEquals(2, j.queryForObject("SELECT COUNT(*) FROM notification WHERE type = 'ORDER_REJECTED' AND ref_id = ?", Integer.class, rejectOrder));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'USER' AND type = 'ORDER_REJECTED' AND ref_id = ?", Integer.class, user.userId(), rejectOrder));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'COUNSELOR' AND type = 'ORDER_REJECTED' AND ref_id = ?", Integer.class, counselor.userId(), rejectOrder));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'CONSULT_ORDER' AND entity_id = ? AND to_state = 'CANCELED' AND reason = 'COUNSELOR_REJECT:SCHEDULE_CONFLICT'", Integer.class, rejectOrder));
        assertEquals(0, j.queryForObject("SELECT COUNT(*) FROM conversation WHERE order_id = ?", Integer.class, rejectOrder));

        // ---------- C. 确认超时扫描：paid_at 改为 25 小时前 → 已取消 + 自动全额退款（COUNSELOR）+ 释放时段 + 用户通知 ----------
        long timeoutOrder = createOrderOk(user.token(), productId, 1, s5, null);
        String timeoutPayNo = payOrderHttp(user.token(), timeoutOrder, 30000);
        paySuccessHttp(timeoutPayNo, "WX-IT-CTO-" + System.nanoTime(), 30000);
        j.update("UPDATE service_order SET paid_at = ? WHERE id = ?", LocalDateTime.now(SHANGHAI).minusHours(25), timeoutOrder);
        int confirmScanned = orderService.scanConfirmTimeouts();
        assertTrue(confirmScanned >= 1, "确认超时扫描应至少关闭本单");
        Map<String, Object> timeoutRow = j.queryForMap("SELECT status, cancel_reason_code, refund_status FROM service_order WHERE id = ?", timeoutOrder);
        assertEquals("CANCELED", timeoutRow.get("status"));
        assertEquals("CONFIRM_TIMEOUT", timeoutRow.get("cancel_reason_code"));
        assertEquals("REFUNDED", timeoutRow.get("refund_status"));
        Map<String, Object> timeoutRefund = j.queryForMap("SELECT * FROM refund_order WHERE order_id = ?", timeoutOrder);
        assertEquals("COUNSELOR", timeoutRefund.get("responsibility"));
        assertEquals("CONFIRM_TIMEOUT", timeoutRefund.get("reason_code"));
        assertEquals("REFUNDED", timeoutRefund.get("status"));
        assertEquals("refund:" + timeoutOrder + ":CONFIRM_TIMEOUT", timeoutRefund.get("idempotency_key"));
        Map<String, Object> s5After = j.queryForMap("SELECT status, order_id FROM schedule_slot WHERE id = ?", s5);
        assertEquals("AVAILABLE", s5After.get("status"));
        assertNull(s5After.get("order_id"));
        assertEquals("CANCELED", j.queryForObject("SELECT status FROM order_appointment WHERE order_id = ? AND seq = 1", String.class, timeoutOrder));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'USER' AND type = 'ORDER_CONFIRM_TIMEOUT' AND ref_id = ?", Integer.class, user.userId(), timeoutOrder));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'CONSULT_ORDER' AND entity_id = ? AND from_state = 'PENDING_CONFIRM' AND to_state = 'CANCELED' AND reason = 'CONFIRM_TIMEOUT'", Integer.class, timeoutOrder));
        assertEquals(0, j.queryForObject("SELECT COUNT(*) FROM conversation WHERE order_id = ?", Integer.class, timeoutOrder));
        // 超时退款只生成 1 张退款单（幂等键 refund:{orderId}:CONFIRM_TIMEOUT），重复扫描不重复退款
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM refund_order WHERE order_id = ?", Integer.class, timeoutOrder));

        // ---------- D. 支付超时扫描：pay_expire_at 改为 1 分钟前 → 已取消 + 释放时段 + 无退款/无会话；再发起支付 → 410 ORDER_PAY_EXPIRED ----------
        long payTimeoutOrder = createOrderOk(user.token(), productId, 1, s6, null);
        payOrderHttp(user.token(), payTimeoutOrder, 30000);
        j.update("UPDATE service_order SET pay_expire_at = ? WHERE id = ?", LocalDateTime.now(SHANGHAI).minusMinutes(1), payTimeoutOrder);
        int payScanned = orderService.scanPayTimeouts();
        assertTrue(payScanned >= 1, "支付超时扫描应至少关闭本单");
        Map<String, Object> payTimeoutRow = j.queryForMap("SELECT status, cancel_reason_code, cancel_reason FROM service_order WHERE id = ?", payTimeoutOrder);
        assertEquals("CANCELED", payTimeoutRow.get("status"));
        assertEquals("PAY_TIMEOUT", payTimeoutRow.get("cancel_reason_code"));
        Map<String, Object> s6After = j.queryForMap("SELECT status, order_id FROM schedule_slot WHERE id = ?", s6);
        assertEquals("AVAILABLE", s6After.get("status"));
        assertNull(s6After.get("order_id"));
        assertEquals("CANCELED", j.queryForObject("SELECT status FROM order_appointment WHERE order_id = ? AND seq = 1", String.class, payTimeoutOrder));
        assertEquals(0, j.queryForObject("SELECT COUNT(*) FROM refund_order WHERE order_id = ?", Integer.class, payTimeoutOrder));
        assertEquals(0, j.queryForObject("SELECT COUNT(*) FROM conversation WHERE order_id = ?", Integer.class, payTimeoutOrder));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'CONSULT_ORDER' AND entity_id = ? AND from_state = 'PENDING_PAY' AND to_state = 'CANCELED' AND reason = 'PAY_TIMEOUT'", Integer.class, payTimeoutOrder));
        HttpResponse<String> payExpired = send("POST", "/api/v1/app/orders/" + payTimeoutOrder + "/pay",
                body(Map.of("channel", "WECHAT")), user.token());
        assertEquals(410, payExpired.statusCode(), payExpired.body());
        assertEquals("ORDER_PAY_EXPIRED", JsonPath.read(payExpired.body(), "$.code"));

        // ---------- E. 关单后到账：支付超时关单后渠道成功回调到达 → ORDER_CLOSED_REFUND + 自动全额退款（PLATFORM） ----------
        long lateOrder = createOrderOk(user.token(), productId, 1, s7, null);
        String latePayNo = payOrderHttp(user.token(), lateOrder, 30000);
        j.update("UPDATE service_order SET pay_expire_at = ? WHERE id = ?", LocalDateTime.now(SHANGHAI).minusMinutes(1), lateOrder);
        assertTrue(orderService.scanPayTimeouts() >= 1);
        assertEquals("CANCELED", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, lateOrder));
        String lateTradeNo = "WX-IT-LATE-" + System.nanoTime();
        HttpResponse<String> lateCb = callbackHttp("wechat", callbackBody("WECHAT", latePayNo, lateTradeNo, "SUCCESS", 30000));
        assertEquals(200, lateCb.statusCode(), lateCb.body());
        assertEquals("SUCCESS", JsonPath.read(lateCb.body(), "$.data.code"));
        assertEquals("ORDER_CLOSED_REFUND", JsonPath.read(lateCb.body(), "$.data.result"));
        assertNotNull(JsonPath.read(lateCb.body(), "$.data.refund.refundNo"));
        Map<String, Object> lateRefund = j.queryForMap("SELECT * FROM refund_order WHERE order_id = ?", lateOrder);
        assertEquals("PLATFORM", lateRefund.get("responsibility"));
        assertEquals("PAID_AFTER_CLOSE", lateRefund.get("reason_code"));
        assertEquals("REFUNDED", lateRefund.get("status"));
        assertEquals("refund:" + lateOrder + ":PAID_AFTER_CLOSE", lateRefund.get("idempotency_key"));
        assertEquals("REFUNDED", j.queryForObject("SELECT refund_status FROM service_order WHERE id = ?", String.class, lateOrder));
        assertEquals("CANCELED", j.queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, lateOrder));
        assertEquals("SUCCESS", j.queryForObject("SELECT status FROM payment_record WHERE payment_no = ?", String.class, latePayNo));

        // 咨询师已取消 tab：拒单 / 确认超时 / 支付超时 / 关单后到账 4 单
        HttpResponse<String> counselorCanceled = send("GET", "/api/v1/app/orders?role=COUNSELOR&tab=CANCELED", null, counselor.token());
        assertEquals(200, counselorCanceled.statusCode(), counselorCanceled.body());
        assertEquals(4, ((Number) JsonPath.read(counselorCanceled.body(), "$.data.total")).intValue());
        List<Map<String, Object>> canceledItems = JsonPath.read(counselorCanceled.body(), "$.data.items");
        List<Long> canceledIds = canceledItems.stream().map(m -> ((Number) m.get("orderId")).longValue()).toList();
        assertTrue(canceledIds.containsAll(List.of(rejectOrder, timeoutOrder, payTimeoutOrder, lateOrder)));
    }
}