package com.ruoyi.zhishan.s4;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.auth.MockSmsSender;
import com.ruoyi.zhishan.auth.SmsSender;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.counselor.CounselorAccountService;
import com.ruoyi.zhishan.counselor.CounselorCertificationService;
import com.ruoyi.zhishan.counselor.CounselorProfileService;
import com.ruoyi.zhishan.presale.PresaleChatService;
import com.ruoyi.zhishan.schedule.ScheduleService;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.YearMonth;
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

/**
 * S4 商品与排期集成验收（TK-011 / TK-012 / TK-013 / TK-014 / TK-015；真实 MySQL + Redis + Flyway V1→V3 + Spring 全上下文 + 真实 HTTP）：
 * 咨询师目录筛选（TC-007）→ 不可约展示（TC-008）→ 关注/搜索历史落库 → 商品创建/提交/审核/上架（TC-052 / TC-053）→
 * 用户侧商品列表与详情（TC-088）→ 可约时间批量新增与重叠拒绝（TC-048 / TC-049）→ 已预约时段不可选（TC-050）→
 * 特殊约定与最少预约节数（TC-051）→ 日程月历分组（TC-092）→ 平台强制下架（TC-054）→ 售前私聊会话与每日条数限制。
 * 运行：scripts/verify-l3.sh 或 ZHISHAN_S1_IT=true mvn -q -pl ruoyi-admin -am -Dtest=S4PersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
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
        "zhishan.presale.daily-message-limit=3"
})
class S4PersistenceIT {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    @LocalServerPort int port;
    @Autowired DataSource dataSource;
    @Autowired SmsSender smsSender;
    @Autowired CounselorCertificationService certService;
    @Autowired CounselorProfileService profileService;
    @Autowired CounselorAccountService accountService;
    @Autowired ScheduleService scheduleService;
    @Autowired PresaleChatService presaleChatService;
    @Autowired com.ruoyi.zhishan.catalog.CounselorProductService productService;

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

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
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
        // 展示字段（城市/评分/服务次数/从业年限/徽章年份）在 S3 无写入接口，IT 直接落库构造列表展示数据
        j.update("UPDATE counselor SET city = ?, district = ?, rating = '4.9', service_count = '320', years_exp = '10年', audit_badge_year = '2021' WHERE id = ?",
                city, city.equals("杭州") ? "西湖区" : "浦东新区", counselorId);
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

    /** MySQL TINYINT(1) 可能以 Boolean 或 Number 返回，统一按真值判断。 */
    private static boolean isTruthy(Object v) {
        if (v instanceof Boolean b) return b;
        if (v instanceof Number n) return n.intValue() != 0;
        return false;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> items(String json) {
        return JsonPath.read(json, "$.data.items");
    }

    private static long idOf(Map<String, Object> item) {
        return ((Number) item.get("id")).longValue();
    }

    private static Map<String, Object> itemById(List<Map<String, Object>> items, long id) {
        return items.stream().filter(m -> ((Number) m.get("id")).longValue() == id).findFirst().orElse(null);
    }

    private long createOnSaleProduct(Session counselor, long counselorId, Map<String, Object> req) throws Exception {
        HttpResponse<String> created = send("POST", "/api/v1/app/counselor/products", body(req), counselor.token());
        assertEquals(200, created.statusCode(), created.body());
        long productId = ((Number) JsonPath.read(created.body(), "$.data.id")).longValue();
        HttpResponse<String> submitted = send("PATCH", "/api/v1/app/counselor/products",
                body(Map.of("id", productId, "action", "SUBMIT")), counselor.token());
        assertEquals(200, submitted.statusCode(), submitted.body());
        assertEquals("PENDING_REVIEW", JsonPath.read(submitted.body(), "$.data.status"));
        productService.approve(productId, 9001L);
        assertEquals("ON_SALE", jdbc().queryForObject("SELECT status FROM counselor_product WHERE id = ?", String.class, productId));
        return productId;
    }

    @Test
    void catalogFollowSlotsProductsAndPresalePersist() throws Exception {
        JdbcTemplate j = jdbc();
        // Flyway 已应用到 V3（本 IT 依赖的 S4 表/列存在）
        Integer v3 = j.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE success = 1 AND version = '3'", Integer.class);
        assertEquals(1, v3, "Flyway V3 迁移应已成功应用");

        Session viewer = loginNewUser(uniquePhone("138"));
        Session counselorA = loginNewUser(uniquePhone("139"));
        Session counselorB = loginNewUser(uniquePhone("137"));
        long cidA = certifyCounselor(counselorA, "林知远", "杭州", List.of("情绪压力"));
        long cidB = certifyCounselor(counselorB, "陈默", "上海", List.of("婚姻家庭"));

        // 咨询师 A：50 分钟视频商品（30000 分）；咨询师 B：语音倾听（20000 分）
        Map<String, Object> prodA = productReq("50分钟视频心理咨询", "情绪压力", "VIDEO", 30000, 50);
        long productA = createOnSaleProduct(counselorA, cidA, prodA);
        Map<String, Object> prodB = productReq("语音倾听", "婚姻家庭", "VOICE", 20000, 30);
        createOnSaleProduct(counselorB, cidB, prodB);

        // 商品与审核落库：ON_SALE / APPROVED + review_task(PRODUCT, APPROVED) + review_log
        Map<String, Object> row = j.queryForMap("SELECT status, audit_status, CAST(modes AS CHAR) AS modes, min_duration_min, category, counselor_id FROM counselor_product WHERE id = ?", productA);
        assertEquals("ON_SALE", row.get("status"));
        assertEquals("APPROVED", row.get("audit_status"));
        assertTrue(String.valueOf(row.get("modes")).contains("\"VIDEO\""));
        assertTrue(String.valueOf(row.get("modes")).contains("30000"));
        assertEquals(50, ((Number) row.get("min_duration_min")).intValue());
        assertEquals("情绪压力", row.get("category"));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM review_task WHERE biz_type = 'PRODUCT' AND biz_id = ? AND status = 'APPROVED'", Integer.class, productA));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM review_log l JOIN review_task t ON l.task_id = t.id WHERE t.biz_type = 'PRODUCT' AND t.biz_id = ? AND l.action = 'APPROVED'", Integer.class, productA));

        // TC-007：按问题分类「情绪压力」+ 咨询方式「VIDEO」筛选 → 只出现 A，不出现 B
        HttpResponse<String> filtered = send("GET", "/api/v1/app/counselors?category=" + enc("情绪压力") + "&mode=VIDEO", null, viewer.token());
        assertEquals(200, filtered.statusCode(), filtered.body());
        List<Map<String, Object>> list = items(filtered.body());
        assertNotNull(itemById(list, cidA), "A 应出现在筛选结果中");
        assertNull(itemById(list, cidB), "B 不应出现在筛选结果中");
        Map<String, Object> itemA = itemById(list, cidA);
        assertEquals(30000, ((Number) itemA.get("priceFromCent")).intValue());
        assertTrue(((List<?>) itemA.get("modes")).contains("VIDEO"));
        // TC-008：A 尚未设置可约时间 → 展示不可约状态「暂无可约时间」，但仍可先聊聊
        @SuppressWarnings("unchecked")
        Map<String, Object> availA = (Map<String, Object>) itemA.get("availability");
        assertEquals(false, availA.get("bookable"));
        assertEquals("暂无可约时间", availA.get("message"));
        assertEquals(true, itemA.get("presaleEnabled"));
        // B：分类「婚姻家庭」+ VOICE 才能命中
        HttpResponse<String> filteredB = send("GET", "/api/v1/app/counselors?category=" + enc("婚姻家庭") + "&mode=VOICE", null, viewer.token());
        List<Map<String, Object>> listB = items(filteredB.body());
        assertNotNull(itemById(listB, cidB));
        assertNull(itemById(listB, cidA));

        // 咨询师详情（tab=SERVICES）+ 服务经验 + 评价摘要
        HttpResponse<String> detail = send("GET", "/api/v1/app/counselors/" + cidA + "?tab=SERVICES", null, viewer.token());
        assertEquals(200, detail.statusCode(), detail.body());
        assertEquals("SERVICES", JsonPath.read(detail.body(), "$.data.tab"));
        assertEquals("50分钟视频心理咨询", JsonPath.read(detail.body(), "$.data.tabData[0].title"));
        List<String> certTypes = JsonPath.read(detail.body(), "$.data.serviceExperience.certTypes");
        assertTrue(certTypes.contains("REAL_NAME") && certTypes.contains("COUNSELOR"));
        assertEquals("10年", JsonPath.read(detail.body(), "$.data.serviceExperience.yearsExp"));
        assertNull(JsonPath.read(detail.body(), "$.data.evaluationSummary.count"));
        assertEquals(false, JsonPath.read(detail.body(), "$.data.followed"));

        // 搜索 + 搜索历史 + 热门搜索
        HttpResponse<String> search = send("GET", "/api/v1/app/search/counselors?keyword=" + enc("林知远"), null, viewer.token());
        assertEquals(200, search.statusCode(), search.body());
        assertNotNull(itemById(items(search.body()), cidA));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM search_history WHERE user_id = ? AND keyword = '林知远'", Integer.class, viewer.userId()));
        HttpResponse<String> hot = send("GET", "/api/v1/app/search/hot", null, viewer.token());
        assertEquals(200, hot.statusCode(), hot.body());
        assertEquals("林知远", JsonPath.read(hot.body(), "$.data.history[0]"));
        List<String> hotKeywords = JsonPath.read(hot.body(), "$.data.hotKeywords");
        assertTrue(hotKeywords.contains("林知远"));

        // 关注 / 取消关注（counselor_follow 落库 + 幂等）
        HttpResponse<String> follow = send("POST", "/api/v1/app/counselors/" + cidA + "/follow", null, viewer.token());
        assertEquals(200, follow.statusCode(), follow.body());
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM counselor_follow WHERE user_id = ? AND counselor_id = ?", Integer.class, viewer.userId(), cidA));
        assertEquals(1, ((Number) JsonPath.read(follow.body(), "$.data.followerCount")).intValue());
        HttpResponse<String> followAgain = send("POST", "/api/v1/app/counselors/" + cidA + "/follow", null, viewer.token());
        assertEquals(1, ((Number) JsonPath.read(followAgain.body(), "$.data.followerCount")).intValue());
        assertEquals(true, JsonPath.read(send("GET", "/api/v1/app/counselors/" + cidA, null, viewer.token()).body(), "$.data.followed"));
        HttpResponse<String> unfollow = send("DELETE", "/api/v1/app/counselors/" + cidA + "/follow", null, viewer.token());
        assertEquals(200, unfollow.statusCode(), unfollow.body());
        assertEquals(0, j.queryForObject("SELECT COUNT(*) FROM counselor_follow WHERE user_id = ? AND counselor_id = ?", Integer.class, viewer.userId(), cidA));

        // TC-088：用户侧商品列表与详情
        HttpResponse<String> pubList = send("GET", "/api/v1/app/counselors/" + cidA + "/products", null, viewer.token());
        assertEquals(200, pubList.statusCode(), pubList.body());
        Map<String, Object> pubItem = items(pubList.body()).get(0);
        assertEquals(productA, idOf(pubItem));
        assertEquals("50分钟视频心理咨询", pubItem.get("title"));
        assertEquals(30000, ((Number) pubItem.get("priceFromCent")).intValue());
        assertEquals(List.of(50), pubItem.get("durationOptions"));
        HttpResponse<String> pubDetail = send("GET", "/api/v1/app/products/" + productA, null, viewer.token());
        assertEquals(200, pubDetail.statusCode(), pubDetail.body());
        assertEquals("50分钟视频心理咨询", JsonPath.read(pubDetail.body(), "$.data.title"));
        assertTrue(String.valueOf((Object) JsonPath.read(pubDetail.body(), "$.data.description")).contains("一对一视频心理咨询"));
        assertEquals(30000, ((Number) JsonPath.read(pubDetail.body(), "$.data.priceFromCent")).intValue());
        List<String> notes = JsonPath.read(pubDetail.body(), "$.data.notes");
        assertFalse(notes.isEmpty());

        // TC-048：批量添加可约时段（次日/后日 × 2 时段 = 4）
        LocalDate base = LocalDate.now(SHANGHAI).withDayOfMonth(1).plusMonths(1);
        Map<String, Object> batch = new LinkedHashMap<>();
        batch.put("startDate", base.toString());
        batch.put("endDate", base.plusDays(1).toString());
        batch.put("slots", List.of(Map.of("start", "09:00", "end", "10:00"), Map.of("start", "14:00", "end", "15:00")));
        HttpResponse<String> added = send("POST", "/api/v1/app/counselor/slots", body(batch), counselorA.token());
        assertEquals(200, added.statusCode(), added.body());
        assertEquals(4, ((Number) JsonPath.read(added.body(), "$.data.added")).intValue());
        assertEquals(4, j.queryForObject("SELECT COUNT(*) FROM schedule_slot WHERE counselor_id = ? AND status = 'AVAILABLE' AND source = 'COUNSELOR'", Integer.class, cidA));

        // TC-049：重叠时段被拒绝，原数据不变
        Map<String, Object> overlap = new LinkedHashMap<>();
        overlap.put("date", base.toString());
        overlap.put("slots", List.of(Map.of("start", "09:30", "end", "10:30")));
        HttpResponse<String> rejected = send("POST", "/api/v1/app/counselor/slots", body(overlap), counselorA.token());
        assertEquals(400, rejected.statusCode(), rejected.body());
        assertEquals("COMMON_PARAM_INVALID", JsonPath.read(rejected.body(), "$.code"));
        assertTrue(String.valueOf((Object) JsonPath.read(rejected.body(), "$.msg")).contains("重叠"));
        assertEquals(4, j.queryForObject("SELECT COUNT(*) FROM schedule_slot WHERE counselor_id = ?", Integer.class, cidA));

        // 用户侧可约时段：仅 AVAILABLE
        HttpResponse<String> slots = send("GET", "/api/v1/app/counselors/" + cidA + "/slots?from=" + base + "&to=" + base.plusDays(1), null, viewer.token());
        assertEquals(200, slots.statusCode(), slots.body());
        assertEquals(true, JsonPath.read(slots.body(), "$.data.available"));
        assertEquals(4, ((List<?>) JsonPath.read(slots.body(), "$.data.slots")).size());

        // TC-050：已被预约的时段不可选（BOOKED 不再出现在用户侧）
        Long bookedId = j.queryForObject("SELECT id FROM schedule_slot WHERE counselor_id = ? AND date = ? AND start_at = ?", Long.class,
                cidA, base.toString(), Timestamp.valueOf(base.atTime(9, 0)));
        j.update("UPDATE schedule_slot SET status = 'BOOKED', order_id = 0 WHERE id = ?", bookedId);
        HttpResponse<String> slotsAfter = send("GET", "/api/v1/app/counselors/" + cidA + "/slots?from=" + base + "&to=" + base.plusDays(1), null, viewer.token());
        List<Map<String, Object>> availableSlots = JsonPath.read(slotsAfter.body(), "$.data.slots");
        assertEquals(3, availableSlots.size());
        assertTrue(availableSlots.stream().noneMatch(m -> ((Number) m.get("id")).longValue() == bookedId));
        HttpResponse<String> mySlots = send("GET", "/api/v1/app/counselor/slots?from=" + base + "&to=" + base.plusDays(1), null, counselorA.token());
        assertEquals(4, ((List<?>) JsonPath.read(mySlots.body(), "$.data.slots")).size());

        // 售前私聊：获取或创建会话（conversation 落库 PRESALE/OPEN、不绑订单、不计时）；重复调用复用同一会话
        HttpResponse<String> presale = send("POST", "/api/v1/app/counselors/" + cidA + "/presale-session", null, viewer.token());
        assertEquals(200, presale.statusCode(), presale.body());
        long convId = ((Number) JsonPath.read(presale.body(), "$.data.conversationId")).longValue();
        Map<String, Object> conv = j.queryForMap("SELECT type, status, read_only, order_id, user_id, counselor_id, started_at FROM conversation WHERE id = ?", convId);
        assertEquals("PRESALE", conv.get("type"));
        assertEquals("OPEN", conv.get("status"));
        assertFalse(isTruthy(conv.get("read_only")), "售前会话 read_only 应为 0");
        assertNull(conv.get("order_id"));
        assertEquals(viewer.userId(), ((Number) conv.get("user_id")).longValue());
        assertEquals(cidA, ((Number) conv.get("counselor_id")).longValue());
        assertNotNull(conv.get("started_at"));
        HttpResponse<String> presaleAgain = send("POST", "/api/v1/app/counselors/" + cidA + "/presale-session", null, viewer.token());
        assertEquals(convId, ((Number) JsonPath.read(presaleAgain.body(), "$.data.conversationId")).longValue());
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM conversation WHERE type = 'PRESALE' AND user_id = ? AND counselor_id = ?", Integer.class, viewer.userId(), cidA));

        // 咨询师关闭售前私聊 → AUTH_FORBIDDEN，不产生新会话
        HttpResponse<String> chatOff = send("PATCH", "/api/v1/app/counselor/chat-settings", body(Map.of("presaleEnabled", false)), counselorA.token());
        assertEquals(200, chatOff.statusCode(), chatOff.body());
        HttpResponse<String> forbidden = send("POST", "/api/v1/app/counselors/" + cidA + "/presale-session", null, viewer.token());
        assertEquals(403, forbidden.statusCode(), forbidden.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(forbidden.body(), "$.code"));
        send("PATCH", "/api/v1/app/counselor/chat-settings", body(Map.of("presaleEnabled", true)), counselorA.token());

        // 售前消息（服务层，IM HTTP 归 TK-022+）：每日条数限制（IT 配置为 3 条）+ seq 自增 + 落库
        for (int i = 1; i <= 3; i++) {
            Map<String, Object> msg = presaleChatService.sendMessage(convId, viewer.userId(), "第 " + i + " 条售前咨询");
            assertEquals(i, ((Number) msg.get("seq")).intValue());
            assertEquals("USER", msg.get("senderRole"));
        }
        ApiException limited = S4TestStack.expectApiError(() -> presaleChatService.sendMessage(convId, viewer.userId(), "第 4 条"));
        assertEquals("COMMON_RATE_LIMITED", limited.errorCode());
        assertEquals(3, j.queryForObject("SELECT COUNT(*) FROM message WHERE session_id = ? AND sender_role = 'USER'", Integer.class, convId));
        Map<String, Object> reply = presaleChatService.sendMessage(convId, counselorA.userId(), "您好，我稍后详细回复您。");
        assertEquals(4, ((Number) reply.get("seq")).intValue());
        assertEquals("COUNSELOR", reply.get("senderRole"));
        List<Integer> seqs = j.queryForList("SELECT seq FROM message WHERE session_id = ? ORDER BY seq", Integer.class, convId);
        assertEquals(List.of(1, 2, 3, 4), seqs);
    }

    @Test
    void scheduleAgreementsAndProductLifecyclePersist() throws Exception {
        JdbcTemplate j = jdbc();
        Session viewer = loginNewUser(uniquePhone("136"));
        Session counselor = loginNewUser(uniquePhone("135"));
        long counselorId = certifyCounselor(counselor, "周明", "杭州", List.of("情绪压力"));
        LocalDate base = LocalDate.now(SHANGHAI).withDayOfMonth(1).plusMonths(1);
        YearMonth ym = YearMonth.from(base);

        // TC-048：单日 3 个时段（上午/下午/晚上）
        Map<String, Object> add = new LinkedHashMap<>();
        add.put("date", base.toString());
        add.put("slots", List.of(Map.of("start", "09:00", "end", "10:00"), Map.of("start", "14:00", "end", "15:00"),
                Map.of("start", "19:00", "end", "20:00")));
        HttpResponse<String> added = send("POST", "/api/v1/app/counselor/slots", body(add), counselor.token());
        assertEquals(200, added.statusCode(), added.body());
        assertEquals(3, ((Number) JsonPath.read(added.body(), "$.data.added")).intValue());
        // 将下午时段置为已预约（订单模块 M5 接入前，直接以 schedule_slot.status 构造）
        j.update("UPDATE schedule_slot SET status = 'BOOKED' WHERE counselor_id = ? AND date = ? AND start_at = ?",
                counselorId, base.toString(), Timestamp.valueOf(base.atTime(14, 0)));

        // TC-092：日程月历按上午 / 下午 / 晚上分组，卡片含时间段与状态
        HttpResponse<String> schedule = send("GET", "/api/v1/app/counselor/schedule?month=" + ym, null, counselor.token());
        assertEquals(200, schedule.statusCode(), schedule.body());
        assertEquals(ym.toString(), JsonPath.read(schedule.body(), "$.data.month"));
        assertEquals(base.toString(), JsonPath.read(schedule.body(), "$.data.days[0].date"));
        assertEquals(1, ((List<?>) JsonPath.read(schedule.body(), "$.data.days[0].groups.MORNING")).size());
        assertEquals(1, ((List<?>) JsonPath.read(schedule.body(), "$.data.days[0].groups.AFTERNOON")).size());
        assertEquals(1, ((List<?>) JsonPath.read(schedule.body(), "$.data.days[0].groups.EVENING")).size());
        assertEquals("09:00", JsonPath.read(schedule.body(), "$.data.days[0].groups.MORNING[0].startTime"));
        assertEquals("BOOKED", JsonPath.read(schedule.body(), "$.data.days[0].groups.AFTERNOON[0].status"));
        assertEquals(3, ((Number) JsonPath.read(schedule.body(), "$.data.totals.total")).intValue());
        assertEquals(2, ((Number) JsonPath.read(schedule.body(), "$.data.totals.available")).intValue());
        assertEquals(1, ((Number) JsonPath.read(schedule.body(), "$.data.totals.booked")).intValue());
        assertNotNull(JsonPath.read(schedule.body(), "$.data.note"));

        // 删除可约时间：按日期只删 AVAILABLE（BOOKED 保留）；已预约时段单独删 → 409 ORDER_SLOT_UNAVAILABLE
        HttpResponse<String> delDate = send("DELETE", "/api/v1/app/counselor/slots", body(Map.of("date", base.toString())), counselor.token());
        assertEquals(200, delDate.statusCode(), delDate.body());
        assertEquals(2, ((Number) JsonPath.read(delDate.body(), "$.data.deleted")).intValue());
        Long bookedSlotId = j.queryForObject("SELECT id FROM schedule_slot WHERE counselor_id = ? AND status = 'BOOKED'", Long.class, counselorId);
        HttpResponse<String> delBooked = send("DELETE", "/api/v1/app/counselor/slots", body(Map.of("ids", List.of(bookedSlotId))), counselor.token());
        assertEquals(409, delBooked.statusCode(), delBooked.body());
        assertEquals("ORDER_SLOT_UNAVAILABLE", JsonPath.read(delBooked.body(), "$.code"));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM schedule_slot WHERE counselor_id = ?", Integer.class, counselorId));
        // 用户侧此时无可用时段 → TC-008 不可约提示
        HttpResponse<String> userSlots = send("GET", "/api/v1/app/counselors/" + counselorId + "/slots?from=" + base + "&to=" + base, null, viewer.token());
        assertEquals(false, JsonPath.read(userSlots.body(), "$.data.available"));
        assertEquals("暂无可约时间", JsonPath.read(userSlots.body(), "$.data.message"));

        // TC-051：特殊约定（平台约定默认开启 + 自拟约定主题必填、说明 ≤300 字、minSessions）
        HttpResponse<String> agreements0 = send("GET", "/api/v1/app/counselor/agreements", null, counselor.token());
        assertEquals(200, agreements0.statusCode(), agreements0.body());
        assertEquals(2, ((List<?>) JsonPath.read(agreements0.body(), "$.data.platform")).size());
        assertEquals("CANCEL", JsonPath.read(agreements0.body(), "$.data.platform[0].type"));
        assertTrue(String.valueOf((Object) JsonPath.read(agreements0.body(), "$.data.platform[0].content")).contains("提前 24 小时"));
        assertEquals(0, ((List<?>) JsonPath.read(agreements0.body(), "$.data.customRules")).size());

        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("title", "家庭咨询需预约 2 节以上");
        rule.put("content", "家庭咨询建议连续预约 2 节及以上，以保证评估与干预的连续性。");
        rule.put("enabled", true);
        rule.put("minSessions", 2);
        HttpResponse<String> saved = send("PUT", "/api/v1/app/counselor/agreements", body(Map.of("customRules", List.of(rule))), counselor.token());
        assertEquals(200, saved.statusCode(), saved.body());
        assertEquals("家庭咨询需预约 2 节以上", JsonPath.read(saved.body(), "$.data.customRules[0].title"));
        assertEquals(2, ((Number) JsonPath.read(saved.body(), "$.data.minSessionsRequired")).intValue());
        Map<String, Object> ruleRow = j.queryForMap("SELECT rule_type, title, content, enabled, min_sessions FROM counselor_special_rule WHERE counselor_id = ?", counselorId);
        assertEquals("CUSTOM", ruleRow.get("rule_type"));
        assertTrue(isTruthy(ruleRow.get("enabled")), "自拟约定 enabled 应为 1");
        assertEquals(2, ((Number) ruleRow.get("min_sessions")).intValue());
        ScheduleService.MinSessionsCheck check = scheduleService.checkMinSessions(counselorId, 1);
        assertEquals(2, check.required());
        assertFalse(check.satisfied());
        assertTrue(check.message().contains("至少预约 2 节"));
        HttpResponse<String> badAgreement = send("PUT", "/api/v1/app/counselor/agreements",
                body(Map.of("customRules", List.of(Map.of("content", "缺少主题")))), counselor.token());
        assertEquals(400, badAgreement.statusCode(), badAgreement.body());
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM counselor_special_rule WHERE counselor_id = ?", Integer.class, counselorId));

        // TC-052：认证通过后创建 50 分钟视频商品并提交 → PENDING_REVIEW，用户端不可见
        HttpResponse<String> created = send("POST", "/api/v1/app/counselor/products",
                body(productReq("50分钟视频心理咨询", "情绪压力", "VIDEO", 30000, 50)), counselor.token());
        assertEquals(200, created.statusCode(), created.body());
        long productId = ((Number) JsonPath.read(created.body(), "$.data.id")).longValue();
        assertEquals("DRAFT", j.queryForObject("SELECT status FROM counselor_product WHERE id = ?", String.class, productId));
        HttpResponse<String> submitted = send("PATCH", "/api/v1/app/counselor/products", body(Map.of("id", productId, "action", "SUBMIT")), counselor.token());
        assertEquals(200, submitted.statusCode(), submitted.body());
        assertEquals("PENDING_REVIEW", JsonPath.read(submitted.body(), "$.data.status"));
        assertEquals("PENDING_REVIEW", j.queryForObject("SELECT status FROM counselor_product WHERE id = ?", String.class, productId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM review_task WHERE biz_type = 'PRODUCT' AND biz_id = ? AND status = 'PENDING'", Integer.class, productId));
        HttpResponse<String> hidden = send("GET", "/api/v1/app/products/" + productId, null, viewer.token());
        assertEquals(409, hidden.statusCode(), hidden.body());
        assertEquals("ORDER_PRODUCT_UNAVAILABLE", JsonPath.read(hidden.body(), "$.code"));
        assertEquals(0, ((List<?>) JsonPath.read(send("GET", "/api/v1/app/counselors/" + counselorId + "/products", null, viewer.token()).body(), "$.data.items")).size());

        // TC-053：审核通过 → ON_SALE 用户端可见 + 审核日志；商品详情带特殊约定「注意事项」
        productService.approve(productId, 9001L);
        assertEquals("ON_SALE", j.queryForObject("SELECT status FROM counselor_product WHERE id = ?", String.class, productId));
        assertEquals("APPROVED", j.queryForObject("SELECT audit_status FROM counselor_product WHERE id = ?", String.class, productId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM review_task WHERE biz_type = 'PRODUCT' AND biz_id = ? AND status = 'APPROVED'", Integer.class, productId));
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM review_log l JOIN review_task t ON l.task_id = t.id WHERE t.biz_type = 'PRODUCT' AND t.biz_id = ? AND l.action = 'APPROVED'", Integer.class, productId));
        HttpResponse<String> detail = send("GET", "/api/v1/app/products/" + productId, null, viewer.token());
        assertEquals(200, detail.statusCode(), detail.body());
        List<String> notes = JsonPath.read(detail.body(), "$.data.notes");
        assertTrue(notes.stream().anyMatch(n -> n.contains("家庭咨询需预约 2 节以上")), "商品注意事项应包含已开启的自拟特殊约定：" + notes);
        assertEquals(1, ((List<?>) JsonPath.read(send("GET", "/api/v1/app/counselors/" + counselorId + "/products", null, viewer.token()).body(), "$.data.items")).size());

        // TC-054：平台强制下架（原因必填）→ OFF_SHELF，用户端不可新售卖；已支付订单履约由订单模块按快照执行（M5）
        HttpResponse<String> noReason = send("POST", "/api/v1/app/products/" + productId + "/force-off-shelf", body(Map.of()), null);
        // 强制下架 HTTP 属 admin 模块（后续 TK），此处直接以 service 层验证；无原因 → REVIEW_REASON_REQUIRED
        assertEquals(403, noReason.statusCode(), "未登录 / 非 app 路径应被鉴权拦截");
        ApiException forceNoReason = S4TestStack.expectApiError(() -> productService.forceOffShelf(productId, 1L, null, " "));
        assertEquals("REVIEW_REASON_REQUIRED", forceNoReason.errorCode());
        assertEquals("ON_SALE", j.queryForObject("SELECT status FROM counselor_product WHERE id = ?", String.class, productId));
        productService.forceOffShelf(productId, 1L, "VIOLATION", "违反平台内容规范");
        Map<String, Object> offRow = j.queryForMap("SELECT status, force_off_reason FROM counselor_product WHERE id = ?", productId);
        assertEquals("OFF_SHELF", offRow.get("status"));
        assertTrue(String.valueOf(offRow.get("force_off_reason")).contains("违反平台内容规范"));
        HttpResponse<String> offDetail = send("GET", "/api/v1/app/products/" + productId, null, viewer.token());
        assertEquals(409, offDetail.statusCode(), offDetail.body());
        assertEquals("ORDER_PRODUCT_UNAVAILABLE", JsonPath.read(offDetail.body(), "$.code"));
        assertEquals(0, ((List<?>) JsonPath.read(send("GET", "/api/v1/app/counselors/" + counselorId + "/products", null, viewer.token()).body(), "$.data.items")).size());
        assertEquals(1, j.queryForObject("SELECT COUNT(*) FROM review_log WHERE action = 'FORCE_OFF_SHELF' AND task_id = (SELECT id FROM review_task WHERE biz_type = 'PRODUCT' AND biz_id = ? ORDER BY id DESC LIMIT 1)", Integer.class, productId));

        // 强制下架后可修改并重新提交审核（需平台再次审核通过）
        Map<String, Object> edit = new LinkedHashMap<>();
        edit.put("id", productId);
        edit.put("action", "SAVE");
        edit.put("description", "修订后的商品说明：一对一视频心理咨询，含首次评估。");
        HttpResponse<String> edited = send("PATCH", "/api/v1/app/counselor/products", body(edit), counselor.token());
        assertEquals(200, edited.statusCode(), edited.body());
        HttpResponse<String> relisted = send("PATCH", "/api/v1/app/counselor/products", body(Map.of("id", productId, "action", "RELIST")), counselor.token());
        assertEquals(200, relisted.statusCode(), relisted.body());
        assertEquals("PENDING_REVIEW", JsonPath.read(relisted.body(), "$.data.status"));

        // 驳回链路：创建 → 提交 → 驳回（原因必填）→ REJECTED 不可见 → 修改后重新提交 → 新审核任务
        HttpResponse<String> created2 = send("POST", "/api/v1/app/counselor/products",
                body(productReq("30分钟文字咨询", "情绪压力", "TEXT", 15000, 30)), counselor.token());
        long product2 = ((Number) JsonPath.read(created2.body(), "$.data.id")).longValue();
        assertEquals(200, send("PATCH", "/api/v1/app/counselor/products", body(Map.of("id", product2, "action", "SUBMIT")), counselor.token()).statusCode());
        ApiException rejectNoReason = S4TestStack.expectApiError(() -> productService.reject(product2, 9001L, "INFO", " "));
        assertEquals("REVIEW_REASON_REQUIRED", rejectNoReason.errorCode());
        productService.reject(product2, 9001L, "INFO_INCOMPLETE", "商品说明信息不完整");
        Map<String, Object> rejRow = j.queryForMap("SELECT status, audit_status, reject_reason FROM counselor_product WHERE id = ?", product2);
        assertEquals("REJECTED", rejRow.get("status"));
        assertTrue(String.valueOf(rejRow.get("reject_reason")).contains("商品说明信息不完整"));
        assertEquals(409, send("GET", "/api/v1/app/products/" + product2, null, viewer.token()).statusCode());
        Map<String, Object> fix = new LinkedHashMap<>();
        fix.put("id", product2);
        fix.put("action", "SAVE");
        fix.put("description", "补充完整后的商品说明：30 分钟文字咨询，聚焦情绪梳理。");
        assertEquals(200, send("PATCH", "/api/v1/app/counselor/products", body(fix), counselor.token()).statusCode());
        HttpResponse<String> resubmit = send("PATCH", "/api/v1/app/counselor/products", body(Map.of("id", product2, "action", "RELIST")), counselor.token());
        assertEquals(200, resubmit.statusCode(), resubmit.body());
        assertEquals("PENDING_REVIEW", JsonPath.read(resubmit.body(), "$.data.status"));
        assertEquals(2, j.queryForObject("SELECT COUNT(*) FROM review_task WHERE biz_type = 'PRODUCT' AND biz_id = ?", Integer.class, product2));
    }
}