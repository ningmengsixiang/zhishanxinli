package com.ruoyi.zhishan.nfr;

import static org.junit.jupiter.api.Assertions.*;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.auth.MockSmsSender;
import com.ruoyi.zhishan.auth.SmsSender;
import com.ruoyi.zhishan.catalog.CounselorProductService;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.counselor.CounselorAccountService;
import com.ruoyi.zhishan.counselor.CounselorCertificationService;
import com.ruoyi.zhishan.counselor.CounselorProfileService;
import com.ruoyi.zhishan.im.ImMessageService;
import com.ruoyi.zhishan.order.OrderService;
import com.ruoyi.zhishan.order.PaymentSigner;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

/**
 * TK-052 性能冒烟与安全自检（真实 MySQL + Redis + Flyway V1→V17 + Spring 全上下文 + 真实 HTTP）：
 * TC-PERM-01 越权 404 且不泄露敏感内容；日志无明文手机号/身份证号/消息内容；敏感信息脱敏响应；
 * 8.4 基线：并发下单 100 并发仅 1 单成功其余 409、同会话 10 并发消息不丢且 seq 不重复、订单详情/50 条消息列表/消息发送 P95 阈值。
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
class SecurityPerfIT {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    @LocalServerPort int port;
    @Autowired DataSource dataSource;
    @Autowired SmsSender smsSender;
    @Autowired CounselorCertificationService certService;
    @Autowired CounselorProfileService profileService;
    @Autowired CounselorAccountService accountService;
    @Autowired CounselorProductService productService;
    @Autowired PaymentSigner signer;
    @Autowired OrderService orderService;
    @Autowired ImMessageService imMessageService;

    private final HttpClient http = HttpClient.newHttpClient();
    private JdbcTemplate jdbc;

    private JdbcTemplate jdbc() {
        if (jdbc == null) jdbc = new JdbcTemplate(dataSource);
        return jdbc;
    }

    private static String body(Object value) {
        try { return JSON.writeValueAsString(value); } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private HttpResponse<String> send(String method, String path, String json, String bearer, Map<String, String> headers) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (json != null) b.header("Content-Type", "application/json");
        if (bearer != null) b.header("Authorization", "Bearer " + bearer);
        if (headers != null) headers.forEach(b::header);
        b.method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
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

    private static Map<String, Object> submitReq(String type, Map<String, Object> payload) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("type", type);
        req.put("payload", payload);
        return req;
    }

    private long certifyCounselor(Session s, String name, String city, List<String> specialties) throws Exception {
        Map<String, Object> real = new LinkedHashMap<>();
        real.put("realName", "张三");
        real.put("idNumber", validIdNumber());
        real.put("idFrontUrl", "https://cdn.example.com/id-front.jpg");
        real.put("idBackUrl", "https://cdn.example.com/id-back.jpg");
        Map<String, Object> pro = new LinkedHashMap<>();
        pro.put("certName", "心理咨询师证书");
        pro.put("certNo", "CERT-2026-001");
        pro.put("certImages", List.of("https://cdn.example.com/c1.jpg", "https://cdn.example.com/c2.jpg"));
        assertEquals(200, send("POST", "/api/v1/app/counselor/certifications", body(submitReq("REAL_NAME", real)), s.token()).statusCode());
        assertEquals(200, send("POST", "/api/v1/app/counselor/certifications", body(submitReq("COUNSELOR", pro)), s.token()).statusCode());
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
        profileService.save(new com.ruoyi.zhishan.common.auth.AuthContext(s.userId(), "USER", s.token()), specReq);
        accountService.updateBasics(counselorId, name, "https://cdn.example.com/avatar-" + counselorId + ".png", "专注心理咨询多年");
        accountService.updateWorkStatus(counselorId, "ONLINE", true, false, false);
        accountService.updateChatSettings(counselorId, true, true);
        j.update("UPDATE counselor SET city = ?, district = ?, rating = '4.9', service_count = '320', years_exp = '10年', audit_badge_year = '2021' WHERE id = ?", city, "西湖区", counselorId);
        return counselorId;
    }

    private long createOnSaleProduct(Session counselor, String title, String mode, int priceCent, int duration) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("title", title);
        req.put("category", "情绪压力");
        req.put("description", "一对一心理咨询，聚焦情绪调节与压力管理。");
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
        List<Map<String, Object>> slots = new ArrayList<>();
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
        return jdbc().queryForObject("SELECT id FROM schedule_slot WHERE counselor_id = ? AND date = ? AND start_at = ?", Long.class, counselorId, date.toString(), date.atTime(hour, 0));
    }

    private static Map<String, Object> orderBody(long productId, long slotId, String question) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("productId", productId);
        b.put("serviceMode", "VIDEO");
        b.put("quantity", 1);
        b.put("appointmentSlotId", slotId);
        b.put("consultationPerson", "张三");
        b.put("questionDesc", question);
        return b;
    }

    private static Map<String, Object> textBody(String clientMsgId, String content) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("clientMsgId", clientMsgId);
        b.put("type", "TEXT");
        b.put("content", content);
        return b;
    }

    private long createPaidConfirmedOrder(Session user, Session counselor, long productId, long slotId, int priceCent, String question) throws Exception {
        HttpResponse<String> created = send("POST", "/api/v1/app/consult-orders", body(orderBody(productId, slotId, question)), user.token());
        assertEquals(200, created.statusCode(), created.body());
        long orderId = ((Number) JsonPath.read(created.body(), "$.data.orderId")).longValue();
        HttpResponse<String> pay = send("POST", "/api/v1/app/orders/" + orderId + "/pay", body(Map.of("channel", "WECHAT")), user.token());
        assertEquals(200, pay.statusCode(), pay.body());
        String paymentNo = JsonPath.read(pay.body(), "$.data.paymentNo");
        String tradeNo = "WX-SELF-" + System.nanoTime();
        Map<String, Object> cb = new LinkedHashMap<>();
        cb.put("paymentNo", paymentNo);
        cb.put("channelTradeNo", tradeNo);
        cb.put("tradeState", "SUCCESS");
        cb.put("amountCent", priceCent);
        cb.put("sign", signer.sign("WECHAT", paymentNo, tradeNo, "SUCCESS", priceCent));
        assertEquals(200, send("POST", "/api/v1/payments/callback/wechat", body(cb), null).statusCode());
        HttpResponse<String> confirm = send("POST", "/api/v1/app/consult-orders/" + orderId + "/confirm", null, counselor.token());
        assertEquals(200, confirm.statusCode(), confirm.body());
        return orderId;
    }

    private static double p95(long[] nanos) {
        long[] a = nanos.clone();
        Arrays.sort(a);
        return a[(int) Math.ceil(a.length * 0.95) - 1] / 1_000_000.0;
    }

    @Test
    void tcPerm01AndPerfBaselineSelfCheck() throws Exception {
        Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        ListAppender<ILoggingEvent> logs = new ListAppender<>();
        logs.start();
        root.addAppender(logs);
        // 显式写入一条自检日志，确保日志捕获链路可用（不以业务路径是否恰好打印 INFO 为依赖）
        root.info("selfcheck-log-capture-ready");
        ExecutorService pool = Executors.newFixedThreadPool(128);
        try {
            JdbcTemplate j = jdbc();
            LocalDate base = LocalDate.now(SHANGHAI).plusDays(5);
            Session userA = loginNewUser(uniquePhone("135"));
            Session userB = loginNewUser(uniquePhone("136"));
            Session counselor = loginNewUser(uniquePhone("137"));
            String idNumber = validIdNumber();
            long counselorId = certifyCounselor(counselor, "顾清和", "杭州", List.of("情绪压力"));
            long productId = createOnSaleProduct(counselor, "50分钟视频心理咨询", "VIDEO", 30000, 50);
            addSlots(counselor, base, "09:00-10:00", "11:00-12:00");
            long slotA = slotId(counselorId, base, 9);
            String secretQuestion = "自检隐私问题描述-仅用户A可见-" + System.nanoTime();
            long orderA = createPaidConfirmedOrder(userA, counselor, productId, slotA, 30000, secretQuestion);
            long sessionA = j.queryForObject("SELECT id FROM conversation WHERE order_id = ? AND type = 'ORDER'", Long.class, orderA);
            j.update("UPDATE conversation SET status = 'SERVING', started_at = ?, base_duration_sec = '3000', updated_at = ? WHERE id = ?",
                    java.time.LocalDateTime.now(SHANGHAI).minusSeconds(10), java.time.LocalDateTime.now(SHANGHAI), sessionA);
            String secretMessage = "隐私会话消息-仅订单双方可见-" + System.nanoTime();
            HttpResponse<String> m = send("POST", "/api/v1/app/sessions/" + sessionA + "/messages", body(textBody("selfcheck-priv-1", secretMessage)), userA.token());
            assertEquals(200, m.statusCode(), m.body());
            // 用户A资料接口：手机号脱敏、无明文；第二咨询师建立无服务关系身份
            HttpResponse<String> me = send("GET", "/api/v1/app/users/me", null, userA.token());
            assertEquals(200, me.statusCode(), me.body());
            assertFalse(me.body().contains(userA.phone()), "资料响应不得含明文手机号");
            assertEquals(userA.phone().substring(0, 3) + "****" + userA.phone().substring(7), JsonPath.read(me.body(), "$.data.phoneMasked"));
            Session counselorB = loginNewUser(uniquePhone("138"));
            certifyCounselor(counselorB, "无关系咨询师", "杭州", List.of("亲子教育"));

            // TC-PERM-01：用户 B 访问用户 A 的订单/会话/消息 → 404 且不泄露手机号、问题描述、会话内容
            List<HttpResponse<String>> denied = List.of(
                    send("GET", "/api/v1/app/orders/" + orderA, null, userB.token()),
                    send("GET", "/api/v1/app/sessions/" + sessionA, null, userB.token()),
                    send("GET", "/api/v1/app/sessions/" + sessionA + "/messages", null, userB.token()),
                    send("POST", "/api/v1/app/sessions/" + sessionA + "/messages", body(textBody("intrude-1", "越权")), userB.token()),
                    send("GET", "/api/v1/app/orders/" + orderA, null, counselorB.token()),
                    send("GET", "/api/v1/app/sessions/" + sessionA, null, counselorB.token()),
                    send("GET", "/api/v1/app/sessions/" + sessionA + "/messages", null, counselorB.token()),
                    send("POST", "/api/v1/app/sessions/" + sessionA + "/messages", body(textBody("intrude-2", "越权")), counselorB.token()));
            for (HttpResponse<String> r : denied) {
                assertEquals(404, r.statusCode(), "越权必须 404: " + r.body());
                for (String secret : List.of(userA.phone(), secretQuestion, secretMessage)) {
                    assertFalse(r.body().contains(secret), "404 响应不得泄露敏感内容: " + secret);
                }
            }
            HttpResponse<String> listB = send("GET", "/api/v1/app/orders?role=USER", null, userB.token());
            assertEquals(200, listB.statusCode(), listB.body());
            assertFalse(listB.body().contains(secretQuestion), "订单列表不得出现他人订单");
            assertEquals(0, j.queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ? AND content LIKE '越权%'", Integer.class, sessionA));

            // 8.4 并发下单：同一时段 100 并发仅 1 单成功、其余 409 ORDER_SLOT_UNAVAILABLE，落库 1 单 1 预约
            long slotC = slotId(counselorId, base, 11);
            String runPrefix = "selfcheck-" + System.nanoTime() + "-";
            List<Long> userIds = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                String hash = runPrefix + i;
                j.update(con -> {
                    var ps = con.prepareStatement("INSERT INTO user (phone_hash, nickname, status, privacy_version) VALUES (?, ?, 'ACTIVE', '2026-12')", java.sql.Statement.RETURN_GENERATED_KEYS);
                    ps.setString(1, hash);
                    ps.setString(2, "并发用户" + hash.substring(hash.length() - 4));
                    return ps;
                }, new GeneratedKeyHolder());
            }
            // 按本轮唯一前缀查回 100 个 id，避免旧数据干扰
            userIds = j.queryForList("SELECT id FROM user WHERE phone_hash LIKE ?", Long.class, runPrefix + "%");
            assertEquals(100, userIds.size(), "并发测试用户准备失败");
            Map<String, Object> concBody = orderBody(productId, slotC, "并发下单同一时段测试");
            CountDownLatch ready = new CountDownLatch(100), go = new CountDownLatch(1);
            AtomicInteger ok = new AtomicInteger(), conflicts = new AtomicInteger(), other = new AtomicInteger();
            AtomicReference<String> lastOther = new AtomicReference<>("");
            List<java.util.concurrent.Future<?>> futures = new ArrayList<>();
            for (Long uid : userIds) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        go.await();
                        orderService.createOrder(uid, concBody, null);
                        ok.incrementAndGet();
                    } catch (ApiException e) {
                        if (e.httpStatus() == 409 && "ORDER_SLOT_UNAVAILABLE".equals(e.errorCode())) conflicts.incrementAndGet();
                        else { other.incrementAndGet(); lastOther.set(e.errorCode() + ":" + e.getMessage()); }
                    } catch (Throwable t) {
                        other.incrementAndGet();
                        lastOther.set(t.getClass().getSimpleName() + ":" + t.getMessage());
                    }
                }));
            }
            assertTrue(ready.await(20, TimeUnit.SECONDS));
            go.countDown();
            for (var f : futures) f.get(60, TimeUnit.SECONDS);
            assertEquals(1, ok.get(), "100 并发同一时段仅 1 单成功");
            assertEquals(99, conflicts.get(), "其余 99 必须 409 ORDER_SLOT_UNAVAILABLE，实际 other=" + other.get() + " " + lastOther.get());
            assertEquals(0, other.get(), "不得出现其它错误: " + lastOther.get());
            assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM service_order WHERE id = (SELECT order_id FROM schedule_slot WHERE id = ?)", Integer.class, slotC));
            assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM order_appointment WHERE slot_id = ?", Integer.class, slotC));

            // 8.4 并发消息：同会话 10 并发发送不丢消息、seq 无重复；50 条消息列表 P95≤500ms；发送到可见 P95≤1s
            CountDownLatch msgGo = new CountDownLatch(1);
            List<java.util.concurrent.Future<Integer>> msgFutures = new ArrayList<>();
            for (int i = 0; i < 10; i++) {
                final int idx = i;
                msgFutures.add(pool.submit(() -> {
                    msgGo.await();
                    Map<String, Object> res = imMessageService.send(userA.userId(), sessionA, textBody("selfcheck-conc-" + idx, "并发消息-" + idx + "-" + secretMessage), null);
                    return ((Number) res.get("seq")).intValue();
                }));
            }
            msgGo.countDown();
            java.util.Set<Integer> seqs = new java.util.HashSet<>();
            for (var f : msgFutures) seqs.add(f.get(30, TimeUnit.SECONDS));
            assertEquals(10, seqs.size(), "10 并发消息 seq 必须互不重复");
            assertEquals(10, j.queryForObject("SELECT COUNT(DISTINCT seq) FROM message WHERE session_id = ? AND client_msg_id LIKE 'selfcheck-conc-%'", Integer.class, sessionA));
            assertEquals(10, j.queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ? AND client_msg_id LIKE 'selfcheck-conc-%'", Integer.class, sessionA));
            for (int i = 0; i < 39; i++) {
                imMessageService.send(i % 2 == 0 ? userA.userId() : counselor.userId(), sessionA, textBody("selfcheck-perf-" + i, "性能基线消息-" + i), null);
            }
            assertEquals(50, j.queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ?", Integer.class, sessionA), "50 条消息样本准备");
            long[] detailNanos = new long[30];
            for (int i = 0; i < detailNanos.length; i++) {
                long t0 = System.nanoTime();
                HttpResponse<String> r = send("GET", "/api/v1/app/orders/" + orderA, null, userA.token());
                detailNanos[i] = System.nanoTime() - t0;
                assertEquals(200, r.statusCode(), r.body());
            }
            long[] listNanos = new long[30];
            for (int i = 0; i < listNanos.length; i++) {
                long t0 = System.nanoTime();
                HttpResponse<String> r = send("GET", "/api/v1/app/sessions/" + sessionA + "/messages?limit=50", null, userA.token());
                listNanos[i] = System.nanoTime() - t0;
                assertEquals(200, r.statusCode(), r.body());
                assertEquals(50, ((Number) JsonPath.read(r.body(), "$.data.total")).intValue(), "消息列表总数应为 50");
                assertEquals(50, ((Number) JsonPath.read(r.body(), "$.data.items.length()")).intValue(), "消息列表应返回 50 条");
            }
            long[] sendNanos = new long[10];
            for (int i = 0; i < sendNanos.length; i++) {
                long t0 = System.nanoTime();
                HttpResponse<String> r = send("POST", "/api/v1/app/sessions/" + sessionA + "/messages", body(textBody("selfcheck-send-" + i, "发送可见性-" + i)), userA.token());
                sendNanos[i] = System.nanoTime() - t0;
                assertEquals(200, r.statusCode(), r.body());
            }
            HttpResponse<String> newest = send("GET", "/api/v1/app/sessions/" + sessionA + "/messages", null, counselor.token());
            assertEquals(200, newest.statusCode(), newest.body());
            assertTrue(newest.body().contains("发送可见性-9"), "接收方应可见最新消息");

            // 日志脱敏：捕获本次全流程日志，不得出现明文手机号、身份证号、消息正文
            String allLogs = logs.list.stream().map(ILoggingEvent::getFormattedMessage).reduce("", (a, b) -> a + "\n" + b);
            assertTrue(logs.list.size() > 0, "日志捕获器应捕获到事件");
            for (String sensitive : List.of(userA.phone(), userB.phone(), counselor.phone(), counselorB.phone(), idNumber, secretQuestion, secretMessage, "并发消息-0")) {
                assertFalse(allLogs.contains(sensitive), "日志不得出现敏感明文: " + sensitive);
            }
            double detailP95 = p95(detailNanos), listP95 = p95(listNanos), sendP95 = p95(sendNanos);
            System.out.printf(Locale.ROOT, "SELFCHECK_PERF orderDetailP95=%.2fms messageList50P95=%.2fms messageSendP95=%.2fms concurrentOrder ok=%d conflict=%d; concurrentMsg=10 uniqueSeq=10; logEvents=%d%n",
                    detailP95, listP95, sendP95, ok.get(), conflicts.get(), logs.list.size());
            assertTrue(detailP95 <= 300.0, "订单详情 P95=" + detailP95);
            assertTrue(listP95 <= 500.0, "50 条消息列表 P95=" + listP95);
            assertTrue(sendP95 <= 1000.0, "消息发送到可见 P95=" + sendP95);
        } finally {
            root.detachAppender(logs);
            pool.shutdownNow();
        }
    }
}
