package com.ruoyi.zhishan.m4;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.im.ImConversationRow;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** M4 L2 HTTP：通话 / 加时 / 结束服务 / 咨询记录 8 个接口（API-SESSION-07 ~ 12、API-ORDER-09 / 10）+ 真实鉴权过滤器。 */
class ServingHttpControllersTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    private M4TestStack s;
    private MockMvc mvc;
    private long user;
    private String userToken;
    private long stranger;
    private String strangerToken;
    private CounselorAccount counselor;
    private String counselorToken;
    private M4TestStack.Seeded serving;

    @BeforeEach void setUp() {
        s = new M4TestStack();
        mvc = s.mvc;
        user = s.newUser("13800004401");
        userToken = s.token(user);
        stranger = s.newUser("13800004402");
        strangerToken = s.token(stranger);
        counselor = s.newCounselor("13900004401", "陆知夏");
        counselorToken = s.counselorToken(counselor);
        serving = s.seedServing(user, counselor, 50);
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

    private static Map<String, Object> kv(Object... pairs) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) m.put(String.valueOf(pairs[i]), pairs[i + 1]);
        return m;
    }

    @Test void protectedEndpointsRequireToken() throws Exception {
        mvc.perform(post("/api/v1/app/sessions/" + serving.sessionId() + "/calls")
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("callType", "VOICE"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(post("/api/v1/app/hangup").contentType(MediaType.APPLICATION_JSON).content(body(kv("callId", "1", "action", "ACCEPT"))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/app/orders/" + serving.orderId() + "/records"))
                .andExpect(status().isForbidden());
    }

    @Test void callFlowOverHttp_startAcceptHangup_list() throws Exception {
        String startResp = mvc.perform(withToken(post("/api/v1/app/sessions/" + serving.sessionId() + "/calls"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("callType", "VOICE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("RINGING"))
                .andExpect(jsonPath("$.data.callType").value("VOICE"))
                .andExpect(jsonPath("$.data.ringTimeoutSeconds").value(60))
                .andReturn().getResponse().getContentAsString();
        String callId = JsonPath.read(startResp, "$.data.callId");
        String rtcToken = JsonPath.read(startResp, "$.data.rtcToken");
        assertTrue(rtcToken.startsWith("mock-rtc-" + callId + "-" + user));

        // 同订单再发起 → 429 COMPONENT_RATE_LIMITED
        mvc.perform(withToken(post("/api/v1/app/sessions/" + serving.sessionId() + "/calls"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("callType", "VIDEO"))))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("COMMON_RATE_LIMITED"));

        // 主叫自己接听 → 403
        mvc.perform(withToken(post("/api/v1/app/hangup"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("callId", callId, "action", "ACCEPT"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

        // 被叫接听 → ACCEPTED
        mvc.perform(withToken(post("/api/v1/app/hangup"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("callId", callId, "action", "ACCEPT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"));

        // 挂断 → ENDED + billableSec
        mvc.perform(withToken(post("/api/v1/app/hangup"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("callId", callId, "action", "HANGUP"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ENDED"))
                .andExpect(jsonPath("$.data.statusLabel").value("已结束"));

        // 通话记录
        mvc.perform(withToken(get("/api/v1/app/sessions/" + serving.sessionId() + "/calls"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].callId").value(callId))
                .andExpect(jsonPath("$.data.items[0].status").value("ENDED"));

        // 会话消息里写入 CALL_RECORD
        mvc.perform(withToken(get("/api/v1/app/sessions/" + serving.sessionId() + "/messages"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].type").value("CALL_RECORD"))
                .andExpect(jsonPath("$.data.items[0].displayText").value("[通话记录]"));
    }

    @Test void rejectCallOverHttpReturnsRejectedLabel() throws Exception {
        String startResp = mvc.perform(withToken(post("/api/v1/app/sessions/" + serving.sessionId() + "/calls"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("callType", "VIDEO"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String callId = JsonPath.read(startResp, "$.data.callId");
        mvc.perform(withToken(post("/api/v1/app/hangup"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("callId", callId, "action", "REJECT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.statusLabel").value("对方已拒绝"))
                .andExpect(jsonPath("$.data.billableSec").value(0));
    }

    @Test void callOutsideServiceHttp409() throws Exception {
        M4TestStack.Seeded pending = s.seedConsult(user, counselor, "CONFIRMED", s.nowLocal().plusHours(1), 50, ImConversationRow.STATUS_PENDING);
        mvc.perform(withToken(post("/api/v1/app/sessions/" + pending.sessionId() + "/calls"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("callType", "VOICE"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CALL_OUTSIDE_SERVICE"));
        mvc.perform(withToken(post("/api/v1/app/sessions/" + pending.sessionId() + "/calls"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("callType", "BAD"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CALL_OUTSIDE_SERVICE"));
    }

    @Test void extraTimeFlowOverHttp() throws Exception {
        String reqResp = mvc.perform(withToken(post("/api/v1/app/sessions/" + serving.sessionId() + "/extra-time"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("minutes", 15))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.minutes").value(15))
                .andExpect(jsonPath("$.data.amountCent").value(1500))
                .andReturn().getResponse().getContentAsString();
        long requestId = ((Number) JsonPath.read(reqResp, "$.data.requestId")).longValue();

        mvc.perform(withToken(post("/api/v1/app/sessions/" + serving.sessionId() + "/extra-time"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("minutes", 30))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EXTRA_TIME_STATE_CONFLICT"));

        mvc.perform(withToken(post("/api/v1/app/extra-time/" + requestId + "/respond"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("accept", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.data.remainingSec").value(3900));

        // 会话详情剩余时长已顺延
        mvc.perform(withToken(get("/api/v1/app/sessions/" + serving.sessionId()), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.remainingSec").value(3900));

        mvc.perform(withToken(post("/api/v1/app/sessions/" + serving.sessionId() + "/extra-time"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("minutes", 20))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
    }

    @Test void endServiceAndRecordsOverHttp() throws Exception {
        // 用户不能结束咨询订单
        mvc.perform(withToken(post("/api/v1/app/sessions/" + serving.sessionId() + "/end"), userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

        // 咨询师提交咨询记录（带全部必填字段）
        Map<String, Object> payload = kv("clientName", "李四", "gender", "女", "age", 30, "occupation", "教师",
                "maritalStatus", "已婚", "familyBackground", "家庭支持良好", "problemDesc", "亲子沟通困扰", "summary", "完成沟通演练");
        String recResp = mvc.perform(withToken(post("/api/v1/app/consult-orders/" + serving.orderId() + "/records"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(kv("payload", payload))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus").value("PENDING_EVALUATE"))
                .andExpect(jsonPath("$.data.evaluationAvailable").value(true))
                .andReturn().getResponse().getContentAsString();
        Object recordId = JsonPath.read(recResp, "$.data.recordId");
        assertNotNull(recordId);

        // 会话已转为只读：结束服务接口返回 SESSION_READ_ONLY；发消息也被拒
        mvc.perform(withToken(post("/api/v1/app/sessions/" + serving.sessionId() + "/end"), counselorToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SESSION_READ_ONLY"));

        // 用户查看咨询记录
        mvc.perform(withToken(get("/api/v1/app/orders/" + serving.orderId() + "/records"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].payload.clientName").value("李四"))
                .andExpect(jsonPath("$.data.items[0].payload.summary").value("完成沟通演练"));

        // 非订单双方不能查看 → 404（TC-PERM-01）
        mvc.perform(withToken(get("/api/v1/app/orders/" + serving.orderId() + "/records"), strangerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
    }

    @Test void listeningEndByUserAndCounselorOverHttp() throws Exception {
        M4TestStack.Seeded listening = s.seedListeningServing(user, counselor, 25);
        mvc.perform(withToken(post("/api/v1/app/sessions/" + listening.sessionId() + "/end"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.endReason").value("USER_ENDED"))
                .andExpect(jsonPath("$.data.orderStatus").value("PENDING_EVALUATE"));
    }
}