package com.ruoyi.zhishan.s3;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

/** S3 L2 HTTP：账号（API-USER-01/02）与咨询师（API-COUNSELOR-06/07/08/12/13/14）真实控制器 + 鉴权过滤器。 */
class S3HttpControllersTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private S3TestStack stack;
    private MockMvc mvc;
    private long userId;
    private String token;

    @BeforeEach void setUp() {
        stack = new S3TestStack();
        mvc = stack.mvc;
        userId = stack.newUser("13800001234");
        token = stack.token(userId);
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

    @Test void protectedEndpointsWithoutTokenReturn403() throws Exception {
        mvc.perform(get("/api/v1/app/users/me"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(get("/api/v1/app/counselor/workbench"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(get("/api/v1/app/users/me").header("Authorization", "Bearer invalid.token"))
                .andExpect(status().isForbidden());
    }

    @Test void usersMeGetPatchAndCancelFlow() throws Exception {
        mvc.perform(withToken(get("/api/v1/app/users/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.nickname").value("用户1234"))
                .andExpect(jsonPath("$.data.phoneMasked").value("138****1234"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.traceId").isString());

        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("nickname", "猛爷");
        patch.put("gender", "MALE");
        patch.put("ageRange", "AGE_26_35");
        patch.put("city", "济宁");
        mvc.perform(withToken(patch("/api/v1/app/users/me"), token)
                        .contentType(MediaType.APPLICATION_JSON).content(body(patch)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("猛爷"))
                .andExpect(jsonPath("$.data.gender").value("MALE"))
                .andExpect(jsonPath("$.data.city").value("济宁"));

        mvc.perform(withToken(patch("/api/v1/app/users/me"), token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));

        // TC-005：存在未完成订单 → 400 且提示文案
        stack.unfinishedOrders.unfinished = 1;
        mvc.perform(withToken(post("/api/v1/app/users/me/cancel"), token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"confirm\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("存在未完成订单，暂不能注销"));

        // TC-006：无未完成订单 + 二次确认 → 200，随后旧 token 失效
        stack.unfinishedOrders.unfinished = 0;
        mvc.perform(withToken(post("/api/v1/app/users/me/cancel"), token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"confirm\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canceled").value(true))
                .andExpect(jsonPath("$.data.status").value("CANCELED"));
        mvc.perform(withToken(get("/api/v1/app/users/me"), token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
    }

    @Test void certificationHttpFlow() throws Exception {
        mvc.perform(withToken(get("/api/v1/app/counselor/certifications"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.certifications.length()").value(6))
                .andExpect(jsonPath("$.data.certifications[0].type").value("REAL_NAME"))
                .andExpect(jsonPath("$.data.certifications[0].status").value("NONE"))
                .andExpect(jsonPath("$.data.summary.canReceiveDispatch").value(false));

        Map<String, Object> req = new LinkedHashMap<>();
        req.put("type", "REAL_NAME");
        req.put("payload", CounselorCertificationServiceTest.realNamePayload());
        mvc.perform(withToken(post("/api/v1/app/counselor/certifications"), token)
                        .contentType(MediaType.APPLICATION_JSON).content(body(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.label").value("实名认证"))
                .andExpect(jsonPath("$.data.payload.idNumber").doesNotExist())
                .andExpect(jsonPath("$.data.summary.pendingCount").value(1));

        mvc.perform(withToken(get("/api/v1/app/counselor/certifications?type=REAL_NAME"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.certifications.length()").value(1))
                .andExpect(jsonPath("$.data.certifications[0].status").value("PENDING"));

        Map<String, Object> bad = new LinkedHashMap<>();
        bad.put("type", "NOPE");
        bad.put("payload", Map.of("x", "y"));
        mvc.perform(withToken(post("/api/v1/app/counselor/certifications"), token)
                        .contentType(MediaType.APPLICATION_JSON).content(body(bad)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        mvc.perform(withToken(get("/api/v1/app/counselor/certifications?type=NOPE"), token))
                .andExpect(status().isBadRequest());
    }

    @Test void profileHttpFlow() throws Exception {
        Map<String, Object> specialty = new LinkedHashMap<>();
        specialty.put("category", "SPECIALTY");
        specialty.put("payload", Map.of("specialties", List.of("焦虑", "抑郁")));
        mvc.perform(withToken(patch("/api/v1/app/counselor/profile"), token)
                        .contentType(MediaType.APPLICATION_JSON).content(body(specialty)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.item.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.completeness").value(10));

        mvc.perform(withToken(get("/api/v1/app/counselor/profile?category=SPECIALTY"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sections.SPECIALTY.items.length()").value(1))
                .andExpect(jsonPath("$.data.sections.QUALIFICATION").doesNotExist())
                .andExpect(jsonPath("$.data.my.entries.length()").value(5))
                .andExpect(jsonPath("$.data.dataCards.length()").value(4));

        mvc.perform(withToken(get("/api/v1/app/counselor/profile?category=BAD"), token))
                .andExpect(status().isBadRequest());
    }

    @Test void albumsHttpFlowWithOwnership() throws Exception {
        Map<String, Object> add = new LinkedHashMap<>();
        add.put("imageUrl", "https://cdn.example.com/1.jpg");
        add.put("title", "咨询室");
        mvc.perform(withToken(post("/api/v1/app/counselor/albums"), token)
                        .contentType(MediaType.APPLICATION_JSON).content(body(add)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].isCover").value(true));

        Map<String, Object> batch = new LinkedHashMap<>();
        batch.put("items", List.of(Map.of("imageUrl", "https://cdn.example.com/2.jpg"),
                Map.of("imageUrl", "https://cdn.example.com/3.jpg")));
        mvc.perform(withToken(post("/api/v1/app/counselor/albums"), token)
                        .contentType(MediaType.APPLICATION_JSON).content(body(batch)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.cover.id").value(1));

        Map<String, Object> setCover = new LinkedHashMap<>();
        setCover.put("action", "setCover");
        setCover.put("id", 2);
        mvc.perform(withToken(post("/api/v1/app/counselor/albums"), token)
                        .contentType(MediaType.APPLICATION_JSON).content(body(setCover)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cover.id").value(2));

        // 其他用户不能改封面 → 403
        long other = stack.newUser("13900001111");
        String otherToken = stack.token(other);
        mvc.perform(withToken(post("/api/v1/app/counselor/albums"), otherToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("action", "setCover", "id", 1))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

        // DELETE：body ids 批量删除，封面（2）被删 → 自动回退
        mvc.perform(withToken(delete("/api/v1/app/counselor/albums"), token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ids\":[2]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.cover.id").value(1));

        // DELETE：query ids=1 → 剩余 1 张，封面回退到 3
        mvc.perform(withToken(delete("/api/v1/app/counselor/albums?ids=1"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.cover.id").value(3));
    }

    @Test void workbenchHttpFlow() throws Exception {
        mvc.perform(withToken(get("/api/v1/app/counselor/workbench"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.greeting").value("Hi, 咨询师"))
                .andExpect(jsonPath("$.data.switches.switchConsult").value(false))
                .andExpect(jsonPath("$.data.entries.length()").value(0))
                .andExpect(jsonPath("$.data.metrics.length()").value(3))
                .andExpect(jsonPath("$.data.commonFunctions.length()").value(7))
                .andExpect(jsonPath("$.data.chatSettings.messageNotify").value(true));

        Map<String, Object> on = new LinkedHashMap<>();
        on.put("workStatus", "ONLINE");
        on.put("switchConsult", true);
        on.put("switchListen", true);
        on.put("switchDispatch", true);
        mvc.perform(withToken(patch("/api/v1/app/counselor/work-status"), token)
                        .contentType(MediaType.APPLICATION_JSON).content(body(on)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.workStatus").value("ONLINE"))
                .andExpect(jsonPath("$.data.switches.switchListen").value(true))
                .andExpect(jsonPath("$.data.entries[6].key").value("LISTENING_ORDERS"))
                .andExpect(jsonPath("$.data.accepting.consult").value(false));

        mvc.perform(withToken(patch("/api/v1/app/counselor/work-status"), token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"switchListen\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.switches.switchListen").value(false))
                .andExpect(jsonPath("$.data.entries.length()").value(6))
                .andExpect(jsonPath("$.data.accepting.listen").value(false));

        mvc.perform(withToken(patch("/api/v1/app/counselor/work-status"), token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"switchListen\":\"not-bool\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("switchListen 需为布尔值"));

        mvc.perform(withToken(patch("/api/v1/app/counselor/chat-settings"), token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"messageNotify\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.chatSettings.messageNotify").value(false))
                .andExpect(jsonPath("$.data.chatSettings.presaleEnabled").value(false));
    }
}