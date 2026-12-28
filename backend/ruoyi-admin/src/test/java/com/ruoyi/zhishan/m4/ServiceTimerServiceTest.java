package com.ruoyi.zhishan.m4;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.ImMessageRow;
import com.ruoyi.zhishan.order.NotificationRow;
import com.ruoyi.zhishan.order.OrderAppointmentRow;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.serving.ServiceTimerService;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M4 L1：服务计时器（TK-028 / TK-030；TC-SES-01 / TC-TIM-01；SDD §7 serviceStartJob / serviceExpireJob / remainingNotifyJob）。 */
class ServiceTimerServiceTest {
    private M4TestStack s;
    private long user;
    private CounselorAccount counselor;

    @BeforeEach void setUp() {
        s = new M4TestStack();
        user = s.newUser("13800004101");
        counselor = s.newCounselor("13900004101", "周砚秋");
    }

    @Test void scanServiceStartStartsDueAppointmentAndTimer() {
        LocalDateTime startAt = s.nowLocal().minusMinutes(1);
        M4TestStack.Seeded x = s.seedConsult(user, counselor, "CONFIRMED", startAt, 50, ImConversationRow.STATUS_PENDING);
        assertEquals(1, s.timer.scanServiceStart());

        ImConversationRow c = s.conv(x.sessionId());
        assertEquals(ImConversationRow.STATUS_SERVING, c.getStatus());
        assertEquals(startAt, c.getStartedAt());
        assertEquals("3000", c.getBaseDurationSec());
        assertEquals("0", c.getExtraDurationSec());
        OrderAppointmentRow a = s.im3.m2.orderMapper.findAppointment(x.appointmentId());
        assertEquals("SERVING", a.getStatus());
        OrderRow o = s.order(x.orderId());
        assertEquals("PENDING_CONSULT", o.getStatus());
        assertEquals("PENDING_SERVE", o.getSubStatus());

        List<ImMessageRow> msgs = s.im3.imMapper.messagesOf(x.sessionId());
        assertEquals(1, msgs.size());
        assertEquals(ImMessageRow.TYPE_SYSTEM_TIP, msgs.get(0).getType());
        assertEquals(ImMessageRow.ROLE_SYSTEM, msgs.get(0).getSenderRole());
        assertTrue(msgs.get(0).getContent().contains("服务已开始"));
        assertTrue(msgs.get(0).getContent().contains("50 分钟"));
        assertFalse(s.im3.m2.orderMapper.logsOf("APPOINTMENT").isEmpty());
        assertFalse(s.im3.m2.orderMapper.logsOf("CONVERSATION").isEmpty());
        // 幂等：再次扫描不重复开始
        assertEquals(0, s.timer.scanServiceStart());
        assertEquals(1, s.im3.imMapper.messagesOf(x.sessionId()).size());
    }

    @Test void scanServiceStartIgnoresNotDueOrUnconfirmed() {
        s.seedConsult(user, counselor, "CONFIRMED", s.nowLocal().plusMinutes(5), 50, ImConversationRow.STATUS_PENDING);
        s.seedConsult(user, counselor, "PENDING_CONFIRM", s.nowLocal().minusMinutes(5), 50, ImConversationRow.STATUS_PENDING);
        assertEquals(0, s.timer.scanServiceStart());
    }

    @Test void lazyRefreshStartsDueConversation() {
        LocalDateTime startAt = s.nowLocal().minusSeconds(30);
        M4TestStack.Seeded x = s.seedConsult(user, counselor, "CONFIRMED", startAt, 60, ImConversationRow.STATUS_PENDING);
        ImConversationRow c = s.im3.imMapper.findConversation(x.sessionId());
        s.timer.refresh(c);
        assertEquals(ImConversationRow.STATUS_SERVING, c.getStatus());
        assertEquals("3600", c.getBaseDurationSec());
    }

    @Test void remainingSecondsAndFiveMinuteReminderOnce() {
        M4TestStack.Seeded x = s.seedServing(user, counselor, 50); // 3000s
        s.advanceSeconds(2699); // 剩余 301s
        assertEquals(0, s.timer.scanRemainingNotify());
        s.advanceSeconds(1); // 剩余 300s
        ImConversationRow c = s.conv(x.sessionId());
        assertEquals(300, s.timer.remainingSec(c, s.nowLocal()));
        assertEquals(1, s.timer.scanRemainingNotify());
        List<ImMessageRow> msgs = s.im3.imMapper.messagesOf(x.sessionId());
        assertEquals(1, msgs.size());
        assertEquals(ImMessageRow.TYPE_SYSTEM_TIP, msgs.get(0).getType());
        assertTrue(msgs.get(0).getContent().startsWith("剩余 5 分钟"));
        assertTrue(c.getRemainingNotified());
        // 会话级防重：再次扫描不重复提醒
        s.advanceSeconds(5);
        assertEquals(0, s.timer.scanRemainingNotify());
        assertEquals(1, s.im3.imMapper.messagesOf(x.sessionId()).size());
    }

    @Test void scanServiceExpireEndsServiceOrderAndConversation() {
        M4TestStack.Seeded x = s.seedServing(user, counselor, 50); // 3000s + grace 5
        s.advanceSeconds(3004);
        assertEquals(0, s.timer.scanServiceExpire());
        assertEquals(ImConversationRow.STATUS_SERVING, s.conv(x.sessionId()).getStatus());

        s.advanceSeconds(1); // 到期 + 宽限 5s
        assertEquals(0, s.timer.remainingSec(s.conv(x.sessionId()), s.nowLocal()));
        assertEquals(1, s.timer.scanServiceExpire());

        ImConversationRow c = s.conv(x.sessionId());
        assertEquals(ImConversationRow.STATUS_ENDED, c.getStatus());
        assertTrue(c.getReadOnly());
        assertEquals("TIME_EXHAUSTED", c.getEndReason());
        assertNotNull(c.getEndedAt());

        OrderRow o = s.order(x.orderId());
        assertEquals("PENDING_EVALUATE", o.getStatus());
        assertEquals("1", o.getUsedCount());
        assertEquals("DONE", s.im3.m2.orderMapper.findAppointment(x.appointmentId()).getStatus());

        List<ImMessageRow> msgs = s.im3.imMapper.messagesOf(x.sessionId());
        ImMessageRow last = msgs.get(msgs.size() - 1);
        assertEquals(ImMessageRow.TYPE_SYSTEM_TIP, last.getType());
        assertEquals("服务时间已到，会话已转为只读", last.getContent());

        List<NotificationRow> notes = s.im3.m2.orderMapper.notifications;
        assertEquals(1, notes.size());
        assertEquals(user, notes.get(0).getUserId());
        assertEquals("SERVICE_ENDED", notes.get(0).getType());
        assertEquals("CONSULT_ORDER", notes.get(0).getRefType());
        assertTrue(notes.get(0).getBody().contains("评价"));

        assertFalse(s.im3.m2.orderMapper.logsOf("CONSULT_ORDER").isEmpty());
        assertFalse(s.im3.m2.orderMapper.logsOf("CONVERSATION").isEmpty());
        assertFalse(s.im3.m2.orderMapper.logsOf("APPOINTMENT").isEmpty());
        // 幂等：再次扫描不重复处理
        assertEquals(0, s.timer.scanServiceExpire());
        assertEquals(1, s.im3.m2.orderMapper.notifications.size());
    }

    @Test void lazyRefreshExpiresOverdueConversation() {
        M4TestStack.Seeded x = s.seedServing(user, counselor, 25); // 1500s
        s.advanceSeconds(1506);
        ImConversationRow c = s.im3.imMapper.findConversation(x.sessionId());
        s.timer.refresh(c);
        assertEquals(ImConversationRow.STATUS_ENDED, c.getStatus());
        assertEquals("TIME_EXHAUSTED", c.getEndReason());
        assertEquals("PENDING_EVALUATE", s.order(x.orderId()).getStatus());
    }

    @Test void serviceExpireClosesActiveCallAndCancelsPendingExtra() {
        M4TestStack.Seeded x = s.seedServing(user, counselor, 25);
        Map<String, Object> call = s.calls.startCall(user, x.sessionId(), body("callType", "VOICE"));
        long callId = Long.parseLong(String.valueOf(call.get("callId")));
        s.calls.hangup(counselor.userId(), body("callId", callId, "action", "ACCEPT"));
        s.advanceSeconds(30);
        // 发起一笔加时但无人响应（直接走 request 后到期，模拟 PENDING 被结束取消）
        Map<String, Object> extra = s.extraTime.request(user, x.sessionId(), body("minutes", 15));
        assertEquals("PENDING", extra.get("status"));

        s.advanceSeconds(1500 - 30 + 5); // 服务到期 + 宽限
        assertEquals(1, s.timer.scanServiceExpire());
        assertEquals("CANCELED", s.servingMapper.findExtra(Long.parseLong(String.valueOf(extra.get("requestId")))).getStatus());
        assertEquals("ENDED", s.servingMapper.findCall(callId).getStatus());
        assertEquals(1505, Integer.parseInt(s.servingMapper.findCall(callId).getBillableSec()));
        List<ImMessageRow> msgs = s.im3.imMapper.messagesOf(x.sessionId());
        assertTrue(msgs.stream().anyMatch(m -> ImMessageRow.TYPE_CALL_RECORD.equals(m.getType())
                && m.getContent().contains("\"billableSec\":1505")));
    }

    @Test void startUsesSnapshotDurationAndLegacyStartedReason() {
        M4TestStack.Seeded x = s.seedConsult(user, counselor, "CONFIRMED", s.nowLocal().minusMinutes(5), 60, ImConversationRow.STATUS_PENDING);
        assertEquals(1, s.timer.scanServiceStart());
        ImConversationRow c = s.conv(x.sessionId());
        assertEquals("3600", c.getBaseDurationSec());
        assertEquals(ImConversationRow.STATUS_SERVING, c.getStatus());
        // 加时后再算到期：base 3600 + extra 900
        s.advanceSeconds(3601);
        ImConversationRow serving = s.conv(x.sessionId());
        s.servingMapper.updateExtraDuration(serving.getId(), "900", s.nowLocal());
        assertEquals(599, s.timer.remainingSec(s.conv(x.sessionId()), s.nowLocal()));
        assertEquals(0, s.timer.scanServiceExpire());
    }

    private static Map<String, Object> body(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }
}