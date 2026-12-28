package com.ruoyi.zhishan.m3;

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
 * M3-IM 集成验收（TK-022 ~ TK-025；真实 MySQL + Redis + Flyway V1→V5 + Spring 全上下文 + 真实 HTTP）：
 * 售前私聊经 IM 接口收发与未读 → 订单会话 PENDING 拒发（CALL_OUTSIDE_SERVICE）→ 置 SERVING 后收发 / 幂等重发 / 列表详情 remainingSec /
 * 标记已读（message_read 只增不减）→ 撤回（原文保留 + recalled_at + state_transition_log 审计）→ 结束只读（SESSION_READ_ONLY）仍可查看 →
 * V5 结构断言（message.client_msg_id VARCHAR(128) + uq_message_client + message_read 唯一键）。
 * 运行：scripts/verify-l3.sh 或 ZHISHAN_S1_IT=true mvn -q -pl ruoyi-admin -am -Dtest=ImPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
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
class ImPersistenceIT {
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

    private long certifyCounselor(Session s, String name, String city, List<String> specialties) throws Exception {
        Map<String, Object> realPayload = new LinkedHashMap<>();
        realPayload.put("realName", "张三");
        realPayload.put("idNumber", validIdNumber());
        realPayload.put("idFrontUrl", "https://cdn.example.com/id-front.jpg");
        realPayload.put("idBackUrl", "https://cdn.example.com/id-back.jpg");
        HttpResponse<String> real = send("POST", "/api/v1/app/counselor/certifications",
                body(Map.of("type", "REAL_NAME", "payload", realPayload)), s.token());
        assertEquals(200, real.statusCode(), real.body());
        Map<String, Object> proPayload = new LinkedHashMap<>();
        proPayload.put("certName", "心理咨询师证书");
        proPayload.put("certNo", "CERT-2026-001");
        proPayload.put("certImages", List.of("https://cdn.example.com/c1.jpg", "https://cdn.example.com/c2.jpg"));
        HttpResponse<String> pro = send("POST", "/api/v1/app/counselor/certifications",
                body(Map.of("type", "COUNSELOR", "payload", proPayload)), s.token());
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

    private long createOnSaleProduct(Session counselor, String title, String mode, int priceCent, int duration) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("title", title);
        req.put("category", "情绪压力");
        req.put("description", "一对一文字心理咨询，聚焦情绪调节与压力管理。");
        req.put("modes", List.of(Map.of("mode", mode, "priceCent", priceCent)));
        req.put("durationOptions", List.of(duration));
        req.put("topicTags", List.of("情绪压力"));
        HttpResponse<String> created = send("POST", "/api/v1/app/counselor/products", body(req), counselor.token());
        assertEquals(200, created.statusCode(), created.body());
        long productId = ((Number) JsonPath.read(created.body(), "$.data.id")).longValue();
        HttpResponse<String> submitted = send("PATCH", "/api/v1/app/counselor/products",
                body(Map.of("id", productId, "action", "SUBMIT")), counselor.token());
        assertEquals(200, submitted.statusCode(), submitted.body());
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

    private HttpResponse<String> createOrderHttp(String userToken, long productId, long slotId) throws Exception {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("productId", productId);
        b.put("serviceMode", "TEXT");
        b.put("quantity", 1);
        b.put("appointmentSlotId", slotId);
        b.put("consultationPerson", "张三");
        b.put("questionDesc", "最近压力较大，希望得到专业疏导。");
        return send("POST", "/api/v1/app/consult-orders", body(b), userToken);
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

    private static Map<String, Object> textBody(String clientMsgId, String content) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("clientMsgId", clientMsgId);
        b.put("type", "TEXT");
        b.put("content", content);
        return b;
    }

    @Test
    void imOrderSessionFlowPersist_pendingReject_serving_send_idempotent_read_recall_readOnly() throws Exception {
        JdbcTemplate j = jdbc();
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE success = 1 AND version = '5'", Integer.class),
                "Flyway V5 迁移应已成功应用");
        // V5 结构断言：client_msg_id VARCHAR(128) + 唯一键 uq_message_client + message_read 唯一键
        Map<String, Object> col = j.queryForMap("SELECT DATA_TYPE, CHARACTER_MAXIMUM_LENGTH, IS_NULLABLE FROM information_schema.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'message' AND COLUMN_NAME = 'client_msg_id'");
        assertEquals("varchar", String.valueOf(col.get("DATA_TYPE")).toLowerCase(Locale.ROOT));
        assertEquals(128L, ((Number) col.get("CHARACTER_MAXIMUM_LENGTH")).longValue());
        assertEquals(1, j.queryForObject("SELECT COUNT(DISTINCT INDEX_NAME) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'message' AND INDEX_NAME = 'uq_message_client' AND NON_UNIQUE = 0", Integer.class));
        assertEquals(2, j.queryForObject("SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'message' AND INDEX_NAME = 'uq_message_client'", Integer.class), "uq_message_client 应为 (session_id, client_msg_id) 两列");
        assertEquals(2, j.queryForObject("SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'message_read' AND INDEX_NAME = 'uk_message_read_session_user' AND NON_UNIQUE = 0", Integer.class));

        Session user = loginNewUser(uniquePhone("134"));
        Session counselor = loginNewUser(uniquePhone("133"));
        long counselorId = certifyCounselor(counselor, "陆知微", "杭州", List.of("情绪压力"));
        long productId = createOnSaleProduct(counselor, "30分钟文字咨询", "TEXT", 10000, 30);
        LocalDate base = LocalDate.now(SHANGHAI).plusDays(3);
        addSlots(counselor, base, "09:00-10:00", "14:00-15:00");
        long slot = slotId(counselorId, base, 9);

        // 建单 → 支付 → 回调成功 → 咨询师确认（生成订单会话 PENDING）
        HttpResponse<String> created = createOrderHttp(user.token(), productId, slot);
        assertEquals(200, created.statusCode(), created.body());
        long orderId = ((Number) JsonPath.read(created.body(), "$.data.orderId")).longValue();
        HttpResponse<String> pay = send("POST", "/api/v1/app/orders/" + orderId + "/pay", body(Map.of("channel", "WECHAT")), user.token());
        assertEquals(200, pay.statusCode(), pay.body());
        String paymentNo = JsonPath.read(pay.body(), "$.data.paymentNo");
        HttpResponse<String> cb = send("POST", "/api/v1/payments/callback/wechat",
                body(callbackBody("WECHAT", paymentNo, "WX-IM-IT-" + System.nanoTime(), "SUCCESS", 10000)), null);
        assertEquals(200, cb.statusCode(), cb.body());
        HttpResponse<String> confirm = send("POST", "/api/v1/app/consult-orders/" + orderId + "/confirm", null, counselor.token());
        assertEquals(200, confirm.statusCode(), confirm.body());

        Map<String, Object> conv = j.queryForMap("SELECT * FROM conversation WHERE order_id = ? AND type = 'ORDER'", orderId);
        long sessionId = ((Number) conv.get("id")).longValue();
        assertEquals("PENDING", conv.get("status"));
        assertEquals(0, j.queryForObject("SELECT read_only + 0 FROM conversation WHERE id = ?", Integer.class, sessionId));
        assertEquals(user.userId(), ((Number) conv.get("user_id")).longValue());
        assertEquals(counselorId, ((Number) conv.get("counselor_id")).longValue());

        // 1) 服务未开始：发消息 → 409 CALL_OUTSIDE_SERVICE，不落库
        HttpResponse<String> early = send("POST", "/api/v1/app/sessions/" + sessionId + "/messages",
                body(textBody("it-im-early", "还没开始")), user.token());
        assertEquals(409, early.statusCode(), early.body());
        assertEquals("CALL_OUTSIDE_SERVICE", JsonPath.read(early.body(), "$.code"));
        assertEquals(0, j.queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ?", Integer.class, sessionId));

        // 2) 模拟服务开始（真实入口见 M4 ServingPersistenceIT：预约到点自动开始）：会话置 SERVING、started_at = 60 秒前、
        //    base_duration_sec = 30 分钟 × 60（与 ServiceTimerService.startIfDue 写入口径一致）
        LocalDateTime startedAt = LocalDateTime.now(SHANGHAI).minusSeconds(60);
        j.update("UPDATE conversation SET status = 'SERVING', started_at = ?, base_duration_sec = '1800', updated_at = ? WHERE id = ?", startedAt, startedAt, sessionId);

        // 用户发文本 seq=1 → 200 落库
        HttpResponse<String> m1 = send("POST", "/api/v1/app/sessions/" + sessionId + "/messages",
                body(textBody("it-im-1", "你好，我想聊聊最近的压力")), user.token());
        assertEquals(200, m1.statusCode(), m1.body());
        assertEquals(1, ((Number) JsonPath.read(m1.body(), "$.data.seq")).intValue());
        assertEquals(false, JsonPath.read(m1.body(), "$.data.duplicate"));
        long msgId = ((Number) JsonPath.read(m1.body(), "$.data.messageId")).longValue();
        Map<String, Object> row1 = j.queryForMap("SELECT * FROM message WHERE id = ?", msgId);
        assertEquals(sessionId, ((Number) row1.get("session_id")).longValue());
        assertEquals(user.userId(), ((Number) row1.get("sender_id")).longValue());
        assertEquals("USER", row1.get("sender_role"));
        assertEquals("TEXT", row1.get("type"));
        assertEquals("你好，我想聊聊最近的压力", row1.get("content"));
        assertEquals("it-im-1", row1.get("client_msg_id"));
        assertEquals(1, ((Number) row1.get("seq")).intValue());
        assertNull(row1.get("recalled_at"));

        // 同 clientMsgId 重发 → duplicate=true，不产生第二条
        HttpResponse<String> dup = send("POST", "/api/v1/app/sessions/" + sessionId + "/messages",
                body(textBody("it-im-1", "重发内容")), user.token());
        assertEquals(200, dup.statusCode(), dup.body());
        assertEquals(true, JsonPath.read(dup.body(), "$.data.duplicate"));
        assertEquals(msgId, ((Number) JsonPath.read(dup.body(), "$.data.messageId")).longValue());
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ? AND client_msg_id = 'it-im-1'", Integer.class, sessionId));

        // 咨询师回复 seq=2；图片消息存 JSON
        HttpResponse<String> m2 = send("POST", "/api/v1/app/sessions/" + sessionId + "/messages",
                body(Map.of("clientMsgId", "it-im-2", "type", "IMAGE",
                        "content", Map.of("urls", List.of("https://cdn.example.com/it-a.png", "https://cdn.example.com/it-b.png")))),
                counselor.token());
        assertEquals(200, m2.statusCode(), m2.body());
        assertEquals(2, ((Number) JsonPath.read(m2.body(), "$.data.seq")).intValue());
        assertEquals("COUNSELOR", JsonPath.read(m2.body(), "$.data.senderRole"));
        assertEquals("[图片]", JsonPath.read(m2.body(), "$.data.displayText"));
        Map<String, Object> row2 = j.queryForMap("SELECT * FROM message WHERE session_id = ? AND seq = 2", sessionId);
        assertTrue(String.valueOf(row2.get("content")).contains("it-a.png"));
        assertEquals(2, j.queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ?", Integer.class, sessionId));

        // 3) 会话详情：服务中、剩余时长 ≈ 30*60-60、对方昵称、输入可用
        HttpResponse<String> detail = send("GET", "/api/v1/app/sessions/" + sessionId, null, user.token());
        assertEquals(200, detail.statusCode(), detail.body());
        assertEquals("SERVING", JsonPath.read(detail.body(), "$.data.status"));
        assertEquals("服务中", JsonPath.read(detail.body(), "$.data.statusLabel"));
        assertEquals(false, JsonPath.read(detail.body(), "$.data.readOnly"));
        assertEquals("陆知微", JsonPath.read(detail.body(), "$.data.peer.name"));
        assertEquals("COUNSELOR", JsonPath.read(detail.body(), "$.data.peerRole"));
        assertEquals(true, JsonPath.read(detail.body(), "$.data.inputEnabled"));
        int remaining = ((Number) JsonPath.read(detail.body(), "$.data.remainingSec")).intValue();
        assertTrue(remaining > 30 * 60 - 120 && remaining <= 30 * 60 - 45, "remainingSec 应在 1680~1755 之间，实际 " + remaining);
        assertEquals(1, ((Number) JsonPath.read(detail.body(), "$.data.unread")).intValue());
        assertEquals(2, ((Number) JsonPath.read(detail.body(), "$.data.latestSeq")).intValue());
        assertEquals("30分钟文字咨询", JsonPath.read(detail.body(), "$.data.order.productTitle"));
        assertEquals("TEXT", JsonPath.read(detail.body(), "$.data.order.serviceMode"));

        // 4) 会话列表：type=ORDER 命中该会话，lastMessage 为图片摘要，未读 1
        HttpResponse<String> list = send("GET", "/api/v1/app/sessions?type=ORDER", null, user.token());
        assertEquals(200, list.statusCode(), list.body());
        List<Map<String, Object>> items = JsonPath.read(list.body(), "$.data.items");
        Map<String, Object> hit = items.stream().filter(i -> ((Number) i.get("sessionId")).longValue() == sessionId).findFirst().orElseThrow();
        assertEquals("ORDER", hit.get("type"));
        assertEquals(1, ((Number) hit.get("unread")).intValue());
        assertEquals("[图片]", ((Map<?, ?>) hit.get("lastMessage")).get("displayText"));
        assertTrue(((Number) JsonPath.read(list.body(), "$.data.unreadTotal")).intValue() >= 1);

        // 消息列表（咨询师侧）：seq 1,2 升序，total 2
        HttpResponse<String> msgs = send("GET", "/api/v1/app/sessions/" + sessionId + "/messages", null, counselor.token());
        assertEquals(200, msgs.statusCode(), msgs.body());
        assertEquals(2, ((Number) JsonPath.read(msgs.body(), "$.data.total")).intValue());
        assertEquals(1, ((Number) JsonPath.read(msgs.body(), "$.data.items[0].seq")).intValue());
        assertEquals("你好，我想聊聊最近的压力", JsonPath.read(msgs.body(), "$.data.items[0].displayText"));
        assertEquals(2, ((Number) JsonPath.read(msgs.body(), "$.data.items[1].seq")).intValue());

        // 5) 标记已读：message_read 落库；回退请求不改写更小值
        HttpResponse<String> read = send("POST", "/api/v1/app/sessions/" + sessionId + "/read", body(Map.of("lastSeq", 2)), user.token());
        assertEquals(200, read.statusCode(), read.body());
        assertEquals(2, ((Number) JsonPath.read(read.body(), "$.data.lastReadSeq")).intValue());
        assertEquals(0, ((Number) JsonPath.read(read.body(), "$.data.unread")).intValue());
        Map<String, Object> readRow = j.queryForMap("SELECT * FROM message_read WHERE session_id = ? AND user_id = ?", sessionId, user.userId());
        assertEquals(2, ((Number) readRow.get("last_read_seq")).intValue());
        assertNotNull(readRow.get("updated_at"));
        HttpResponse<String> back = send("POST", "/api/v1/app/sessions/" + sessionId + "/read", body(Map.of("lastSeq", 1)), user.token());
        assertEquals(200, back.statusCode(), back.body());
        assertEquals(2, ((Number) JsonPath.read(back.body(), "$.data.lastReadSeq")).intValue());
        assertEquals(2, j.queryForObject("SELECT last_read_seq FROM message_read WHERE session_id = ? AND user_id = ?", Integer.class, sessionId, user.userId()));
        HttpResponse<String> afterReadDetail = send("GET", "/api/v1/app/sessions/" + sessionId, null, user.token());
        assertEquals(0, ((Number) JsonPath.read(afterReadDetail.body(), "$.data.unread")).intValue());

        // 6) 撤回：2 分钟内可撤，原文保留、recalled_at 置位、state_transition_log 记审计、对外隐藏内容
        HttpResponse<String> recall = send("POST", "/api/v1/app/messages/" + msgId + "/recall", null, user.token());
        assertEquals(200, recall.statusCode(), recall.body());
        assertEquals(true, JsonPath.read(recall.body(), "$.data.recalled"));
        assertEquals("对方撤回了一条消息", JsonPath.read(recall.body(), "$.data.displayText"));
        Map<String, Object> recalled = j.queryForMap("SELECT content, recalled_at FROM message WHERE id = ?", msgId);
        assertEquals("你好，我想聊聊最近的压力", recalled.get("content"));
        assertNotNull(recalled.get("recalled_at"));
        Map<String, Object> log = j.queryForMap("SELECT * FROM state_transition_log WHERE entity_type = 'MESSAGE' AND entity_id = ? ORDER BY id DESC LIMIT 1", msgId);
        assertEquals("SENT", log.get("from_state"));
        assertEquals("RECALLED", log.get("to_state"));
        assertEquals(user.userId(), ((Number) log.get("actor_id")).longValue());
        assertEquals("USER", log.get("actor_role"));
        assertEquals("RECALL", log.get("reason"));
        HttpResponse<String> afterRecall = send("GET", "/api/v1/app/sessions/" + sessionId + "/messages", null, counselor.token());
        assertEquals(true, JsonPath.read(afterRecall.body(), "$.data.items[0].recalled"));
        assertNull(JsonPath.read(afterRecall.body(), "$.data.items[0].content"));
        assertEquals("对方撤回了一条消息", JsonPath.read(afterRecall.body(), "$.data.items[0].displayText"));
        // 对方撤回用户消息 → 403；再撤一次幂等 → 200
        HttpResponse<String> strangerRecall = send("POST", "/api/v1/app/messages/" + msgId + "/recall", null, counselor.token());
        assertEquals(403, strangerRecall.statusCode(), strangerRecall.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(strangerRecall.body(), "$.code"));
        assertEquals(200, send("POST", "/api/v1/app/messages/" + msgId + "/recall", null, user.token()).statusCode());
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'MESSAGE' AND entity_id = ?", Integer.class, msgId));

        // 7) 结束服务 → 只读：拒发 SESSION_READ_ONLY，消息仍可查看
        j.update("UPDATE conversation SET status = 'ENDED', read_only = 1, ended_at = ?, end_reason = 'USER_END' WHERE id = ?",
                LocalDateTime.now(SHANGHAI), sessionId);
        HttpResponse<String> ended = send("POST", "/api/v1/app/sessions/" + sessionId + "/messages",
                body(textBody("it-im-3", "结束后发送")), user.token());
        assertEquals(409, ended.statusCode(), ended.body());
        assertEquals("SESSION_READ_ONLY", JsonPath.read(ended.body(), "$.code"));
        assertEquals(2, j.queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ?", Integer.class, sessionId));
        HttpResponse<String> viewAfterEnd = send("GET", "/api/v1/app/sessions/" + sessionId + "/messages", null, user.token());
        assertEquals(200, viewAfterEnd.statusCode(), viewAfterEnd.body());
        HttpResponse<String> detailAfterEnd = send("GET", "/api/v1/app/sessions/" + sessionId, null, user.token());
        assertEquals(200, detailAfterEnd.statusCode(), detailAfterEnd.body());
        assertEquals(true, JsonPath.read(detailAfterEnd.body(), "$.data.readOnly"));
        assertEquals(0, ((Number) JsonPath.read(detailAfterEnd.body(), "$.data.remainingSec")).intValue());
        assertEquals(false, JsonPath.read(detailAfterEnd.body(), "$.data.inputEnabled"));
        // 非参与方（另一用户）看详情 → 404（TC-PERM-01）
        Session outsider = loginNewUser(uniquePhone("135"));
        HttpResponse<String> forbidden = send("GET", "/api/v1/app/sessions/" + sessionId, null, outsider.token());
        assertEquals(404, forbidden.statusCode(), forbidden.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(forbidden.body(), "$.code"));
    }

    @Test
    void presaleSessionSharedBetweenPresaleServiceAndImApi() throws Exception {
        Session user = loginNewUser(uniquePhone("136"));
        Session counselor = loginNewUser(uniquePhone("137"));
        long counselorId = certifyCounselor(counselor, "沈听澜", "杭州", List.of("情绪压力"));

        // API-PRESALE-01 建售前会话（conversation type=PRESALE status=OPEN）
        HttpResponse<String> opened = send("POST", "/api/v1/app/counselors/" + counselorId + "/presale-session", null, user.token());
        assertEquals(200, opened.statusCode(), opened.body());
        long conversationId = ((Number) JsonPath.read(opened.body(), "$.data.conversationId")).longValue();
        assertEquals(true, JsonPath.read(opened.body(), "$.data.created"));

        // 通过 IM 接口在售前会话发言（OPEN 不计时）：用户 seq=1、咨询师 seq=2
        HttpResponse<String> u1 = send("POST", "/api/v1/app/sessions/" + conversationId + "/messages",
                body(textBody("presale-it-1", "想先了解下咨询流程")), user.token());
        assertEquals(200, u1.statusCode(), u1.body());
        assertEquals(1, ((Number) JsonPath.read(u1.body(), "$.data.seq")).intValue());
        HttpResponse<String> c1 = send("POST", "/api/v1/app/sessions/" + conversationId + "/messages",
                body(textBody("presale-it-2", "您好，先做一次 30 分钟文字咨询即可")), counselor.token());
        assertEquals(200, c1.statusCode(), c1.body());
        assertEquals(2, ((Number) JsonPath.read(c1.body(), "$.data.seq")).intValue());

        assertEquals(2, jdbc().queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ?", Integer.class, conversationId));
        assertEquals(2, jdbc().queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ? AND client_msg_id IS NOT NULL", Integer.class, conversationId));

        // 会话列表：用户侧可见 PRESALE 会话，详情的 remainingSec 为 null、状态 OPEN、输入可用
        HttpResponse<String> list = send("GET", "/api/v1/app/sessions?type=PRESALE", null, user.token());
        assertEquals(200, list.statusCode(), list.body());
        List<Map<String, Object>> items = JsonPath.read(list.body(), "$.data.items");
        Map<String, Object> hit = items.stream().filter(i -> ((Number) i.get("sessionId")).longValue() == conversationId).findFirst().orElseThrow();
        assertEquals("PRESALE", hit.get("type"));
        assertEquals("OPEN", hit.get("status"));
        assertEquals(1, ((Number) hit.get("unread")).intValue());
        assertEquals("您好，先做一次 30 分钟文字咨询即可", ((Map<?, ?>) hit.get("lastMessage")).get("displayText"));
        HttpResponse<String> detail = send("GET", "/api/v1/app/sessions/" + conversationId, null, user.token());
        assertEquals(200, detail.statusCode(), detail.body());
        assertNull(JsonPath.read(detail.body(), "$.data.remainingSec"));
        assertEquals(true, JsonPath.read(detail.body(), "$.data.inputEnabled"));
        // 未读数通过列表再次确认随已读归零
        assertEquals(200, send("POST", "/api/v1/app/sessions/" + conversationId + "/read", body(Map.of("lastSeq", 2)), user.token()).statusCode());
        assertEquals(0, ((Number) JsonPath.read(send("GET", "/api/v1/app/sessions/" + conversationId, null, user.token()).body(), "$.data.unread")).intValue());
    }
}