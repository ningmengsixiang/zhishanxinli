package com.ruoyi.zhishan.m10;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.content.ContentItemRow;
import com.ruoyi.zhishan.content.HomeSlotRow;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M10 L1：ContentService（API-CONTENT-01 首页运营位与百科分类/分页 + API-ADMIN-13/14 服务层）。 */
class ContentServiceTest {
    private M10TestStack s;
    private LocalDateTime now;

    @BeforeEach void setUp() {
        s = new M10TestStack();
        now = s.nowLocal();
    }

    private void seedHomeSlots() {
        s.seedSlot("BANNER", "品牌横幅", "PUBLISHED", 1, null, null);
        s.seedSlot("SERVICE_ENTRY", "心理咨询", "PUBLISHED", 1, null, null);
        s.seedSlot("SERVICE_ENTRY", "情绪自测", "PUBLISHED", 2, null, null);
        s.seedSlot("GUIDE", "咨询指南", "PUBLISHED", 1, null, null);
        s.seedSlot("RECOMMEND", "推荐内容", "PUBLISHED", 1, null, null);
        s.seedSlot("BANNER", "未来生效横幅", "PUBLISHED", 2, now.plusDays(1), null);
        s.seedSlot("BANNER", "已过期横幅", "PUBLISHED", 3, null, now.minusDays(1));
        s.seedSlot("BANNER", "草稿横幅", "DRAFT", 4, null, null);
    }

    @Test void meditationsReturnsHomeSlotsTabsCategoriesAndPaginates() {
        seedHomeSlots();
        for (int i = 1; i <= 9; i++) {
            s.contentMapper.seedContent("ARTICLE", "文章" + i, "情绪压力", "PUBLISHED", i, 5);
        }
        s.contentMapper.seedContent("MEDITATION", "冥想1", "情绪压力", "PUBLISHED", 10, 8);
        s.contentMapper.seedContent("VIDEO", "视频1", "人际关系", "PUBLISHED", 11, 6);
        s.contentMapper.seedContent("ARTICLE", "草稿", "情绪压力", "DRAFT", 1, 1);
        s.contentMapper.seedContent("COURSE", "下架课", "个人成长", "OFFLINE", 1, 1);

        Map<String, Object> page1 = s.content.meditations(null, null, null);
        Map<?, ?> home = (Map<?, ?>) page1.get("home");
        assertEquals(1, ((List<?>) home.get("banners")).size());
        assertEquals(2, ((List<?>) home.get("services")).size());
        assertEquals(1, ((List<?>) home.get("guides")).size());
        assertEquals(1, ((List<?>) home.get("recommendations")).size());
        assertEquals(5, ((List<?>) page1.get("questionCategories")).size());
        assertEquals(11, ((Number) page1.get("total")).intValue());
        assertEquals(10, ((List<?>) page1.get("items")).size());
        assertEquals(true, page1.get("hasMore"));
        assertEquals("c:10", page1.get("nextCursor"));
        List<?> tabs = (List<?>) page1.get("tabs");
        assertEquals("ALL", ((Map<?, ?>) tabs.get(0)).get("type"));
        assertEquals(11, ((Number) ((Map<?, ?>) tabs.get(0)).get("count")).intValue());
        List<?> categories = (List<?>) page1.get("categories");
        assertTrue(categories.stream().anyMatch(o -> "情绪压力".equals(((Map<?, ?>) o).get("category"))
                && ((Number) ((Map<?, ?>) o).get("count")).intValue() == 10));

        Map<String, Object> page2 = s.content.meditations("c:10", null, null);
        assertEquals(1, ((List<?>) page2.get("items")).size());
        assertEquals(false, page2.get("hasMore"));
        assertNull(page2.get("nextCursor"));
        Map<String, Object> med = s.content.meditations(null, "冥想", "情绪压力");
        assertEquals(1, ((Number) med.get("total")).intValue());
        Map<?, ?> item = (Map<?, ?>) ((List<?>) med.get("items")).get(0);
        assertEquals("MEDITATION", item.get("type"));
        assertEquals("冥想", item.get("typeLabel"));
        assertNotNull(item.get("bodyUrl"));
        assertNotNull(item.get("publishedAt"));
    }

    @Test void meditationsValidatesCursorAndType() {
        ApiException e1 = assertThrows(ApiException.class, () -> s.content.meditations("bad", null, null));
        assertEquals("COMMON_PARAM_INVALID", e1.errorCode());
        assertEquals("cursor 不合法", e1.getMessage());
        ApiException e2 = assertThrows(ApiException.class, () -> s.content.meditations("c:-1", null, null));
        assertEquals("cursor 不合法", e2.getMessage());
        ApiException e3 = assertThrows(ApiException.class, () -> s.content.meditations(null, "PODCAST", null));
        assertEquals("type 不合法", e3.getMessage());
    }

    @Test void adminUpdatesHomeSlotWithValidationAndEffectiveWindow() {
        HomeSlotRow slot = s.seedSlot("BANNER", "旧标题", "PUBLISHED", 1, null, null);
        Map<String, Object> updated = s.content.adminUpdateHomeSlot(slot.getId(), Map.of(
                "title", "新标题", "sort", 5, "status", "PUBLISHED",
                "linkType", "CONTENT", "linkValue", "12",
                "startAt", now.minusHours(1).toString(), "endAt", now.plusHours(1).toString()));
        assertEquals("新标题", updated.get("title"));
        assertEquals(5, ((Number) updated.get("sort")).intValue());
        assertEquals("CONTENT", updated.get("linkType"));
        assertNotNull(updated.get("startAt"));
        assertNotNull(updated.get("endAt"));

        ApiException badStatus = assertThrows(ApiException.class,
                () -> s.content.adminUpdateHomeSlot(slot.getId(), Map.of("status", "ONLINE")));
        assertEquals("status 不合法", badStatus.getMessage());
        ApiException badTime = assertThrows(ApiException.class,
                () -> s.content.adminUpdateHomeSlot(slot.getId(), Map.of("startAt", now.plusHours(2).toString(),
                        "endAt", now.toString())));
        assertEquals("生效时间不合法", badTime.getMessage());
        ApiException missing = assertThrows(ApiException.class, () -> s.content.adminUpdateHomeSlot(9999, Map.of("title", "x")));
        assertEquals("运营位不存在", missing.getMessage());

        Map<String, Object> listed = s.content.adminListHomeSlots(null);
        assertEquals(1, ((Number) listed.get("total")).intValue());
        ApiException badCursor = assertThrows(ApiException.class, () -> s.content.adminListHomeSlots("x:1"));
        assertEquals("cursor 不合法", badCursor.getMessage());
    }

    @Test void adminContentStatusPublishOfflineAndListFilters() {
        ContentItemRow draft = s.contentMapper.seedContent("ARTICLE", "草稿文章", "情绪压力", "DRAFT", 1, 5);
        assertEquals(0, ((Number) s.content.meditations(null, null, null).get("total")).intValue());

        Map<String, Object> published = s.content.adminUpdateContentStatus(draft.getId(), Map.of("action", "PUBLISH", "reason", "审核通过"));
        assertEquals("PUBLISHED", published.get("status"));
        assertNotNull(published.get("publishedAt"));
        assertEquals(1, ((Number) s.content.meditations(null, null, null).get("total")).intValue());

        Map<String, Object> draftList = s.content.adminListContents("ARTICLE", "DRAFT", null);
        assertEquals(0, ((Number) draftList.get("total")).intValue());
        Map<String, Object> pubList = s.content.adminListContents("文章", "PUBLISHED", null);
        assertEquals(1, ((Number) pubList.get("total")).intValue());
        assertEquals("草稿文章", ((Map<?, ?>) ((List<?>) pubList.get("items")).get(0)).get("title"));

        Map<String, Object> offline = s.content.adminUpdateContentStatus(draft.getId(), Map.of("action", "OFFLINE", "reason", "内容调整"));
        assertEquals("OFFLINE", offline.get("status"));
        assertEquals(0, ((Number) s.content.meditations(null, null, null).get("total")).intValue());

        ApiException badAction = assertThrows(ApiException.class, () -> s.content.adminUpdateContentStatus(draft.getId(), Map.of("action", "DELETE")));
        assertEquals("action 不合法", badAction.getMessage());
        ApiException badStatus = assertThrows(ApiException.class, () -> s.content.adminListContents(null, "ARCHIVED", null));
        assertEquals("status 不合法", badStatus.getMessage());
        ApiException missing = assertThrows(ApiException.class, () -> s.content.adminUpdateContentStatus(9999, Map.of("action", "PUBLISH")));
        assertEquals("内容不存在", missing.getMessage());
    }
}