package com.ruoyi.zhishan.m3;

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
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** M3 L2 HTTP：IM 6 个接口（API-SESSION-01 ~ 06）+ 真实鉴权过滤器 + 错误码映射（TK-022 ~ TK-025）。 */
class ImHttpControllersTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    private ImTestStack s;
    private MockMvc mvc;
    private long user;
    private String userToken;
    private long stranger;
    private String strangerToken;
    private CounselorAccount counselor;
    private String counselorToken;
    private long presaleSession;
    private long servingSession;
    private long endedSession;
    private long pendingSession;

    @BeforeEach void setUp() {
        s = new ImTestStack();
        mvc = s.mvc;
        user = s.newUser("13800000321");
        userToken = s.token(user);
        stranger = s.newUser("13800000322");
        strangerToken = s.token(stranger);
        counselor = s.newCounselor("13900000321", "顾南乔");
        counselorToken = s.counselorToken(counselor);
        presaleSession = s.seedPresale(user, counselor.id());
        endedSession = s.seedOrder(9002L, user, counselor.id(), ImConversationRow.STATUS_ENDED, s.nowLocal().minusMinutes(40), true, "3000", "0");
        pendingSession = s.seedOrder(9003L, user, counselor.id(), ImConversationRow.STATUS_PENDING, null, false, "3000", "0");
        // 服务中会话最后写入（id 最大）：同一时刻 updated_at 并列时按 id DESC 排在最前
        servingSession = s.seedOrder(9001L, user, counselor.id(), ImConversationRow.STATUS_SERVING, s.nowLocal(), false, "3000", "0");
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

    private static Map<String, Object> sendBody(String clientMsgId, String type, Object content) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("clientMsgId", clientMsgId);
        b.put("type", type);
        b.put("content", content);
        return b;
    }

    @Test void protectedEndpointsRequireToken() throws Exception {
        mvc.perform(get("/api/v1/app/sessions"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(post("/api/v1/app/sessions/" + servingSession + "/messages")
                        .contentType(MediaType.APPLICATION_JSON).content(body(sendBody("n-1", "TEXT", "x"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
    }

    @Test void fullImFlowOverHttp_sessionListDetail_sendIdempotent_list_recall_read() throws Exception {
        // 1) 用户发消息（TEXT）
        String sendResp = mvc.perform(withToken(post("/api/v1/app/sessions/" + servingSession + "/messages"), userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(sendBody("h-1", "TEXT", "你好，开始咨询吧"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.seq").value(1))
                .andExpect(jsonPath("$.data.duplicate").value(false))
                .andExpect(jsonPath("$.data.displayText").value("你好，开始咨询吧"))
                .andExpect(jsonPath("$.data.senderRole").value("USER"))
                .andReturn().getResponse().getContentAsString();
        long msgId = ((Number) JsonPath.read(sendResp, "$.data.messageId")).longValue();

        // 2) 同 clientMsgId 重发 → duplicate=true，不新增
        mvc.perform(withToken(post("/api/v1/app/sessions/" + servingSession + "/messages"), userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(sendBody("h-1", "TEXT", "重发"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.duplicate").value(true))
                .andExpect(jsonPath("$.data.seq").value(1))
                .andExpect(jsonPath("$.data.messageId").value(msgId));

        // 3) 咨询师回复（IMAGE）+ Idempotency-Key 兜底（无 clientMsgId）
        Map<String, Object> imgBody = new LinkedHashMap<>();
        imgBody.put("type", "IMAGE");
        imgBody.put("content", Map.of("urls", List.of("https://cdn.example.com/a.png", "https://cdn.example.com/b.png")));
        mvc.perform(withToken(post("/api/v1/app/sessions/" + servingSession + "/messages"), counselorToken)
                        .header("Idempotency-Key", "hdr-2")
                        .contentType(MediaType.APPLICATION_JSON).content(body(imgBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.seq").value(2))
                .andExpect(jsonPath("$.data.senderRole").value("COUNSELOR"))
                .andExpect(jsonPath("$.data.type").value("IMAGE"))
                .andExpect(jsonPath("$.data.displayText").value("[图片]"))
                .andExpect(jsonPath("$.data.clientMsgId").value("hdr-2"));

        // 4) 会话列表：用户侧两个订单会话 + 售前；serving 排在最前（最后发消息）
        mvc.perform(withToken(get("/api/v1/app/sessions"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(4))
                .andExpect(jsonPath("$.data.counts.ORDER").value(3))
                .andExpect(jsonPath("$.data.counts.PRESALE").value(1))
                .andExpect(jsonPath("$.data.unreadTotal").value(1))
                .andExpect(jsonPath("$.data.items[0].sessionId").value(servingSession))
                .andExpect(jsonPath("$.data.items[0].lastMessage.displayText").value("[图片]"))
                .andExpect(jsonPath("$.data.items[0].unread").value(1))
                .andExpect(jsonPath("$.data.items[0].inputEnabled").value(true));
        mvc.perform(withToken(get("/api/v1/app/sessions").param("type", "PRESALE"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].sessionId").value(presaleSession));

        // 5) 会话详情（咨询师视角）
        mvc.perform(withToken(get("/api/v1/app/sessions/" + servingSession), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.viewerRole").value("COUNSELOR"))
                .andExpect(jsonPath("$.data.peer.role").value("USER"))
                .andExpect(jsonPath("$.data.remainingSec").value(3000))
                .andExpect(jsonPath("$.data.recallMinutes").value(2))
                .andExpect(jsonPath("$.data.latestSeq").value(2))
                .andExpect(jsonPath("$.data.totalMessages").value(2));

        // 6) 消息列表：最新 20 条升序
        mvc.perform(withToken(get("/api/v1/app/sessions/" + servingSession + "/messages"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.latestSeq").value(2))
                .andExpect(jsonPath("$.data.items[0].seq").value(1))
                .andExpect(jsonPath("$.data.items[1].seq").value(2))
                .andExpect(jsonPath("$.data.hasMore").value(false));
        // 增量
        mvc.perform(withToken(get("/api/v1/app/sessions/" + servingSession + "/messages").param("seq", "1"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].seq").value(2));

        // 7) 标记已读
        mvc.perform(withToken(post("/api/v1/app/sessions/" + servingSession + "/read"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("lastSeq", 2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lastReadSeq").value(2))
                .andExpect(jsonPath("$.data.unread").value(0));

        // 8) 用户撤回自己的消息
        mvc.perform(withToken(post("/api/v1/app/messages/" + msgId + "/recall"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recalled").value(true))
                .andExpect(jsonPath("$.data.displayText").value("对方撤回了一条消息"))
                .andExpect(jsonPath("$.data.recalledAt").isNotEmpty());
        mvc.perform(withToken(get("/api/v1/app/sessions/" + servingSession + "/messages"), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].recalled").value(true))
                .andExpect(jsonPath("$.data.items[0].content").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].displayText").value("对方撤回了一条消息"));
    }

    @Test void errorMappings_readOnly_outsideService_recallExpired_forbidden() throws Exception {
        // 只读会话发消息 → 409 SESSION_READ_ONLY
        mvc.perform(withToken(post("/api/v1/app/sessions/" + endedSession + "/messages"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(sendBody("e-1", "TEXT", "hi"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SESSION_READ_ONLY"));
        // 订单未开始发消息 → 409 CALL_OUTSIDE_SERVICE
        mvc.perform(withToken(post("/api/v1/app/sessions/" + pendingSession + "/messages"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(sendBody("p-1", "TEXT", "hi"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CALL_OUTSIDE_SERVICE"));
        // 非参与方 → 404（TC-PERM-01）
        mvc.perform(withToken(get("/api/v1/app/sessions/" + servingSession), strangerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(withToken(post("/api/v1/app/sessions/" + servingSession + "/messages"), strangerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(sendBody("s-1", "TEXT", "hi"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        // 参数校验 → 400
        mvc.perform(withToken(post("/api/v1/app/sessions/" + servingSession + "/messages"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("type", "TEXT", "content", "缺 clientMsgId"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        mvc.perform(withToken(post("/api/v1/app/sessions/" + servingSession + "/messages"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(sendBody("bad-1", "TEXT", ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        // 会话不存在 → 400
        mvc.perform(withToken(get("/api/v1/app/sessions/987654"), userToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));

        // 撤回超时 → 409 MESSAGE_RECALL_EXPIRED
        String sendResp = mvc.perform(withToken(post("/api/v1/app/sessions/" + servingSession + "/messages"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(sendBody("exp-1", "TEXT", "这条会过期"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long msgId = ((Number) JsonPath.read(sendResp, "$.data.messageId")).longValue();
        s.m2.s4.clock.advanceSeconds(121);
        mvc.perform(withToken(post("/api/v1/app/messages/" + msgId + "/recall"), userToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MESSAGE_RECALL_EXPIRED"));
        // 咨询师撤用户的消费 → 403
        mvc.perform(withToken(post("/api/v1/app/messages/" + msgId + "/recall"), counselorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
    }

    @Test void presaleDailyLimitMapsTo429RateLimited() throws Exception {
        for (int i = 1; i <= 20; i++) {
            mvc.perform(withToken(post("/api/v1/app/sessions/" + presaleSession + "/messages"), userToken)
                            .contentType(MediaType.APPLICATION_JSON).content(body(sendBody("pl-" + i, "TEXT", "问" + i))))
                    .andExpect(status().isOk());
        }
        mvc.perform(withToken(post("/api/v1/app/sessions/" + presaleSession + "/messages"), userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(sendBody("pl-21", "TEXT", "第21条"))))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("COMMON_RATE_LIMITED"));
        // 咨询师仍可回复
        mvc.perform(withToken(post("/api/v1/app/sessions/" + presaleSession + "/messages"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(sendBody("pl-c1", "TEXT", "您好"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.seq").value(21));
    }
}