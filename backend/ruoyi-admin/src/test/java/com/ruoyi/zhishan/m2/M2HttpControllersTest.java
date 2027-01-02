package com.ruoyi.zhishan.m2;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.schedule.ScheduleSlotRow;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** M2 L2 HTTP：订单 8 个接口 + 支付回调公开入口 + 鉴权过滤器（TK-016 ~ TK-021）。 */
class M2HttpControllersTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final LocalDateTime SLOT1 = LocalDateTime.of(2026, 12, 29, 10, 0);

    private M2TestStack stack;
    private MockMvc mvc;
    private long user;
    private String userToken;
    private long otherUser;
    private String otherToken;
    private CounselorAccount counselor;
    private String counselorToken;
    private long productId;
    private long slotId;

    @BeforeEach void setUp() {
        stack = new M2TestStack();
        mvc = stack.mvc;
        user = stack.newUser("13800000401");
        userToken = stack.token(user);
        otherUser = stack.newUser("13800000402");
        otherToken = stack.token(otherUser);
        counselor = stack.newCounselor("13900000401", "林知远");
        counselorToken = stack.counselorToken(counselor);
        productId = stack.onSaleProduct(counselor.id(), "50分钟视频心理咨询", "VIDEO", 30000, 50);
        slotId = stack.seedSlot(counselor.id(), SLOT1, 50).getId();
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

    private long createViaHttp(String bearer, String idemKey) throws Exception {
        Map<String, Object> reqBody = M2TestStack.createBody(productId, "VIDEO", 1, slotId);
        MockHttpServletRequestBuilder req = withToken(post("/api/v1/app/consult-orders"), bearer)
                .contentType(MediaType.APPLICATION_JSON).content(body(reqBody));
        if (idemKey != null) req.header("Idempotency-Key", idemKey);
        String resp = mvc.perform(req)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING_PAY"))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resp, "$.data.orderId")).longValue();
    }

    @Test void protectedEndpointsWithoutTokenReturn403_andCallbackRouteIsPublic() throws Exception {
        mvc.perform(get("/api/v1/app/orders"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(post("/api/v1/app/consult-orders").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        // 回调入口无 token 可达（公开路径）：空报文 → 400 COMMON_PARAM_INVALID 而不是 403
        mvc.perform(post("/api/v1/payments/callback/wechat").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
    }

    @Test void orderLifecycleOverHttp_createPayCallbackConfirmListDetailCancel() throws Exception {
        // 建单（带 Idempotency-Key）；重复提交 → 409 ORDER_IDEMPOTENT_REPLAY
        long orderId = createViaHttp(userToken, "http-idem-001");
        Map<String, Object> reqBody = M2TestStack.createBody(productId, "VIDEO", 1, slotId);
        mvc.perform(withToken(post("/api/v1/app/consult-orders"), userToken).header("Idempotency-Key", "http-idem-001")
                        .contentType(MediaType.APPLICATION_JSON).content(body(reqBody)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_IDEMPOTENT_REPLAY"));

        // 发起支付（渠道小写宽松）
        String payResp = mvc.perform(withToken(post("/api/v1/app/orders/" + orderId + "/pay"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("channel", "wechat"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.channel").value("WECHAT"))
                .andExpect(jsonPath("$.data.amountCent").value(30000))
                .andReturn().getResponse().getContentAsString();
        String paymentNo = JsonPath.read(payResp, "$.data.paymentNo");
        Object payParams = JsonPath.read(payResp, "$.data.payParams");
        assertTrue(String.valueOf(payParams).contains("wechat://pay"));

        // 未支付前：列表待付款 1、详情可支付
        mvc.perform(withToken(get("/api/v1/app/orders").param("tab", "PENDING_PAY"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].orderId").value(orderId));
        mvc.perform(withToken(get("/api/v1/app/orders/" + orderId), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.permissions.canPay").value(true))
                .andExpect(jsonPath("$.data.progress.steps.length()").value(5));
        // 他人查看 → 404（TC-PERM-01：越权统一 404 不泄露对象存在）
        mvc.perform(withToken(get("/api/v1/app/orders/" + orderId), otherToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

        // 支付回调（无 token 公开入口）→ 待确认
        Map<String, Object> cb = stack.callbackBody("WECHAT", paymentNo, "WX-HTTP-001", "SUCCESS", 30000);
        mvc.perform(post("/api/v1/payments/callback/wechat").contentType(MediaType.APPLICATION_JSON).content(body(cb)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.result").value("SUCCESS"));
        // 重复回调 → 幂等应答成功
        mvc.perform(post("/api/v1/payments/callback/wechat").contentType(MediaType.APPLICATION_JSON).content(body(cb)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.duplicate").value(true));
        // 回调验签失败 → 401 PAYMENT_VERIFY_FAILED
        Map<String, Object> bad = new LinkedHashMap<>(cb);
        bad.put("channelTradeNo", "WX-HTTP-BAD");
        bad.put("sign", "bad-sign");
        mvc.perform(post("/api/v1/payments/callback/wechat").contentType(MediaType.APPLICATION_JSON).content(body(bad)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("PAYMENT_VERIFY_FAILED"));

        // 咨询师待确认列表 + 确认接单
        mvc.perform(withToken(get("/api/v1/app/orders").param("role", "COUNSELOR").param("tab", "PENDING_CONFIRM"), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].userNickname").value("用户0401"))
                .andExpect(jsonPath("$.data.subCounts.PENDING_CONFIRM").value(1));
        mvc.perform(withToken(post("/api/v1/app/consult-orders/" + orderId + "/confirm"), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_CONSULT"))
                .andExpect(jsonPath("$.data.subStatus").value("PENDING_SERVE"))
                .andExpect(jsonPath("$.data.conversationId").isNumber());
        // 用户待咨询列表（中文 tab 别名）
        mvc.perform(withToken(get("/api/v1/app/orders").param("tab", "待咨询"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.subCounts.PENDING_SERVE").value(1));
        // 详情：会话入口可用
        mvc.perform(withToken(get("/api/v1/app/orders/" + orderId), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.conversation.readOnly").value(false))
                .andExpect(jsonPath("$.data.permissions.canEnterSession").value(true));

        // 用户自助取消（距开始 48h > 24h）→ 已取消 + 全额退款
        mvc.perform(withToken(post("/api/v1/app/orders/" + orderId + "/cancel"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("reason", "行程有变"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELED"))
                .andExpect(jsonPath("$.data.refundStatus").value("REFUNDED"))
                .andExpect(jsonPath("$.data.conversationReadOnly").value(true));
        // 取消后再取消 → 409
        mvc.perform(withToken(post("/api/v1/app/orders/" + orderId + "/cancel"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("reason", "再次取消"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_STATE_CONFLICT"));

        // 列表已取消 tab 有 1 单
        mvc.perform(withToken(get("/api/v1/app/orders").param("tab", "CANCELED"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test void rejectAndAddAppointmentOverHttp() throws Exception {
        long orderId = createViaHttp(userToken, null);
        String payResp = mvc.perform(withToken(post("/api/v1/app/orders/" + orderId + "/pay"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("channel", "WECHAT"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String paymentNo = JsonPath.read(payResp, "$.data.paymentNo");
        mvc.perform(post("/api/v1/payments/callback/wechat").contentType(MediaType.APPLICATION_JSON)
                        .content(body(stack.callbackBody("WECHAT", paymentNo, "WX-HTTP-REJ", "SUCCESS", 30000))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.result").value("SUCCESS"));

        // 用户不能拒单 → 403
        mvc.perform(withToken(post("/api/v1/app/consult-orders/" + orderId + "/reject"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("reasonCode", "R1", "reason", "不想要了"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        // 拒单缺原因 → 400 COMMON_PARAM_INVALID
        mvc.perform(withToken(post("/api/v1/app/consult-orders/" + orderId + "/reject"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("reasonCode", "R1"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        // 拒单成功 → 已取消 + 全额退款
        mvc.perform(withToken(post("/api/v1/app/consult-orders/" + orderId + "/reject"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("reasonCode", "SCHEDULE_CONFLICT", "reason", "临时有急诊"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELED"))
                .andExpect(jsonPath("$.data.refundStatus").value("REFUNDED"))
                .andExpect(jsonPath("$.data.refund.refundNo").exists());
        assertEquals(ScheduleSlotRow.AVAILABLE, stack.s4.scheduleMapper.findById(slotId).getStatus());

        // 追加预约：2 次订单 → 确认后追加第二个时段
        long slot2 = stack.seedSlot(counselor.id(), SLOT1.plusDays(1), 50).getId();
        long multi = stack.createOrder(user, productId, "VIDEO", 2, slot2);
        String payNo2 = (String) stack.payments.payParams(user, multi, "WECHAT").get("paymentNo");
        stack.payments.callback("WECHAT", stack.callbackBody("WECHAT", payNo2, "WX-HTTP-MULTI", "SUCCESS", 60000));
        mvc.perform(withToken(post("/api/v1/app/consult-orders/" + multi + "/confirm"), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_CONSULT"));
        long slot3 = stack.seedSlot(counselor.id(), SLOT1.plusDays(2), 50).getId();
        mvc.perform(withToken(post("/api/v1/app/consult-orders/" + multi + "/appointments"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("slotId", slot3))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.seq").value(2))
                .andExpect(jsonPath("$.data.appointment.status").value("CONFIRMED"));
        // 次数已用完 → 409 ORDER_STATE_CONFLICT；未确认的待付款订单追加预约同样冲突
        mvc.perform(withToken(post("/api/v1/app/consult-orders/" + multi + "/appointments"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("slotId", 999999))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_STATE_CONFLICT"));
        // 他人不能给该订单追加预约 → 404（TC-PERM-01）
        mvc.perform(withToken(post("/api/v1/app/consult-orders/" + multi + "/appointments"), otherToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("slotId", slot2))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
    }
}