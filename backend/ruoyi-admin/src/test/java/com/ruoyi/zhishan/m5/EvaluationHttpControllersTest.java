package com.ruoyi.zhishan.m5;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** M5 L2 HTTP：评价提交 / 咨询师回复 / 评价列表 3 个接口（API-ORDER-11~13）+ 真实鉴权过滤器。 */
class EvaluationHttpControllersTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    private M5TestStack s;
    private MockMvc mvc;
    private long user;
    private String userToken;
    private CounselorAccount counselor;
    private String counselorToken;
    private long orderId;

    @BeforeEach void setUp() {
        s = new M5TestStack();
        mvc = s.mvc;
        user = s.newUser("13800005601");
        userToken = s.token(user);
        counselor = s.newCounselor("13900005601", "陆知夏");
        counselorToken = s.counselorToken(counselor);
        orderId = s.seedPendingEvaluate(user, counselor);
    }

    private static String body(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder b, String token) {
        return token == null ? b : b.header("Authorization", "Bearer " + token);
    }

    private static Map<String, Object> eval(Object rating, Object tags, Object content, Object anonymous) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rating", rating);
        m.put("tags", tags);
        m.put("content", content);
        m.put("anonymous", anonymous);
        return m;
    }

    @Test void protectedEndpointsRequireToken() throws Exception {
        mvc.perform(post("/api/v1/app/orders/" + orderId + "/evaluation")
                        .contentType(MediaType.APPLICATION_JSON).content(body(eval(5, List.of(), "好", false))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(post("/api/v1/app/evaluations/1/reply")
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("content", "感谢"))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/app/counselors/" + counselor.id() + "/evaluations"))
                .andExpect(status().isForbidden());
    }

    @Test void submitAndDuplicateOverHttp() throws Exception {
        String resp = mvc.perform(withToken(post("/api/v1/app/orders/" + orderId + "/evaluation"), userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(eval(5, List.of("专业耐心", "很有帮助"), "咨询后情绪稳定很多", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.rating").value(5))
                .andExpect(jsonPath("$.data.tags[0]").value("专业耐心"))
                .andExpect(jsonPath("$.data.content").value("咨询后情绪稳定很多"))
                .andExpect(jsonPath("$.data.anonymous").value(false))
                .andReturn().getResponse().getContentAsString();
        assertEquals("COMPLETED", s.m4.im3.m2.orderMapper.findById(orderId).getStatus());
        assertNotNull(JsonPath.read(resp, "$.data.evaluationId"));

        mvc.perform(withToken(post("/api/v1/app/orders/" + orderId + "/evaluation"), userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(eval(4, List.of(), "再评一次", false))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_STATE_CONFLICT"))
                .andExpect(jsonPath("$.msg").value("该订单已评价"));
    }

    @Test void submitValidationErrorOverHttp() throws Exception {
        mvc.perform(withToken(post("/api/v1/app/orders/" + orderId + "/evaluation"), userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(eval(6, List.of(), "内容", false))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"))
                .andExpect(jsonPath("$.msg").value("评分需为 1-5 的整数"));
        assertEquals("PENDING_EVALUATE", s.m4.im3.m2.orderMapper.findById(orderId).getStatus());
    }

    @Test void replyFlowOverHttp() throws Exception {
        String resp = mvc.perform(withToken(post("/api/v1/app/orders/" + orderId + "/evaluation"), userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(eval(5, List.of("专业耐心"), "谢谢温老师", true))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long evalId = ((Number) JsonPath.read(resp, "$.data.evaluationId")).longValue();

        mvc.perform(withToken(post("/api/v1/app/evaluations/" + evalId + "/reply"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("content", "用户不能回复"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

        mvc.perform(withToken(post("/api/v1/app/evaluations/" + evalId + "/reply"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("content", "感谢您的认可，期待再次为您服务"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.replyContent").value("感谢您的认可，期待再次为您服务"))
                .andExpect(jsonPath("$.data.repliedAt").isNotEmpty())
                .andExpect(jsonPath("$.data.userName").value("匿名用户"));

        mvc.perform(withToken(post("/api/v1/app/evaluations/" + evalId + "/reply"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("content", "再次回复"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_STATE_CONFLICT"))
                .andExpect(jsonPath("$.msg").value("该评价已回复"));
    }

    @Test void listOverHttp() throws Exception {
        long secondOrder = s.seedPendingEvaluate(user, counselor);
        mvc.perform(withToken(post("/api/v1/app/orders/" + orderId + "/evaluation"), userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(eval(5, List.of("专业耐心"), "很好", false))))
                .andExpect(status().isOk());
        mvc.perform(withToken(post("/api/v1/app/orders/" + secondOrder + "/evaluation"), userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(eval(3, List.of("一般"), "还可以", true))))
                .andExpect(status().isOk());

        mvc.perform(withToken(get("/api/v1/app/counselors/" + counselor.id() + "/evaluations"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.averageRating").value(4.0))
                .andExpect(jsonPath("$.data.counts.ALL").value(2))
                .andExpect(jsonPath("$.data.counts.GOOD").value(1))
                .andExpect(jsonPath("$.data.counts.MEDIUM").value(1))
                .andExpect(jsonPath("$.data.counts.BAD").value(0))
                .andExpect(jsonPath("$.data.pageSize").value(10))
                .andExpect(jsonPath("$.data.nextCursor").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].rating").value(3))
                .andExpect(jsonPath("$.data.items[0].userName").value("匿名用户"))
                .andExpect(jsonPath("$.data.items[1].anonymous").value(false));

        mvc.perform(withToken(get("/api/v1/app/counselors/" + counselor.id() + "/evaluations?cursor=x:1"), userToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"))
                .andExpect(jsonPath("$.msg").value("cursor 不合法"));
    }
}