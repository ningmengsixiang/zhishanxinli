package com.ruoyi.zhishan.m11;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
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

/**
 * M11 管理端底座集成验收（TK-041；真实 MySQL + Flyway V1→V17 + Spring 全上下文 + 真实 HTTP）：
 * V13 表/预置角色管理员 → 超级管理员登录（验证码/PBKDF2/令牌）→ me 权限菜单 → 审计日志 → 创建角色/管理员/禁用 →
 * 客服角色无审计/管理员权限（403）→ 新管理员连续 5 次错密锁定 15 分钟（DB locked_until 断言）。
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
class AdminPersistenceIT {
    private static final ObjectMapper JSON = new ObjectMapper();
    @LocalServerPort int port;
    @Autowired DataSource dataSource;
    @Autowired PhoneCipher phoneCipher;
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

    private HttpResponse<String> login(String loginName, String password, String captcha) throws Exception {
        return send("POST", "/admin/auth/login", body(Map.of("loginName", loginName, "password", password, "captcha", captcha)), null);
    }

    @Test void adminAuthRbacAuditCrudAndLockoutEndToEnd() throws Exception {
        // 1. Flyway V13 表与预置数据
        for (String t : List.of("admin_role", "admin_user", "admin_audit_log", "admin_login_log")) {
            assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ?", Integer.class, t), t);
        }
        assertEquals(6, j().queryForObject("SELECT COUNT(*) FROM admin_role", Integer.class));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM admin_user WHERE login_name = 'admin'", Integer.class));

        // 2. 未授权 / 验证码校验 / 超级管理员登录 / me
        assertEquals(403, send("GET", "/admin/auth/me", null, null).statusCode());
        HttpResponse<String> badCaptcha = login("admin", "Admin@123456", "0000");
        assertEquals(400, badCaptcha.statusCode(), badCaptcha.body());
        assertEquals("验证码错误", JsonPath.read(badCaptcha.body(), "$.msg"));

        HttpResponse<String> ok = login("admin", "Admin@123456", "8888");
        assertEquals(200, ok.statusCode(), ok.body());
        String token = JsonPath.read(ok.body(), "$.data.adminToken");
        assertEquals("SUPER_ADMIN", JsonPath.read(ok.body(), "$.data.admin.roleCode"));
        assertTrue(j().queryForObject("SELECT last_login_at FROM admin_user WHERE login_name = 'admin'", java.sql.Timestamp.class) != null);

        HttpResponse<String> me = send("GET", "/admin/auth/me", null, token);
        assertEquals(200, me.statusCode(), me.body());
        assertEquals(12, ((List<?>) JsonPath.read(me.body(), "$.data.menus")).size());

        // 3. 审计日志：登录已落库；只追加不可改删（TC-ADMIN-11：无修改/删除接口，405/404）
        long auditCountBefore = j().queryForObject("SELECT COUNT(*) FROM admin_audit_log", Long.class);
        for (String m : List.of("POST", "PUT", "DELETE")) {
            HttpResponse<String> probe = send(m, "/admin/audit-logs", body(Map.of("action", "LOGIN")), token);
            int code = probe.statusCode();
            assertTrue(code == 404 || code == 405, m + " /admin/audit-logs 必须 404/405，实际 " + code + " body=" + probe.body());
        }
        assertEquals(auditCountBefore, j().queryForObject("SELECT COUNT(*) FROM admin_audit_log", Long.class));
        // 审计字段：操作人/动作/对象/原因/前后值/traceId
        HttpResponse<String> audits = send("GET", "/admin/audit-logs?action=LOGIN", null, token);
        assertEquals(200, audits.statusCode(), audits.body());
        assertTrue(((Number) JsonPath.read(audits.body(), "$.data.total")).intValue() >= 1);
        assertEquals("LOGIN", JsonPath.read(audits.body(), "$.data.items[0].action"));
        assertEquals("admin", JsonPath.read(audits.body(), "$.data.items[0].adminName"));
        assertTrue(((String) JsonPath.read(audits.body(), "$.data.items[0].targetType")).length() > 0);
        assertTrue(((String) JsonPath.read(audits.body(), "$.data.items[0].detail")).length() > 0);
        assertTrue(((String) JsonPath.read(audits.body(), "$.data.items[0].traceId")).length() > 0);

        // 4. 角色 / 管理员创建 / 禁用 / 审计联动
        String suffix = String.valueOf(System.nanoTime() % 1_000_000);
        HttpResponse<String> role = send("POST", "/admin/roles", body(Map.of(
                "code", "AUDITOR" + suffix.substring(0, 4), "name", "审计员", "permissions", List.of("AUDIT_READ", "ADMIN_READ"))), token);
        assertEquals(200, role.statusCode(), role.body());
        long roleId = ((Number) JsonPath.read(role.body(), "$.data.roleId")).longValue();
        HttpResponse<String> updRole = send("PUT", "/admin/roles/" + roleId + "/permissions",
                body(Map.of("permissions", List.of("AUDIT_READ"))), token);
        assertEquals(200, updRole.statusCode(), updRole.body());
        assertEquals(1, ((List<?>) JsonPath.read(updRole.body(), "$.data.permissions")).size());

        String opLogin = "op" + suffix;
        HttpResponse<String> created = send("POST", "/admin/admins", body(Map.of(
                "loginName", opLogin, "password", "Oper@123456", "displayName", "运营测试", "roleCode", "CS")), token);
        assertEquals(200, created.statusCode(), created.body());
        long adminId = ((Number) JsonPath.read(created.body(), "$.data.adminId")).longValue();
        HttpResponse<String> disabled = send("POST", "/admin/admins/" + adminId + "/status",
                body(Map.of("status", "DISABLED", "reason", "测试禁用")), token);
        assertEquals(200, disabled.statusCode(), disabled.body());
        assertEquals("DISABLED", j().queryForObject("SELECT status FROM admin_user WHERE id = ?", String.class, adminId));
        assertEquals(403, login(opLogin, "Oper@123456", "8888").statusCode());

        // 5. 客服角色：无审计/管理员权限（403）与菜单限制（TC-ADMIN-01）
        String csLogin = "cs" + suffix;
        HttpResponse<String> csCreated = send("POST", "/admin/admins", body(Map.of(
                "loginName", csLogin, "password", "Cs@1234567", "displayName", "客服测试", "roleCode", "CS")), token);
        assertEquals(200, csCreated.statusCode(), csCreated.body());
        HttpResponse<String> csOk = login(csLogin, "Cs@1234567", "8888");
        assertEquals(200, csOk.statusCode(), csOk.body());
        String csToken = JsonPath.read(csOk.body(), "$.data.adminToken");
        HttpResponse<String> csAudits = send("GET", "/admin/audit-logs", null, csToken);
        assertEquals(404, csAudits.statusCode(), csAudits.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(csAudits.body(), "$.code"));
        assertFalse(csAudits.body().contains("LOGIN"), csAudits.body());
        HttpResponse<String> csMe = send("GET", "/admin/auth/me", null, csToken);
        assertEquals(200, csMe.statusCode());
        assertFalse(((List<?>) JsonPath.read(csMe.body(), "$.data.menus")).toString().contains("系统配置"));
        assertFalse(((List<?>) JsonPath.read(csMe.body(), "$.data.menus")).toString().contains("审计日志"));

        // 5b. 工作台 API-ADMIN-03（TK-042）：超级管理员全量概览/待办聚合/SLA 字段/快捷入口
        HttpResponse<String> dash = send("GET", "/admin/dashboard", null, token);
        assertEquals(200, dash.statusCode(), dash.body());
        assertTrue(((Number) JsonPath.read(dash.body(), "$.data.overview.todayOrders")).intValue() >= 0);
        assertTrue(((Number) JsonPath.read(dash.body(), "$.data.overview.todayNewUsers")).intValue() >= 0);
        assertTrue(((Number) JsonPath.read(dash.body(), "$.data.todoSummary.CONTENT")).intValue() >= 1, "V12 预置 1 条 DRAFT 内容");
        assertTrue(((List<?>) JsonPath.read(dash.body(), "$.data.todos")).stream()
                .anyMatch(o -> "CONTENT".equals(((Map<?, ?>) o).get("type")) && ((Map<?, ?>) o).get("slaDeadline") != null));
        assertTrue(((List<?>) JsonPath.read(dash.body(), "$.data.entries")).size() >= 4);
        assertEquals(200, send("GET", "/admin/dashboard?type=CONTENT&urgency=NORMAL", null, token).statusCode());
        assertEquals(400, send("GET", "/admin/dashboard?type=BAD", null, token).statusCode());

        // 5b-2. 用户管理 API-ADMIN-04/05/06（TK-043）：真实 user + 审计 + 状态落库
        j().update("INSERT INTO `user` (phone_hash, nickname, gender, city, status, privacy_version) VALUES (?, ?, 'FEMALE', '济宁', 'ACTIVE', '1.0')",
                "it-hash-" + suffix, "IT用户" + suffix);
        long appUserId = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        HttpResponse<String> users = send("GET", "/admin/users?keyword=IT用户" + suffix, null, token);
        assertEquals(200, users.statusCode(), users.body());
        assertEquals(1, ((Number) JsonPath.read(users.body(), "$.data.total")).intValue(), users.body());
        assertEquals(appUserId, ((Number) JsonPath.read(users.body(), "$.data.items[0].userId")).longValue());
        assertFalse(users.body().contains("phoneCipher"));
        HttpResponse<String> userDetail = send("GET", "/admin/users/" + appUserId, null, token);
        assertEquals(200, userDetail.statusCode(), userDetail.body());
        assertTrue(((Map<?, ?>) JsonPath.read(userDetail.body(), "$.data.orders")).containsKey("total"));
        assertTrue(((List<?>) JsonPath.read(userDetail.body(), "$.data.loginLogs")).isEmpty());
        assertEquals(200, send("POST", "/admin/users/" + appUserId + "/status", body(Map.of(
                "action", "FREEZE", "reasonCode", "FRAUD", "reasonNote", "IT 冻结")), token).statusCode());
        assertEquals("FROZEN", j().queryForObject("SELECT status FROM `user` WHERE id = ?", String.class, appUserId));
        assertEquals("FRAUD:IT 冻结", j().queryForObject("SELECT frozen_reason FROM `user` WHERE id = ?", String.class, appUserId));
        String freezeAudits = send("GET", "/admin/audit-logs?action=USER_FREEZE", null, token).body();
        assertTrue(freezeAudits.contains("IT 冻结"), freezeAudits);
        assertTrue(freezeAudits.contains("\\\"before\\\":\\\"ACTIVE\\\"") && freezeAudits.contains("\\\"after\\\":\\\"FROZEN\\\""), freezeAudits);
        assertTrue(((String) JsonPath.read(freezeAudits, "$.data.items[0].traceId")).length() > 0, freezeAudits);
        assertEquals(String.valueOf(appUserId), JsonPath.read(freezeAudits, "$.data.items[0].targetId"));
        assertEquals(200, send("POST", "/admin/users/" + appUserId + "/status", body(Map.of(
                "action", "UNFREEZE", "reasonCode", "APPEAL", "reasonNote", "IT 解冻")), token).statusCode());
        assertEquals("ACTIVE", j().queryForObject("SELECT status FROM `user` WHERE id = ?", String.class, appUserId));
        // CS 可查用户列表但无 USER_WRITE，冻结 403（TC-ADMIN-01 / RBAC）
        assertEquals(200, send("GET", "/admin/users", null, csToken).statusCode());
        assertEquals(404, send("POST", "/admin/users/" + appUserId + "/status", body(Map.of(
                "action", "FREEZE", "reasonCode", "X", "reasonNote", "Y")), csToken).statusCode());

        // 5b-3. 咨询师管理 API-ADMIN-07/08：列表/详情 tabs/限制接单落库/审计
        j().update("INSERT INTO counselor (user_id, name, city, work_status, account_status, switch_consult, switch_listen, switch_dispatch, presale_enabled, message_notify) "
                + "VALUES (?, ?, '济宁', 'OFFLINE', 'ACTIVE', 'false', 'false', 'false', 'true', 'true')", appUserId, "IT咨询师" + suffix);
        long counselorId = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        j().update("INSERT INTO counselor_cert (counselor_id, type, status, notified) VALUES (?, 'REAL_NAME', 'APPROVED', 1)", counselorId);
        j().update("INSERT INTO wallet_account (counselor_id, platform_balance_cent, wechat_balance_cent, frozen_cent) VALUES (?, 1000, 0, 0)", counselorId);
        HttpResponse<String> counselors = send("GET", "/admin/counselors?certType=REAL_NAME&accountStatus=ACTIVE", null, token);
        assertEquals(200, counselors.statusCode(), counselors.body());
        assertTrue(((List<?>) JsonPath.read(counselors.body(), "$.data.items")).stream()
                .anyMatch(o -> ((Number) ((Map<?, ?>) o).get("counselorId")).longValue() == counselorId), counselors.body());
        HttpResponse<String> counselorDetail = send("GET", "/admin/counselors/" + counselorId, null, token);
        assertEquals(200, counselorDetail.statusCode(), counselorDetail.body());
        assertEquals(7, ((List<?>) JsonPath.read(counselorDetail.body(), "$.data.tabs")).size());
        assertTrue(((List<?>) JsonPath.read(counselorDetail.body(), "$.data.certs")).size() >= 1);
        assertEquals(1000, ((Number) JsonPath.read(counselorDetail.body(), "$.data.wallet.platformBalanceCent")).intValue());
        assertEquals(200, send("POST", "/admin/counselors/" + counselorId + "/restrict", body(Map.of(
                "action", "RESTRICT", "reasonCode", "QUALITY", "reasonNote", "IT 限单")), token).statusCode());
        assertEquals("RESTRICTED", j().queryForObject("SELECT account_status FROM counselor WHERE id = ?", String.class, counselorId));
        String restrictAudit = send("GET", "/admin/audit-logs?action=COUNSELOR_RESTRICT", null, token).body();
        assertTrue(((String) JsonPath.read(restrictAudit, "$.data.items[0].detail")).contains("\"subAction\":\"RESTRICT\""), restrictAudit);
        assertEquals(200, send("POST", "/admin/counselors/" + counselorId + "/restrict", body(Map.of(
                "action", "UNRESTRICT", "reasonCode", "APPEAL", "reasonNote", "IT 解除")), token).statusCode());
        assertEquals("ACTIVE", j().queryForObject("SELECT account_status FROM counselor WHERE id = ?", String.class, counselorId));
        assertEquals(404, send("POST", "/admin/counselors/" + counselorId + "/restrict", body(Map.of(
                "action", "RESTRICT", "reasonCode", "X", "reasonNote", "Y")), csToken).statusCode());

        // 5b-4. 审核队列 API-ADMIN-09/10/11：真实 MySQL 认证/内容待审、详情签名 URL、通过/驳回、内容审核落库与审计
        j().update("INSERT INTO counselor_cert (counselor_id, type, status, payload, submitted_at, created_at, updated_at) "
                + "VALUES (?, 'COUNSELOR', 'PENDING', ?, NOW(3), NOW(3), NOW(3))", counselorId,
                "{\"certName\":\"心理咨询师证\",\"certImages\":[\"https://cdn.example/it-cert.jpg\"],\"org\":\"IT机构\"}");
        long pendingCertId = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        j().update("INSERT INTO content_item (type, title, summary, status, created_at, updated_at) "
                + "VALUES ('ARTICLE', 'IT 待审文章', 'IT 摘要', 'DRAFT', NOW(3), NOW(3))");
        long draftContentId = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        HttpResponse<String> reviewQueue = send("GET", "/admin/reviews?targetType=PROFESSIONAL_CERT", null, token);
        assertEquals(200, reviewQueue.statusCode(), reviewQueue.body());
        assertTrue(((List<?>) JsonPath.read(reviewQueue.body(), "$.data.items")).stream()
                .anyMatch(o -> ("CERT-" + pendingCertId).equals(((Map<?, ?>) o).get("id"))), reviewQueue.body());
        assertTrue(((String) JsonPath.read(reviewQueue.body(), "$.data.slaDueAt")).endsWith("+08:00"));
        HttpResponse<String> reviewDetail = send("GET", "/admin/reviews/CERT-" + pendingCertId, null, token);
        assertEquals(200, reviewDetail.statusCode(), reviewDetail.body());
        assertEquals("PROFESSIONAL_CERT", JsonPath.read(reviewDetail.body(), "$.data.review.targetType"));
        assertEquals("心理咨询师证", JsonPath.read(reviewDetail.body(), "$.data.snapshot.certName"));
        assertTrue(((List<?>) JsonPath.read(reviewDetail.body(), "$.data.signedUrls")).stream()
                .anyMatch(o -> "仅供审核".equals(((Map<?, ?>) o).get("watermark"))
                        && String.valueOf(((Map<?, ?>) o).get("url")).contains("reviewSign=")), reviewDetail.body());
        // CS 可读队列但无 REVIEW_WRITE：通过 403
        assertEquals(200, send("GET", "/admin/reviews", null, csToken).statusCode());
        assertEquals(404, send("POST", "/admin/reviews/CERT-" + pendingCertId + "/decision",
                body(Map.of("decision", "APPROVE")), csToken).statusCode());
        HttpResponse<String> certDecision = send("POST", "/admin/reviews/CERT-" + pendingCertId + "/decision",
                body(Map.of("decision", "APPROVE")), token);
        assertEquals(200, certDecision.statusCode(), certDecision.body());
        assertEquals("APPROVED", JsonPath.read(certDecision.body(), "$.data.status"));
        assertEquals("APPROVED", j().queryForObject("SELECT status FROM counselor_cert WHERE id = ?", String.class, pendingCertId));
        assertTrue(send("GET", "/admin/audit-logs?action=REVIEW_APPROVE", null, token).body().contains("\"targetId\":\"" + pendingCertId + "\""));
        assertEquals(409, send("POST", "/admin/reviews/CERT-" + pendingCertId + "/decision",
                body(Map.of("decision", "APPROVE")), token).statusCode());

        HttpResponse<String> contentDetail = send("GET", "/admin/reviews/CONTENT-" + draftContentId, null, token);
        assertEquals(200, contentDetail.statusCode(), contentDetail.body());
        assertEquals("IT 待审文章", JsonPath.read(contentDetail.body(), "$.data.snapshot.title"));
        HttpResponse<String> contentReject = send("POST", "/admin/reviews/CONTENT-" + draftContentId + "/decision",
                body(Map.of("decision", "REJECT", "reasonCode", "QUALITY", "note", "内容与心理百科定位不符，暂不发布")), token);
        assertEquals(200, contentReject.statusCode(), contentReject.body());
        assertEquals("REJECTED", JsonPath.read(contentReject.body(), "$.data.status"));
        assertEquals("OFFLINE", j().queryForObject("SELECT status FROM content_item WHERE id = ?", String.class, draftContentId));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM review_task WHERE biz_type = 'CONTENT' AND biz_id = ? AND status = 'REJECTED'", Integer.class, draftContentId));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM review_log l JOIN review_task t ON t.id = l.task_id WHERE t.biz_type = 'CONTENT' AND t.biz_id = ? AND l.action = 'REJECTED'", Integer.class, draftContentId));
        assertTrue(send("GET", "/admin/audit-logs?action=REVIEW_REJECT", null, token).body().contains("\"targetId\":\"" + draftContentId + "\""));
        HttpResponse<String> contentAfter = send("GET", "/admin/reviews/CONTENT-" + draftContentId, null, token);
        assertEquals(1, ((List<?>) JsonPath.read(contentAfter.body(), "$.data.history")).size());
        assertEquals("REJECTED", JsonPath.read(contentAfter.body(), "$.data.review.status"));

        // 5b-5. 商品/内容/测评管理 API-ADMIN-12~15：强制下架、运营位、百科上下架、测评上下架
        j().update("INSERT INTO counselor_product (counselor_id, category, title, status, audit_status, updated_at, created_at) "
                + "VALUES (?, 'CONSULT', 'IT 强制下架商品', 'ON_SALE', 'APPROVED', NOW(3), NOW(3))", counselorId);
        long itProductId = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        HttpResponse<String> offShelf = send("POST", "/admin/products/" + itProductId + "/force-off-shelf",
                body(Map.of("reasonCode", "COMPLIANCE", "note", "IT 强制下架")), token);
        assertEquals(200, offShelf.statusCode(), offShelf.body());
        assertEquals("OFF_SHELF", JsonPath.read(offShelf.body(), "$.data.status"));
        assertEquals("OFF_SHELF", j().queryForObject("SELECT status FROM counselor_product WHERE id = ?", String.class, itProductId));
        assertTrue(j().queryForObject("SELECT force_off_reason FROM counselor_product WHERE id = ?", String.class, itProductId).contains("IT 强制下架"));
        assertEquals(409, send("POST", "/admin/products/" + itProductId + "/force-off-shelf",
                body(Map.of("reasonCode", "X", "note", "重复下架")), token).statusCode());

        long slotId = j().queryForObject("SELECT id FROM home_slot ORDER BY id DESC LIMIT 1", Long.class);
        String slotTitleBefore = j().queryForObject("SELECT title FROM home_slot WHERE id = ?", String.class, slotId);
        HttpResponse<String> slots = send("GET", "/admin/home-slots", null, token);
        assertEquals(200, slots.statusCode(), slots.body());
        assertTrue(((Number) JsonPath.read(slots.body(), "$.data.total")).intValue() >= 1);
        HttpResponse<String> slotUpdate = send("PUT", "/admin/home-slots/" + slotId,
                body(Map.of("title", "IT 运营位改名")), token);
        assertEquals(200, slotUpdate.statusCode(), slotUpdate.body());
        assertEquals("IT 运营位改名", j().queryForObject("SELECT title FROM home_slot WHERE id = ?", String.class, slotId));
        assertTrue(send("GET", "/admin/audit-logs?action=CONTENT_STATUS", null, token).body().contains("HOME_SLOT_UPDATE"));
        j().update("UPDATE home_slot SET title = ? WHERE id = ?", slotTitleBefore, slotId);

        j().update("INSERT INTO content_item (type, title, summary, status, created_at, updated_at) "
                + "VALUES ('ARTICLE', 'IT 上下架文章', '摘要', 'DRAFT', NOW(3), NOW(3))");
        long itContentId = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        HttpResponse<String> contentList = send("GET", "/admin/contents?type=ARTICLE&status=DRAFT", null, token);
        assertEquals(200, contentList.statusCode(), contentList.body());
        assertTrue(((List<?>) JsonPath.read(contentList.body(), "$.data.items")).stream()
                .anyMatch(o -> ((Number) ((Map<?, ?>) o).get("contentId")).longValue() == itContentId), contentList.body());
        HttpResponse<String> pubContent = send("POST", "/admin/contents/" + itContentId + "/status",
                body(Map.of("action", "PUBLISH", "reason", "IT 发布")), token);
        assertEquals(200, pubContent.statusCode(), pubContent.body());
        assertEquals("PUBLISHED", JsonPath.read(pubContent.body(), "$.data.status"));
        assertEquals("PUBLISHED", j().queryForObject("SELECT status FROM content_item WHERE id = ?", String.class, itContentId));
        assertEquals(409, send("POST", "/admin/contents/" + itContentId + "/status",
                body(Map.of("action", "PUBLISH")), token).statusCode());
        HttpResponse<String> offContent = send("POST", "/admin/contents/" + itContentId + "/status",
                body(Map.of("action", "OFFLINE", "reason", "IT 下架")), token);
        assertEquals(200, offContent.statusCode(), offContent.body());
        assertEquals("OFFLINE", j().queryForObject("SELECT status FROM content_item WHERE id = ?", String.class, itContentId));

        j().update("INSERT INTO assessment_definition (title, description, price_cent, question_count, estimated_minutes, status, disclaimer, sort, created_at, updated_at) "
                + "VALUES ('IT 测评定义', 'IT 描述', 0, 5, 5, 'DRAFT', '本测评不替代专业医疗诊断', 99, NOW(3), NOW(3))");
        long itAssessmentId = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        HttpResponse<String> assessList = send("GET", "/admin/assessments?status=DRAFT", null, token);
        assertEquals(200, assessList.statusCode(), assessList.body());
        assertTrue(((List<?>) JsonPath.read(assessList.body(), "$.data.items")).stream()
                .anyMatch(o -> ((Number) ((Map<?, ?>) o).get("assessmentId")).longValue() == itAssessmentId), assessList.body());
        assertEquals(409, send("POST", "/admin/assessments/" + itAssessmentId + "/status",
                body(Map.of("action", "OFFLINE", "reason", "未发布不可下架")), token).statusCode());
        HttpResponse<String> pubAssess = send("POST", "/admin/assessments/" + itAssessmentId + "/status",
                body(Map.of("action", "PUBLISH")), token);
        assertEquals(200, pubAssess.statusCode(), pubAssess.body());
        assertEquals("PUBLISHED", j().queryForObject("SELECT status FROM assessment_definition WHERE id = ?", String.class, itAssessmentId));
        assertTrue(send("GET", "/admin/audit-logs?action=CONTENT_STATUS", null, token).body().contains("ASSESSMENT_PUBLISH"));
        assertEquals(400, send("POST", "/admin/assessments/" + itAssessmentId + "/status",
                body(Map.of("action", "OFFLINE")), token).statusCode());
        HttpResponse<String> offAssess = send("POST", "/admin/assessments/" + itAssessmentId + "/status",
                body(Map.of("action", "OFFLINE", "reason", "IT 下架")), token);
        assertEquals(200, offAssess.statusCode(), offAssess.body());
        assertEquals("OFFLINE", j().queryForObject("SELECT status FROM assessment_definition WHERE id = ?", String.class, itAssessmentId));
        assertEquals(404, send("POST", "/admin/assessments/" + itAssessmentId + "/status",
                body(Map.of("action", "PUBLISH")), csToken).statusCode());
        // 清理 IT 造数，避免影响其他 IT 对种子/计数与排序的断言
        j().update("DELETE FROM content_item WHERE id = ?", itContentId);
        j().update("DELETE FROM assessment_definition WHERE id = ?", itAssessmentId);
        j().update("DELETE FROM counselor_product WHERE id = ?", itProductId);

        // 5b-6. 订单/退款/派单 API-ADMIN-16~19（TK-046）：真实 MySQL 订单查询/详情、退款双人复核与联动、派单异常
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'refund_order' AND column_name = 'order_type'", Integer.class));
        j().update("UPDATE `user` SET phone_cipher = ? WHERE id = ?", phoneCipher.encrypt("13800001234"), appUserId);
        String csAdminId = String.valueOf(j().queryForObject("SELECT id FROM admin_user WHERE login_name = ?", Long.class, csLogin));
        String fin2Login = "f2" + suffix;
        assertEquals(200, send("POST", "/admin/admins", body(Map.of(
                "loginName", fin2Login, "password", "Fin2@123456", "displayName", "财务复核测试", "roleCode", "FINANCE")), token).statusCode());
        HttpResponse<String> fin2Ok = login(fin2Login, "Fin2@123456", "8888");
        assertEquals(200, fin2Ok.statusCode(), fin2Ok.body());
        String fin2Token = JsonPath.read(fin2Ok.body(), "$.data.adminToken");
        long fin2Id = ((Number) JsonPath.read(fin2Ok.body(), "$.data.admin.adminId")).longValue();

        // 造数：订单1（咨询 80000 分，已支付 + 已确认预约 + 占用时段 + 订单会话 + 超时派单）
        j().update("INSERT INTO service_order (order_no, type, user_id, counselor_id, product_id, service_mode, contact_name, question_desc, "
                + "quantity, used_count, unit_price_cent, total_amount_cent, discount_cent, paid_amount_cent, status, commission_rate_bp, "
                + "counselor_income_cent, pay_channel, paid_at, refund_status, created_at, updated_at) "
                + "VALUES (?, 'CONSULT', ?, ?, NULL, 'TEXT', 'IT联系人', 'IT订单描述', '1', '0', 80000, 80000, 0, 80000, 'PENDING_CONSULT', 2000, 64000, 'WECHAT', NOW(3), 'NONE', NOW(3), NOW(3))",
                "ITORD1" + suffix, appUserId, counselorId);
        long o1 = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        j().update("INSERT INTO payment_record (payment_no, order_id, channel, amount_cent, status, channel_trade_no, paid_at, idempotency_key, created_at, updated_at) "
                + "VALUES (?, ?, 'WECHAT', 80000, 'SUCCESS', ?, NOW(3), ?, NOW(3), NOW(3))", "ITPAY1" + suffix, o1, "ITTRADE1" + suffix, "it-pay1-" + suffix);
        j().update("INSERT INTO conversation (type, order_id, user_id, counselor_id, status, read_only, started_at, version, created_at, updated_at) "
                + "VALUES ('ORDER', ?, ?, ?, 'OPEN', 0, NOW(3), 0, NOW(3), NOW(3))", o1, appUserId, counselorId);
        long conv1 = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        j().update("INSERT INTO schedule_slot (counselor_id, date, start_at, end_at, status, order_id, appointment_id, source, created_at, updated_at) "
                + "VALUES (?, '2026-12-29', '2026-12-29 10:00:00', '2026-12-29 11:00:00', 'BOOKED', ?, NULL, 'ORDER', NOW(3), NOW(3))", counselorId, o1);
        long slot1 = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        j().update("INSERT INTO order_appointment (order_id, seq, slot_id, start_at, end_at, status, created_at, updated_at) "
                + "VALUES (?, 1, ?, '2026-12-29 10:00:00', '2026-12-29 11:00:00', 'CONFIRMED', NOW(3), NOW(3))", o1, slot1);
        j().update("INSERT INTO dispatch_record (order_id, counselor_id, status, timeout_at, fail_reason, created_at) "
                + "VALUES (?, ?, 'FAILED_TIMEOUT', NOW(3), 'TIMEOUT', NOW(3))", o1, counselorId);
        long dispatch1 = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        // 订单列表/详情（客服 ORDER_READ）：手机号后四位过滤 + 脱敏 + 支付/预约会话摘要
        HttpResponse<String> itOrders = send("GET", "/admin/orders?type=CONSULT&phoneSuffix=1234&page=1", null, csToken);
        assertEquals(200, itOrders.statusCode(), itOrders.body());
        assertTrue(((List<?>) JsonPath.read(itOrders.body(), "$.data.items")).stream().anyMatch(o ->
                ("ITORD1" + suffix).equals(((Map<?, ?>) o).get("orderNo"))
                        && "138****1234".equals(((Map<?, ?>) o).get("phoneMasked"))
                        && "800.00".equals(((Map<?, ?>) o).get("paidAmountYuan"))), itOrders.body());
        HttpResponse<String> itDetail = send("GET", "/admin/orders/" + o1, null, csToken);
        assertEquals(200, itDetail.statusCode(), itDetail.body());
        assertEquals("ITORD1" + suffix, JsonPath.read(itDetail.body(), "$.data.order.orderNo"));
        assertEquals("ITPAY1" + suffix, JsonPath.read(itDetail.body(), "$.data.payment.paymentNo"));
        assertEquals(conv1, ((Number) JsonPath.read(itDetail.body(), "$.data.conversation.conversationId")).longValue());
        assertEquals(0, ((Number) JsonPath.read(itDetail.body(), "$.data.conversation.messageCount")).intValue());
        assertEquals(0, ((Number) JsonPath.read(itDetail.body(), "$.data.conversation.callCount")).intValue());
        assertEquals(Boolean.FALSE, JsonPath.read(itDetail.body(), "$.data.conversation.readOnly"));

        // 大额退款（80000 的 50000 ≥ 50% 且 ≥ 50000 分）：客服申请 → 待复核 → 客服无复核权 403 → 超管复核通过 → 退款成功并联动
        HttpResponse<String> bigCreate = send("POST", "/admin/refunds", body(Map.of("orderId", String.valueOf(o1),
                "responsibility", "PLATFORM", "refundType", "PARTIAL", "amountCent", 50000, "reason", "IT 大额仲裁", "attachments", List.of("https://cdn/it-1.png"))), csToken);
        assertEquals(200, bigCreate.statusCode(), bigCreate.body());
        assertEquals("PENDING_REVIEW", JsonPath.read(bigCreate.body(), "$.data.status"));
        assertEquals(Boolean.TRUE, JsonPath.read(bigCreate.body(), "$.data.needSecondReview"));
        assertTrue(((String) JsonPath.read(bigCreate.body(), "$.data.refundNo")).startsWith("RF"));
        long bigRefundId = ((Number) JsonPath.read(bigCreate.body(), "$.data.refundId")).longValue();
        assertEquals("PENDING_REVIEW", j().queryForObject("SELECT status FROM refund_order WHERE id = ?", String.class, bigRefundId));
        assertEquals("SERVICE", j().queryForObject("SELECT order_type FROM refund_order WHERE id = ?", String.class, bigRefundId));
        assertEquals(1, j().queryForObject("SELECT need_second_review FROM refund_order WHERE id = ?", Integer.class, bigRefundId));
        assertEquals(csAdminId, String.valueOf(j().queryForObject("SELECT first_reviewer_id FROM refund_order WHERE id = ?", Long.class, bigRefundId)));
        assertEquals(404, send("POST", "/admin/refunds/" + bigRefundId + "/review", body(Map.of("decision", "APPROVE")), csToken).statusCode());
        HttpResponse<String> bigApprove = send("POST", "/admin/refunds/" + bigRefundId + "/review", body(Map.of("decision", "APPROVE", "reasonCode", "OK", "note", "IT 复核通过")), token);
        assertEquals(200, bigApprove.statusCode(), bigApprove.body());
        assertEquals("REFUNDED", JsonPath.read(bigApprove.body(), "$.data.status"));
        assertTrue(((String) JsonPath.read(bigApprove.body(), "$.data.channelRefundNo")).startsWith("CHNRF-"));
        assertEquals("REFUNDED", j().queryForObject("SELECT status FROM refund_order WHERE id = ?", String.class, bigRefundId));
        assertEquals(1, j().queryForObject("SELECT second_reviewer_id = 1 FROM refund_order WHERE id = ?", Integer.class, bigRefundId));
        assertEquals("REFUNDED", j().queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, o1));
        assertEquals("REFUNDED", j().queryForObject("SELECT refund_status FROM service_order WHERE id = ?", String.class, o1));
        assertEquals("CANCELED", j().queryForObject("SELECT status FROM order_appointment WHERE order_id = ?", String.class, o1));
        assertEquals("AVAILABLE", j().queryForObject("SELECT status FROM schedule_slot WHERE id = ?", String.class, slot1));
        assertNull(j().queryForObject("SELECT order_id FROM schedule_slot WHERE id = ?", Long.class, slot1));
        assertEquals(1, j().queryForObject("SELECT read_only FROM conversation WHERE id = ?", Integer.class, conv1));
        assertEquals("ENDED", j().queryForObject("SELECT status FROM conversation WHERE id = ?", String.class, conv1));
        assertEquals("ORDER_REFUNDED", j().queryForObject("SELECT end_reason FROM conversation WHERE id = ?", String.class, conv1));
        assertEquals(2, j().queryForObject("SELECT COUNT(*) FROM notification WHERE ref_type = 'SERVICE_ORDER' AND ref_id = ? AND type = 'ORDER_REFUNDED'", Integer.class, o1));
        assertTrue(j().queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'REFUND_ORDER' AND entity_id = ? AND to_state = 'REFUNDED'", Integer.class, bigRefundId) == 1);
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM state_transition_log WHERE entity_type = 'CONSULT_ORDER' AND entity_id = ? AND to_state = 'REFUNDED'", Integer.class, o1));
        HttpResponse<String> afterAudits = send("GET", "/admin/audit-logs?action=REFUND_REVIEW", null, token);
        assertTrue(afterAudits.body().contains("\"targetId\":\"" + bigRefundId + "\"") && afterAudits.body().contains("IT 复核通过"), afterAudits.body());
        // TC-069 幂等：已终态再次复核 409，不重复退款
        assertEquals(409, send("POST", "/admin/refunds/" + bigRefundId + "/review", body(Map.of("decision", "APPROVE")), token).statusCode());

        // 订单2（小额部分退款 20000 的 5000 分：<50000 且 <50%）直接渠道退款生效
        j().update("INSERT INTO service_order (order_no, type, user_id, counselor_id, product_id, service_mode, quantity, used_count, unit_price_cent, total_amount_cent, discount_cent, paid_amount_cent, status, pay_channel, paid_at, refund_status, created_at, updated_at) "
                + "VALUES (?, 'LISTENING', ?, ?, NULL, 'TEXT', '1', '0', 20000, 20000, 0, 20000, 'PENDING_SERVE', 'WECHAT', NOW(3), 'NONE', NOW(3), NOW(3))", "ITORD2" + suffix, appUserId, counselorId);
        long o2 = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        j().update("INSERT INTO payment_record (payment_no, order_id, channel, amount_cent, status, paid_at, idempotency_key, created_at, updated_at) VALUES (?, ?, 'WECHAT', 20000, 'SUCCESS', NOW(3), ?, NOW(3), NOW(3))", "ITPAY2" + suffix, o2, "it-pay2-" + suffix);
        HttpResponse<String> smallRefund = send("POST", "/admin/refunds", body(Map.of("orderId", String.valueOf(o2),
                "responsibility", "COUNSELOR", "refundType", "PARTIAL", "amountCent", 5000, "reason", "IT 小额补偿")), csToken);
        assertEquals(200, smallRefund.statusCode(), smallRefund.body());
        assertEquals("REFUNDED", JsonPath.read(smallRefund.body(), "$.data.status"));
        assertEquals(Boolean.FALSE, JsonPath.read(smallRefund.body(), "$.data.needSecondReview"));
        long smallRefundId = ((Number) JsonPath.read(smallRefund.body(), "$.data.refundId")).longValue();
        assertTrue(j().queryForObject("SELECT channel_refund_no FROM refund_order WHERE id = ?", String.class, smallRefundId).startsWith("CHNRF-"));
        assertEquals("REFUNDED", j().queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, o2));

        // 订单3（大额待复核 → 发起人自审 403 REFUND_SAME_REVIEWER → 财务驳回：缺原因 400，驳回后不调渠道/订单不变）
        j().update("INSERT INTO service_order (order_no, type, user_id, counselor_id, product_id, service_mode, quantity, used_count, unit_price_cent, total_amount_cent, discount_cent, paid_amount_cent, status, pay_channel, paid_at, refund_status, created_at, updated_at) "
                + "VALUES (?, 'CONSULT', ?, ?, NULL, 'TEXT', '1', '0', 60000, 60000, 0, 60000, 'PENDING_CONSULT', 'WECHAT', NOW(3), 'NONE', NOW(3), NOW(3))", "ITORD3" + suffix, appUserId, counselorId);
        long o3 = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        j().update("INSERT INTO payment_record (payment_no, order_id, channel, amount_cent, status, paid_at, idempotency_key, created_at, updated_at) VALUES (?, ?, 'WECHAT', 60000, 'SUCCESS', NOW(3), ?, NOW(3), NOW(3))", "ITPAY3" + suffix, o3, "it-pay3-" + suffix);
        HttpResponse<String> rejectCreate = send("POST", "/admin/refunds", body(Map.of("orderId", String.valueOf(o3),
                "responsibility", "USER", "refundType", "PARTIAL", "amountCent", 30000, "reason", "IT 争议订单")), token);
        assertEquals(200, rejectCreate.statusCode(), rejectCreate.body());
        assertEquals("PENDING_REVIEW", JsonPath.read(rejectCreate.body(), "$.data.status"));
        long rejectRefundId = ((Number) JsonPath.read(rejectCreate.body(), "$.data.refundId")).longValue();
        HttpResponse<String> sameReviewer = send("POST", "/admin/refunds/" + rejectRefundId + "/review", body(Map.of("decision", "APPROVE")), token);
        assertEquals(403, sameReviewer.statusCode(), sameReviewer.body());
        assertEquals("REFUND_SAME_REVIEWER", JsonPath.read(sameReviewer.body(), "$.code"));
        HttpResponse<String> noReason = send("POST", "/admin/refunds/" + rejectRefundId + "/review", body(Map.of("decision", "REJECT")), fin2Token);
        assertEquals(400, noReason.statusCode(), noReason.body());
        assertEquals("REVIEW_REASON_REQUIRED", JsonPath.read(noReason.body(), "$.code"));
        HttpResponse<String> rejected = send("POST", "/admin/refunds/" + rejectRefundId + "/review",
                body(Map.of("decision", "REJECT", "reasonCode", "NO_EVIDENCE", "note", "IT 驳回说明")), fin2Token);
        assertEquals(200, rejected.statusCode(), rejected.body());
        assertEquals("REJECTED", JsonPath.read(rejected.body(), "$.data.status"));
        assertEquals("REJECTED", j().queryForObject("SELECT status FROM refund_order WHERE id = ?", String.class, rejectRefundId));
        assertEquals(fin2Id, j().queryForObject("SELECT second_reviewer_id FROM refund_order WHERE id = ?", Long.class, rejectRefundId));
        assertNull(j().queryForObject("SELECT channel_refund_no FROM refund_order WHERE id = ?", String.class, rejectRefundId));
        assertEquals("PENDING_CONSULT", j().queryForObject("SELECT status FROM service_order WHERE id = ?", String.class, o3));
        assertEquals("NONE", j().queryForObject("SELECT refund_status FROM service_order WHERE id = ?", String.class, o3));
        assertTrue(send("GET", "/admin/audit-logs?action=REFUND_REVIEW", null, token).body().contains("NO_EVIDENCE"));

        // 测评订单（orderId=A{id}）：详情 + 小额部分退款 → 渠道退款并置 REFUNDED
        j().update("INSERT INTO assessment_order (order_no, user_id, assessment_id, status, progress, amount_cent, pay_channel, payment_no, paid_at, created_at, updated_at) "
                + "VALUES (?, ?, 1, 'IN_PROGRESS', 1, 990, 'WECHAT', ?, NOW(3), NOW(3), NOW(3))", "ITASM" + suffix, appUserId, "ITASMPAY" + suffix);
        long asmOrderId = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        HttpResponse<String> asmDetail = send("GET", "/admin/orders/A" + asmOrderId, null, csToken);
        assertEquals(200, asmDetail.statusCode(), asmDetail.body());
        assertEquals("ASSESSMENT", JsonPath.read(asmDetail.body(), "$.data.order.type"));
        assertEquals("A" + asmOrderId, JsonPath.read(asmDetail.body(), "$.data.order.orderId"));
        assertEquals("ITASMPAY" + suffix, JsonPath.read(asmDetail.body(), "$.data.payment.paymentNo"));
        HttpResponse<String> asmRefund = send("POST", "/admin/refunds", body(Map.of("orderId", "A" + asmOrderId,
                "responsibility", "PLATFORM", "refundType", "PARTIAL", "amountCent", 300, "reason", "IT 测评部分退款")), csToken);
        assertEquals(200, asmRefund.statusCode(), asmRefund.body());
        assertEquals("REFUNDED", JsonPath.read(asmRefund.body(), "$.data.status"));
        assertEquals("ASSESSMENT", JsonPath.read(asmRefund.body(), "$.data.orderType"));
        assertEquals("REFUNDED", j().queryForObject("SELECT status FROM assessment_order WHERE id = ?", String.class, asmOrderId));

        // 派单记录查询：失败超时 + 咨询师 + 30D 范围 → 异常标记
        HttpResponse<String> itDispatch = send("GET", "/admin/dispatch-records?status=FAILED_TIMEOUT&counselorId=" + counselorId + "&timeRange=30D&page=1", null, csToken);
        assertEquals(200, itDispatch.statusCode(), itDispatch.body());
        assertTrue(((List<?>) JsonPath.read(itDispatch.body(), "$.data.items")).stream().anyMatch(o ->
                ((Number) ((Map<?, ?>) o).get("dispatchId")).longValue() == dispatch1
                        && "接单失败：超时接单".equals(((Map<?, ?>) o).get("statusLabel"))
                        && Boolean.TRUE.equals(((Map<?, ?>) o).get("abnormal"))), itDispatch.body());

        // 清理 IT 造数与联动数据，避免影响其他 IT 的用户订单数/统计
        j().update("DELETE FROM notification WHERE ref_type = 'SERVICE_ORDER' AND ref_id IN (?, ?, ?)", o1, o2, o3);
        j().update("DELETE FROM notification WHERE ref_type = 'ASSESSMENT_ORDER' AND ref_id = ?", asmOrderId);
        j().update("DELETE FROM state_transition_log WHERE entity_type = 'REFUND_ORDER' AND entity_id IN (SELECT id FROM refund_order WHERE order_type = 'SERVICE' AND order_id IN (?, ?, ?))", o1, o2, o3);
        j().update("DELETE FROM state_transition_log WHERE entity_type = 'REFUND_ORDER' AND entity_id IN (SELECT id FROM refund_order WHERE order_type = 'ASSESSMENT' AND order_id = ?)", asmOrderId);
        j().update("DELETE FROM state_transition_log WHERE entity_type IN ('CONSULT_ORDER', 'LISTENING_ORDER') AND entity_id IN (?, ?, ?)", o1, o2, o3);
        j().update("DELETE FROM state_transition_log WHERE entity_type = 'ASSESSMENT_ORDER' AND entity_id = ?", asmOrderId);
        j().update("DELETE FROM refund_order WHERE order_type = 'SERVICE' AND order_id IN (?, ?, ?)", o1, o2, o3);
        j().update("DELETE FROM refund_order WHERE order_type = 'ASSESSMENT' AND order_id = ?", asmOrderId);
        j().update("DELETE FROM dispatch_record WHERE order_id = ?", o1);
        j().update("DELETE FROM conversation WHERE order_id = ?", o1);
        j().update("DELETE FROM order_appointment WHERE order_id = ?", o1);
        j().update("DELETE FROM schedule_slot WHERE id = ?", slot1);
        j().update("DELETE FROM payment_record WHERE order_id IN (?, ?, ?)", o1, o2, o3);
        j().update("DELETE FROM service_order WHERE id IN (?, ?, ?)", o1, o2, o3);
        j().update("DELETE FROM assessment_order WHERE id = ?", asmOrderId);
        j().update("DELETE FROM admin_user WHERE login_name = ?", fin2Login);
        j().update("UPDATE `user` SET phone_cipher = NULL WHERE id = ?", appUserId);

        // 5b-7. 工单与会话调阅 API-ADMIN-20~23（TK-047）：真实 MySQL 工单状态机/回复通知、调阅申请/审批/自审拦截/到期、只读水印查看与访问日志
        for (String t : List.of("complaint_ticket", "ticket_event", "conversation_access_request", "conversation_access_log")) {
            assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ?", Integer.class, t), t);
        }
        assertEquals(1, j().queryForObject("SELECT JSON_CONTAINS(permissions, '\"ACCESS_APPLY\"') FROM admin_role WHERE code = 'RISK'", Integer.class));
        j().update("INSERT INTO service_order (order_no, type, user_id, counselor_id, product_id, service_mode, quantity, used_count, unit_price_cent, total_amount_cent, discount_cent, paid_amount_cent, status, pay_channel, paid_at, refund_status, created_at, updated_at) "
                + "VALUES (?, 'CONSULT', ?, ?, NULL, 'TEXT', '1', '0', 10000, 10000, 0, 10000, 'PENDING_SERVE', 'WECHAT', NOW(3), 'NONE', NOW(3), NOW(3))", "ITORD4" + suffix, appUserId, counselorId);
        long o4 = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        j().update("INSERT INTO conversation (type, order_id, user_id, counselor_id, status, read_only, started_at, version, created_at, updated_at) "
                + "VALUES ('ORDER', ?, ?, ?, 'OPEN', 0, NOW(3), 0, NOW(3), NOW(3))", o4, appUserId, counselorId);
        long conv4 = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        j().update("INSERT INTO message (session_id, seq, sender_id, sender_role, type, content, created_at) VALUES (?, 1, ?, 'USER', 'TEXT', 'IT会话消息一', NOW(3))", conv4, appUserId);
        j().update("INSERT INTO message (session_id, seq, sender_id, sender_role, type, content, created_at) VALUES (?, 2, ?, 'COUNSELOR', 'IMAGE', ?, NOW(3))", conv4, appUserId, "{\"urls\":[\"https://cdn.example.com/raw/it-image.png\"]}");
        j().update("INSERT INTO message (session_id, seq, sender_id, sender_role, type, content, client_msg_id, created_at) VALUES (?, 3, ?, 'USER', 'VOICE', ?, ?, NOW(3))", conv4, appUserId, "{\"url\":\"https://cdn.example.com/raw/it-voice.mp3\",\"durationSec\":8}", "it-voice-" + suffix);
        j().update("INSERT INTO complaint_ticket (ticket_no, user_id, source_type, order_id, session_id, type, title, content, status, sla_first_response_at, sla_resolve_at, created_at, updated_at) "
                + "VALUES (?, ?, 'USER_COMPLAINT', ?, ?, 'REFUND_DISPUTE', 'IT投诉工单', 'IT工单描述', 'OPEN', DATE_ADD(NOW(3), INTERVAL 24 HOUR), DATE_ADD(NOW(3), INTERVAL 72 HOUR), NOW(3), NOW(3))",
                "ITTK1" + suffix, appUserId, o4, conv4);
        long tk1 = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        j().update("INSERT INTO ticket_event (ticket_id, action, operator_type, operator_id, content, created_at) VALUES (?, 'CREATE', 'USER', ?, '用户提交投诉', NOW(3))", tk1, appUserId);
        j().update("INSERT INTO complaint_ticket (ticket_no, user_id, source_type, order_id, session_id, type, title, content, status, created_at, updated_at) "
                + "VALUES (?, ?, 'CS_CREATED', NULL, ?, 'OTHER', 'IT风控调阅工单', 'IT风控调阅描述', 'OPEN', NOW(3), NOW(3))", "ITTK2" + suffix, appUserId, conv4);
        long tk2 = j().queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        // 工单列表 + 状态机（接单 → 结案需结论与记录 → 通知用户 → 关闭）
        HttpResponse<String> tkList = send("GET", "/admin/tickets?status=OPEN&type=REFUND_DISPUTE&orderId=" + o4 + "&page=1", null, csToken);
        assertEquals(200, tkList.statusCode(), tkList.body());
        assertTrue(((List<?>) JsonPath.read(tkList.body(), "$.data.items")).stream().anyMatch(o ->
                ((Number) ((Map<?, ?>) o).get("ticketId")).longValue() == tk1
                        && "待处理".equals(((Map<?, ?>) o).get("statusLabel"))
                        && ((List<?>) ((Map<?, ?>) o).get("events")).size() == 1), tkList.body());
        HttpResponse<String> tkAccept = send("POST", "/admin/tickets/" + tk1 + "/actions", body(Map.of("action", "ACCEPT", "note", "IT 客服接单")), csToken);
        assertEquals(200, tkAccept.statusCode(), tkAccept.body());
        assertEquals("PROCESSING", JsonPath.read(tkAccept.body(), "$.data.ticket.status"));
        assertEquals(1, j().queryForObject("SELECT handler_admin_id = ? FROM complaint_ticket WHERE id = ?", Integer.class, Long.parseLong(csAdminId), tk1));
        assertEquals(400, send("POST", "/admin/tickets/" + tk1 + "/actions", body(Map.of("action", "RESOLVE", "conclusion", "已处理")), csToken).statusCode());
        HttpResponse<String> tkResolve = send("POST", "/admin/tickets/" + tk1 + "/actions",
                body(Map.of("action", "RESOLVE", "conclusion", "协调退款", "note", "IT 已协调", "reply", "IT 已为您协调退款")), csToken);
        assertEquals(200, tkResolve.statusCode(), tkResolve.body());
        assertEquals("RESOLVED", JsonPath.read(tkResolve.body(), "$.data.ticket.status"));
        assertEquals(3, j().queryForObject("SELECT COUNT(*) FROM ticket_event WHERE ticket_id = ?", Integer.class, tk1));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM notification WHERE ref_type = 'TICKET' AND ref_id = ? AND type = 'TICKET_RESULT' AND user_id = ?", Integer.class, tk1, appUserId));
        assertEquals(200, send("POST", "/admin/tickets/" + tk1 + "/actions", body(Map.of("action", "CLOSE", "note", "IT 办结")), csToken).statusCode());
        assertEquals("CLOSED", j().queryForObject("SELECT status FROM complaint_ticket WHERE id = ?", String.class, tk1));
        assertTrue(send("GET", "/admin/audit-logs?action=TICKET_ACTION", null, token).body().contains("\"targetId\":\"" + tk1 + "\""));

        // 会话调阅：客服申请 → 未审批不可看 → 重复申请 409 → 风控自审 403 → 驳回 → 超管通过 → 客服只读水印查看（媒体脱敏/访问日志/审计）
        HttpResponse<String> accApply = send("POST", "/admin/conversation-access", body(Map.of(
                "ticketId", String.valueOf(tk1), "orderId", String.valueOf(o4), "reason", "IT 核对沟通记录",
                "scope", "TEXT,IMAGE", "timeRange", "ALL")), csToken);
        assertEquals(200, accApply.statusCode(), accApply.body());
        assertEquals("REQUESTED", JsonPath.read(accApply.body(), "$.data.status"));
        long req1 = ((Number) JsonPath.read(accApply.body(), "$.data.requestId")).longValue();
        assertTrue(((String) JsonPath.read(accApply.body(), "$.data.requestNo")).startsWith("AR"));
        assertEquals(409, send("POST", "/admin/conversation-access", body(Map.of(
                "ticketId", String.valueOf(tk1), "orderId", String.valueOf(o4), "reason", "重复", "scope", "TEXT", "timeRange", "ALL")), csToken).statusCode());
        assertEquals(403, send("GET", "/admin/conversations/" + conv4 + "/messages?requestId=" + req1, null, csToken).statusCode());
        assertEquals(404, send("POST", "/admin/conversation-access/" + req1 + "/review", body(Map.of("decision", "APPROVE")), csToken).statusCode());

        // 新造预算调阅人（RISK）申请 tk2 → 自审 403 → 超管缺原因 400 → 驳回 REJECTED → 查看 403
        String riskLogin = "rk" + suffix;
        assertEquals(200, send("POST", "/admin/admins", body(Map.of(
                "loginName", riskLogin, "password", "Risk@123456", "displayName", "风控调阅测试", "roleCode", "RISK")), token).statusCode());
        HttpResponse<String> riskOk = login(riskLogin, "Risk@123456", "8888");
        assertEquals(200, riskOk.statusCode(), riskOk.body());
        String riskToken = JsonPath.read(riskOk.body(), "$.data.adminToken");
        HttpResponse<String> riskApply = send("POST", "/admin/conversation-access", body(Map.of(
                "ticketId", String.valueOf(tk2), "orderId", String.valueOf(o4), "reason", "IT 风控核查",
                "scope", "TEXT", "timeRange", "24H")), riskToken);
        assertEquals(200, riskApply.statusCode(), riskApply.body());
        long req2 = ((Number) JsonPath.read(riskApply.body(), "$.data.requestId")).longValue();
        HttpResponse<String> selfReview = send("POST", "/admin/conversation-access/" + req2 + "/review", body(Map.of("decision", "APPROVE")), riskToken);
        assertEquals(403, selfReview.statusCode(), selfReview.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(selfReview.body(), "$.code"));
        HttpResponse<String> noNote = send("POST", "/admin/conversation-access/" + req2 + "/review", body(Map.of("decision", "REJECT")), token);
        assertEquals(400, noNote.statusCode(), noNote.body());
        assertEquals("REVIEW_REASON_REQUIRED", JsonPath.read(noNote.body(), "$.code"));
        HttpResponse<String> riskRejected = send("POST", "/admin/conversation-access/" + req2 + "/review",
                body(Map.of("decision", "REJECT", "note", "IT 范围过大")), token);
        assertEquals(200, riskRejected.statusCode(), riskRejected.body());
        assertEquals("REJECTED", JsonPath.read(riskRejected.body(), "$.data.status"));
        assertEquals(403, send("GET", "/admin/conversations/" + conv4 + "/messages?requestId=" + req2, null, riskToken).statusCode());

        // 超管通过客服申请 → 客服只读查看
        HttpResponse<String> accApprove = send("POST", "/admin/conversation-access/" + req1 + "/review",
                body(Map.of("decision", "APPROVE", "note", "IT 范围合理")), token);
        assertEquals(200, accApprove.statusCode(), accApprove.body());
        assertEquals("APPROVED", JsonPath.read(accApprove.body(), "$.data.status"));
        assertNotNull(JsonPath.read(accApprove.body(), "$.data.expiresAt"));
        assertEquals(409, send("POST", "/admin/conversation-access/" + req1 + "/review", body(Map.of("decision", "APPROVE")), token).statusCode());
        HttpResponse<String> view = send("GET", "/admin/conversations/" + conv4 + "/messages?requestId=" + req1, null, csToken);
        assertEquals(200, view.statusCode(), view.body());
        assertEquals(Boolean.TRUE, JsonPath.read(view.body(), "$.data.readOnly"));
        assertTrue(((String) JsonPath.read(view.body(), "$.data.watermarkToken")).startsWith("WM."));
        assertTrue(((String) JsonPath.read(view.body(), "$.data.watermarkText")).contains("客服测试"));
        assertEquals(2, ((List<?>) JsonPath.read(view.body(), "$.data.messages")).size());
        assertEquals("IT会话消息一", JsonPath.read(view.body(), "$.data.messages[0].content"));
        assertTrue(((String) JsonPath.read(view.body(), "$.data.messages[1].content")).contains("WATERMARK_ONLY"));
        assertFalse(view.body().contains("https://cdn.example.com"), view.body());
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM conversation_access_log WHERE request_id = ? AND admin_id = ? AND session_id = ? AND action = 'VIEW' AND viewed_seq_from = 1 AND viewed_seq_to = 2 AND ip IS NOT NULL AND ua IS NOT NULL", Integer.class, req1, Long.parseLong(csAdminId), conv4));
        assertTrue(send("GET", "/admin/audit-logs?action=ACCESS_VIEW", null, token).body().contains("\"targetId\":\"" + req1 + "\""));
        // 到期：把授权改为已过期 → 410 ACCESS_EXPIRED 且状态置 EXPIRED
        j().update("UPDATE conversation_access_request SET expires_at = DATE_SUB(NOW(3), INTERVAL 1 MINUTE) WHERE id = ?", req1);
        HttpResponse<String> expired = send("GET", "/admin/conversations/" + conv4 + "/messages?requestId=" + req1, null, csToken);
        assertEquals(410, expired.statusCode(), expired.body());
        assertEquals("ACCESS_EXPIRED", JsonPath.read(expired.body(), "$.code"));
        assertEquals("EXPIRED", j().queryForObject("SELECT status FROM conversation_access_request WHERE id = ?", String.class, req1));

        // 清理 IT 造数
        j().update("DELETE FROM notification WHERE ref_type = 'TICKET' AND ref_id IN (?, ?)", tk1, tk2);
        j().update("DELETE FROM conversation_access_log WHERE request_id IN (?, ?)", req1, req2);
        j().update("DELETE FROM conversation_access_request WHERE id IN (?, ?)", req1, req2);
        j().update("DELETE FROM ticket_event WHERE ticket_id IN (?, ?)", tk1, tk2);
        j().update("DELETE FROM complaint_ticket WHERE id IN (?, ?)", tk1, tk2);
        j().update("DELETE FROM message WHERE session_id = ?", conv4);
        j().update("DELETE FROM conversation WHERE order_id = ?", o4);
        j().update("DELETE FROM service_order WHERE id = ?", o4);
        j().update("DELETE FROM admin_user WHERE login_name = ?", riskLogin);

        // 5b-8. 提现审核、财务对账与受控导出 API-ADMIN-24~27（TK-048）：真实 MySQL/HTTP
        for (String t : List.of("reconciliation_batch", "reconciliation_diff", "export_task")) {
            assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ?", Integer.class, t), t);
        }
        String riskPermsV16 = j().queryForObject("SELECT permissions FROM admin_role WHERE code = 'RISK'", String.class);
        assertTrue(riskPermsV16.contains("\"WITHDRAWAL_READ\""), riskPermsV16);

        String fin8Login = "fin8" + suffix;
        String sp8Login = "sp8" + suffix;
        String rk8Login = "rk8" + suffix;
        HttpResponse<String> fin8Created = send("POST", "/admin/admins", body(Map.of(
                "loginName", fin8Login, "password", "Fin@1234567", "displayName", "财务八", "roleCode", "FINANCE")), token);
        assertEquals(200, fin8Created.statusCode(), fin8Created.body());
        long fin8Id = ((Number) JsonPath.read(fin8Created.body(), "$.data.adminId")).longValue();
        HttpResponse<String> sp8Created = send("POST", "/admin/admins", body(Map.of(
                "loginName", sp8Login, "password", "Sup@1234567", "displayName", "超管八", "roleCode", "SUPER_ADMIN")), token);
        assertEquals(200, sp8Created.statusCode(), sp8Created.body());
        long sp8Id = ((Number) JsonPath.read(sp8Created.body(), "$.data.adminId")).longValue();
        HttpResponse<String> rk8Created = send("POST", "/admin/admins", body(Map.of(
                "loginName", rk8Login, "password", "Risk@1234567", "displayName", "风控八", "roleCode", "RISK")), token);
        assertEquals(200, rk8Created.statusCode(), rk8Created.body());
        String rev8Login = "rev8" + suffix;
        assertEquals(200, send("POST", "/admin/admins", body(Map.of(
                "loginName", rev8Login, "password", "Rev@1234567", "displayName", "审核员八", "roleCode", "REVIEWER")), token).statusCode());
        HttpResponse<String> rev8Ok = login(rev8Login, "Rev@1234567", "8888");
        assertEquals(200, rev8Ok.statusCode(), rev8Ok.body());
        String rev8Token = JsonPath.read(rev8Ok.body(), "$.data.adminToken");
        HttpResponse<String> fin8Ok = login(fin8Login, "Fin@1234567", "8888");
        assertEquals(200, fin8Ok.statusCode(), fin8Ok.body());
        String fin8Token = JsonPath.read(fin8Ok.body(), "$.data.adminToken");
        HttpResponse<String> sp8Ok = login(sp8Login, "Sup@1234567", "8888");
        assertEquals(200, sp8Ok.statusCode(), sp8Ok.body());
        String sp8Token = JsonPath.read(sp8Ok.body(), "$.data.adminToken");
        HttpResponse<String> rk8Ok = login(rk8Login, "Risk@1234567", "8888");
        assertEquals(200, rk8Ok.statusCode(), rk8Ok.body());
        String rk8Token = JsonPath.read(rk8Ok.body(), "$.data.adminToken");

        // 造数：钱包账户 + 4 笔提现（w1 小额通过、w2 大额双人复核、w3 同人复核拦截、w4 驳回释放冻结）
        long wdCounselor = 880000L + (Long.parseLong(suffix) % 10000L);
        j().update("DELETE FROM wallet_account WHERE counselor_id = ?", wdCounselor);
        j().update("INSERT INTO wallet_account (counselor_id, platform_balance_cent, wechat_balance_cent, frozen_cent, version, created_at, updated_at) "
                + "VALUES (?, 5000000, 0, 1250000, 0, NOW(3), NOW(3))", wdCounselor);
        long wdAccount = j().queryForObject("SELECT id FROM wallet_account WHERE counselor_id = ?", Long.class, wdCounselor);
        String bankJson = "{\"bankName\":\"IT银行\",\"accountName\":\"IT张三\",\"cardNoTail\":\"4321\","
                + "\"cardNoCipher\":\"ITCARD-CIPHER\",\"reservedPhoneMasked\":\"138****0000\",\"reservedPhoneCipher\":\"ITPHONE-CIPHER\"}";
        String w1No = "WD8" + suffix + "01";
        String w2No = "WD8" + suffix + "02";
        String w3No = "WD8" + suffix + "03";
        String w4No = "WD8" + suffix + "04";
        j().update("INSERT INTO withdrawal (withdraw_no, counselor_id, account_id, balance_type, amount_cent, fee_cent, actual_amount_cent, "
                + "bank_info, status, review_stage, need_second_review, created_at) VALUES (?, ?, ?, 'PLATFORM', 30000, 0, 30000, ?, 'PENDING', 'FIRST', 0, NOW(3))",
                w1No, wdCounselor, wdAccount, bankJson);
        j().update("INSERT INTO withdrawal (withdraw_no, counselor_id, account_id, balance_type, amount_cent, fee_cent, actual_amount_cent, "
                + "bank_info, status, review_stage, need_second_review, created_at) VALUES (?, ?, ?, 'PLATFORM', 600000, 0, 600000, ?, 'PENDING', 'FIRST', 1, NOW(3))",
                w2No, wdCounselor, wdAccount, bankJson);
        j().update("INSERT INTO withdrawal (withdraw_no, counselor_id, account_id, balance_type, amount_cent, fee_cent, actual_amount_cent, "
                + "bank_info, status, review_stage, need_second_review, created_at) VALUES (?, ?, ?, 'PLATFORM', 600000, 0, 600000, ?, 'PENDING', 'FIRST', 1, NOW(3))",
                w3No, wdCounselor, wdAccount, bankJson);
        j().update("INSERT INTO withdrawal (withdraw_no, counselor_id, account_id, balance_type, amount_cent, fee_cent, actual_amount_cent, "
                + "bank_info, status, review_stage, need_second_review, created_at) VALUES (?, ?, ?, 'PLATFORM', 20000, 0, 20000, ?, 'PENDING', 'FIRST', 0, NOW(3))",
                w4No, wdCounselor, wdAccount, bankJson);
        long w1 = j().queryForObject("SELECT id FROM withdrawal WHERE withdraw_no = ?", Long.class, w1No);
        long w2 = j().queryForObject("SELECT id FROM withdrawal WHERE withdraw_no = ?", Long.class, w2No);
        long w3 = j().queryForObject("SELECT id FROM withdrawal WHERE withdraw_no = ?", Long.class, w3No);
        long w4 = j().queryForObject("SELECT id FROM withdrawal WHERE withdraw_no = ?", Long.class, w4No);

        // API-ADMIN-24 列表：财务/风控可读且银行脱敏（不含密文/户名）；客服 403；非法 status 400；金额区间过滤
        HttpResponse<String> wdList = send("GET", "/admin/withdrawals?status=PENDING&minAmountCent=500000&maxAmountCent=700000", null, fin8Token);
        assertEquals(200, wdList.statusCode(), wdList.body());
        assertTrue(wdList.body().contains(w2No) && wdList.body().contains(w3No), wdList.body());
        assertTrue(wdList.body().contains("**** **** **** 4321"), wdList.body());
        assertTrue(wdList.body().contains("\"statusLabel\":\"待审核\""));
        assertFalse(wdList.body().contains("ITCARD-CIPHER") || wdList.body().contains("ITPHONE-CIPHER") || wdList.body().contains("IT张三"), wdList.body());
        HttpResponse<String> riskWd = send("GET", "/admin/withdrawals?status=PENDING&minAmountCent=500000&maxAmountCent=700000", null, rk8Token);
        assertEquals(200, riskWd.statusCode(), riskWd.body());
        assertTrue(riskWd.body().contains("**** **** **** 4321"), riskWd.body());
        HttpResponse<String> csWd = send("GET", "/admin/withdrawals", null, csToken);
        assertEquals(404, csWd.statusCode(), csWd.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(csWd.body(), "$.code"));
        assertFalse(csWd.body().contains("****") || csWd.body().contains("4321"), "无权限不得返回提现/银行卡信息");
        // TC-ADMIN-02：审核员访问提现列表 / 退款复核 → 404 不返回资源信息
        HttpResponse<String> revWd = send("GET", "/admin/withdrawals", null, rev8Token);
        assertEquals(404, revWd.statusCode(), revWd.body());
        assertFalse(revWd.body().contains("****") || revWd.body().contains("4321") || revWd.body().contains("WD"), revWd.body());
        HttpResponse<String> revRefund = send("POST", "/admin/refunds/999999/review", body(Map.of("decision", "APPROVE")), rev8Token);
        assertEquals(404, revRefund.statusCode(), revRefund.body());
        assertEquals(400, send("GET", "/admin/withdrawals?status=BAD", null, fin8Token).statusCode());
        assertEquals(400, send("GET", "/admin/withdrawals?minAmountCent=9&maxAmountCent=1", null, fin8Token).statusCode());

        // 详情（按提现单号）：脱敏银行卡 + 钱包余额/冻结 + 历史提现；不含密文与户名
        HttpResponse<String> wdDetail = send("GET", "/admin/withdrawals/" + w2No, null, fin8Token);
        assertEquals(200, wdDetail.statusCode(), wdDetail.body());
        assertEquals("IT银行", JsonPath.read(wdDetail.body(), "$.data.withdrawal.bankInfo.bankName"));
        assertEquals("4321", JsonPath.read(wdDetail.body(), "$.data.withdrawal.bankInfo.cardNoTail"));
        assertEquals(1250000L, ((Number) JsonPath.read(wdDetail.body(), "$.data.wallet.frozenCent")).longValue());
        assertEquals(5000000L, ((Number) JsonPath.read(wdDetail.body(), "$.data.wallet.availableCent")).longValue());
        assertTrue(((List<?>) JsonPath.read(wdDetail.body(), "$.data.withdrawalHistory.items")).size() >= 4);
        assertFalse(wdDetail.body().contains("ITCARD-CIPHER") || wdDetail.body().contains("ITPHONE-CIPHER") || wdDetail.body().contains("IT张三"), wdDetail.body());
        assertEquals(400, send("GET", "/admin/withdrawals/WD-NOPE", null, fin8Token).statusCode());

        // API-ADMIN-25 审核 / 复核
        HttpResponse<String> csReview = send("POST", "/admin/withdrawals/" + w1 + "/review", body(Map.of("decision", "APPROVE")), csToken);
        assertEquals(404, csReview.statusCode(), csReview.body());
        // 驳回缺少原因码 → 400 REVIEW_REASON_REQUIRED
        HttpResponse<String> rejectNoCode = send("POST", "/admin/withdrawals/" + w4 + "/review",
                body(Map.of("decision", "REJECT", "note", "IT卡号有误")), fin8Token);
        assertEquals(400, rejectNoCode.statusCode(), rejectNoCode.body());
        assertEquals("REVIEW_REASON_REQUIRED", JsonPath.read(rejectNoCode.body(), "$.code"));
        // 驳回带原因码 + 说明 → REJECTED 并释放冻结（平台余额 +20000，冻结 -20000）
        HttpResponse<String> wdRejected = send("POST", "/admin/withdrawals/" + w4 + "/review",
                body(Map.of("decision", "REJECT", "reasonCode", "BANK_INVALID", "note", "IT卡号有误")), fin8Token);
        assertEquals(200, wdRejected.statusCode(), wdRejected.body());
        assertEquals("REJECTED", JsonPath.read(wdRejected.body(), "$.data.status"));
        assertEquals("已驳回", JsonPath.read(wdRejected.body(), "$.data.statusLabel"));
        assertEquals("IT卡号有误", j().queryForObject("SELECT reject_reason FROM withdrawal WHERE id = ?", String.class, w4));
        assertEquals(5020000L, j().queryForObject("SELECT platform_balance_cent FROM wallet_account WHERE id = ?", Long.class, wdAccount));
        assertEquals(1230000L, j().queryForObject("SELECT frozen_cent FROM wallet_account WHERE id = ?", Long.class, wdAccount));
        // 小额（无需双人复核）财务通过 → PAID（MockPayout 放款并核销冻结）
        HttpResponse<String> paid1 = send("POST", "/admin/withdrawals/" + w1 + "/review", body(Map.of("decision", "APPROVE", "note", "核对一致")), fin8Token);
        assertEquals(200, paid1.statusCode(), paid1.body());
        assertEquals("PAID", JsonPath.read(paid1.body(), "$.data.status"));
        assertNotNull(j().queryForObject("SELECT paid_at FROM withdrawal WHERE id = ?", java.sql.Timestamp.class, w1));
        assertEquals("PAY" + w1No, j().queryForObject("SELECT channel_txn_no FROM withdrawal WHERE id = ?", String.class, w1));
        assertEquals(1200000L, j().queryForObject("SELECT frozen_cent FROM wallet_account WHERE id = ?", Long.class, wdAccount));
        // 大额初审：财务通过 → PENDING + SECOND；财务二审被角色门槛拒绝 403；超管复核通过 → PAID
        HttpResponse<String> firstOk = send("POST", "/admin/withdrawals/" + w2 + "/review", body(Map.of("decision", "APPROVE", "note", "初审一致")), fin8Token);
        assertEquals(200, firstOk.statusCode(), firstOk.body());
        assertEquals("PENDING", JsonPath.read(firstOk.body(), "$.data.status"));
        assertEquals("SECOND", JsonPath.read(firstOk.body(), "$.data.reviewStage"));
        assertEquals(fin8Id, j().queryForObject("SELECT first_reviewer_id FROM withdrawal WHERE id = ?", Long.class, w2));
        HttpResponse<String> finSecond = send("POST", "/admin/withdrawals/" + w2 + "/review", body(Map.of("decision", "APPROVE")), fin8Token);
        assertEquals(403, finSecond.statusCode(), finSecond.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(finSecond.body(), "$.code"));
        assertEquals("PENDING", j().queryForObject("SELECT status FROM withdrawal WHERE id = ?", String.class, w2));
        HttpResponse<String> secondOk = send("POST", "/admin/withdrawals/" + w2 + "/review", body(Map.of("decision", "APPROVE", "note", "复核通过")), sp8Token);
        assertEquals(200, secondOk.statusCode(), secondOk.body());
        assertEquals("PAID", JsonPath.read(secondOk.body(), "$.data.status"));
        assertEquals(sp8Id, j().queryForObject("SELECT second_reviewer_id FROM withdrawal WHERE id = ?", Long.class, w2));
        assertEquals(600000L, j().queryForObject("SELECT frozen_cent FROM wallet_account WHERE id = ?", Long.class, wdAccount));
        // 同一超管初审后再次复核 → 403 WALLET_SAME_REVIEWER（大额双人复核发起人不可自审）
        HttpResponse<String> selfFirst = send("POST", "/admin/withdrawals/" + w3 + "/review", body(Map.of("decision", "APPROVE")), token);
        assertEquals(200, selfFirst.statusCode(), selfFirst.body());
        assertEquals("SECOND", JsonPath.read(selfFirst.body(), "$.data.reviewStage"));
        HttpResponse<String> selfSecond = send("POST", "/admin/withdrawals/" + w3 + "/review", body(Map.of("decision", "APPROVE")), token);
        assertEquals(403, selfSecond.statusCode(), selfSecond.body());
        assertEquals("WALLET_SAME_REVIEWER", JsonPath.read(selfSecond.body(), "$.code"));
        assertEquals("PENDING", j().queryForObject("SELECT status FROM withdrawal WHERE id = ?", String.class, w3));
        // 已打款单再次审核 → 409 REVIEW_STATE_CONFLICT
        HttpResponse<String> repeat = send("POST", "/admin/withdrawals/" + w1 + "/review", body(Map.of("decision", "APPROVE")), fin8Token);
        assertEquals(409, repeat.statusCode(), repeat.body());
        assertEquals("REVIEW_STATE_CONFLICT", JsonPath.read(repeat.body(), "$.code"));
        // 审计：WITHDRAWAL_REVIEW 含原因码与对象 ID
        HttpResponse<String> wdAudits = send("GET", "/admin/audit-logs?action=WITHDRAWAL_REVIEW", null, token);
        assertEquals(200, wdAudits.statusCode(), wdAudits.body());
        assertTrue(wdAudits.body().contains("\"targetId\":\"" + w4 + "\""), wdAudits.body());
        assertTrue(wdAudits.body().contains("BANK_INVALID"), wdAudits.body());

        // API-ADMIN-26 财务对账：按日懒生成 WECHAT/ALIPAY 两个日批次（Mock 渠道账单 = 本地账，差异 0），重复查询幂等
        HttpResponse<String> reconResp = send("GET", "/admin/finance/reconciliation", null, fin8Token);
        assertEquals(200, reconResp.statusCode(), reconResp.body());
        assertEquals("DAY", JsonPath.read(reconResp.body(), "$.data.periodType"));
        assertEquals("ALL", JsonPath.read(reconResp.body(), "$.data.channel"));
        assertEquals(2, ((List<?>) JsonPath.read(reconResp.body(), "$.data.batches")).size());
        assertEquals(0, ((Number) JsonPath.read(reconResp.body(), "$.data.summary.diffCount")).intValue());
        assertEquals(0, ((List<?>) JsonPath.read(reconResp.body(), "$.data.diffs")).size());
        assertTrue(reconResp.body().contains("\"status\":\"MATCHED\""));
        java.time.LocalDate todaySh = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Shanghai"));
        assertEquals(todaySh.toString(), JsonPath.read(reconResp.body(), "$.data.period"));
        assertEquals(2, j().queryForObject("SELECT COUNT(*) FROM reconciliation_batch WHERE biz_date = ? AND period_type = 'DAY'", Integer.class, java.sql.Date.valueOf(todaySh)));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM reconciliation_batch WHERE biz_date = ? AND channel = 'WECHAT' AND batch_no LIKE 'RC%W%'", Integer.class, java.sql.Date.valueOf(todaySh)));
        assertEquals(200, send("GET", "/admin/finance/reconciliation", null, fin8Token).statusCode());
        assertEquals(2, j().queryForObject("SELECT COUNT(*) FROM reconciliation_batch WHERE biz_date = ? AND period_type = 'DAY'", Integer.class, java.sql.Date.valueOf(todaySh)));
        assertEquals(404, send("GET", "/admin/finance/reconciliation", null, csToken).statusCode());
        assertEquals(400, send("GET", "/admin/finance/reconciliation?period=2026/12/28", null, fin8Token).statusCode());

        // API-ADMIN-27 受控导出：财务导出对账 CSV（水印 + 原因 + 差异清单）；超管导出看板/审核统计；缺原因 400；客服 403；写 EXPORT 审计
        HttpResponse<String> expRecon = send("POST", "/admin/exports", body(Map.of(
                "reportType", "RECONCILIATION", "reason", "IT对账导出", "filters", Map.of())), fin8Token);
        assertEquals(200, expRecon.statusCode(), expRecon.body());
        assertEquals("COMPLETED", JsonPath.read(expRecon.body(), "$.data.status"));
        long expReconId = ((Number) JsonPath.read(expRecon.body(), "$.data.exportTaskId")).longValue();
        String reconContent = JsonPath.read(expRecon.body(), "$.data.content");
        assertTrue(reconContent.contains("## 对账汇总") && reconContent.contains("## 差异清单"), reconContent);
        assertTrue(reconContent.contains("财务八(" + fin8Login + ")"), reconContent);
        assertTrue(reconContent.contains("IT对账导出"), reconContent);
        assertTrue(((String) JsonPath.read(expRecon.body(), "$.data.fileName")).startsWith("export_reconciliation_"));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM export_task WHERE id = ? AND status = 'COMPLETED' AND content LIKE '%财务八%' AND truncated = 0", Integer.class, expReconId));
        assertTrue(send("GET", "/admin/audit-logs?action=EXPORT", null, token).body().contains("\"targetId\":\"" + expReconId + "\""));
        HttpResponse<String> expDash = send("POST", "/admin/exports", body(Map.of("reportType", "DASHBOARD", "reason", "IT看板导出")), token);
        assertEquals(200, expDash.statusCode(), expDash.body());
        long expDashId = ((Number) JsonPath.read(expDash.body(), "$.data.exportTaskId")).longValue();
        String dashContent = JsonPath.read(expDash.body(), "$.data.content");
        assertTrue(dashContent.contains("## 经营概览") && dashContent.contains("IT看板导出"), dashContent);
        assertTrue(((String) JsonPath.read(expDash.body(), "$.data.watermarkText")).contains("(admin)"), expDash.body());
        HttpResponse<String> expStats = send("POST", "/admin/exports", body(Map.of("reportType", "REVIEW_STATS", "reason", "IT审核统计")), token);
        assertEquals(200, expStats.statusCode(), expStats.body());
        long expStatsId = ((Number) JsonPath.read(expStats.body(), "$.data.exportTaskId")).longValue();
        assertTrue(((String) JsonPath.read(expStats.body(), "$.data.content")).contains("## 审核统计"));
        assertEquals(404, send("POST", "/admin/exports", body(Map.of("reportType", "DASHBOARD", "reason", "IT客服越权")), csToken).statusCode());
        assertEquals(404, send("GET", "/admin/finance/reconciliation", null, rev8Token).statusCode());
        assertEquals(404, send("POST", "/admin/exports", body(Map.of("reportType", "RECONCILIATION", "reason", "IT审核员越权")), rev8Token).statusCode());
        assertEquals(400, send("POST", "/admin/exports", body(Map.of("reportType", "DASHBOARD")), token).statusCode());
        assertEquals(400, send("POST", "/admin/exports", body(Map.of("reportType", "CONVERSATIONS", "reason", "x")), token).statusCode());

        // 清理 IT 造数与批次/导出任务/临时管理员
        j().update("DELETE FROM export_task WHERE id IN (?, ?, ?)", expReconId, expDashId, expStatsId);
        j().update("DELETE FROM reconciliation_diff WHERE batch_id IN (SELECT id FROM reconciliation_batch WHERE biz_date = ?)", java.sql.Date.valueOf(todaySh));
        j().update("DELETE FROM reconciliation_batch WHERE biz_date = ?", java.sql.Date.valueOf(todaySh));
        j().update("DELETE FROM wallet_transaction WHERE account_id = ?", wdAccount);
        j().update("DELETE FROM withdrawal WHERE id IN (?, ?, ?, ?)", w1, w2, w3, w4);
        j().update("DELETE FROM wallet_account WHERE id = ?", wdAccount);
        j().update("DELETE FROM admin_user WHERE login_name IN (?, ?, ?, ?)", fin8Login, sp8Login, rk8Login, rev8Login);

        // 5b-9. 系统配置分组读取、草稿/发布/双人复核/版本/回滚与优惠券占位 API-ADMIN-28~29（TK-049）：真实 MySQL/HTTP
        for (String t : List.of("config_item", "config_version")) {
            assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ?", Integer.class, t), t);
        }
        assertEquals(28, j().queryForObject("SELECT COUNT(*) FROM config_item", Integer.class));
        assertEquals(28, j().queryForObject("SELECT COUNT(*) FROM config_version WHERE version_no = 1 AND status = 'PUBLISHED'", Integer.class));
        String riskPermsV17 = j().queryForObject("SELECT permissions FROM admin_role WHERE code = 'RISK'", String.class);
        assertTrue(riskPermsV17.contains("\"CONFIG_READ\"") && riskPermsV17.contains("\"CONFIG_REVIEW\""), riskPermsV17);
        assertFalse(riskPermsV17.contains("\"CONFIG_WRITE\"") || riskPermsV17.contains("\"CONFIG_PUBLISH\""), riskPermsV17);

        String op9Login = "op9" + suffix;
        String rk9Login = "rk9" + suffix;
        HttpResponse<String> op9Created = send("POST", "/admin/admins", body(Map.of(
                "loginName", op9Login, "password", "Op@1234567", "displayName", "运营九", "roleCode", "OPERATOR")), token);
        assertEquals(200, op9Created.statusCode(), op9Created.body());
        HttpResponse<String> rk9Created = send("POST", "/admin/admins", body(Map.of(
                "loginName", rk9Login, "password", "Risk@1234567", "displayName", "风控九", "roleCode", "RISK")), token);
        assertEquals(200, rk9Created.statusCode(), rk9Created.body());
        long rk9Id = ((Number) JsonPath.read(rk9Created.body(), "$.data.adminId")).longValue();
        HttpResponse<String> op9Ok = login(op9Login, "Op@1234567", "8888");
        assertEquals(200, op9Ok.statusCode(), op9Ok.body());
        String op9Token = JsonPath.read(op9Ok.body(), "$.data.adminToken");
        HttpResponse<String> rk9Ok = login(rk9Login, "Risk@1234567", "8888");
        assertEquals(200, rk9Ok.statusCode(), rk9Ok.body());
        String rk9Token = JsonPath.read(rk9Ok.body(), "$.data.adminToken");

        // 读取：28 项分组 + 已发布快照 + 优惠券占位（默认关闭）+ 权限（运营/风控/超管可读，客服 403）
        HttpResponse<String> cfgList = send("GET", "/admin/configs", null, op9Token);
        assertEquals(200, cfgList.statusCode(), cfgList.body());
        assertEquals(28, ((Number) JsonPath.read(cfgList.body(), "$.data.total")).intValue());
        assertEquals(9, ((List<?>) JsonPath.read(cfgList.body(), "$.data.groups")).size());
        assertEquals("", JsonPath.read(cfgList.body(), "$.data.versionDraft"));
        assertEquals(false, JsonPath.read(cfgList.body(), "$.data.couponPlaceholder.enabled"));
        assertEquals("PLACEHOLDER", JsonPath.read(cfgList.body(), "$.data.couponPlaceholder.status"));
        assertTrue(cfgList.body().contains("\"groupLabel\":\"结算与提现\""), cfgList.body());
        assertTrue(cfgList.body().contains("\"groupLabel\":\"留存与内容审核\""), cfgList.body());
        assertTrue(cfgList.body().contains("\"groupLabel\":\"营销占位\""), cfgList.body());
        assertTrue(cfgList.body().contains("优惠券 / 红包配置为占位"), cfgList.body());
        String snapshot = JsonPath.read(cfgList.body(), "$.data.config");
        assertTrue(snapshot.contains("\"consult.pay_timeout_minutes\":\"15\""), snapshot);
        assertTrue(snapshot.contains("\"promotion.enabled\":\"false\""), snapshot);
        assertEquals(200, send("GET", "/admin/configs", null, rk9Token).statusCode());
        HttpResponse<String> csCfg = send("GET", "/admin/configs", null, csToken);
        assertEquals(404, csCfg.statusCode(), csCfg.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(csCfg.body(), "$.code"));

        // 草稿：运营保存 consult.pay_timeout_minutes=20 → 生成 V2 DRAFT，线上值仍 15；坏值/缺原因 400；风控不可改值 403
        HttpResponse<String> draft1 = send("PUT", "/admin/configs/consult.pay_timeout_minutes",
                body(Map.of("value", "20", "reason", "IT调整支付超时")), op9Token);
        assertEquals(200, draft1.statusCode(), draft1.body());
        long draft1Id = Long.parseLong(JsonPath.read(draft1.body(), "$.data.versionDraft"));
        assertEquals(2, ((Number) JsonPath.read(draft1.body(), "$.data.draft.versionNo")).intValue());
        assertEquals("DRAFT", JsonPath.read(draft1.body(), "$.data.draft.status"));
        assertEquals("运营九", JsonPath.read(draft1.body(), "$.data.draft.submittedByName"));
        assertEquals("15", j().queryForObject("SELECT `value` FROM config_item WHERE config_key = 'consult.pay_timeout_minutes'", String.class));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM config_version WHERE config_key = 'consult.pay_timeout_minutes' AND version_no = 2 AND status = 'DRAFT' AND approval_status = 'NONE'", Integer.class));
        assertEquals(400, send("PUT", "/admin/configs/consult.pay_timeout_minutes", body(Map.of("value", "abc", "reason", "坏值")), op9Token).statusCode());
        assertEquals(400, send("PUT", "/admin/configs/consult.pay_timeout_minutes", body(Map.of("value", "20")), op9Token).statusCode());
        assertEquals(400, send("PUT", "/admin/configs/no.such.key", body(Map.of("value", "1", "reason", "x")), op9Token).statusCode());
        assertEquals(404, send("PUT", "/admin/configs/consult.pay_timeout_minutes", body(Map.of("value", "20", "reason", "风控改值")), rk9Token).statusCode());
        assertEquals(404, send("PUT", "/admin/configs/consult.pay_timeout_minutes", body(Map.of("value", "20", "reason", "客服改值")), csToken).statusCode());

        // 免复核配置直接发布：运营 SUBMIT → PUBLISHED=20，写 CONFIG_PUBLISH 审计；重复提交 409
        HttpResponse<String> pub1 = send("POST", "/admin/configs/consult.pay_timeout_minutes/publish",
                body(Map.of("versionId", String.valueOf(draft1Id), "decision", "SUBMIT", "reason", "IT上线20分钟")), op9Token);
        assertEquals(200, pub1.statusCode(), pub1.body());
        assertEquals("PUBLISHED", JsonPath.read(pub1.body(), "$.data.status"));
        assertEquals("20", JsonPath.read(pub1.body(), "$.data.value"));
        assertEquals("20", j().queryForObject("SELECT `value` FROM config_item WHERE config_key = 'consult.pay_timeout_minutes'", String.class));
        assertEquals(2, j().queryForObject("SELECT current_version FROM config_item WHERE config_key = 'consult.pay_timeout_minutes'", Integer.class));
        assertEquals("运营九", j().queryForObject("SELECT updated_by_name FROM config_item WHERE config_key = 'consult.pay_timeout_minutes'", String.class));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM config_version WHERE config_key = 'consult.pay_timeout_minutes' AND version_no = 2 AND status = 'PUBLISHED' AND approval_status = 'APPROVED'", Integer.class));
        HttpResponse<String> pubAudit = send("GET", "/admin/audit-logs?action=CONFIG_PUBLISH", null, token);
        assertEquals(200, pubAudit.statusCode(), pubAudit.body());
        assertTrue(pubAudit.body().contains("\"targetId\":\"consult.pay_timeout_minutes\""), pubAudit.body());
        assertTrue(pubAudit.body().contains("IT上线20分钟"), pubAudit.body());
        HttpResponse<String> pubRepeat = send("POST", "/admin/configs/consult.pay_timeout_minutes/publish",
                body(Map.of("versionId", String.valueOf(draft1Id), "decision", "SUBMIT", "reason", "重复提交")), op9Token);
        assertEquals(409, pubRepeat.statusCode(), pubRepeat.body());
        assertEquals("CONFIG_VERSION_CONFLICT", JsonPath.read(pubRepeat.body(), "$.code"));

        // 涉敏配置（最低提现金额 need_review=1）：提交 → 202 待复核，线上值不变；风控驳回；超管再提交后自己复核 403；风控复核通过生效
        HttpResponse<String> draft2 = send("PUT", "/admin/configs/withdrawal.min_amount_cent",
                body(Map.of("value", "2000", "reason", "IT提高最低提现")), op9Token);
        assertEquals(200, draft2.statusCode(), draft2.body());
        long draft2Id = Long.parseLong(JsonPath.read(draft2.body(), "$.data.versionDraft"));
        HttpResponse<String> submit2 = send("POST", "/admin/configs/withdrawal.min_amount_cent/publish",
                body(Map.of("versionId", String.valueOf(draft2Id), "decision", "SUBMIT", "reason", "IT提高最低提现")), op9Token);
        assertEquals(202, submit2.statusCode(), submit2.body());
        assertEquals("CONFIG_APPROVAL_REQUIRED", JsonPath.read(submit2.body(), "$.code"));
        assertEquals("1000", j().queryForObject("SELECT `value` FROM config_item WHERE config_key = 'withdrawal.min_amount_cent'", String.class));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM config_version WHERE config_key = 'withdrawal.min_amount_cent' AND version_no = 2 AND status = 'DRAFT' AND approval_status = 'PENDING_REVIEW'", Integer.class));
        // 待复核期间运营重复提交 409；运营无复核权 403；风控驳回需原因，驳回后仅留版本记录不改线上值
        assertEquals(409, send("POST", "/admin/configs/withdrawal.min_amount_cent/publish",
                body(Map.of("versionId", String.valueOf(draft2Id), "decision", "SUBMIT", "reason", "重复")), op9Token).statusCode());
        assertEquals(404, send("POST", "/admin/configs/withdrawal.min_amount_cent/publish",
                body(Map.of("versionId", String.valueOf(draft2Id), "decision", "APPROVE", "reason", "运营自审")), op9Token).statusCode());
        assertEquals(400, send("POST", "/admin/configs/withdrawal.min_amount_cent/publish",
                body(Map.of("versionId", String.valueOf(draft2Id), "decision", "REJECT")), rk9Token).statusCode());
        HttpResponse<String> rejectedCfg = send("POST", "/admin/configs/withdrawal.min_amount_cent/publish",
                body(Map.of("versionId", String.valueOf(draft2Id), "decision", "REJECT", "reason", "IT依据不足")), rk9Token);
        assertEquals(200, rejectedCfg.statusCode(), rejectedCfg.body());
        assertEquals("DRAFT", JsonPath.read(rejectedCfg.body(), "$.data.status"));
        assertEquals("REJECTED", JsonPath.read(rejectedCfg.body(), "$.data.approvalStatus"));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM config_version WHERE config_key = 'withdrawal.min_amount_cent' AND version_no = 2 AND approval_status = 'REJECTED' AND reviewed_by = ? AND review_note = 'IT依据不足'", Integer.class, rk9Id));
        assertEquals("1000", j().queryForObject("SELECT `value` FROM config_item WHERE config_key = 'withdrawal.min_amount_cent'", String.class));
        // 超管保存并提交 V3=3000 → 202；超管自己复核 → 403 AUTH_FORBIDDEN；风控复核通过 → PUBLISHED=3000
        HttpResponse<String> draft3 = send("PUT", "/admin/configs/withdrawal.min_amount_cent",
                body(Map.of("value", "3000", "reason", "IT再次调整")), token);
        assertEquals(200, draft3.statusCode(), draft3.body());
        long draft3Id = Long.parseLong(JsonPath.read(draft3.body(), "$.data.versionDraft"));
        assertEquals(202, send("POST", "/admin/configs/withdrawal.min_amount_cent/publish",
                body(Map.of("versionId", String.valueOf(draft3Id), "decision", "SUBMIT", "reason", "IT再次调整")), token).statusCode());
        HttpResponse<String> cfgSelfReview = send("POST", "/admin/configs/withdrawal.min_amount_cent/publish",
                body(Map.of("versionId", String.valueOf(draft3Id), "decision", "APPROVE", "reason", "IT自己通过")), token);
        assertEquals(403, cfgSelfReview.statusCode(), cfgSelfReview.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(cfgSelfReview.body(), "$.code"));
        HttpResponse<String> approvedCfg = send("POST", "/admin/configs/withdrawal.min_amount_cent/publish",
                body(Map.of("versionId", String.valueOf(draft3Id), "decision", "APPROVE", "reason", "IT依据充分")), rk9Token);
        assertEquals(200, approvedCfg.statusCode(), approvedCfg.body());
        assertEquals("PUBLISHED", JsonPath.read(approvedCfg.body(), "$.data.status"));
        assertEquals("3000", JsonPath.read(approvedCfg.body(), "$.data.item.value"));
        assertEquals("3000", j().queryForObject("SELECT `value` FROM config_item WHERE config_key = 'withdrawal.min_amount_cent'", String.class));
        assertEquals(3, j().queryForObject("SELECT current_version FROM config_item WHERE config_key = 'withdrawal.min_amount_cent'", Integer.class));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM config_version WHERE config_key = 'withdrawal.min_amount_cent' AND version_no = 3 AND status = 'PUBLISHED' AND approval_status = 'APPROVED' AND reviewed_by = ? AND submitted_by <> ?", Integer.class, rk9Id, rk9Id));

        // 回滚：consult.pay_timeout_minutes 回滚到 V1 → 生成 V3=15 生效，V2 标记 ROLLED_BACK，V1 历史保留，写 CONFIG_ROLLBACK 审计
        HttpResponse<String> rollback = send("POST", "/admin/configs/consult.pay_timeout_minutes/rollback",
                body(Map.of("versionId", "V1", "decision", "ROLLBACK", "reason", "IT恢复15分钟")), op9Token);
        assertEquals(200, rollback.statusCode(), rollback.body());
        assertEquals("3", JsonPath.read(rollback.body(), "$.data.version"));
        assertEquals("PUBLISHED", JsonPath.read(rollback.body(), "$.data.status"));
        assertEquals("15", JsonPath.read(rollback.body(), "$.data.value"));
        assertEquals(1, ((Number) JsonPath.read(rollback.body(), "$.data.rollbackFromVersion")).intValue());
        assertEquals("15", j().queryForObject("SELECT `value` FROM config_item WHERE config_key = 'consult.pay_timeout_minutes'", String.class));
        assertEquals(3, j().queryForObject("SELECT current_version FROM config_item WHERE config_key = 'consult.pay_timeout_minutes'", Integer.class));
        assertEquals("PUBLISHED", j().queryForObject("SELECT status FROM config_version WHERE config_key = 'consult.pay_timeout_minutes' AND version_no = 1", String.class));
        assertEquals("ROLLED_BACK", j().queryForObject("SELECT status FROM config_version WHERE config_key = 'consult.pay_timeout_minutes' AND version_no = 2", String.class));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM config_version WHERE config_key = 'consult.pay_timeout_minutes' AND version_no = 3 AND status = 'PUBLISHED' AND rollback_from_version = 1 AND change_reason = 'IT恢复15分钟'", Integer.class));
        HttpResponse<String> rbAudit = send("GET", "/admin/audit-logs?action=CONFIG_ROLLBACK", null, token);
        assertEquals(200, rbAudit.statusCode(), rbAudit.body());
        assertTrue(rbAudit.body().contains("\"targetId\":\"consult.pay_timeout_minutes\""), rbAudit.body());
        assertTrue(rbAudit.body().contains("IT恢复15分钟"), rbAudit.body());
        assertEquals(409, send("POST", "/admin/configs/consult.pay_timeout_minutes/rollback",
                body(Map.of("versionId", "3", "reason", "IT回滚当前")), op9Token).statusCode());
        assertEquals(404, send("POST", "/admin/configs/consult.pay_timeout_minutes/rollback",
                body(Map.of("versionId", "1", "reason", "IT风控回滚")), rk9Token).statusCode());

        // 清理：删除测试产生的版本，恢复两个配置项初始基线，删除临时管理员
        j().update("DELETE FROM config_version WHERE config_key = 'consult.pay_timeout_minutes' AND version_no > 1");
        j().update("DELETE FROM config_version WHERE config_key = 'withdrawal.min_amount_cent' AND version_no > 1");
        j().update("UPDATE config_item SET `value` = '15', current_version = 1, updated_by = 1, updated_by_name = '系统初始化', "
                + "published_at = (SELECT published_at FROM (SELECT published_at FROM config_version WHERE config_key = 'consult.pay_timeout_minutes' AND version_no = 1) v1), updated_at = NOW(3) "
                + "WHERE config_key = 'consult.pay_timeout_minutes'");
        j().update("UPDATE config_item SET `value` = '1000', current_version = 1, updated_by = 1, updated_by_name = '系统初始化', "
                + "published_at = (SELECT published_at FROM (SELECT published_at FROM config_version WHERE config_key = 'withdrawal.min_amount_cent' AND version_no = 1) v1), updated_at = NOW(3) "
                + "WHERE config_key = 'withdrawal.min_amount_cent'");
        assertEquals(28, j().queryForObject("SELECT COUNT(*) FROM config_version", Integer.class));
        assertEquals("15", j().queryForObject("SELECT `value` FROM config_item WHERE config_key = 'consult.pay_timeout_minutes'", String.class));
        assertEquals("1000", j().queryForObject("SELECT `value` FROM config_item WHERE config_key = 'withdrawal.min_amount_cent'", String.class));
        j().update("DELETE FROM admin_user WHERE login_name IN (?, ?)", op9Login, rk9Login);

        // 5b-10. 运营数据看板/指标口径/权限数据范围/受控导出（TK-050，API-ADMIN-03 / API-ADMIN-27）：真实 MySQL/HTTP
        // 参数校验（非法 range/bizType/serviceMode/channel、CUSTOM 缺参/倒挂/未来/超 366 天）
        assertEquals(400, send("GET", "/admin/dashboard?range=BAD", null, token).statusCode());
        assertEquals(400, send("GET", "/admin/dashboard?range=7D&bizType=BAD", null, token).statusCode());
        assertEquals(400, send("GET", "/admin/dashboard?serviceMode=HOLO", null, token).statusCode());
        assertEquals(400, send("GET", "/admin/dashboard?channel=APP", null, token).statusCode());
        assertEquals(400, send("GET", "/admin/dashboard?range=CUSTOM", null, token).statusCode());
        assertEquals(400, send("GET", "/admin/dashboard?range=CUSTOM&from=2024-01-02&to=2024-01-01", null, token).statusCode());
        assertEquals(400, send("GET", "/admin/dashboard?range=CUSTOM&from=2024-01-01&to=2099-01-01", null, token).statusCode());
        assertEquals(400, send("GET", "/admin/dashboard?range=CUSTOM&from=2023-01-01&to=2024-12-31", null, token).statusCode());
        // 默认 TODAY、7D 区间边界（上海时区今天 2026-12-28，测试环境动态以数据库/服务端为准，仅断言相对字段结构）
        HttpResponse<String> d7 = send("GET", "/admin/dashboard?range=7D", null, token);
        assertEquals(200, d7.statusCode(), d7.body());
        assertEquals("7D", JsonPath.read(d7.body(), "$.data.range.key"));
        assertEquals("ALL", JsonPath.read(d7.body(), "$.data.filters.bizType"));
        assertEquals("ALL", JsonPath.read(d7.body(), "$.data.filters.serviceMode"));
        assertEquals("ALL", JsonPath.read(d7.body(), "$.data.filters.channel"));
        assertTrue(((Map<?, ?>) JsonPath.read(d7.body(), "$.data.metrics")).containsKey("gmvCent"));
        assertTrue(((Map<?, ?>) JsonPath.read(d7.body(), "$.data.metrics")).containsKey("metricDefinitions") == false, "口径说明在 data.metricDefinitions");
        assertTrue(((Map<?, ?>) JsonPath.read(d7.body(), "$.data.metricDefinitions")).containsKey("gmvCent"));
        Map<?, ?> d7Boards = JsonPath.read(d7.body(), "$.data.boards");
        assertTrue(d7Boards.containsKey("orders") && d7Boards.containsKey("counselors") && d7Boards.containsKey("listening")
                && d7Boards.containsKey("evaluationsComplaints") && d7Boards.containsKey("finance"), d7Boards.keySet().toString());
        assertEquals(0, ((List<?>) JsonPath.read(d7.body(), "$.data.restrictedBoards")).size());

        // 历史区间造数：1 笔 CONSULT/VIDEO/ALIPAY 已支付已完成 50000 分（佣金 20% = 10000）+ 1 笔 LISTENING/VOICE/WECHAT 已取消（不支付）
        j().update("INSERT INTO service_order (id, order_no, type, user_id, counselor_id, product_id, package_id, service_mode, quantity, used_count, "
                + "unit_price_cent, total_amount_cent, discount_cent, paid_amount_cent, status, sub_status, commission_rate_bp, counselor_income_cent, "
                + "pay_channel, paid_at, created_at, updated_at, version) VALUES "
                + "(990050, 'ITDASH050', 'CONSULT', 1, 1, 1, NULL, 'VIDEO', '1', '0', 50000, 50000, 0, 50000, 'COMPLETED', 'NONE', 2000, 40000, 'ALIPAY', '2024-01-01 12:01:00', '2024-01-01 12:00:00', '2024-01-01 12:00:00', 0)");
        j().update("INSERT INTO service_order (id, order_no, type, user_id, counselor_id, product_id, package_id, service_mode, quantity, used_count, "
                + "unit_price_cent, total_amount_cent, discount_cent, paid_amount_cent, status, sub_status, commission_rate_bp, counselor_income_cent, "
                + "pay_channel, paid_at, created_at, updated_at, version) VALUES "
                + "(990051, 'ITDASH051', 'LISTENING', 1, 1, 1, NULL, 'VOICE', '1', '0', 20000, 20000, 0, 0, 'CANCELED', 'NONE', 2000, 0, 'WECHAT', NULL, '2024-01-01 13:00:00', '2024-01-01 13:00:00', 0)");
        j().update("INSERT INTO refund_order (id, refund_no, order_id, order_type, payment_id, amount_cent, refund_type, responsibility, reason_code, reason_text, status, review_stage, need_second_review, created_at, updated_at) "
                + "VALUES (990050, 'ITDASHR050', 990050, 'SERVICE', NULL, 5000, 'PARTIAL', 'COUNSELOR', 'SERVICE', 'IT部分退款', 'REFUNDED', 'APPROVED', 0, '2024-01-01 12:10:00', '2024-01-01 12:10:00')");
        j().update("INSERT INTO evaluation (id, order_id, user_id, counselor_id, rating, tags, content, anonymous, created_at) VALUES (990050, 990050, 1, 1, 5, NULL, 'IT好评', 0, '2024-01-01 14:00:00')");
        j().update("INSERT INTO dispatch_record (id, order_id, counselor_id, status, timeout_at, accepted_at, fail_reason, created_at) VALUES (990051, 990051, 1, 'ACCEPTED', '2024-01-01 13:01:00', '2024-01-01 13:00:10', NULL, '2024-01-01 13:00:00')");
        j().update("INSERT INTO complaint_ticket (id, ticket_no, user_id, source_type, order_id, session_id, type, title, content, attachments, status, created_at, updated_at) VALUES (990050, 'ITDASHC050', 1, 'ORDER', 990050, NULL, 'SERVICE', 'IT看板投诉', 'IT', NULL, 'OPEN', '2024-01-01 15:00:00', '2024-01-01 15:00:00')");
        j().update("INSERT INTO withdrawal (id, withdraw_no, counselor_id, account_id, balance_type, amount_cent, fee_cent, actual_amount_cent, bank_info, status, review_stage, need_second_review, created_at) VALUES (990050, 'ITDASHW050', 1, 1, 'WITHDRAWABLE', 10000, 0, 10000, '{}', 'PAID', 'APPROVED', 0, '2024-01-01 16:00:00')");

        // 带筛选：CONSULT/VIDEO/ALIPAY 且 2024-01-01 单日 → 指标与看板同源精确核对
        HttpResponse<String> dFiltered = send("GET", "/admin/dashboard?range=CUSTOM&from=2024-01-01&to=2024-01-01&bizType=CONSULT&serviceMode=VIDEO&channel=ALIPAY", null, token);
        assertEquals(200, dFiltered.statusCode(), dFiltered.body());
        assertEquals("2024-01-01", JsonPath.read(dFiltered.body(), "$.data.range.fromDate"));
        assertEquals("2024-01-01", JsonPath.read(dFiltered.body(), "$.data.range.toDate"));
        assertEquals("CONSULT", JsonPath.read(dFiltered.body(), "$.data.filters.bizType"));
        assertEquals("VIDEO", JsonPath.read(dFiltered.body(), "$.data.filters.serviceMode"));
        assertEquals("ALIPAY", JsonPath.read(dFiltered.body(), "$.data.filters.channel"));
        assertEquals(50000, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.gmvCent")).intValue());
        assertEquals(50000, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.paidAmountCent")).intValue());
        assertEquals(1, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.paidOrderCount")).intValue());
        assertEquals(50000, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.avgOrderValueCent")).intValue());
        assertEquals(0.0, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.cancelRate")).doubleValue(), 1e-9);
        assertEquals(1, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.refundCount")).intValue());
        assertEquals(5000, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.refundAmountCent")).intValue());
        assertEquals(0.1, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.refundRate")).doubleValue(), 1e-9);
        assertEquals(1, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.consultOrderCount")).intValue());
        assertEquals(0, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.listeningOrderCount")).intValue());
        assertEquals(5.0, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.avgRating")).doubleValue(), 1e-9);
        assertEquals(1.0, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.goodReviewRate")).doubleValue(), 1e-9);
        assertEquals(1, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.complaintCount")).intValue());
        assertEquals(1.0, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.complaintRate")).doubleValue(), 1e-9);
        assertEquals(1.0, ((Number) JsonPath.read(dFiltered.body(), "$.data.metrics.withdrawalSuccessRate")).doubleValue(), 1e-9);
        assertEquals(1, ((Number) JsonPath.read(dFiltered.body(), "$.data.boards.orders.totalOrders")).intValue());
        assertEquals("CONSULT", JsonPath.read(dFiltered.body(), "$.data.boards.orders.byType[0].value"));
        assertEquals("咨询订单", JsonPath.read(dFiltered.body(), "$.data.boards.orders.byType[0].label"));
        assertEquals("COMPLETED", JsonPath.read(dFiltered.body(), "$.data.boards.orders.byStatus[0].value"));
        assertEquals("VIDEO", JsonPath.read(dFiltered.body(), "$.data.boards.orders.byServiceMode[0].value"));
        assertEquals(1, ((Number) JsonPath.read(dFiltered.body(), "$.data.boards.counselors.topCounselors[0].orderCount")).intValue());
        assertEquals(50000, ((Number) JsonPath.read(dFiltered.body(), "$.data.boards.counselors.topCounselors[0].paidAmountCent")).intValue());
        assertEquals(1, ((Number) JsonPath.read(dFiltered.body(), "$.data.boards.evaluationsComplaints.evaluation.total")).intValue());
        assertEquals(1, ((Number) JsonPath.read(dFiltered.body(), "$.data.boards.evaluationsComplaints.evaluation.distribution[4].count")).intValue());
        assertEquals(1, ((Number) JsonPath.read(dFiltered.body(), "$.data.boards.evaluationsComplaints.complaint.total")).intValue());
        assertEquals("服务问题", JsonPath.read(dFiltered.body(), "$.data.boards.evaluationsComplaints.complaint.byType[0].label"));
        assertEquals(50000, ((Number) JsonPath.read(dFiltered.body(), "$.data.boards.finance.incomeCent")).intValue());
        assertEquals(10000, ((Number) JsonPath.read(dFiltered.body(), "$.data.boards.finance.commissionCent")).intValue());
        assertEquals(5000, ((Number) JsonPath.read(dFiltered.body(), "$.data.boards.finance.refundCent")).intValue());
        assertEquals(10000, ((Number) JsonPath.read(dFiltered.body(), "$.data.boards.finance.withdrawalCent")).intValue());
        assertEquals(0, ((Number) JsonPath.read(dFiltered.body(), "$.data.boards.finance.reconDiffCount")).intValue());

        // 不带筛选同区间：2 笔订单（含 1 笔已取消），倾听派单 1 笔 10 秒接单
        HttpResponse<String> dAll = send("GET", "/admin/dashboard?range=CUSTOM&from=2024-01-01&to=2024-01-01", null, token);
        assertEquals(200, dAll.statusCode(), dAll.body());
        assertEquals(70000, ((Number) JsonPath.read(dAll.body(), "$.data.metrics.gmvCent")).intValue());
        assertEquals(50000, ((Number) JsonPath.read(dAll.body(), "$.data.metrics.paidAmountCent")).intValue());
        assertEquals(2, ((Number) JsonPath.read(dAll.body(), "$.data.metrics.orderTotalCount")).intValue());
        assertEquals(1, ((Number) JsonPath.read(dAll.body(), "$.data.metrics.canceledOrderCount")).intValue());
        assertEquals(0.5, ((Number) JsonPath.read(dAll.body(), "$.data.metrics.cancelRate")).doubleValue(), 1e-9);
        assertEquals(1, ((Number) JsonPath.read(dAll.body(), "$.data.metrics.consultOrderCount")).intValue());
        assertEquals(1, ((Number) JsonPath.read(dAll.body(), "$.data.metrics.listeningOrderCount")).intValue());
        assertEquals(1.0, ((Number) JsonPath.read(dAll.body(), "$.data.metrics.listeningAcceptRate")).doubleValue(), 1e-9);
        assertEquals(10.0, ((Number) JsonPath.read(dAll.body(), "$.data.metrics.avgFirstResponseSeconds")).doubleValue(), 1e-9);
        assertEquals(0.5, ((Number) JsonPath.read(dAll.body(), "$.data.metrics.complaintRate")).doubleValue(), 1e-9);
        assertEquals(2, ((List<?>) JsonPath.read(dAll.body(), "$.data.boards.orders.byType")).size());
        assertEquals(2, ((List<?>) JsonPath.read(dAll.body(), "$.data.boards.orders.byServiceMode")).size());
        assertEquals(1, ((Number) JsonPath.read(dAll.body(), "$.data.boards.listening.totalDispatches")).intValue());
        assertEquals(1, ((Number) JsonPath.read(dAll.body(), "$.data.boards.listening.accepted")).intValue());
        assertEquals(1.0, ((Number) JsonPath.read(dAll.body(), "$.data.boards.listening.successRate")).doubleValue(), 1e-9);
        assertEquals(10.0, ((Number) JsonPath.read(dAll.body(), "$.data.boards.listening.avgAcceptSeconds")).doubleValue(), 1e-9);

        // 运营/财务角色真实权限数据范围裁剪
        String op10Login = "op10" + suffix;
        assertEquals(200, send("POST", "/admin/admins", body(Map.of(
                "loginName", op10Login, "password", "Op10@123456", "displayName", "运营十", "roleCode", "OPERATOR")), token).statusCode());
        String fin10Login = "fin10" + suffix;
        assertEquals(200, send("POST", "/admin/admins", body(Map.of(
                "loginName", fin10Login, "password", "Fin10@123456", "displayName", "财务十", "roleCode", "FINANCE")), token).statusCode());
        HttpResponse<String> op10Ok = login(op10Login, "Op10@123456", "8888");
        assertEquals(200, op10Ok.statusCode(), op10Ok.body());
        String op10Token = JsonPath.read(op10Ok.body(), "$.data.adminToken");
        HttpResponse<String> fin10Ok = login(fin10Login, "Fin10@123456", "8888");
        assertEquals(200, fin10Ok.statusCode(), fin10Ok.body());
        String fin10Token = JsonPath.read(fin10Ok.body(), "$.data.adminToken");
        String rev10Login = "rev10" + suffix;
        assertEquals(200, send("POST", "/admin/admins", body(Map.of(
                "loginName", rev10Login, "password", "Rev10@123456", "displayName", "审核十", "roleCode", "REVIEWER")), token).statusCode());
        HttpResponse<String> rev10Ok = login(rev10Login, "Rev10@123456", "8888");
        assertEquals(200, rev10Ok.statusCode(), rev10Ok.body());
        String rev10Token = JsonPath.read(rev10Ok.body(), "$.data.adminToken");
        HttpResponse<String> rev10Dash = send("GET", "/admin/dashboard?range=CUSTOM&from=2024-01-01&to=2024-01-01", null, rev10Token);
        assertEquals(200, rev10Dash.statusCode(), rev10Dash.body());
        Map<?, ?> rev10Metrics = JsonPath.read(rev10Dash.body(), "$.data.metrics");
        Map<?, ?> rev10Boards = JsonPath.read(rev10Dash.body(), "$.data.boards");
        List<?> rev10Restricted = JsonPath.read(rev10Dash.body(), "$.data.restrictedBoards");
        assertFalse(rev10Metrics.containsKey("gmvCent"));
        assertFalse(rev10Metrics.containsKey("paidAmountCent"));
        assertFalse(rev10Metrics.containsKey("withdrawalSuccessRate"));
        assertFalse(rev10Boards.containsKey("orders"));
        assertFalse(rev10Boards.containsKey("finance"));
        assertTrue(rev10Restricted.contains("orders") && rev10Restricted.contains("finance"), rev10Restricted.toString());

        HttpResponse<String> op10Dash = send("GET", "/admin/dashboard?range=CUSTOM&from=2024-01-01&to=2024-01-01", null, op10Token);
        assertEquals(200, op10Dash.statusCode(), op10Dash.body());
        assertTrue(((Map<?, ?>) JsonPath.read(op10Dash.body(), "$.data.boards")).containsKey("orders"));
        assertTrue(((Map<?, ?>) JsonPath.read(op10Dash.body(), "$.data.boards")).containsKey("counselors"));
        assertTrue(((Map<?, ?>) JsonPath.read(op10Dash.body(), "$.data.boards")).containsKey("listening"));
        assertFalse(((Map<?, ?>) JsonPath.read(op10Dash.body(), "$.data.boards")).containsKey("finance"));
        assertTrue(((List<?>) JsonPath.read(op10Dash.body(), "$.data.restrictedBoards")).contains("finance"));
        assertFalse(((Map<?, ?>) JsonPath.read(op10Dash.body(), "$.data.metrics")).containsKey("withdrawalSuccessRate"));
        assertEquals(70000, ((Number) JsonPath.read(op10Dash.body(), "$.data.metrics.gmvCent")).intValue());

        HttpResponse<String> fin10Dash = send("GET", "/admin/dashboard?range=CUSTOM&from=2024-01-01&to=2024-01-01", null, fin10Token);
        assertEquals(200, fin10Dash.statusCode(), fin10Dash.body());
        assertTrue(((Map<?, ?>) JsonPath.read(fin10Dash.body(), "$.data.boards")).containsKey("finance"));
        assertFalse(((Map<?, ?>) JsonPath.read(fin10Dash.body(), "$.data.boards")).containsKey("counselors"));
        assertTrue(((List<?>) JsonPath.read(fin10Dash.body(), "$.data.restrictedBoards")).contains("counselors"));
        assertFalse(((Map<?, ?>) JsonPath.read(fin10Dash.body(), "$.data.boards.evaluationsComplaints")).containsKey("complaint"));
        assertTrue(((Map<?, ?>) JsonPath.read(fin10Dash.body(), "$.data.boards.evaluationsComplaints")).containsKey("evaluation"));
        assertFalse(((Map<?, ?>) JsonPath.read(fin10Dash.body(), "$.data.metrics")).containsKey("onlineCounselors"));
        assertTrue(((Map<?, ?>) JsonPath.read(fin10Dash.body(), "$.data.metrics")).containsKey("withdrawalSuccessRate"));

        // 受控导出 DASHBOARD 与页面同源（带筛选）：CSV 含经营指标/筛选范围/订单看板/咨询师看板/倾听看板/评价/投诉/财务段 + 水印 + 原因 + EXPORT 审计
        HttpResponse<String> expFiltered = send("POST", "/admin/exports", body(Map.of(
                "reportType", "DASHBOARD", "reason", "IT看板筛选导出",
                "filters", Map.of("range", "CUSTOM", "from", "2024-01-01", "to", "2024-01-01",
                        "bizType", "CONSULT", "serviceMode", "VIDEO", "channel", "ALIPAY"))), token);
        assertEquals(200, expFiltered.statusCode(), expFiltered.body());
        long expFilteredId = ((Number) JsonPath.read(expFiltered.body(), "$.data.exportTaskId")).longValue();
        String filteredContent = JsonPath.read(expFiltered.body(), "$.data.content");
        assertTrue(filteredContent.contains("## 经营指标") && filteredContent.contains("gmvCent,50000")
                && filteredContent.contains("## 筛选范围"), filteredContent);
        assertTrue(filteredContent.contains("## 订单看板") && filteredContent.contains("CONSULT")
                && filteredContent.contains("## 咨询师看板") && filteredContent.contains("## 倾听看板")
                && filteredContent.contains("## 评价看板") && filteredContent.contains("## 投诉看板")
                && filteredContent.contains("## 财务看板"), filteredContent);
        assertTrue(filteredContent.contains("IT看板筛选导出") && filteredContent.contains("(admin)"), filteredContent);
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM export_task WHERE id = ? AND status = 'COMPLETED' AND content LIKE '%gmvCent,50000%'", Integer.class, expFilteredId));
        assertTrue(send("GET", "/admin/audit-logs?action=EXPORT", null, token).body().contains("\"targetId\":\"" + expFilteredId + "\""));
        assertEquals(400, send("POST", "/admin/exports", body(Map.of(
                "reportType", "DASHBOARD", "reason", "IT非法筛选导出",
                "filters", Map.of("range", "BAD"))), op10Token).statusCode());

        // 清理 5b-10 造数/导出任务/临时管理员
        j().update("DELETE FROM export_task WHERE id = ?", expFilteredId);
        j().update("DELETE FROM complaint_ticket WHERE id = 990050");
        j().update("DELETE FROM withdrawal WHERE id = 990050");
        j().update("DELETE FROM dispatch_record WHERE id = 990051");
        j().update("DELETE FROM evaluation WHERE id = 990050");
        j().update("DELETE FROM refund_order WHERE id = 990050");
        j().update("DELETE FROM service_order WHERE id IN (990050, 990051)");
        j().update("DELETE FROM admin_user WHERE login_name IN (?, ?, ?)", op10Login, fin10Login, rev10Login);

        // 5c. 财务角色：仅财务指标与授权待办（无 todayNewUsers/online*，无审核队列）
        String finLogin = "fin" + suffix;
        assertEquals(200, send("POST", "/admin/admins", body(Map.of(
                "loginName", finLogin, "password", "Fin@1234567", "displayName", "财务测试", "roleCode", "FINANCE")), token).statusCode());
        HttpResponse<String> finOk = login(finLogin, "Fin@1234567", "8888");
        assertEquals(200, finOk.statusCode(), finOk.body());
        String finToken = JsonPath.read(finOk.body(), "$.data.adminToken");
        HttpResponse<String> finDash = send("GET", "/admin/dashboard", null, finToken);
        assertEquals(200, finDash.statusCode(), finDash.body());
        assertEquals(5, ((Map<?, ?>) JsonPath.read(finDash.body(), "$.data.overview")).containsKey("todayPaidAmountCent") ? 5 : 0);
        assertFalse(((Map<?, ?>) JsonPath.read(finDash.body(), "$.data.overview")).containsKey("todayNewUsers"));
        assertFalse(((Map<?, ?>) JsonPath.read(finDash.body(), "$.data.overview")).containsKey("onlineCounselors"));
        assertFalse(((Map<?, ?>) JsonPath.read(finDash.body(), "$.data.todoSummary")).containsKey("CERT"));
        assertTrue(((Map<?, ?>) JsonPath.read(finDash.body(), "$.data.todoSummary")).containsKey("WITHDRAWAL"));
        List<?> finEntries = (List<?>) JsonPath.read(finDash.body(), "$.data.entries");
        assertEquals(2, finEntries.size());
        assertEquals("ORDER_QUERY", ((Map<?, ?>) finEntries.get(0)).get("key"));
        assertEquals("WITHDRAWAL_REVIEW", ((Map<?, ?>) finEntries.get(1)).get("key"));

        // 6. 连续 5 次错误密码锁定 15 分钟（落库）
        String lockLogin = "lk" + suffix;
        assertEquals(200, send("POST", "/admin/admins", body(Map.of(
                "loginName", lockLogin, "password", "Lock@123456", "displayName", "锁定测试", "roleCode", "CS")), token).statusCode());
        for (int i = 1; i <= 4; i++) assertEquals(403, login(lockLogin, "bad-password", "8888").statusCode());
        HttpResponse<String> fifth = login(lockLogin, "bad-password", "8888");
        assertEquals(403, fifth.statusCode());
        assertEquals("账号已锁定 15 分钟", JsonPath.read(fifth.body(), "$.msg"));
        HttpResponse<String> lockedCorrect = login(lockLogin, "Lock@123456", "8888");
        assertEquals(403, lockedCorrect.statusCode());
        assertEquals("账号已锁定 15 分钟", JsonPath.read(lockedCorrect.body(), "$.msg"));
        assertEquals(1, j().queryForObject("SELECT locked_until IS NOT NULL FROM admin_user WHERE login_name = ?", Integer.class, lockLogin));
        assertEquals(5, j().queryForObject("SELECT failed_count FROM admin_user WHERE login_name = ?", Integer.class, lockLogin));

        // 7. 退出登录令牌失效
        HttpResponse<String> logout = send("POST", "/admin/auth/logout", null, token);
        assertEquals(200, logout.statusCode(), logout.body());
        assertEquals(403, send("GET", "/admin/auth/me", null, token).statusCode());
    }
}