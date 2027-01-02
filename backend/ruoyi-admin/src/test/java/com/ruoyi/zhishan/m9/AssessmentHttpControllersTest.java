package com.ruoyi.zhishan.m9;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.zhishan.assessment.AssessmentDefinitionRow;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** M9 L2 HTTP：API-ASSESS-01 列表详情 / API-ASSESS-02 创建并支付 / API-ASSESS-03 断点提交与报告（鉴权/校验/归属隔离）。 */
class AssessmentHttpControllersTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private M9TestStack s;
    private MockMvc mvc;
    private long user;
    private String token;

    @BeforeEach void setUp() {
        s = new M9TestStack();
        mvc = s.mvc;
        user = s.newUser("13800009101");
        token = s.token(user);
    }

    private MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + token);
    }

    private static String json(Object v) {
        try { return JSON.writeValueAsString(v); } catch (Exception e) { throw new IllegalStateException(e); }
    }

    @Test void assessmentsRequireAuthAndListDetailContract() throws Exception {
        mvc.perform(get("/api/v1/app/assessments")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        AssessmentDefinitionRow d = s.seedAssessment("情绪测评", 990, "PUBLISHED", 2);
        mvc.perform(get("/api/v1/app/assessments/" + d.getId())).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

        mvc.perform(withToken(get("/api/v1/app/assessments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].assessmentId").value(d.getId()))
                .andExpect(jsonPath("$.data.items[0].questionCount").value(2))
                .andExpect(jsonPath("$.data.hasMore").value(false));
        mvc.perform(withToken(get("/api/v1/app/assessments").param("cursor", "bad")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));

        mvc.perform(withToken(get("/api/v1/app/assessments/" + d.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.questions.length()").value(2))
                .andExpect(jsonPath("$.data.questions[0].seq").value(1))
                .andExpect(jsonPath("$.data.questions[0].options[0].key").value("A"))
                .andExpect(jsonPath("$.data.questions[0].options[0].score").doesNotExist())
                .andExpect(jsonPath("$.data.disclaimer").value(org.hamcrest.Matchers.containsString("不替代专业医疗诊断")))
                .andExpect(jsonPath("$.data.myOrder").doesNotExist());
        mvc.perform(withToken(get("/api/v1/app/assessments/99999")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
    }

    @Test void createAssessmentOrderAndPayValidation() throws Exception {
        AssessmentDefinitionRow d = s.seedAssessment("情绪测评", 990, "PUBLISHED", 3);
        mvc.perform(withToken(post("/api/v1/app/assessment-orders"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("assessmentId", d.getId(), "channel", "WECHAT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.statusText").value("未完成"))
                .andExpect(jsonPath("$.data.paid").value(true))
                .andExpect(jsonPath("$.data.amountCent").value(990))
                .andExpect(jsonPath("$.data.orderNo").value(org.hamcrest.Matchers.startsWith("ASM")))
                .andExpect(jsonPath("$.data.progress.currentQuestion").value(1))
                .andExpect(jsonPath("$.data.reused").value(false));

        mvc.perform(withToken(post("/api/v1/app/assessment-orders"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("channel", "WECHAT"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        mvc.perform(withToken(post("/api/v1/app/assessment-orders"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("assessmentId", d.getId(), "channel", "CASH"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
    }

    @Test void submitPartialThenResumeAndCompleteReport() throws Exception {
        AssessmentDefinitionRow d = s.seedAssessment("长测评", 990, "PUBLISHED", 30);
        String created = mvc.perform(withToken(post("/api/v1/app/assessment-orders"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("assessmentId", d.getId(), "channel", "ALIPAY"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long orderId = ((Number) com.jayway.jsonpath.JsonPath.read(created, "$.data.assessmentOrderId")).longValue();

        Map<String, Object> part = new LinkedHashMap<>();
        for (int i = 1; i <= 20; i++) part.put(String.valueOf(i), "A");
        mvc.perform(withToken(post("/api/v1/app/assessment-orders/" + orderId + "/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("answers", part))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.completed").value(false))
                .andExpect(jsonPath("$.data.statusText").value("未完成"))
                .andExpect(jsonPath("$.data.progress.answeredCount").value(20))
                .andExpect(jsonPath("$.data.progress.currentQuestion").value(21));

        mvc.perform(withToken(get("/api/v1/app/assessments/" + d.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.myOrder.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.myOrder.progress.currentQuestion").value(21))
                .andExpect(jsonPath("$.data.myOrder.progress.answers.20").value("A"));

        Map<String, Object> tail = new LinkedHashMap<>();
        for (int i = 21; i <= 30; i++) tail.put(String.valueOf(i), "B");
        mvc.perform(withToken(post("/api/v1/app/assessment-orders/" + orderId + "/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("answers", tail))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.completed").value(true))
                .andExpect(jsonPath("$.data.alreadyCompleted").value(false))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.statusText").value("已完成"))
                .andExpect(jsonPath("$.data.report.totalScore").value(10))
                .andExpect(jsonPath("$.data.report.maxScore").value(90))
                .andExpect(jsonPath("$.data.report.disclaimer").value(org.hamcrest.Matchers.containsString("不替代专业医疗诊断")))
                .andExpect(jsonPath("$.data.report.helpEntry.hotline").value(org.hamcrest.Matchers.containsString("12356")))
                .andExpect(jsonPath("$.data.report.suggestions.length()").value(org.hamcrest.Matchers.greaterThan(0)));

        mvc.perform(withToken(post("/api/v1/app/assessment-orders/" + orderId + "/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("answers", tail))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadyCompleted").value(true));
    }

    @Test void otherUserCannotSeeProgressOrSubmitOrder() throws Exception {
        AssessmentDefinitionRow d = s.seedAssessment("情绪测评", 990, "PUBLISHED", 3);
        String created = mvc.perform(withToken(post("/api/v1/app/assessment-orders"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("assessmentId", d.getId(), "channel", "WECHAT"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long orderId = ((Number) com.jayway.jsonpath.JsonPath.read(created, "$.data.assessmentOrderId")).longValue();
        long other = s.newUser("13800009102");
        String otherToken = s.token(other);

        mvc.perform(get("/api/v1/app/assessments/" + d.getId()).header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.myOrder").doesNotExist());
        mvc.perform(post("/api/v1/app/assessment-orders/" + orderId + "/submit")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("answers", Map.of("1", "A")))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
    }

    @Test void submitValidationRejectsBadPayload() throws Exception {
        AssessmentDefinitionRow d = s.seedAssessment("情绪测评", 990, "PUBLISHED", 3);
        String created = mvc.perform(withToken(post("/api/v1/app/assessment-orders"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("assessmentId", d.getId(), "channel", "WECHAT"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long orderId = ((Number) com.jayway.jsonpath.JsonPath.read(created, "$.data.assessmentOrderId")).longValue();
        mvc.perform(withToken(post("/api/v1/app/assessment-orders/" + orderId + "/submit"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        mvc.perform(withToken(post("/api/v1/app/assessment-orders/" + orderId + "/submit"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("answers", Map.of("1", "X")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
    }
}
