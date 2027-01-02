package com.ruoyi.zhishan.s4;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** TK-011 / TK-012：咨询师列表筛选、排序、分页、搜索历史、热门搜索、详情 tab、关注（TC-007 / TC-008 数据侧）。 */
class CounselorCatalogServiceTest {
    private S4TestStack stack;
    private long viewer;
    private long userA;
    private long userB;
    private long counselorA;
    private long counselorB;

    @BeforeEach void setUp() {
        stack = new S4TestStack();
        viewer = stack.newUser("13800000001");
        userA = stack.newUser("13800000002");
        userB = stack.newUser("13800000003");
        counselorA = stack.certifyCounselor(userA, "林知远", "杭州", List.of("情绪压力")).id();
        counselorB = stack.certifyCounselor(userB, "陈默", "上海", List.of("婚姻家庭")).id();
        var rowA = stack.catalogMapper.counselors.get(counselorA);
        rowA.setRating("4.9");
        rowA.setServiceCount("320");
        rowA.setYearsExp("10年");
        rowA.setDistrict("西湖区");
        rowA.setCity("杭州");
        rowA.setAuditBadgeYear("2021");
        var rowB = stack.catalogMapper.counselors.get(counselorB);
        rowB.setRating("4.6");
        rowB.setServiceCount("120");
        rowB.setYearsExp("6年");
        rowB.setCity("上海");
        stack.seedOnSaleProduct(counselorA, "50分钟视频心理咨询", "情绪压力", "VIDEO", 30000, 50);
        stack.seedOnSaleProduct(counselorA, "30分钟文字咨询", "情绪压力", "TEXT", 15000, 30);
        stack.seedOnSaleProduct(counselorB, "语音倾听", "婚姻家庭", "VOICE", 20000, 30);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> items(Map<String, Object> page) {
        return (List<Map<String, Object>>) page.get("items");
    }

    private static long num(Object o) { return ((Number) o).longValue(); }

    @Test void listFiltersByCategoryAndMode() {
        // TC-007：选「情绪压力」+「VIDEO」→ 只展示同时满足分类与方式的咨询师（A），B 不出现
        Map<String, Object> page = stack.catalog.list(viewer, "情绪压力", null, "VIDEO", null, null, null);
        List<Map<String, Object>> list = items(page);
        assertEquals(1, list.size());
        assertEquals(counselorA, num(list.get(0).get("id")));
        assertEquals("情绪压力", stack.catalogMapper.lastQuery.category);
        assertEquals("VIDEO", stack.catalogMapper.lastQuery.mode);
        assertEquals(1L, num(page.get("total")));
        assertNull(page.get("nextCursor"));
        assertEquals(15000, ((Number) list.get(0).get("priceFromCent")).intValue());
        assertEquals(2, ((List<?>) list.get(0).get("modes")).size());

        // 分类「婚姻家庭」+ VIDEO → 方式不匹配 B，结果为空
        Map<String, Object> none = stack.catalog.list(viewer, "婚姻家庭", null, "VIDEO", null, null, null);
        assertTrue(items(none).isEmpty());
    }

    @Test void listAvailabilityAndQuickTags() {
        LocalDateTime nowLocal = LocalDateTime.of(2026, 12, 27, 10, 0); // 上海 10:00
        stack.scheduleMapper.seedSlot(counselorA, "2026-12-27", nowLocal.withHour(11).withMinute(0),
                nowLocal.withHour(12).withMinute(0), "AVAILABLE");
        stack.scheduleMapper.seedSlot(counselorA, "2026-12-27", nowLocal.withHour(19).withMinute(0),
                nowLocal.withHour(20).withMinute(0), "AVAILABLE");
        stack.scheduleMapper.seedSlot(counselorB, "2026-12-27", nowLocal.withHour(20).withMinute(0),
                nowLocal.withHour(21).withMinute(0), "BOOKED");

        Map<String, Object> page = stack.catalog.list(viewer, null, null, null, null, null, null);
        assertEquals(2, items(page).size());
        Map<String, Object> a = items(page).stream().filter(m -> num(m.get("id")) == counselorA).findFirst().orElseThrow();
        Map<String, Object> b = items(page).stream().filter(m -> num(m.get("id")) == counselorB).findFirst().orElseThrow();
        @SuppressWarnings("unchecked")
        Map<String, Object> availA = (Map<String, Object>) a.get("availability");
        assertEquals(true, availA.get("bookable"));
        assertEquals("今天 11:00", availA.get("nextSlotText"));
        assertNull(availA.get("message"));
        @SuppressWarnings("unchecked")
        Map<String, Object> availB = (Map<String, Object>) b.get("availability");
        assertEquals(false, availB.get("bookable"));
        assertEquals("暂无可约时间", availB.get("message")); // TC-008

        // 现在有空：2 小时内（10:00–12:00）有可约时段 → 仅 A
        Map<String, Object> nowAvail = stack.catalog.list(viewer, null, null, null, "NOW_AVAILABLE", null, null);
        assertEquals(1, items(nowAvail).size());
        assertEquals(counselorA, num(items(nowAvail).get(0).get("id")));
        // 今日可约 → 仅 A（B 的时段已预约）
        Map<String, Object> today = stack.catalog.list(viewer, null, null, null, "TODAY_AVAILABLE", null, null);
        assertEquals(1, items(today).size());
        assertEquals(counselorA, num(items(today).get(0).get("id")));
        // 地区筛选：杭州 → 仅 A
        Map<String, Object> city = stack.catalog.list(viewer, null, "杭州", null, null, null, null);
        assertEquals(1, items(city).size());
        assertEquals(counselorA, num(items(city).get(0).get("id")));
    }

    @Test void sortAndParamValidation() {
        Map<String, Object> asc = stack.catalog.list(viewer, null, null, null, null, "PRICE_ASC", null);
        assertEquals(counselorA, num(items(asc).get(0).get("id"))); // 15000 < 20000
        Map<String, Object> desc = stack.catalog.list(viewer, null, null, null, null, "PRICE_DESC", null);
        assertEquals(counselorB, num(items(desc).get(0).get("id")));
        Map<String, Object> rating = stack.catalog.list(viewer, null, null, null, null, "RATING_DESC", null);
        assertEquals(counselorA, num(items(rating).get(0).get("id")));
        Map<String, Object> exp = stack.catalog.list(viewer, null, null, null, null, "EXPERIENCE_DESC", null);
        assertEquals(counselorA, num(items(exp).get(0).get("id")));

        ApiException badSort = S4TestStack.expectApiError(() -> stack.catalog.list(viewer, null, null, null, null, "HOT", null));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), badSort.errorCode());
        ApiException badMode = S4TestStack.expectApiError(() -> stack.catalog.list(viewer, null, null, "FAX", null, null, null));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), badMode.errorCode());
        ApiException badTag = S4TestStack.expectApiError(() -> stack.catalog.list(viewer, null, null, null, "VIP", null, null));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), badTag.errorCode());
        ApiException badCursor = S4TestStack.expectApiError(() -> stack.catalog.list(viewer, null, null, null, null, null, "%%%"));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), badCursor.errorCode());
    }

    @Test void paginationWithCursor() {
        for (int i = 0; i < 10; i++) {
            long u = stack.newUser("139000000" + String.format("%02d", i));
            stack.certifyCounselor(u, "咨询师" + i, "杭州", List.of("情绪压力"));
        }
        Map<String, Object> page1 = stack.catalog.list(viewer, "情绪压力", null, null, null, null, null);
        assertEquals(10, items(page1).size());
        assertEquals(11L, num(page1.get("total")));
        String cursor = (String) page1.get("nextCursor");
        assertNotNull(cursor);
        Map<String, Object> page2 = stack.catalog.list(viewer, "情绪压力", null, null, null, null, cursor);
        assertEquals(1, items(page2).size());
        assertNull(page2.get("nextCursor"));
        assertNotEquals(num(items(page1).get(0).get("id")), num(items(page2).get(0).get("id")));
    }

    @Test void searchRecordsHistoryAndHot() {
        Map<String, Object> res = stack.catalog.search(viewer, " 情绪 ", null, null);
        assertEquals(1, items(res).size());
        assertEquals(counselorA, num(items(res).get(0).get("id")));
        assertEquals("情绪", res.get("keyword"));
        assertEquals("COUNSELOR", res.get("type"));

        // 再次搜索同一关键词 → 历史按最近去重
        stack.catalog.search(viewer, "情绪", "COUNSELOR", null);
        stack.catalog.search(viewer, "林知远", null, null);
        Map<String, Object> hot = stack.catalog.hot(viewer);
        assertEquals(List.of("林知远", "情绪"), hot.get("history"));
        @SuppressWarnings("unchecked")
        List<String> hotKeywords = (List<String>) hot.get("hotKeywords");
        assertEquals(8, hotKeywords.size());
        assertTrue(hotKeywords.contains("林知远"));
        assertTrue(hotKeywords.contains("情绪"));

        // 无历史用户：热门词回落默认词库
        long fresh = stack.newUser("13800000099");
        @SuppressWarnings("unchecked")
        Map<String, Object> freshHot = stack.catalog.hot(fresh);
        assertEquals(List.of(), freshHot.get("history"));
        assertEquals(8, ((List<?>) freshHot.get("hotKeywords")).size());

        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.catalog.search(viewer, "  ", null, null)).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.catalog.search(viewer, "情绪", "ORDER", null)).errorCode());
    }

    @Test void detailTabsFollowAndEvaluation() {
        Map<String, Object> d = stack.catalog.detail(viewer, counselorA, null);
        assertEquals("林知远", d.get("name"));
        assertEquals("PROFILE", d.get("tab"));
        assertEquals(false, d.get("followed"));
        assertEquals(true, d.get("canPresale"));
        @SuppressWarnings("unchecked")
        Map<String, Object> tabData = (Map<String, Object>) d.get("tabData");
        assertEquals(List.of("情绪压力"), tabData.get("specialties"));
        @SuppressWarnings("unchecked")
        Map<String, Object> exp = (Map<String, Object>) d.get("serviceExperience");
        assertEquals("10年", exp.get("yearsExp"));
        assertTrue(((List<?>) exp.get("certTypes")).containsAll(List.of("REAL_NAME", "COUNSELOR")));
        @SuppressWarnings("unchecked")
        Map<String, Object> eval = (Map<String, Object>) d.get("evaluationSummary");
        assertEquals(4.9, ((Number) eval.get("avgRating")).doubleValue(), 1e-6);
        assertNull(eval.get("count"));
        assertTrue(((List<?>) d.get("services")).size() == 2);

        Map<String, Object> services = stack.catalog.detail(viewer, counselorA, "SERVICES");
        assertTrue(services.get("tabData") instanceof List<?> && ((List<?>) services.get("tabData")).size() == 2);
        Map<String, Object> evals = stack.catalog.detail(viewer, counselorA, "EVALUATIONS");
        assertTrue(evals.get("tabData") instanceof Map<?, ?>);
        Map<String, Object> album = stack.catalog.detail(viewer, counselorA, "ALBUM");
        assertTrue(album.get("tabData") instanceof List<?>);
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.catalog.detail(viewer, counselorA, "PRICE")).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.catalog.detail(viewer, 999999L, null)).errorCode());

        // 关注：幂等 + 计数
        Map<String, Object> f1 = stack.catalog.follow(viewer, counselorA);
        assertEquals(true, f1.get("followed"));
        assertEquals(1, ((Number) f1.get("followerCount")).intValue());
        Map<String, Object> f2 = stack.catalog.follow(viewer, counselorA);
        assertEquals(1, ((Number) f2.get("followerCount")).intValue());
        assertEquals(true, stack.catalog.detail(viewer, counselorA, null).get("followed"));
        Map<String, Object> u1 = stack.catalog.unfollow(viewer, counselorA);
        assertEquals(false, u1.get("followed"));
        assertEquals(0, ((Number) u1.get("followerCount")).intValue());
        assertEquals(false, stack.catalog.detail(viewer, counselorA, null).get("followed"));

        // 未认证咨询师不可见
        long plainUser = stack.newUser("13800000077");
        long plainCounselorId = stack.counselors.ensureForUser(plainUser).id();
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.catalog.follow(viewer, plainCounselorId)).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.catalog.detail(viewer, plainCounselorId, null)).errorCode());
    }
}