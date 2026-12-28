package com.ruoyi.zhishan.m10;

import static org.junit.jupiter.api.Assertions.*;

import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.auth.MockSmsSender;
import com.ruoyi.zhishan.auth.SmsSender;
import com.ruoyi.zhishan.content.ContentService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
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
 * M10 心理百科与首页运营位集成验收（TK-040；真实 MySQL + Redis + Flyway V1→V12 + Spring 全上下文 + 真实 HTTP）：
 * V12 表/索引 → 预置首页运营位（banner/4 服务入口/指南/推荐 + 生效时间过滤）→ 心理百科分类/类型/分页
 * （11 条已发布，草稿/下架不可见，冥想详情含音频 bodyUrl）→ API-ADMIN-13/14 服务层更新运营位/上下架内容后用户端可见性联动。
 * 运行：scripts/verify-l3.sh 或 ZHISHAN_S1_IT=true mvn -q -pl ruoyi-admin -am -Dtest=ContentPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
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
class ContentPersistenceIT {
    @LocalServerPort int port;
    @Autowired DataSource dataSource;
    @Autowired SmsSender smsSender;
    @Autowired ContentService contentService;

    private final HttpClient http = HttpClient.newHttpClient();
    private JdbcTemplate jdbc;

    private JdbcTemplate j() {
        if (jdbc == null) jdbc = new JdbcTemplate(dataSource);
        return jdbc;
    }

    private static String body(Object v) {
        try { return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(v); } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private HttpResponse<String> send(String method, String path, String json, String bearer) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (json != null) b.header("Content-Type", "application/json");
        if (bearer != null) b.header("Authorization", "Bearer " + bearer);
        b.method(method, json == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String loginNewUser(String phone) throws Exception {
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
        return JsonPath.read(res.body(), "$.data.token");
    }

    private static int intAt(String doc, String path) {
        return ((Number) JsonPath.read(doc, path)).intValue();
    }

    private static String str(String doc, String path) {
        Object v = JsonPath.read(doc, path);
        return v == null ? null : String.valueOf(v);
    }

    private static int sizeAt(String doc, String path) {
        return ((java.util.List<?>) JsonPath.read(doc, path)).size();
    }

    @Test void content_homeSlotsMeditationsFiltersAdminVisibilityEndToEnd() throws Exception {
        // 1. Flyway V12 表与索引断言
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                + "AND table_name = 'content_item'", Integer.class));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                + "AND table_name = 'home_slot'", Integer.class));
        List<Map<String, Object>> idx = j().queryForList("SELECT table_name, index_name FROM information_schema.statistics "
                + "WHERE table_schema = DATABASE() AND index_name IN ('idx_content_status_type_sort','idx_content_status_category_sort',"
                + "'idx_home_slot_code_status','idx_home_slot_status_sort') GROUP BY table_name, index_name ORDER BY index_name");
        assertEquals(4, idx.size());

        String phone = "139" + String.format("%08d", System.nanoTime() % 100_000_000L);
        String token = loginNewUser(phone);

        // 2. 首页运营位 + 心理百科分页（登录可访问）
        HttpResponse<String> p1 = send("GET", "/api/v1/app/meditations", null, token);
        assertEquals(200, p1.statusCode(), p1.body());
        assertEquals(2, sizeAt(p1.body(), "$.data.home.banners"));
        assertEquals(4, sizeAt(p1.body(), "$.data.home.services"));
        assertEquals(1, sizeAt(p1.body(), "$.data.home.guides"));
        assertEquals(2, sizeAt(p1.body(), "$.data.home.recommendations"));
        assertEquals(5, sizeAt(p1.body(), "$.data.questionCategories"));
        assertEquals(11, intAt(p1.body(), "$.data.total"));
        assertEquals(10, sizeAt(p1.body(), "$.data.items"));
        assertEquals(true, JsonPath.read(p1.body(), "$.data.hasMore"));
        assertEquals("c:10", JsonPath.read(p1.body(), "$.data.nextCursor"));
        assertEquals(11, intAt(p1.body(), "$.data.tabs[0].count"));

        HttpResponse<String> p2 = send("GET", "/api/v1/app/meditations?cursor=c:10", null, token);
        assertEquals(200, p2.statusCode(), p2.body());
        assertEquals(1, sizeAt(p2.body(), "$.data.items"));
        assertEquals(false, JsonPath.read(p2.body(), "$.data.hasMore"));
        assertTrue(p2.body().contains("职场压力调节指南"));

        HttpResponse<String> med = send("GET", "/api/v1/app/meditations?type=MEDITATION&category=" 
                + java.net.URLEncoder.encode("情绪压力", StandardCharsets.UTF_8), null, token);
        assertEquals(200, med.statusCode(), med.body());
        assertEquals(2, intAt(med.body(), "$.data.total"));
        assertEquals("MEDITATION", JsonPath.read(med.body(), "$.data.items[0].type"));
        assertTrue(str(med.body(), "$.data.items[0].bodyUrl").endsWith(".mp3"));
        assertFalse(med.body().contains("草稿内容（未发布）"));
        assertFalse(med.body().contains("已下架冥想"));

        HttpResponse<String> bad = send("GET", "/api/v1/app/meditations?type=PODCAST", null, token);
        assertEquals(400, bad.statusCode(), bad.body());
        assertEquals("COMMON_PARAM_INVALID", JsonPath.read(bad.body(), "$.code"));

        // 3. API-ADMIN-13 运营位更新/生效时间（服务层）→ 用户端可见性联动
        Map<String, Object> slots = contentService.adminListHomeSlots(null);
        assertEquals(9, ((Number) slots.get("total")).intValue());
        List<?> items = (List<?>) slots.get("items");
        long bannerId = ((Number) ((Map<?, ?>) items.get(0)).get("slotId")).longValue();
        Map<String, Object> updated = contentService.adminUpdateHomeSlot(bannerId,
                Map.of("startAt", OffsetDateTime.now().plusDays(1).toString()));
        assertNotNull(updated.get("startAt"));
        HttpResponse<String> afterSchedule = send("GET", "/api/v1/app/meditations", null, token);
        assertEquals(1, sizeAt(afterSchedule.body(), "$.data.home.banners"));
        contentService.adminUpdateHomeSlot(bannerId, Map.of("startAt", ""));
        HttpResponse<String> afterClear = send("GET", "/api/v1/app/meditations", null, token);
        assertEquals(2, sizeAt(afterClear.body(), "$.data.home.banners"));

        // 4. API-ADMIN-14 内容上下架（服务层）→ 用户端可见性联动
        Map<String, Object> drafts = contentService.adminListContents("ARTICLE", "DRAFT", null);
        assertEquals(1, ((Number) drafts.get("total")).intValue());
        long draftId = ((Number) ((Map<?, ?>) ((List<?>) drafts.get("items")).get(0)).get("contentId")).longValue();
        Map<String, Object> published = contentService.adminUpdateContentStatus(draftId, Map.of("action", "PUBLISH", "reason", "审核通过"));
        assertEquals("PUBLISHED", published.get("status"));
        HttpResponse<String> afterPublish = send("GET", "/api/v1/app/meditations?type=ARTICLE", null, token);
        assertEquals(5, intAt(afterPublish.body(), "$.data.total"));
        assertTrue(afterPublish.body().contains("草稿内容（未发布）"));

        Map<String, Object> offline = contentService.adminUpdateContentStatus(draftId, Map.of("action", "OFFLINE", "reason", "内容调整"));
        assertEquals("OFFLINE", offline.get("status"));
        HttpResponse<String> afterOffline = send("GET", "/api/v1/app/meditations?type=ARTICLE", null, token);
        assertEquals(4, intAt(afterOffline.body(), "$.data.total"));
        assertFalse(afterOffline.body().contains("草稿内容（未发布）"));
        assertEquals("OFFLINE", j().queryForObject("SELECT status FROM content_item WHERE id = ?", String.class, draftId));
        assertEquals("PUBLISHED", j().queryForObject("SELECT status FROM home_slot WHERE id = ?", String.class, bannerId));
        j().update("UPDATE content_item SET status = 'DRAFT', published_at = NULL WHERE id = ?", draftId);
    }
}