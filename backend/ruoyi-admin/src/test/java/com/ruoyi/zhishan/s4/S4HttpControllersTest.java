package com.ruoyi.zhishan.s4;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** S4 L2 HTTP：目录/关注、商品、排期/约定、售前会话真实控制器 + 鉴权过滤器（TK-011..015）。 */
class S4HttpControllersTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private S4TestStack stack;
    private MockMvc mvc;
    private long viewer;
    private String viewerToken;
    private long counselorUser;
    private String counselorToken;
    private long counselorId;

    @BeforeEach void setUp() {
        stack = new S4TestStack();
        mvc = stack.mvc;
        viewer = stack.newUser("13800000041");
        viewerToken = stack.token(viewer);
        counselorUser = stack.newUser("13800000042");
        counselorToken = stack.token(counselorUser);
        counselorId = stack.certifyCounselor(counselorUser, "林知远", "杭州", List.of("情绪压力")).id();
        streamProduct(counselorId, "50分钟视频心理咨询", "VIDEO", 30000, 50);
    }

    private static String body(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder builder, String bearer) {
        return bearer == null ? builder : builder.header("Authorization", "Bearer " + bearer);
    }

    private long streamProduct(long counselorId, String title, String mode, int priceCent, int duration) {
        return stack.seedOnSaleProduct(counselorId, title, "情绪压力", mode, priceCent, duration);
    }

    @Test void protectedEndpointsWithoutTokenReturn403() throws Exception {
        mvc.perform(get("/api/v1/app/counselors"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(post("/api/v1/app/counselors/" + counselorId + "/presale-session"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(get("/api/v1/app/counselor/products"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
    }

    @Test void catalogSearchHotDetailAndFollowOverHttp() throws Exception {
        mvc.perform(withToken(get("/api/v1/app/counselors").param("category", "情绪压力").param("mode", "VIDEO"), viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(counselorId))
                .andExpect(jsonPath("$.data.items[0].availability.bookable").value(false))
                .andExpect(jsonPath("$.data.items[0].availability.message").value("暂无可约时间"));

        mvc.perform(withToken(get("/api/v1/app/search/counselors").param("keyword", "林知远"), viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].name").value("林知远"))
                .andExpect(jsonPath("$.data.keyword").value("林知远"));
        mvc.perform(withToken(get("/api/v1/app/search/hot"), viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.history[0]").value("林知远"));

        mvc.perform(withToken(get("/api/v1/app/counselors/" + counselorId).param("tab", "SERVICES"), viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tab").value("SERVICES"))
                .andExpect(jsonPath("$.data.tabData[0].title").value("50分钟视频心理咨询"))
                .andExpect(jsonPath("$.data.tabData[0].priceFromCent").value(30000))
                .andExpect(jsonPath("$.data.services[0].modes[0].mode").value("VIDEO"))
                .andExpect(jsonPath("$.data.serviceExperience.certTypes[0]").exists());

        mvc.perform(withToken(get("/api/v1/app/counselors/999999"), viewerToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));

        mvc.perform(withToken(post("/api/v1/app/counselors/" + counselorId + "/follow"), viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.followed").value(true))
                .andExpect(jsonPath("$.data.followerCount").value(1));
        mvc.perform(withToken(delete("/api/v1/app/counselors/" + counselorId + "/follow"), viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.followed").value(false))
                .andExpect(jsonPath("$.data.followerCount").value(0));
    }

    @Test void productManagementAndPublicEndpointsOverHttp() throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("title", "50分钟视频心理咨询");
        req.put("category", "情绪压力");
        req.put("description", "一对一视频心理咨询，聚焦情绪调节与压力管理。");
        req.put("modes", List.of(Map.of("mode", "VIDEO", "priceCent", 32000)));
        req.put("durationOptions", List.of(50));
        String created = mvc.perform(withToken(post("/api/v1/app/counselor/products"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.priceFromCent").value(32000))
                .andReturn().getResponse().getContentAsString();
        long productId = ((Number) ((Map<?, ?>) com.ruoyi.zhishan.common.JsonUtil.toMap(created).get("data")).get("id")).longValue();

        mvc.perform(withToken(patch("/api/v1/app/counselor/products"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("id", productId, "action", "SUBMIT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));

        mvc.perform(withToken(get("/api/v1/app/counselor/products").param("status", "PENDING"), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.counts.pending").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(productId));

        // 待审核 / 未上架商品对用户不可见（ORDER_PRODUCT_UNAVAILABLE）
        mvc.perform(withToken(get("/api/v1/app/products/" + productId), viewerToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_PRODUCT_UNAVAILABLE"));

        stack.products.approve(productId, 9001L);
        mvc.perform(withToken(get("/api/v1/app/products/" + productId), viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("50分钟视频心理咨询"))
                .andExpect(jsonPath("$.data.priceFromCent").value(32000))
                .andExpect(jsonPath("$.data.notes").isArray());
        mvc.perform(withToken(get("/api/v1/app/counselors/" + counselorId + "/products"), viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(2));
    }

    @Test void scheduleAndAgreementsEndpointsOverHttp() throws Exception {
        Map<String, Object> add = new LinkedHashMap<>();
        add.put("date", "2026-12-28");
        add.put("slots", List.of(Map.of("start", "09:00", "end", "10:00"), Map.of("start", "14:00", "end", "15:00")));
        mvc.perform(withToken(post("/api/v1/app/counselor/slots"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(add)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.added").value(2));

        mvc.perform(withToken(get("/api/v1/app/counselors/" + counselorId + "/slots")
                        .param("from", "2026-12-28").param("to", "2026-12-28"), viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(true))
                .andExpect(jsonPath("$.data.slots.length()").value(2))
                .andExpect(jsonPath("$.data.slots[0].startTime").value("09:00"));

        // 重叠 → 400 且原数据不变
        Map<String, Object> overlap = new LinkedHashMap<>();
        overlap.put("date", "2026-12-28");
        overlap.put("slots", List.of(Map.of("start", "09:30", "end", "10:30")));
        mvc.perform(withToken(post("/api/v1/app/counselor/slots"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(overlap)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        assertEquals(2, stack.scheduleMapper.slots.size());

        mvc.perform(withToken(get("/api/v1/app/counselor/schedule").param("month", "2026-12"), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.month").value("2026-12"))
                .andExpect(jsonPath("$.data.days[0].date").value("2026-12-28"))
                .andExpect(jsonPath("$.data.days[0].groups.MORNING.length()").value(1))
                .andExpect(jsonPath("$.data.days[0].groups.AFTERNOON.length()").value(1));

        // 特殊约定
        mvc.perform(withToken(get("/api/v1/app/counselor/agreements"), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.platform.length()").value(2))
                .andExpect(jsonPath("$.data.platform[0].type").value("CANCEL"))
                .andExpect(jsonPath("$.data.customRules.length()").value(0));
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("title", "家庭咨询需预约 2 节以上");
        rule.put("content", "家庭咨询建议连续预约 2 节及以上。");
        rule.put("enabled", true);
        rule.put("minSessions", 2);
        mvc.perform(withToken(put("/api/v1/app/counselor/agreements"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("customRules", List.of(rule)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customRules[0].title").value("家庭咨询需预约 2 节以上"))
                .andExpect(jsonPath("$.data.minSessionsRequired").value(2));
        mvc.perform(withToken(put("/api/v1/app/counselor/agreements"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("customRules", List.of(Map.of("content", "缺主题"))))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));

        // 删除当日可约时间后，用户侧提示暂无可约时间
        mvc.perform(withToken(delete("/api/v1/app/counselor/slots"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("date", "2026-12-28"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deleted").value(2));
        mvc.perform(withToken(get("/api/v1/app/counselors/" + counselorId + "/slots"), viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(false))
                .andExpect(jsonPath("$.data.message").value("暂无可约时间"));
    }

    @Test void presaleSessionEndpointOverHttp() throws Exception {
        mvc.perform(withToken(post("/api/v1/app/counselors/" + counselorId + "/presale-session"), viewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.type").value("PRESALE"))
                .andExpect(jsonPath("$.data.conversationId").isNumber());

        stack.counselors.updateChatSettings(counselorId, false, true);
        mvc.perform(withToken(post("/api/v1/app/counselors/" + counselorId + "/presale-session"), viewerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
    }
}