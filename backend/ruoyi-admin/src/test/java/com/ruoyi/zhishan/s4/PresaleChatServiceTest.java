package com.ruoyi.zhishan.s4;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** TK-015：售前私聊（获取/复用会话、聊天设置开关、消息发送与每日条数限制、只读/参与方校验）。 */
class PresaleChatServiceTest {
    private S4TestStack stack;
    private long viewer;
    private long counselorUser;
    private long counselorId;

    @BeforeEach void setUp() {
        stack = new S4TestStack();
        viewer = stack.newUser("13800000031");
        counselorUser = stack.newUser("13800000032");
        counselorId = stack.certifyCounselor(counselorUser, "林知远", "杭州", List.of("情绪压力")).id();
    }

    private static long cid(Map<String, Object> m) { return ((Number) m.get("conversationId")).longValue(); }

    @Test void openSessionCreatesAndReuses() {
        Map<String, Object> first = stack.presale.openSession(viewer, counselorId);
        assertEquals(true, first.get("created"));
        assertEquals("PRESALE", first.get("type"));
        assertEquals("OPEN", first.get("status"));
        assertEquals(false, first.get("readOnly"));
        assertEquals(20, ((Number) first.get("dailyLimit")).intValue());
        assertEquals(20, ((Number) first.get("remainingToday")).intValue());
        long conversationId = cid(first);
        assertTrue(conversationId > 0);

        // 同一用户与同一咨询师复用同一 OPEN 会话，不重复建会话（售前私聊不绑订单、不计时）
        Map<String, Object> second = stack.presale.openSession(viewer, counselorId);
        assertEquals(false, second.get("created"));
        assertEquals(conversationId, cid(second));
        assertEquals(1, stack.presaleMapper.conversations.size());
        var row = stack.presaleMapper.findConversation(conversationId);
        assertEquals(viewer, row.getUserId());
        assertEquals(counselorId, row.getCounselorId());
        assertNull(row.getOrderId());
        assertNotNull(row.getStartedAt());
    }

    @Test void presaleDisabledSelfAndUnknownRejected() {
        // 咨询师聊天设置关闭售前私聊 → AUTH_FORBIDDEN
        stack.counselors.updateChatSettings(counselorId, false, true);
        ApiException off = S4TestStack.expectApiError(() -> stack.presale.openSession(viewer, counselorId));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), off.errorCode());
        assertTrue(off.getMessage().contains("售前私聊"));
        assertTrue(stack.presaleMapper.conversations.isEmpty());

        // 重新开启后可发起
        stack.counselors.updateChatSettings(counselorId, true, true);
        assertTrue(cid(stack.presale.openSession(viewer, counselorId)) > 0);

        // 不能向自己发起
        ApiException self = S4TestStack.expectApiError(() -> stack.presale.openSession(counselorUser, counselorId));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), self.errorCode());
        assertTrue(self.getMessage().contains("自己"));

        // 未知/未认证咨询师 → COMMON_PARAM_INVALID
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.presale.openSession(viewer, 999999L)).errorCode());
        long plain = stack.newUser("13800000033");
        long plainCounselor = stack.counselors.ensureForUser(plain).id();
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.presale.openSession(viewer, plainCounselor)).errorCode());
    }

    @Test void sendMessageSeqRolesAndValidation() {
        long conv = cid(stack.presale.openSession(viewer, counselorId));

        Map<String, Object> userMsg = stack.presale.sendMessage(conv, viewer, "  您好，想了解一下咨询方式  ");
        assertEquals(1, ((Number) userMsg.get("seq")).intValue());
        assertEquals("USER", userMsg.get("senderRole"));
        assertEquals("TEXT", userMsg.get("type"));
        assertEquals("您好，想了解一下咨询方式", userMsg.get("content"));
        assertEquals(19, ((Number) userMsg.get("remainingToday")).intValue());

        Map<String, Object> counselorMsg = stack.presale.sendMessage(conv, counselorUser, "您好，主要是视频咨询，每次 50 分钟。");
        assertEquals(2, ((Number) counselorMsg.get("seq")).intValue());
        assertEquals("COUNSELOR", counselorMsg.get("senderRole"));
        assertFalse(counselorMsg.containsKey("remainingToday"));

        // 非参与方 → AUTH_FORBIDDEN
        long outsider = stack.newUser("13800000034");
        ApiException ex = S4TestStack.expectApiError(() -> stack.presale.sendMessage(conv, outsider, "插话"));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), ex.errorCode());

        // 文本 1–1000 字
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.presale.sendMessage(conv, viewer, "   ")).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.presale.sendMessage(conv, viewer, "字".repeat(1001))).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.presale.sendMessage(999999L, viewer, "你好")).errorCode());

        // 打开会话返回的剩余条数反映当日已发
        Map<String, Object> reopened = stack.presale.openSession(viewer, counselorId);
        assertEquals(19, ((Number) reopened.get("remainingToday")).intValue());
    }

    @Test void dailyMessageLimitResetsNextDay() {
        long conv = cid(stack.presale.openSession(viewer, counselorId));
        for (int i = 1; i <= 20; i++) {
            Map<String, Object> out = stack.presale.sendMessage(conv, viewer, "第 " + i + " 条咨询");
            assertEquals(20 - i, ((Number) out.get("remainingToday")).intValue());
        }
        // 第 21 条 → COMMON_RATE_LIMITED
        ApiException limited = S4TestStack.expectApiError(() -> stack.presale.sendMessage(conv, viewer, "第 21 条"));
        assertEquals(ErrorCode.COMMON_RATE_LIMITED.name(), limited.errorCode());
        assertTrue(limited.getMessage().contains("上限"));
        assertEquals(20, stack.presaleMapper.messages.size());

        // 咨询师回复不受用户条数限制
        Map<String, Object> reply = stack.presale.sendMessage(conv, counselorUser, "收到，我稍后详细回复您。");
        assertEquals(21, ((Number) reply.get("seq")).intValue());
        assertEquals("COUNSELOR", reply.get("senderRole"));

        // 次日（上海时间）额度恢复
        stack.clock.advanceSeconds(24 * 3600);
        Map<String, Object> nextDay = stack.presale.sendMessage(conv, viewer, "第二天再问一个问题");
        assertEquals(19, ((Number) nextDay.get("remainingToday")).intValue());
        assertEquals(22, ((Number) nextDay.get("seq")).intValue());
    }

    @Test void readOnlyOrEndedSessionRejected() {
        long conv = cid(stack.presale.openSession(viewer, counselorId));
        var row = stack.presaleMapper.conversations.get(conv);
        row.setReadOnly(true);
        ApiException ro = S4TestStack.expectApiError(() -> stack.presale.sendMessage(conv, viewer, "还能发吗"));
        assertEquals(ErrorCode.SESSION_READ_ONLY.name(), ro.errorCode());
        ApiException roOpen = S4TestStack.expectApiError(() -> stack.presale.openSession(viewer, counselorId));
        assertEquals(ErrorCode.SESSION_READ_ONLY.name(), roOpen.errorCode());

        row.setReadOnly(false);
        row.setStatus("ENDED");
        assertEquals(ErrorCode.SESSION_READ_ONLY.name(), S4TestStack.expectApiError(() -> stack.presale.sendMessage(conv, counselorUser, "结束")).errorCode());
    }
}