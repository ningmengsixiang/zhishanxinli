package com.ruoyi.zhishan.m8;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.auth.MockSmsSender;
import com.ruoyi.zhishan.auth.SmsSender;
import com.ruoyi.zhishan.notify.MockNotifySmsGateway;
import com.ruoyi.zhishan.notify.MockPushGateway;
import com.ruoyi.zhishan.notify.NotificationService;
import com.ruoyi.zhishan.notify.NotifySmsGateway;
import com.ruoyi.zhishan.notify.OutboxEventRow;
import com.ruoyi.zhishan.notify.PushGateway;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * M8 通知中心集成验收（TK-038；真实 MySQL + Redis + Flyway V1→V10 + Spring 全上下文 + 真实 HTTP）：
 * Flyway V10 outbox_event / notification 索引 → 咨询师确认订单落站内通知 + CONSULT_CONFIRMED outbox 事件 →
 * dispatchPending 发送确认短信（仅此事件）+ 推送占位（MockPushGateway）→ outbox 状态 SENT →
 * GET /api/v1/app/notifications 分页（20/页，n:<offset>）/ 未读数 / markRead=true 当前页已读 / 用户与咨询师箱隔离。
 * 运行：scripts/verify-l3.sh 或 ZHISHAN_S1_IT=true mvn -q -pl ruoyi-admin -am -Dtest=NotifyPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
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
class NotifyPersistenceIT {
    private static final ObjectMapper JSON = new ObjectMapper();

    @LocalServerPort int port;
    @Autowired DataSource dataSource;
    @Autowired SmsSender smsSender;
    @Autowired NotificationService notificationService;
    @Autowired PushGateway pushGateway;
    @Autowired NotifySmsGateway notifySmsGateway;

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

    private static String uniquePhone(String prefix) {
        return prefix + String.format("%08d", System.nanoTime() % 100_000_000L);
    }

    private long insertCounselor(long userId, String name) {
        j().update("INSERT INTO counselor (user_id, name, work_status, account_status) VALUES (?, ?, 'ONLINE', 'ACTIVE')", userId, name);
        return j().queryForObject("SELECT id FROM counselor WHERE user_id = ?", Long.class, userId);
    }

    private long insertPendingConfirmOrder(long userId, long counselorId) {
        String no = "CO" + System.nanoTime();
        j().update("INSERT INTO service_order (order_no, type, user_id, counselor_id, status, paid_amount_cent, "
                        + "commission_rate_bp, refund_status, paid_at, created_at, updated_at) "
                        + "VALUES (?, 'CONSULT', ?, ?, 'PENDING_CONFIRM', 10000, 2000, 'NONE', NOW(3), NOW(3), NOW(3))",
                no, userId, counselorId);
        return j().queryForObject("SELECT id FROM service_order WHERE order_no = ?", Long.class, no);
    }

    @Test void notificationCenter_listReadConfirmSmsAndPushPlaceholderEndToEnd() throws Exception {
        // 1. Flyway V10 表/索引断言
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                + "AND table_name = 'outbox_event'", Integer.class));
        assertEquals("user_id,user_type,created_at,id", j().queryForObject(
                "SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index) FROM information_schema.statistics "
                        + "WHERE table_schema = DATABASE() AND table_name = 'notification' "
                        + "AND index_name = 'idx_notification_user_created'", String.class));

        Session user = loginNewUser(uniquePhone("138"));
        Session counselorUser = loginNewUser(uniquePhone("139"));
        long counselorId = insertCounselor(counselorUser.userId(), "通知测试咨询师");
        String userPhone = j().queryForObject("SELECT phone_cipher FROM `user` WHERE id = ?", String.class, user.userId());
        assertTrue(userPhone != null && userPhone.startsWith("v1:"));

        // 2. 咨询师确认接单（真实 HTTP）→ 站内通知 ORDER_CONFIRMED + outbox CONSULT_CONFIRMED
        long orderId = insertPendingConfirmOrder(user.userId(), counselorId);
        HttpResponse<String> confirm = send("POST", "/api/v1/app/consult-orders/" + orderId + "/confirm", null,
                counselorUser.token());
        assertEquals(200, confirm.statusCode(), confirm.body());
        String orderNo = JsonPath.read(confirm.body(), "$.data.orderNo");
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'USER' "
                + "AND type = 'ORDER_CONFIRMED' AND ref_type = 'CONSULT_ORDER' AND ref_id = ?", Integer.class,
                user.userId(), orderId));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM outbox_event WHERE event_type = 'CONSULT_CONFIRMED' "
                + "AND aggregate_type = 'CONSULT_ORDER' AND aggregate_id = ? AND status = 'PENDING'", Integer.class, orderId));
        Map<String, Object> evRow = j().queryForMap("SELECT id, event_id, payload FROM outbox_event "
                + "WHERE event_type = 'CONSULT_CONFIRMED' AND aggregate_id = ?", orderId);
        assertTrue(String.valueOf(evRow.get("event_id")).length() >= 32);
        assertTrue(String.valueOf(evRow.get("payload")).contains(orderNo));

        // 3. 分发：确认短信仅 CONSULT_CONFIRMED 且手机号解密成功；推送占位同步受理；outbox → SENT
        Map<String, Object> d = notificationService.dispatchPending(200);
        assertTrue(((Number) d.get("sent")).longValue() >= 1);
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM outbox_event WHERE aggregate_type = 'CONSULT_ORDER' "
                + "AND aggregate_id = ? AND status = 'SENT'", Integer.class, orderId));
        MockNotifySmsGateway sms = (MockNotifySmsGateway) notifySmsGateway;
        assertTrue(sms.sent().stream().anyMatch(n -> "CONSULT_CONFIRMED".equals(n.scene())
                && n.phone().startsWith("138") && n.content().contains(orderNo)));
        MockPushGateway push = (MockPushGateway) pushGateway;
        assertTrue(push.sent().stream().anyMatch(e -> "CONSULT_CONFIRMED".equals(e.getEventType())
                && Long.valueOf(orderId).equals(e.getAggregateId())));

        // 4. 追加 24 条用户站内通知（共 25 条）与 1 条同账号咨询师箱通知，验证分页/已读/隔离
        for (int i = 1; i <= 24; i++) {
            // 以订单确认通知的 created_at 为基准递增，避免 CI 与本地 MySQL/JVM 时区差异影响排序
            j().update("INSERT INTO notification (user_id, user_type, type, title, body, ref_type, ref_id, created_at) "
                    + "VALUES (?, 'USER', 'TEST_NOTICE', ?, ?, 'TEMP', ?, DATE_ADD((SELECT created_at FROM ("
                    + "SELECT created_at FROM notification WHERE user_id = ? AND user_type = 'USER' "
                    + "AND type = 'ORDER_CONFIRMED' AND ref_id = ?) base), INTERVAL ? SECOND))",
                    user.userId(), "测试通知" + i, "正文" + i, i, user.userId(), orderId, 100 + i);
        }
        j().update("INSERT INTO notification (user_id, user_type, type, title, body, ref_type, ref_id, created_at) "
                + "VALUES (?, 'COUNSELOR', 'COUNSELOR_NOTICE', '咨询师箱通知', '正文', 'TEMP', 1, NOW(3))", user.userId());
        assertEquals(25, j().queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'USER'",
                Integer.class, user.userId()));

        // 未带 userType 默认 USER；首屏 20 条、未读 25、nextCursor n:20
        HttpResponse<String> first = send("GET", "/api/v1/app/notifications", null, user.token());
        assertEquals(200, first.statusCode(), first.body());
        assertEquals("USER", JsonPath.read(first.body(), "$.data.userType"));
        assertEquals(25, ((Number) JsonPath.read(first.body(), "$.data.total")).intValue());
        assertEquals(25, ((Number) JsonPath.read(first.body(), "$.data.unreadTotal")).intValue());
        assertEquals(20, ((Number) JsonPath.read(first.body(), "$.data.pageSize")).intValue());
        assertEquals(true, JsonPath.read(first.body(), "$.data.hasMore"));
        assertEquals("n:20", JsonPath.read(first.body(), "$.data.nextCursor"));
        assertEquals(20, ((java.util.List<?>) JsonPath.read(first.body(), "$.data.items")).size());
        assertEquals("测试通知24", JsonPath.read(first.body(), "$.data.items[0].title"));
        assertEquals(false, JsonPath.read(first.body(), "$.data.items[0].read"));

        // 当前页已读：updatedCount=20，剩余未读 5
        HttpResponse<String> marked = send("GET", "/api/v1/app/notifications?markRead=true", null, user.token());
        assertEquals(200, marked.statusCode(), marked.body());
        assertEquals(20, ((Number) JsonPath.read(marked.body(), "$.data.updatedCount")).intValue());
        assertEquals(5, ((Number) JsonPath.read(marked.body(), "$.data.unreadTotal")).intValue());
        assertEquals(true, JsonPath.read(marked.body(), "$.data.items[0].read"));
        assertNotNull(JsonPath.read(marked.body(), "$.data.items[0].readAt"));

        // 第二页 5 条并全部已读 → unreadTotal=0；再读幂等 updatedCount=0
        HttpResponse<String> second = send("GET", "/api/v1/app/notifications?cursor=n:20&markRead=true", null, user.token());
        assertEquals(200, second.statusCode(), second.body());
        assertEquals(5, ((java.util.List<?>) JsonPath.read(second.body(), "$.data.items")).size());
        assertEquals(5, ((Number) JsonPath.read(second.body(), "$.data.updatedCount")).intValue());
        assertEquals(0, ((Number) JsonPath.read(second.body(), "$.data.unreadTotal")).intValue());
        assertEquals(false, JsonPath.read(second.body(), "$.data.hasMore"));
        HttpResponse<String> again = send("GET", "/api/v1/app/notifications?markRead=true", null, user.token());
        assertEquals(0, ((Number) JsonPath.read(again.body(), "$.data.updatedCount")).intValue());
        assertEquals(0, j().queryForObject("SELECT COUNT(*) FROM notification WHERE user_id = ? AND user_type = 'USER' "
                + "AND read_at IS NULL", Integer.class, user.userId()));

        // 咨询师箱不受用户箱已读影响
        HttpResponse<String> cbox = send("GET", "/api/v1/app/notifications?userType=COUNSELOR", null, user.token());
        assertEquals(200, cbox.statusCode(), cbox.body());
        assertEquals(1, ((Number) JsonPath.read(cbox.body(), "$.data.total")).intValue());
        assertEquals(1, ((Number) JsonPath.read(cbox.body(), "$.data.unreadTotal")).intValue());

        // 参数校验：非法 cursor / userType / markRead → 400 COMMON_PARAM_INVALID
        HttpResponse<String> badCursor = send("GET", "/api/v1/app/notifications?cursor=x:1", null, user.token());
        assertEquals(400, badCursor.statusCode(), badCursor.body());
        assertEquals("COMMON_PARAM_INVALID", JsonPath.read(badCursor.body(), "$.code"));
        HttpResponse<String> badType = send("GET", "/api/v1/app/notifications?userType=ADMIN", null, user.token());
        assertEquals(400, badType.statusCode(), badType.body());
        assertEquals("COMMON_PARAM_INVALID", JsonPath.read(badType.body(), "$.code"));
        HttpResponse<String> badMark = send("GET", "/api/v1/app/notifications?markRead=1", null, user.token());
        assertEquals(400, badMark.statusCode(), badMark.body());
        assertEquals("COMMON_PARAM_INVALID", JsonPath.read(badMark.body(), "$.code"));

        // 5. 5 类推送占位事件（支付成功/确认/新消息/来电/服务结束）均通过 outbox → MockPushGateway
        notificationService.publish(NotificationService.EVENT_PAYMENT_SUCCESS, "CONSULT_ORDER", orderId, "{\"orderId\":" + orderId + "}");
        notificationService.publish(NotificationService.EVENT_NEW_MESSAGE, "MESSAGE", 10L, "{\"messageId\":10}");
        notificationService.publish(NotificationService.EVENT_CALL_RINGING, "CALL_RECORD", 11L, "{\"callId\":11}");
        notificationService.publish(NotificationService.EVENT_SERVICE_ENDED, "CONSULT_ORDER", orderId, "{\"orderId\":" + orderId + "}");
        notificationService.dispatchPending(50);
        java.util.Set<String> pushed = push.sent().stream().map(OutboxEventRow::getEventType).collect(Collectors.toSet());
        assertTrue(pushed.containsAll(java.util.List.of("PAYMENT_SUCCESS", "CONSULT_CONFIRMED", "NEW_MESSAGE",
                "CALL_RINGING", "SERVICE_ENDED")), pushed.toString());
        // 确认短信只发 CONSULT_CONFIRMED（上述其他事件不会再产生短信；本用例订单的确认短信只发 1 次）
        assertEquals(1, sms.sent().stream().filter(n -> "CONSULT_CONFIRMED".equals(n.scene())
                && n.content().contains(orderNo)).count());
        assertTrue(sms.sent().stream().allMatch(n -> "CONSULT_CONFIRMED".equals(n.scene())));
        // PII 不出现在 outbox payload 中（payload 仅业务标识）
        String payloads = j().queryForList("SELECT payload FROM outbox_event", String.class).stream()
                .collect(Collectors.joining(" "));
        assertFalse(payloads.contains(Base64.getEncoder().encodeToString(userPhone.getBytes(StandardCharsets.UTF_8))));
    }
}
