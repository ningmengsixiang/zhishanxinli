package com.ruoyi.zhishan.m10;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** M10 L2 HTTP：API-CONTENT-01 GET /api/v1/app/meditations（鉴权/查询/校验）。 */
class ContentHttpControllersTest {
    private M10TestStack s;
    private MockMvc mvc;
    private String token;

    @BeforeEach void setUp() {
        s = new M10TestStack();
        mvc = s.mvc;
        long user = s.newUser("13800010101");
        token = s.token(user);
    }

    private MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + token);
    }

    @Test void meditationsRequiresAuth() throws Exception {
        mvc.perform(get("/api/v1/app/meditations"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
    }

    @Test void meditationsHomeContentTabsAndPagination() throws Exception {
        s.seedSlot("BANNER", "品牌横幅", "PUBLISHED", 1, null, null);
        s.seedSlot("SERVICE_ENTRY", "心理咨询", "PUBLISHED", 1, null, null);
        s.seedSlot("SERVICE_ENTRY", "情绪自测", "PUBLISHED", 2, null, null);
        s.seedSlot("SERVICE_ENTRY", "倾诉热线", "PUBLISHED", 3, null, null);
        s.seedSlot("SERVICE_ENTRY", "心理百科", "PUBLISHED", 4, null, null);
        s.seedSlot("GUIDE", "咨询指南", "PUBLISHED", 1, null, null);
        s.seedSlot("RECOMMEND", "推荐内容", "PUBLISHED", 1, null, null);
        for (int i = 1; i <= 11; i++) {
            s.contentMapper.seedContent(i % 2 == 0 ? "MEDITATION" : "ARTICLE", "内容" + i, "情绪压力", "PUBLISHED", i, 8);
        }
        s.contentMapper.seedContent("ARTICLE", "草稿", "情绪压力", "DRAFT", 12, 8);

        mvc.perform(withToken(get("/api/v1/app/meditations")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.home.banners.length()").value(1))
                .andExpect(jsonPath("$.data.home.services.length()").value(4))
                .andExpect(jsonPath("$.data.home.guides.length()").value(1))
                .andExpect(jsonPath("$.data.home.recommendations.length()").value(1))
                .andExpect(jsonPath("$.data.questionCategories.length()").value(5))
                .andExpect(jsonPath("$.data.total").value(11))
                .andExpect(jsonPath("$.data.items.length()").value(10))
                .andExpect(jsonPath("$.data.hasMore").value(true))
                .andExpect(jsonPath("$.data.nextCursor").value("c:10"))
                .andExpect(jsonPath("$.data.tabs[0].type").value("ALL"))
                .andExpect(jsonPath("$.data.tabs[0].count").value(11))
                .andExpect(jsonPath("$.data.items[0].contentId").isNumber())
                .andExpect(jsonPath("$.data.items[0].typeLabel").value("文章"));

        mvc.perform(withToken(get("/api/v1/app/meditations").param("cursor", "c:10")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.hasMore").value(false));

        mvc.perform(withToken(get("/api/v1/app/meditations").param("type", "冥想").param("category", "情绪压力")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(5))
                .andExpect(jsonPath("$.data.items[0].type").value("MEDITATION"))
                .andExpect(jsonPath("$.data.items[0].bodyUrl").isNotEmpty());
    }

    @Test void meditationsRejectsInvalidQuery() throws Exception {
        mvc.perform(withToken(get("/api/v1/app/meditations").param("cursor", "bad")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"))
                .andExpect(jsonPath("$.msg").value("cursor 不合法"));
        mvc.perform(withToken(get("/api/v1/app/meditations").param("type", "PODCAST")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"))
                .andExpect(jsonPath("$.msg").value("type 不合法"));
    }
}