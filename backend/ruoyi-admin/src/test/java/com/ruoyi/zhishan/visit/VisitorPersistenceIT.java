package com.ruoyi.zhishan.visit;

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
 * TK-054 来访管理集成验收（API-COUNSELOR-16 / TC-095；真实 MySQL + Redis + Flyway V1→V20 + Spring 全上下文 + 真实 HTTP）：
 * 两位来访者其中一位仅有未支付订单（无服务关系）→ 列表仅展示有服务关系来访者 → 卡片含昵称/总订单数/业务类型标签/履约进度/距上次服务/快捷标签 →
 * 按履约进度、距上次服务、快捷标签、关键词筛选与排序 → 来访主页订单历史/咨询记录/评价（仅当前咨询师订单，截断 50）→
 * 非咨询师 403 → 无服务关系来访者主页 404 不泄露 → 非法参数 400 → 响应不含手机号 PII。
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
class VisitorPersistenceIT {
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

    private long insertCounselor(long userId, String name) {
        KeyHolder kh = new GeneratedKeyHolder();
        j().update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO counselor (user_id, name, gender, city, work_status, account_status, switch_consult, switch_listen, switch_dispatch, presale_enabled, message_notify) "
                            + "VALUES (?, ?, 'MALE', '济宁', 'ONLINE', 'APPROVED', 'ON', 'ON', 'ON', 'OFF', 'true')", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, userId);
            ps.setString(2, name);
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    private void updateVisitorProfile(long userId, String nickname, String gender, String city, String ageRange) {
        j().update("UPDATE `user` SET nickname=?, gender=?, city=?, age_range=? WHERE id=?", nickname, gender, city, ageRange, userId);
    }

    private long insertOrder(String orderNo, long userId, long counselorId, String type, String mode, String status,
                             long paidCent, String refundStatus, LocalDateTime createdAt, LocalDateTime paidAt, LocalDateTime completedAt) {
        KeyHolder kh = new GeneratedKeyHolder();
        j().update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO service_order (order_no, type, user_id, counselor_id, service_mode, status, refund_status, unit_price_cent, total_amount_cent, discount_cent, paid_amount_cent, commission_rate_bp, counselor_income_cent, created_at, paid_at, completed_at, updated_at, version) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?, 1000, 0, ?, ?, ?, ?, 0)", Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, orderNo); ps.setString(2, type); ps.setLong(3, userId); ps.setLong(4, counselorId);
            ps.setString(5, mode); ps.setString(6, status); ps.setString(7, refundStatus);
            ps.setLong(8, paidCent); ps.setLong(9, paidCent); ps.setLong(10, paidCent);
            ps.setTimestamp(11, createdAt == null ? null : Timestamp.valueOf(createdAt));
            ps.setTimestamp(12, paidAt == null ? null : Timestamp.valueOf(paidAt));
            ps.setTimestamp(13, completedAt == null ? null : Timestamp.valueOf(completedAt));
            ps.setTimestamp(14, Timestamp.valueOf(completedAt != null ? completedAt : (paidAt != null ? paidAt : createdAt)));
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    @Test void tc095_visitorListDetailAndRelationGuardEndToEnd() throws Exception {
        String suffix = String.valueOf(System.nanoTime() % 1_000_000);
        String phoneC = uniquePhone("139");
        String phoneA = uniquePhone("137");
        String phoneB = uniquePhone("136");
        String phoneOther = uniquePhone("135");
        Session c = loginNewUser(phoneC);
        Session a = loginNewUser(phoneA);
        Session b = loginNewUser(phoneB);
        Session other = loginNewUser(phoneOther);
        long counselorId = insertCounselor(c.userId(), "来访测试咨询师" + suffix);
        long otherCounselorId = insertCounselor(other.userId(), "其他咨询师" + suffix);
        Integer userCount = j().queryForObject("SELECT COUNT(*) FROM `user` WHERE id IN (?,?,?,?)", Integer.class, c.userId(), a.userId(), b.userId(), other.userId());
        assertEquals(4, userCount);
        // 清理兜底：即使断言失败也删除本轮造数，保持干净库计数
        long[] orderIds = new long[0];
        long evalId = 0;
        long recordId = 0;
        try {
            updateVisitorProfile(a.userId(), "小夏" + suffix, "FEMALE", "济宁", "AGE_26_35");
            updateVisitorProfile(b.userId(), "阿川" + suffix, "MALE", "临沂", "AGE_18_25");
            // 来访者 A：有服务关系（已完成一单 + 待服务一单）；另有一单属于其他咨询师（不得计入/展示）
            LocalDateTime nowSh = LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
            LocalDateTime doneAt = nowSh.minusDays(8);
            LocalDateTime pendingPaidAt = nowSh.minusDays(2);
            long aOrderDone = insertOrder("V" + suffix + "-A1", a.userId(), counselorId, "CONSULT", "VIDEO", "COMPLETED",
                    50000, "NONE", doneAt.minusDays(2), doneAt.minusDays(1), doneAt);
            long aOrderPending = insertOrder("V" + suffix + "-A2", a.userId(), counselorId, "LISTENING", "VOICE", "PENDING_SERVE",
                    9900, "NONE", pendingPaidAt.minusHours(1), pendingPaidAt, null);
            long aOrderOther = insertOrder("V" + suffix + "-A3", a.userId(), otherCounselorId, "CONSULT", "TEXT", "COMPLETED",
                    30000, "NONE", LocalDateTime.of(2026, 12, 22, 9, 0), LocalDateTime.of(2026, 12, 22, 9, 5), LocalDateTime.of(2026, 12, 23, 10, 0));
            // 来访者 B：只有未支付即取消订单 → 不形成服务关系，不得出现在列表/主页
            long bOrderUnpaid = insertOrder("V" + suffix + "-B1", b.userId(), counselorId, "CONSULT", "TEXT", "CANCELED",
                    0, null, LocalDateTime.of(2026, 12, 27, 9, 0), null, null);
            // 来访者 A 的咨询记录与评价（挂在已完成订单）
            LocalDateTime submitted = LocalDateTime.of(2026, 12, 20, 10, 5);
            KeyHolder rkh = new GeneratedKeyHolder();
            j().update(con -> {
                PreparedStatement ps = con.prepareStatement("INSERT INTO counseling_record (order_id, counselor_id, payload, submitted_at) VALUES (?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS);
                ps.setLong(1, aOrderDone); ps.setLong(2, counselorId); ps.setString(3, "{\"summary\":\"来访记录\"}"); ps.setTimestamp(4, Timestamp.valueOf(submitted));
                return ps;
            }, rkh);
            recordId = rkh.getKey().longValue();
            KeyHolder ekh = new GeneratedKeyHolder();
            j().update(con -> {
                PreparedStatement ps = con.prepareStatement("INSERT INTO evaluation (order_id, user_id, counselor_id, rating, tags, content, anonymous, created_at) VALUES (?, ?, ?, 5, ?, ?, 0, ?)", Statement.RETURN_GENERATED_KEYS);
                ps.setLong(1, aOrderDone); ps.setLong(2, a.userId()); ps.setLong(3, counselorId);
                ps.setString(4, "[\"专业耐心\",\"思路清晰\"]"); ps.setString(5, "很有帮助");
                ps.setTimestamp(6, Timestamp.valueOf(LocalDateTime.of(2026, 12, 20, 11, 0)));
                return ps;
            }, ekh);
            evalId = ekh.getKey().longValue();
            orderIds = new long[]{aOrderDone, aOrderPending, aOrderOther, bOrderUnpaid};

            // 1) 列表：仅展示有服务关系来访者 A（B 只有未支付取消单，被排除；其他咨询师订单不计入）
            HttpResponse<String> listRes = send("GET", "/api/v1/app/counselor/visitors", null, c.token());
            assertEquals(200, listRes.statusCode(), listRes.body());
            assertEquals(1, ((Number) JsonPath.read(listRes.body(), "$.data.total")).intValue());
            assertEquals(20, ((Number) JsonPath.read(listRes.body(), "$.data.pageSize")).intValue());
            assertEquals(a.userId(), ((Number) JsonPath.read(listRes.body(), "$.data.items[0].visitorId")).longValue());
            assertEquals("小夏" + suffix, JsonPath.read(listRes.body(), "$.data.items[0].nickname"));
            assertEquals(2, ((Number) JsonPath.read(listRes.body(), "$.data.items[0].totalOrders")).intValue());
            assertEquals(List.of("CONSULT", "LISTENING"), JsonPath.read(listRes.body(), "$.data.items[0].bizTypes"));
            assertEquals(List.of("心理咨询", "在线倾听"), JsonPath.read(listRes.body(), "$.data.items[0].bizTypeLabels"));
            assertEquals("PENDING_SERVICE", JsonPath.read(listRes.body(), "$.data.items[0].progress"));
            assertEquals("待服务", JsonPath.read(listRes.body(), "$.data.items[0].progressLabel"));
            assertEquals(8, ((Number) JsonPath.read(listRes.body(), "$.data.items[0].lastServiceDays")).intValue());
            assertEquals("8天前", JsonPath.read(listRes.body(), "$.data.items[0].lastServiceLabel"));
            List<String> tags = JsonPath.read(listRes.body(), "$.data.items[0].quickTags[*].key");
            assertTrue(tags.contains("PENDING_SERVICE") && tags.contains("REPEAT_VISITOR") && tags.contains("RECENT_SERVICE"), tags.toString());
            assertFalse(tags.contains("NEW_VISITOR"));
            // 响应不得泄露手机号
            assertFalse(listRes.body().contains(phoneA) || listRes.body().contains(phoneB) || listRes.body().contains(phoneC), "列表响应不得含手机号");
            // quickTags 计数：全部 1，待服务 1，复购 1，近30天服务 1
            assertEquals(1, ((Number) JsonPath.read(listRes.body(), "$.data.quickTags[0].count")).intValue());
            assertEquals("ALL", JsonPath.read(listRes.body(), "$.data.quickTags[0].key"));
            Map<String, Integer> qt = new LinkedHashMap<>();
            List<Map<String, Object>> qts = JsonPath.read(listRes.body(), "$.data.quickTags");
            for (Map<String, Object> q : qts) qt.put((String) q.get("key"), ((Number) q.get("count")).intValue());
            assertEquals(0, qt.get("IN_SERVICE"));
            assertEquals(1, qt.get("PENDING_SERVICE"));
            assertEquals(1, qt.get("REPEAT_VISITOR"));
            assertEquals(0, qt.get("NEW_VISITOR"));
            assertEquals(1, qt.get("RECENT_SERVICE"));

            // 2) 筛选：履约进度 / 距上一次服务 / 快捷标签 / 关键词（命中与不命中）
            assertEquals(1, ((Number) JsonPath.read(send("GET", "/api/v1/app/counselor/visitors?progress=PENDING_SERVICE", null, c.token()).body(), "$.data.total")).intValue());
            assertEquals(0, ((Number) JsonPath.read(send("GET", "/api/v1/app/counselor/visitors?progress=COMPLETED", null, c.token()).body(), "$.data.total")).intValue());
            assertEquals(1, ((Number) JsonPath.read(send("GET", "/api/v1/app/counselor/visitors?lastService=30D", null, c.token()).body(), "$.data.total")).intValue());
            assertEquals(0, ((Number) JsonPath.read(send("GET", "/api/v1/app/counselor/visitors?lastService=NEVER", null, c.token()).body(), "$.data.total")).intValue());
            assertEquals(1, ((Number) JsonPath.read(send("GET", "/api/v1/app/counselor/visitors?tag=RECENT_SERVICE", null, c.token()).body(), "$.data.total")).intValue());
            assertEquals(0, ((Number) JsonPath.read(send("GET", "/api/v1/app/counselor/visitors?tag=NEW_VISITOR", null, c.token()).body(), "$.data.total")).intValue());
            assertEquals(1, ((Number) JsonPath.read(send("GET", "/api/v1/app/counselor/visitors?keyword=" + java.net.URLEncoder.encode("小夏" + suffix, StandardCharsets.UTF_8), null, c.token()).body(), "$.data.total")).intValue());
            assertEquals(1, ((Number) JsonPath.read(send("GET", "/api/v1/app/counselor/visitors?keyword=" + a.userId(), null, c.token()).body(), "$.data.total")).intValue());
            assertEquals(0, ((Number) JsonPath.read(send("GET", "/api/v1/app/counselor/visitors?keyword=" + java.net.URLEncoder.encode("阿川" + suffix, StandardCharsets.UTF_8), null, c.token()).body(), "$.data.total")).intValue());
            HttpResponse<String> badCursor = send("GET", "/api/v1/app/counselor/visitors?cursor=bad", null, c.token());
            assertEquals(400, badCursor.statusCode(), badCursor.body());
            assertEquals("COMMON_PARAM_INVALID", JsonPath.read(badCursor.body(), "$.code"));
            assertEquals(400, send("GET", "/api/v1/app/counselor/visitors?progress=BAD", null, c.token()).statusCode());
            assertEquals(400, send("GET", "/api/v1/app/counselor/visitors?visitorId=abc", null, c.token()).statusCode());

            // 3) 来访主页（visitorId 与 userId 别名等价）：资料/统计/进度/订单历史/咨询记录/评价
            HttpResponse<String> detailRes = send("GET", "/api/v1/app/counselor/visitors?visitorId=" + a.userId(), null, c.token());
            assertEquals(200, detailRes.statusCode(), detailRes.body());
            assertEquals(a.userId(), ((Number) JsonPath.read(detailRes.body(), "$.data.visitorId")).longValue());
            assertEquals("小夏" + suffix, JsonPath.read(detailRes.body(), "$.data.profile.nickname"));
            assertEquals("FEMALE", JsonPath.read(detailRes.body(), "$.data.profile.gender"));
            assertEquals("济宁", JsonPath.read(detailRes.body(), "$.data.profile.city"));
            assertEquals("AGE_26_35", JsonPath.read(detailRes.body(), "$.data.profile.ageRange"));
            assertEquals(2, ((Number) JsonPath.read(detailRes.body(), "$.data.stats.totalOrders")).intValue());
            assertEquals(1, ((Number) JsonPath.read(detailRes.body(), "$.data.stats.consultOrders")).intValue());
            assertEquals(1, ((Number) JsonPath.read(detailRes.body(), "$.data.stats.listeningOrders")).intValue());
            assertEquals(1, ((Number) JsonPath.read(detailRes.body(), "$.data.stats.completedOrders")).intValue());
            assertEquals(1, ((Number) JsonPath.read(detailRes.body(), "$.data.stats.pendingOrders")).intValue());
            assertEquals(59900, ((Number) JsonPath.read(detailRes.body(), "$.data.stats.totalPaidCent")).intValue());
            assertEquals("PENDING_SERVICE", JsonPath.read(detailRes.body(), "$.data.progress"));
            // 订单历史：仅当前咨询师与 A 的 2 单；不含其他咨询师订单，也不含 B 的未支付单
            assertEquals(2, ((List<?>) JsonPath.read(detailRes.body(), "$.data.orders")).size());
            List<Number> orderIdsInDetail = JsonPath.read(detailRes.body(), "$.data.orders[*].orderId");
            List<Long> ids = orderIdsInDetail.stream().map(Number::longValue).toList();
            assertTrue(ids.contains(aOrderDone) && ids.contains(aOrderPending));
            assertFalse(ids.contains(aOrderOther));
            assertFalse(ids.contains(bOrderUnpaid));
            assertEquals("待服务", JsonPath.read(detailRes.body(), "$.data.orders[0].statusLabel"));
            assertEquals("已完成", JsonPath.read(detailRes.body(), "$.data.orders[1].statusLabel"));
            assertEquals("语音", JsonPath.read(detailRes.body(), "$.data.orders[0].serviceModeLabel"));
            assertEquals("视频", JsonPath.read(detailRes.body(), "$.data.orders[1].serviceModeLabel"));
            assertEquals(1, ((List<?>) JsonPath.read(detailRes.body(), "$.data.records")).size());
            assertEquals(recordId, ((Number) JsonPath.read(detailRes.body(), "$.data.records[0].recordId")).longValue());
            assertEquals(1, ((List<?>) JsonPath.read(detailRes.body(), "$.data.evaluations")).size());
            assertEquals(evalId, ((Number) JsonPath.read(detailRes.body(), "$.data.evaluations[0].evaluationId")).longValue());
            assertEquals(List.of("专业耐心", "思路清晰"), JsonPath.read(detailRes.body(), "$.data.evaluations[0].tags"));
            assertEquals(Boolean.FALSE, JsonPath.read(detailRes.body(), "$.data.evaluations[0].anonymous"));
            assertNotNull(JsonPath.read(detailRes.body(), "$.data.generatedAt"));
            assertFalse(detailRes.body().contains(phoneA), "主页响应不得含手机号");
            // userId 别名同样可打开主页
            HttpResponse<String> alias = send("GET", "/api/v1/app/counselor/visitors?userId=" + a.userId(), null, c.token());
            assertEquals(200, alias.statusCode(), alias.body());
            assertEquals(a.userId(), ((Number) JsonPath.read(alias.body(), "$.data.visitorId")).longValue());

            // 4) 越权与身份：无服务关系来访者主页 404（隐藏，不泄露对象存在）；非咨询师 403
            HttpResponse<String> unrelated = send("GET", "/api/v1/app/counselor/visitors?visitorId=" + b.userId(), null, c.token());
            assertEquals(404, unrelated.statusCode(), unrelated.body());
            assertEquals("AUTH_FORBIDDEN", JsonPath.read(unrelated.body(), "$.code"));
            assertEquals("资源不存在", JsonPath.read(unrelated.body(), "$.msg"));
            assertFalse(unrelated.body().contains("阿川" + suffix) || unrelated.body().contains(phoneB), "404 不得泄露来访者信息");
            HttpResponse<String> nonCounselor = send("GET", "/api/v1/app/counselor/visitors", null, a.token());
            assertEquals(403, nonCounselor.statusCode(), nonCounselor.body());
            assertEquals("AUTH_FORBIDDEN", JsonPath.read(nonCounselor.body(), "$.code"));
            // 未登录：鉴权过滤器拒绝（403）
            assertEquals(403, send("GET", "/api/v1/app/counselor/visitors", null, null).statusCode());
            // 其他咨询师只看到自己的来访者（A 的其他咨询师订单构成与该咨询师的服务关系）
            HttpResponse<String> otherList = send("GET", "/api/v1/app/counselor/visitors", null, other.token());
            assertEquals(200, otherList.statusCode(), otherList.body());
            assertEquals(1, ((Number) JsonPath.read(otherList.body(), "$.data.total")).intValue());
            assertEquals(a.userId(), ((Number) JsonPath.read(otherList.body(), "$.data.items[0].visitorId")).longValue());
            assertEquals(1, ((Number) JsonPath.read(otherList.body(), "$.data.items[0].totalOrders")).intValue());
            assertEquals("COMPLETED", JsonPath.read(otherList.body(), "$.data.items[0].progress"));
            assertTrue(((List<String>) JsonPath.read(otherList.body(), "$.data.items[0].quickTags[*].key")).contains("RECENT_SERVICE"));
        } finally {
            if (evalId > 0) j().update("DELETE FROM evaluation WHERE id = ?", evalId);
            if (recordId > 0) j().update("DELETE FROM counseling_record WHERE id = ?", recordId);
            for (long oid : orderIds) j().update("DELETE FROM service_order WHERE id = ?", oid);
            j().update("DELETE FROM service_order WHERE counselor_id IN (?, ?)", counselorId, otherCounselorId);
            j().update("DELETE FROM counseling_record WHERE counselor_id IN (?, ?)", counselorId, otherCounselorId);
            j().update("DELETE FROM evaluation WHERE counselor_id IN (?, ?)", counselorId, otherCounselorId);
            j().update("DELETE FROM counselor WHERE id IN (?, ?)", counselorId, otherCounselorId);
            for (long uid : new long[]{c.userId(), a.userId(), b.userId(), other.userId()}) {
                j().update("DELETE FROM user_login_log WHERE user_id = ?", uid);
                j().update("DELETE FROM consent_record WHERE user_id = ?", uid);
                j().update("DELETE FROM `user` WHERE id = ?", uid);
            }
        }
    }
}
