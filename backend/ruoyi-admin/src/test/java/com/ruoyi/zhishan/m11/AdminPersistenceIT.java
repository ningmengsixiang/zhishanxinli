package com.ruoyi.zhishan.m11;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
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
 * M11 管理端底座集成验收（TK-041；真实 MySQL + Flyway V1→V13 + Spring 全上下文 + 真实 HTTP）：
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

        // 3. 审计日志：登录已落库
        HttpResponse<String> audits = send("GET", "/admin/audit-logs?action=LOGIN", null, token);
        assertEquals(200, audits.statusCode(), audits.body());
        assertTrue(((Number) JsonPath.read(audits.body(), "$.data.total")).intValue() >= 1);
        assertEquals("LOGIN", JsonPath.read(audits.body(), "$.data.items[0].action"));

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
        assertEquals(403, csAudits.statusCode(), csAudits.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(csAudits.body(), "$.code"));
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
        assertTrue(send("GET", "/admin/audit-logs?action=USER_FREEZE", null, token).body().contains("IT 冻结"));
        assertEquals(200, send("POST", "/admin/users/" + appUserId + "/status", body(Map.of(
                "action", "UNFREEZE", "reasonCode", "APPEAL", "reasonNote", "IT 解冻")), token).statusCode());
        assertEquals("ACTIVE", j().queryForObject("SELECT status FROM `user` WHERE id = ?", String.class, appUserId));
        // CS 可查用户列表但无 USER_WRITE，冻结 403（TC-ADMIN-01 / RBAC）
        assertEquals(200, send("GET", "/admin/users", null, csToken).statusCode());
        assertEquals(403, send("POST", "/admin/users/" + appUserId + "/status", body(Map.of(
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
        assertEquals(403, send("POST", "/admin/counselors/" + counselorId + "/restrict", body(Map.of(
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
        assertEquals(403, send("POST", "/admin/reviews/CERT-" + pendingCertId + "/decision",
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
        assertEquals(403, send("POST", "/admin/assessments/" + itAssessmentId + "/status",
                body(Map.of("action", "PUBLISH")), csToken).statusCode());
        // 清理 IT 造数，避免影响其他 IT 对种子/计数与排序的断言
        j().update("DELETE FROM content_item WHERE id = ?", itContentId);
        j().update("DELETE FROM assessment_definition WHERE id = ?", itAssessmentId);
        j().update("DELETE FROM counselor_product WHERE id = ?", itProductId);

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