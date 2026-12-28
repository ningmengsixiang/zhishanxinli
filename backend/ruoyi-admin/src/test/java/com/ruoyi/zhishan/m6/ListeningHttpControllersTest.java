package com.ruoyi.zhishan.m6;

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

/** M6 L2 HTTP：倾听 5 个接口（API-LISTEN-01~05）+ 真实鉴权过滤器 + 支付/结束/评价复用。 */
class ListeningHttpControllersTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    private M6TestStack s;
    private MockMvc mvc;
    private long user;
    private String userToken;
    private CounselorAccount counselor;
    private String counselorToken;
    private long welfarePkg;
    private long paidPkg;

    @BeforeEach void setUp() {
        s = new M6TestStack();
        mvc = s.mvc;
        user = s.newUser("13800006301");
        userToken = s.token(user);
        counselor = s.newListeningCounselor("13900006301", "苏清和");
        counselorToken = s.counselorToken(counselor);
        welfarePkg = s.seedPackage(counselor.id(), "公益倾听 25 分钟", 0L, 25, true);
        paidPkg = s.seedPackage(counselor.id(), "深度倾诉 25 分钟", 5000L, 25, false);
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

    private Map<String, Object> createReq(long packageId, String mode) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("packageId", packageId);
        m.put("serviceMode", mode);
        return m;
    }

    @Test void catalogEndpoints_returnListAndDetail_withAuthAndValidation() throws Exception {
        mvc.perform(get("/api/v1/app/listening/counselors"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(withToken(get("/api/v1/app/listening/counselors"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(10))
                .andExpect(jsonPath("$.data.sort").value("COMPREHENSIVE"))
                .andExpect(jsonPath("$.data.items[0].counselorId").value(counselor.id()))
                .andExpect(jsonPath("$.data.items[0].name").value("苏清和"))
                .andExpect(jsonPath("$.data.items[0].workStatusLabel").value("在线"))
                .andExpect(jsonPath("$.data.items[0].canInitiate").value(true))
                .andExpect(jsonPath("$.data.items[0].priceCent").value(0))
                .andExpect(jsonPath("$.data.items[0].durationMin").value(25))
                .andExpect(jsonPath("$.data.items[0].specialties[0]").value("情绪压力"));

        mvc.perform(withToken(get("/api/v1/app/listening/counselors")
                        .param("gender", "FEMALE").param("ageRange", "AGE_26_35")
                        .param("specialties", "情绪压力").param("sort", "PRICE_ASC"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));
        mvc.perform(withToken(get("/api/v1/app/listening/counselors").param("cursor", "bad"), userToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"))
                .andExpect(jsonPath("$.msg").value("cursor 不合法"));
        mvc.perform(withToken(get("/api/v1/app/listening/counselors").param("sort", "BAD"), userToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));

        mvc.perform(withToken(get("/api/v1/app/listening/counselors/" + counselor.id()), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.counselorId").value(counselor.id()))
                .andExpect(jsonPath("$.data.packages.length()").value(2))
                .andExpect(jsonPath("$.data.packages[0].priceCent").value(0))
                .andExpect(jsonPath("$.data.packages[0].isWelfare").value(true))
                .andExpect(jsonPath("$.data.packages[1].priceCent").value(5000))
                .andExpect(jsonPath("$.data.certificates[?(@.type == 'LISTENER')].label").value("倾听师"))
                .andExpect(jsonPath("$.data.evaluations.total").value(0));
        mvc.perform(withToken(get("/api/v1/app/listening/counselors/999999"), userToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"))
                .andExpect(jsonPath("$.msg").value("倾诉师不存在"));

        // 忙碌中不可发起，但有明确提示
        s.setWorkStatus(counselor.id(), "BUSY");
        mvc.perform(withToken(get("/api/v1/app/listening/counselors/" + counselor.id()), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canInitiate").value(false))
                .andExpect(jsonPath("$.data.workStatusLabel").value("忙碌中"));
        mvc.perform(withToken(post("/api/v1/app/listening-orders").contentType(MediaType.APPLICATION_JSON)
                        .content(body(createReq(welfarePkg, "TEXT"))), userToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_STATE_CONFLICT"))
                .andExpect(jsonPath("$.msg").value("倾听师忙碌中，请稍后再试或选择其他倾听师"));
    }

    @Test void createOrderHttp_freePaidPaymentCallback_andOrderQueries() throws Exception {
        mvc.perform(post("/api/v1/app/listening-orders").contentType(MediaType.APPLICATION_JSON)
                        .content(body(createReq(welfarePkg, "TEXT"))))
                .andExpect(status().isForbidden());
        mvc.perform(withToken(post("/api/v1/app/listening-orders").contentType(MediaType.APPLICATION_JSON)
                                .content(body(createReq(welfarePkg, "ONSITE"))), userToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));

        // 0 元公益包：直接进入待服务并生成派单
        String freeResp = mvc.perform(withToken(post("/api/v1/app/listening-orders").contentType(MediaType.APPLICATION_JSON)
                        .content(body(createReq(welfarePkg, "TEXT"))), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_SERVE"))
                .andExpect(jsonPath("$.data.statusLabel").value("待服务"))
                .andExpect(jsonPath("$.data.needPay").value(false))
                .andExpect(jsonPath("$.data.dispatch.status").value("WAITING"))
                .andReturn().getResponse().getContentAsString();
        long freeOrderId = ((Number) JsonPath.read(freeResp, "$.data.orderId")).longValue();

        // 付费包：待付款 → 发起支付 → 支付回调 → 待服务 + 派单
        String paidResp = mvc.perform(withToken(post("/api/v1/app/listening-orders").contentType(MediaType.APPLICATION_JSON)
                        .content(body(createReq(paidPkg, "VOICE"))), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_PAY"))
                .andExpect(jsonPath("$.data.needPay").value(true))
                .andExpect(jsonPath("$.data.dispatch").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long paidOrderId = ((Number) JsonPath.read(paidResp, "$.data.orderId")).longValue();
        String payResp = mvc.perform(withToken(post("/api/v1/app/orders/" + paidOrderId + "/pay")
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("channel", "WECHAT"))), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentNo").isString())
                .andReturn().getResponse().getContentAsString();
        String paymentNo = JsonPath.read(payResp, "$.data.paymentNo");
        Map<String, Object> cb = s.callbackBody("WECHAT", paymentNo, "WX-HTTP-LS-001", "SUCCESS", 5000);
        mvc.perform(post("/api/v1/payments/callback/wechat").contentType(MediaType.APPLICATION_JSON).content(body(cb)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.result").value("SUCCESS"));
        assertEquals("PENDING_SERVE", s.m4.im3.m2.orderMapper.findById(paidOrderId).getStatus());

        // 倾听师派单记录：两条等待接单
        mvc.perform(withToken(get("/api/v1/app/counselor/dispatch-records"), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].statusLabel").value("等待接单"))
                .andExpect(jsonPath("$.data.items[0].canAccept").value(true))
                .andExpect(jsonPath("$.data.items[0].orderNo").isString());
        mvc.perform(withToken(get("/api/v1/app/counselor/dispatch-records"), userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(withToken(get("/api/v1/app/counselor/dispatch-records").param("status", "BAD"), counselorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));

        // 我的订单（type=LISTENING）与详情
        mvc.perform(withToken(get("/api/v1/app/orders").param("type", "LISTENING").param("tab", "待服务"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].type").value("LISTENING"))
                .andExpect(jsonPath("$.data.items[0].statusLabel").value("待服务"))
                .andExpect(jsonPath("$.data.items[0].productTitle").value("深度倾诉 25 分钟"));
        mvc.perform(withToken(get("/api/v1/app/orders/" + freeOrderId), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.type").value("LISTENING"))
                .andExpect(jsonPath("$.data.progress.steps[1].label").value("待服务"))
                .andExpect(jsonPath("$.data.progress.steps[2].label").value("服务中"));
    }

    @Test void acceptEndEvaluateReplyHttp_fullListeningLoop() throws Exception {
        long orderId = ((Number) JsonPath.read(mvc.perform(withToken(post("/api/v1/app/listening-orders")
                        .contentType(MediaType.APPLICATION_JSON).content(body(createReq(welfarePkg, "VIDEO"))), userToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.data.orderId")).longValue();
        String records = mvc.perform(withToken(get("/api/v1/app/counselor/dispatch-records").param("status", "等待接单"), counselorToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long dispatchId = ((Number) JsonPath.read(records, "$.data.items[0].dispatchId")).longValue();

        // 他人（普通用户）无权接单
        mvc.perform(withToken(post("/api/v1/app/dispatch/" + dispatchId + "/accept"), userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

        String acceptResp = mvc.perform(withToken(post("/api/v1/app/dispatch/" + dispatchId + "/accept"), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus").value("SERVING"))
                .andExpect(jsonPath("$.data.orderStatusLabel").value("服务中"))
                .andExpect(jsonPath("$.data.dispatchStatus").value("ACCEPTED"))
                .andExpect(jsonPath("$.data.dispatchStatusLabel").value("接单成功"))
                .andExpect(jsonPath("$.data.baseDurationSec").value(1500))
                .andExpect(jsonPath("$.data.canEnterSession").value(true))
                .andReturn().getResponse().getContentAsString();
        long convId = ((Number) JsonPath.read(acceptResp, "$.data.conversationId")).longValue();
        mvc.perform(withToken(post("/api/v1/app/dispatch/" + dispatchId + "/accept"), counselorToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value("该派单已接单"));

        // 在服务中的会话读取（M3/M4 session）可用
        mvc.perform(withToken(get("/api/v1/app/sessions/" + convId), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SERVING"));

        // 用户结束倾听（倾听允许用户侧结束）→ 待评价 → 提交评价 → 咨询师回复 → 已完成
        mvc.perform(withToken(post("/api/v1/app/sessions/" + convId + "/end"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ENDED"))
                .andExpect(jsonPath("$.data.readOnly").value(true))
                .andExpect(jsonPath("$.data.orderStatus").value("PENDING_EVALUATE"));
        Map<String, Object> ev = new LinkedHashMap<>();
        ev.put("rating", 5);
        ev.put("tags", List.of("耐心倾听"));
        ev.put("content", "倾诉完很轻松");
        ev.put("anonymous", false);
        String evResp = mvc.perform(withToken(post("/api/v1/app/orders/" + orderId + "/evaluation")
                        .contentType(MediaType.APPLICATION_JSON).content(body(ev)), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rating").value(5))
                .andReturn().getResponse().getContentAsString();
        long evaluationId = ((Number) JsonPath.read(evResp, "$.data.evaluationId")).longValue();
        mvc.perform(withToken(post("/api/v1/app/evaluations/" + evaluationId + "/reply")
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("content", "谢谢信任"))), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.replyContent").value("谢谢信任"));
        mvc.perform(withToken(get("/api/v1/app/orders/" + orderId), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.statusLabel").value("已完成"));
        mvc.perform(withToken(get("/api/v1/app/counselors/" + counselor.id() + "/evaluations"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.averageRating").value(5.0));
        // 派单记录变为接单成功
        mvc.perform(withToken(get("/api/v1/app/counselor/dispatch-records").param("status", "接单成功"), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].orderStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.data.items[0].canAccept").value(false));
    }

    @Test void acceptAfterDispatchTimeoutHttp_returns409() throws Exception {
        long orderId = ((Number) JsonPath.read(mvc.perform(withToken(post("/api/v1/app/listening-orders")
                        .contentType(MediaType.APPLICATION_JSON).content(body(createReq(welfarePkg, "TEXT"))), userToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.data.orderId")).longValue();
        String records = mvc.perform(withToken(get("/api/v1/app/counselor/dispatch-records"), counselorToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long dispatchId = ((Number) JsonPath.read(records, "$.data.items[0].dispatchId")).longValue();
        s.advanceSeconds(61);
        mvc.perform(withToken(post("/api/v1/app/dispatch/" + dispatchId + "/accept"), counselorToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_STATE_CONFLICT"))
                .andExpect(jsonPath("$.msg").value("派单已超时失败"));
        mvc.perform(withToken(get("/api/v1/app/orders/" + orderId), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELED"));
    }
}