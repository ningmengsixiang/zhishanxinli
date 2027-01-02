package com.ruoyi.zhishan.s3;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.auth.MockSmsSender;
import com.ruoyi.zhishan.auth.SmsCodeService;
import com.ruoyi.zhishan.auth.SmsSender;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.counselor.CounselorCertificationService;
import com.ruoyi.zhishan.counselor.CounselorProfileService;
import java.lang.reflect.Field;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * S3 账号与咨询师集成验收（TK-007/008/009/010；真实 MySQL + Redis + Flyway V1→V2 + Spring 全上下文 + 真实 HTTP）：
 * 资料读写落库 → 未完成订单拦截注销 → 注销成功（会话失效 / 手机号不可再登录 / 注销日志）→
 * 咨询师懒建档 → 工作状态三开关与聊天设置落库 → 认证提交 / 审核通过 → 工作台接单态 → 执业档案同步 →
 * 相册增删改封面排序落库 → 工作台待办与今日预计收益（service_order 真实汇总）。
 * 运行：scripts/verify-l3.sh 或 ZHISHAN_S1_IT=true mvn -q -pl ruoyi-admin -am -Dtest=S3PersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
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
        "spring.quartz.auto-startup=false"
})
class S3PersistenceIT {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    @LocalServerPort int port;
    @Autowired DataSource dataSource;
    @Autowired SmsSender smsSender;
    @Autowired SmsCodeService smsCodeService;
    @Autowired CounselorCertificationService certService;
    @Autowired CounselorProfileService profileService;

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

    private HttpResponse<String> send(String method, String path, String json, String bearer) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (json != null) b.header("Content-Type", "application/json");
        if (bearer != null) b.header("Authorization", "Bearer " + bearer);
        b.method(method, json == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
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

    private void clearSmsCooldown() throws Exception {
        Field f = SmsCodeService.class.getDeclaredField("entries");
        f.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, ?> entries = (Map<String, ?>) f.get(smsCodeService);
        entries.clear();
    }

    @Test
    void tc005_tc006_userProfileAndCancelPersistAndRevokeSession() throws Exception {
        String phone = uniquePhone("138");
        Session s = loginNewUser(phone);
        JdbcTemplate j = jdbc();

        // 1) 资料读取：手机号脱敏自 phone_cipher 解密
        HttpResponse<String> me = send("GET", "/api/v1/app/users/me", null, s.token());
        assertEquals(200, me.statusCode(), me.body());
        assertEquals("用户" + phone.substring(7), JsonPath.read(me.body(), "$.data.nickname"));
        assertEquals(phone.substring(0, 3) + "****" + phone.substring(7), JsonPath.read(me.body(), "$.data.phoneMasked"));
        assertEquals("ACTIVE", JsonPath.read(me.body(), "$.data.status"));

        // 2) 修改资料落库（user 表 5 列）
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("nickname", "猛爷");
        patch.put("avatar", "https://cdn.example.com/avatar.png");
        patch.put("gender", "MALE");
        patch.put("ageRange", "AGE_26_35");
        patch.put("city", "济宁");
        HttpResponse<String> updated = send("PATCH", "/api/v1/app/users/me", body(patch), s.token());
        assertEquals(200, updated.statusCode(), updated.body());
        assertEquals("猛爷", JsonPath.read(updated.body(), "$.data.nickname"));
        Map<String, Object> userRow = j.queryForMap(
                "SELECT nickname, avatar, gender, age_range, city, phone_hash, status FROM `user` WHERE id = ?", s.userId());
        assertEquals("猛爷", userRow.get("nickname"));
        assertEquals("https://cdn.example.com/avatar.png", userRow.get("avatar"));
        assertEquals("MALE", userRow.get("gender"));
        assertEquals("AGE_26_35", userRow.get("age_range"));
        assertEquals("济宁", userRow.get("city"));
        String phoneHashBefore = String.valueOf(userRow.get("phone_hash"));

        // 3) TC-005：存在未完成订单 → 400 拦截，账号状态不变
        j.update("INSERT INTO service_order (order_no, type, user_id, status, quantity, unit_price_cent, "
                + "total_amount_cent, discount_cent, paid_amount_cent) VALUES (?, 'CONSULT', ?, 'PENDING_PAY', '1', 100, 100, 0, 0)",
                "IT-S3-" + UUID.randomUUID().toString().substring(0, 12), s.userId());
        HttpResponse<String> blocked = send("POST", "/api/v1/app/users/me/cancel", "{\"confirm\":true}", s.token());
        assertEquals(400, blocked.statusCode(), blocked.body());
        assertEquals("存在未完成订单，暂不能注销", JsonPath.read(blocked.body(), "$.msg"));
        assertEquals("ACTIVE", j.queryForObject("SELECT status FROM `user` WHERE id = ?", String.class, s.userId()));

        // 4) TC-006：订单取消（终态）后可注销 → 写入注销日志，user 脱敏、phone_hash 保留、phone_cipher 清除
        j.update("UPDATE service_order SET status = 'CANCELED' WHERE user_id = ?", s.userId());
        HttpResponse<String> canceled = send("POST", "/api/v1/app/users/me/cancel", "{\"confirm\":true}", s.token());
        assertEquals(200, canceled.statusCode(), canceled.body());
        assertEquals(Boolean.TRUE, JsonPath.read(canceled.body(), "$.data.canceled"));
        Map<String, Object> after = j.queryForMap(
                "SELECT nickname, avatar, phone_hash, phone_cipher, wechat_open_id, status FROM `user` WHERE id = ?", s.userId());
        assertEquals("已注销用户", after.get("nickname"));
        assertNull(after.get("avatar"));
        assertNull(after.get("phone_cipher"), "注销后清除手机号密文");
        assertNull(after.get("wechat_open_id"));
        assertEquals(phoneHashBefore, after.get("phone_hash"), "phone_hash 保留以拦住同手机号再次登录");
        assertEquals("CANCELED", after.get("status"));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM account_cancel_log WHERE user_id = ?", Integer.class, s.userId()));
        Map<String, Object> logRow = j.queryForMap("SELECT phone_hash, reason FROM account_cancel_log WHERE user_id = ?", s.userId());
        assertEquals(phoneHashBefore, logRow.get("phone_hash"));
        assertEquals("USER_INITIATED", logRow.get("reason"));

        // 5) 旧 token 立即失效（Redis 用户级水位）→ 403
        HttpResponse<String> stale = send("GET", "/api/v1/app/users/me", null, s.token());
        assertEquals(403, stale.statusCode(), stale.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(stale.body(), "$.code"));

        // 6) 同手机号无法再次登录 → 403 AUTH_ACCOUNT_CANCELED（清短信冷却后重新发码）
        clearSmsCooldown();
        HttpResponse<String> resend = send("POST", "/api/v1/app/auth/sms/send", body(Map.of("phone", phone, "agreed", true)), null);
        assertEquals(200, resend.statusCode(), resend.body());
        String code2 = ((MockSmsSender) smsSender).lastCode(phone).orElseThrow();
        Map<String, Object> relogin = new LinkedHashMap<>();
        relogin.put("phone", phone);
        relogin.put("code", code2);
        relogin.put("agreed", true);
        HttpResponse<String> blockedLogin = send("POST", "/api/v1/app/auth/login/sms", body(relogin), null);
        assertEquals(403, blockedLogin.statusCode(), blockedLogin.body());
        assertEquals("AUTH_ACCOUNT_CANCELED", JsonPath.read(blockedLogin.body(), "$.code"));
        assertEquals(0, j.queryForObject("SELECT COUNT(*) FROM `user` WHERE phone_hash = ? AND status <> 'CANCELED'",
                Integer.class, phoneHashBefore), "不得因重复登录新建同手机号账号");

        // 7) Flyway V2 成功记录 + 新增表存在
        assertEquals(1, j.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '2' AND success = 1", Integer.class));
        for (String table : List.of("counselor_profile_item", "review_task", "review_log", "counselor_album", "account_cancel_log")) {
            assertEquals(1, j.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ?",
                    Integer.class, table), "缺少表 " + table);
        }
    }

    @Test
    void counselorOnboardingPersistsAndWorkbenchAggregatesRealOrders() throws Exception {
        String phone = uniquePhone("139");
        Session s = loginNewUser(phone);
        JdbcTemplate j = jdbc();

        // 1) 工作台首次访问 → 懒建档 counselor：OFFLINE / 三开关 false / presale false / message_notify true
        HttpResponse<String> wb0 = send("GET", "/api/v1/app/counselor/workbench", null, s.token());
        assertEquals(200, wb0.statusCode(), wb0.body());
        assertEquals("Hi, 咨询师", JsonPath.read(wb0.body(), "$.data.greeting"));
        Map<String, Object> c0 = j.queryForMap("SELECT * FROM counselor WHERE user_id = ?", s.userId());
        long counselorId = ((Number) c0.get("id")).longValue();
        assertEquals("OFFLINE", c0.get("work_status"));
        assertEquals("false", c0.get("switch_consult"));
        assertEquals("false", c0.get("switch_listen"));
        assertEquals("false", c0.get("switch_dispatch"));
        assertEquals("false", c0.get("presale_enabled"));
        assertEquals("true", c0.get("message_notify"));

        // 重复访问不重复建档（uk_counselor_user_id）
        assertEquals(200, send("GET", "/api/v1/app/counselor/workbench", null, s.token()).statusCode());
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM counselor WHERE user_id = ?", Integer.class, s.userId()));

        // 2) 工作状态三开关 + 聊天设置落库
        Map<String, Object> ws = new LinkedHashMap<>();
        ws.put("workStatus", "ONLINE");
        ws.put("switchConsult", true);
        ws.put("switchListen", true);
        ws.put("switchDispatch", true);
        HttpResponse<String> wsRes = send("PATCH", "/api/v1/app/counselor/work-status", body(ws), s.token());
        assertEquals(200, wsRes.statusCode(), wsRes.body());
        Map<String, Object> c1 = j.queryForMap("SELECT * FROM counselor WHERE id = ?", counselorId);
        assertEquals("ONLINE", c1.get("work_status"));
        assertEquals("true", c1.get("switch_consult"));
        assertEquals("true", c1.get("switch_listen"));
        assertEquals("true", c1.get("switch_dispatch"));

        HttpResponse<String> chat = send("PATCH", "/api/v1/app/counselor/chat-settings",
                "{\"presaleEnabled\":true,\"messageNotify\":false}", s.token());
        assertEquals(200, chat.statusCode(), chat.body());
        Map<String, Object> c2 = j.queryForMap("SELECT presale_enabled, message_notify FROM counselor WHERE id = ?", counselorId);
        assertEquals("true", c2.get("presale_enabled"));
        assertEquals("false", c2.get("message_notify"));

        // 3) 未认证：在线也不可接单
        HttpResponse<String> wbUncert = send("GET", "/api/v1/app/counselor/workbench", null, s.token());
        assertEquals(false, JsonPath.read(wbUncert.body(), "$.data.accepting.consult"));
        assertEquals(false, JsonPath.read(wbUncert.body(), "$.data.certification.canReceiveDispatch"));

        // 4) 提交实名认证 + 心理咨询师认证 → counselor_cert & review_task 落库 PENDING
        HttpResponse<String> realSubmit = send("POST", "/api/v1/app/counselor/certifications",
                body(CounselorCertificationServiceTest.submitReq("REAL_NAME", CounselorCertificationServiceTest.realNamePayload())), s.token());
        assertEquals(200, realSubmit.statusCode(), realSubmit.body());
        assertEquals("PENDING", JsonPath.read(realSubmit.body(), "$.data.status"));
        HttpResponse<String> proSubmit = send("POST", "/api/v1/app/counselor/certifications",
                body(CounselorCertificationServiceTest.submitReq("COUNSELOR", CounselorCertificationServiceTest.professionalPayload("心理咨询师证书"))), s.token());
        assertEquals(200, proSubmit.statusCode(), proSubmit.body());

        Map<String, Object> certRow = j.queryForMap(
                "SELECT id, status, payload, submitted_at FROM counselor_cert WHERE counselor_id = ? AND type = 'REAL_NAME' ORDER BY id DESC LIMIT 1", counselorId);
        long realCertId = ((Number) certRow.get("id")).longValue();
        assertEquals("PENDING", certRow.get("status"));
        assertNotNull(certRow.get("submitted_at"));
        String certPayload = String.valueOf(certRow.get("payload"));
        assertFalse(certPayload.contains(CounselorCertificationServiceTest.validIdNumber()), "身份证号须加密存储，不得明文落库");
        assertTrue(certPayload.matches("(?s).*\"idNumberCipher\"\\s*:\\s*\"v1:.*"), "payload 内身份证号应为 AES-256-GCM 密文（idNumberCipher）");
        assertFalse(certPayload.matches("(?s).*\"idNumber\"\\s*:.*"), "payload 不得保留明文 idNumber 字段");
        assertTrue(certPayload.matches("(?s).*\"idNumberMasked\"\\s*:.*"), "payload 仅回显脱敏身份证号");
        assertEquals(2, j.queryForObject(
                "SELECT COUNT(*) FROM review_task WHERE submitter_id = ? AND status = 'PENDING' AND biz_type IN ('REAL_NAME_CERT','PROFESSIONAL_CERT')",
                Integer.class, s.userId()));
        long proCertId = j.queryForObject(
                "SELECT id FROM counselor_cert WHERE counselor_id = ? AND type = 'COUNSELOR' ORDER BY id DESC LIMIT 1", Long.class, counselorId);

        // 5) 审核通过（service 层真实审核动作，管理员 HTTP 属后续 TK）→ 审核日志 + 工作台接单态变化
        certService.approve(realCertId, 9001);
        certService.approve(proCertId, 9001);
        assertEquals("APPROVED", j.queryForObject("SELECT status FROM counselor_cert WHERE id = ?", String.class, realCertId));
        assertNotNull(j.queryForObject("SELECT approved_at FROM counselor_cert WHERE id = ?", Timestamp.class, realCertId));
        assertEquals(0, j.queryForObject("SELECT COUNT(*) FROM review_task WHERE submitter_id = ? AND status = 'PENDING' AND biz_type IN ('REAL_NAME_CERT','PROFESSIONAL_CERT')", Integer.class, s.userId()));
        assertEquals(2, j.queryForObject(
                "SELECT COUNT(*) FROM review_log l JOIN review_task t ON l.task_id = t.id WHERE t.submitter_id = ? AND t.biz_type IN ('REAL_NAME_CERT','PROFESSIONAL_CERT')",
                Integer.class, s.userId()));

        HttpResponse<String> wbCert = send("GET", "/api/v1/app/counselor/workbench", null, s.token());
        assertEquals(true, JsonPath.read(wbCert.body(), "$.data.certification.canReceiveDispatch"));
        assertEquals(true, JsonPath.read(wbCert.body(), "$.data.certification.canListProduct"));
        assertEquals(true, JsonPath.read(wbCert.body(), "$.data.accepting.consult"));
        assertEquals(true, JsonPath.read(wbCert.body(), "$.data.accepting.listen"));
        assertEquals(true, JsonPath.read(wbCert.body(), "$.data.accepting.dispatch"));

        // 6) 执业档案：SPECIALTY 免审同步 counselor.specialties；PRACTICE_TITLES 审核通过后同步 title_tags
        AuthContext ctx = new AuthContext(s.userId(), "USER", s.token());
        Map<String, Object> specReq = new LinkedHashMap<>();
        specReq.put("category", "SPECIALTY");
        specReq.put("payload", Map.of("specialties", List.of("焦虑", "亲子关系")));
        Map<String, Object> specRes = profileService.save(ctx, specReq);
        assertEquals("APPROVED", item(specRes).get("status"));
        String specialties = j.queryForObject("SELECT specialties FROM counselor WHERE id = ?", String.class, counselorId);
        assertTrue(specialties.contains("焦虑") && specialties.contains("亲子关系"), specialties);
        assertEquals(1, j.queryForObject(
                "SELECT COUNT(*) FROM counselor_profile_item WHERE counselor_id = ? AND category = 'SPECIALTY' AND audit_status = 'APPROVED'",
                Integer.class, counselorId));

        Map<String, Object> titleReq = new LinkedHashMap<>();
        titleReq.put("category", "PRACTICE_TITLES");
        titleReq.put("payload", Map.of("titles", List.of("国家二级心理咨询师", "婚姻家庭咨询师")));
        Map<String, Object> titleRes = profileService.save(ctx, titleReq);
        long titleItemId = ((Number) item(titleRes).get("id")).longValue();
        assertEquals("PENDING", item(titleRes).get("status"));
        assertNull(j.queryForObject("SELECT title_tags FROM counselor WHERE id = ?", String.class, counselorId), "审核通过前不写入头衔");
        assertEquals(1, j.queryForObject(
                "SELECT COUNT(*) FROM review_task WHERE biz_type = 'PRACTICE_ARCHIVE' AND biz_id = ? AND status = 'PENDING'",
                Integer.class, titleItemId));
        profileService.approve(titleItemId, 9001);
        String titleTags = j.queryForObject("SELECT title_tags FROM counselor WHERE id = ?", String.class, counselorId);
        assertTrue(titleTags.contains("国家二级心理咨询师") && titleTags.contains("婚姻家庭咨询师"), titleTags);
        assertEquals("APPROVED", j.queryForObject("SELECT audit_status FROM counselor_profile_item WHERE id = ?", String.class, titleItemId));

        HttpResponse<String> profileView = send("GET", "/api/v1/app/counselor/profile", null, s.token());
        assertEquals(200, profileView.statusCode(), profileView.body());
        assertEquals(10, ((Number) JsonPath.read(profileView.body(), "$.data.completeness")).intValue(), "完成度按 10 个专业模块计：SPECIALTY 1 个（执业档案不计入）");

        // 7) 相册：新增 → 批量上传 → 改封面 → 删封面自动回退，全部落库
        HttpResponse<String> a1 = send("POST", "/api/v1/app/counselor/albums",
                body(Map.of("imageUrl", "https://cdn.example.com/it-1.jpg", "title", "咨询室")), s.token());
        assertEquals(200, a1.statusCode(), a1.body());
        long albumId1 = ((Number) JsonPath.read(a1.body(), "$.data.items[0].id")).longValue();
        Map<String, Object> batch = new LinkedHashMap<>();
        batch.put("items", List.of(Map.of("imageUrl", "https://cdn.example.com/it-2.jpg"),
                Map.of("imageUrl", "https://cdn.example.com/it-3.jpg", "title", "团辅室")));
        HttpResponse<String> a2 = send("POST", "/api/v1/app/counselor/albums", body(batch), s.token());
        assertEquals(200, a2.statusCode(), a2.body());
        assertEquals(3, ((Number) JsonPath.read(a2.body(), "$.data.total")).intValue());
        long albumId2 = ((Number) JsonPath.read(a2.body(), "$.data.items[1].id")).longValue();
        HttpResponse<String> a3 = send("POST", "/api/v1/app/counselor/albums",
                body(Map.of("action", "setCover", "id", albumId2)), s.token());
        assertEquals(200, a3.statusCode(), a3.body());
        assertEquals(1, j.queryForObject("SELECT is_cover FROM counselor_album WHERE id = ?", Integer.class, albumId2));
        assertEquals(0, j.queryForObject("SELECT is_cover FROM counselor_album WHERE id = ?", Integer.class, albumId1));
        assertEquals(3, j.queryForObject("SELECT COUNT(*) FROM counselor_album WHERE counselor_id = ?", Integer.class, counselorId));

        HttpResponse<String> del = send("DELETE", "/api/v1/app/counselor/albums", "{\"ids\":[" + albumId2 + "]}", s.token());
        assertEquals(200, del.statusCode(), del.body());
        assertEquals(2, ((Number) JsonPath.read(del.body(), "$.data.total")).intValue());
        assertEquals(albumId1, ((Number) JsonPath.read(del.body(), "$.data.cover.id")).longValue(), "封面被删自动回退到剩余第一张");
        assertEquals(2, j.queryForObject("SELECT COUNT(*) FROM counselor_album WHERE counselor_id = ?", Integer.class, counselorId));
        assertEquals(1, j.queryForObject("SELECT is_cover FROM counselor_album WHERE id = ?", Integer.class, albumId1));

        // 8) 工作台聚合真实订单：待付款 / 待咨询 / 今日预计收益（仅 CONSULT、当日已支付、排除 CANCELED/REFUNDED）
        insertOrder("CONSULT", s.userId(), counselorId, "PENDING_PAY", 0L, null);
        insertOrder("CONSULT", s.userId(), counselorId, "PENDING_CONSULT", 12345L, Instant.now());
        insertOrder("CONSULT", s.userId(), counselorId, "PENDING_EVALUATE", 5000L, Instant.now());
        insertOrder("CONSULT", s.userId(), counselorId, "CANCELED", 9999L, Instant.now());
        insertOrder("CONSULT", s.userId(), counselorId, "REFUNDED", 8888L, Instant.now());
        insertOrder("CONSULT", s.userId(), counselorId, "PENDING_CONSULT", 7777L,
                LocalDate.now(SHANGHAI).minusDays(1).atTime(10, 0).atZone(SHANGHAI).toInstant());
        insertOrder("LISTENING", s.userId(), counselorId, "SERVING", 3000L, Instant.now());

        HttpResponse<String> wbOrder = send("GET", "/api/v1/app/counselor/workbench", null, s.token());
        assertEquals(200, wbOrder.statusCode(), wbOrder.body());
        assertEquals(1, ((Number) JsonPath.read(wbOrder.body(), "$.data.todos.pendingPay")).intValue());
        assertEquals(2, ((Number) JsonPath.read(wbOrder.body(), "$.data.todos.pendingConsult")).intValue(), "当前待咨询 1 + 昨日待咨询 1");
        assertEquals(1, ((Number) JsonPath.read(wbOrder.body(), "$.data.todos.pendingEvaluate")).intValue());
        assertEquals(6, ((Number) JsonPath.read(wbOrder.body(), "$.data.todos.allOrders")).intValue());
        assertEquals(1, ((Number) JsonPath.read(wbOrder.body(), "$.data.todos.listeningOrders")).intValue());
        assertEquals(17345L, ((Number) JsonPath.read(wbOrder.body(), "$.data.today.todayIncomeCent")).longValue());
        assertEquals("173.45", JsonPath.read(wbOrder.body(), "$.data.today.todayIncomeYuan"));
        assertEquals(2, ((Number) JsonPath.read(wbOrder.body(), "$.data.today.consultCount")).intValue());
        assertEquals(false, JsonPath.read(wbOrder.body(), "$.data.chatSettings.messageNotify"));
        assertEquals(true, JsonPath.read(wbOrder.body(), "$.data.chatSettings.presaleEnabled"));

        // 9) 关闭倾听开关 → 服务层不再接收倾听派单、入口隐藏（落库生效）
        HttpResponse<String> off = send("PATCH", "/api/v1/app/counselor/work-status", "{\"switchListen\":false}", s.token());
        assertEquals(200, off.statusCode(), off.body());
        assertEquals("false", j.queryForObject("SELECT switch_listen FROM counselor WHERE id = ?", String.class, counselorId));
        HttpResponse<String> wbOff = send("GET", "/api/v1/app/counselor/workbench", null, s.token());
        assertEquals(false, JsonPath.read(wbOff.body(), "$.data.accepting.listen"));
        List<String> keys = JsonPath.read(wbOff.body(), "$.data.entries[*].key");
        assertFalse(keys.contains("LISTENING_ORDERS"), "关闭倾听后入口隐藏：" + keys);
        assertTrue(keys.contains("DISPATCH_RECORDS"));
    }

    private void insertOrder(String type, long userId, long counselorId, String status, long incomeCent, Instant paidAt) {
        LocalDate today = LocalDate.now(SHANGHAI);
        // 为保证「今日」窗口严格落入查询区间，当日订单用当前时刻（跨零点运行属极端情况，用 max(paidAt, 今日 00:00:01)）
        Instant effective = paidAt == null ? null : paidAt;
        if (effective != null && paidAt.isAfter(today.atStartOfDay(SHANGHAI).toInstant()) && effective.isBefore(today.atStartOfDay(SHANGHAI).toInstant().plusSeconds(1))) {
            effective = today.atStartOfDay(SHANGHAI).toInstant().plusSeconds(1);
        }
        jdbc().update("INSERT INTO service_order (order_no, type, user_id, counselor_id, status, quantity, unit_price_cent, "
                        + "total_amount_cent, discount_cent, paid_amount_cent, counselor_income_cent, paid_at) "
                        + "VALUES (?, ?, ?, ?, ?, '1', 0, 0, 0, 0, ?, ?)",
                "IT-S3-" + UUID.randomUUID().toString().substring(0, 12), type, userId, counselorId, status,
                incomeCent, effective == null ? null : Timestamp.from(effective));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> item(Map<String, Object> saveResp) {
        return (Map<String, Object>) saveResp.get("item");
    }
}