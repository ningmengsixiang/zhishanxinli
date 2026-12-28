package com.ruoyi.zhishan.m4;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.ImMessageRow;
import com.ruoyi.zhishan.serving.CallRecordRow;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M4 L1：RTC 通话服务（TK-026 / TK-027；API-SESSION-07 / 08 / 09；TC-CALL-01 / 02 / 03）。 */
class CallServiceTest {
    private M4TestStack s;
    private long user;
    private CounselorAccount counselor;
    private long sessionId;
    private M4TestStack.Seeded seeded;

    @BeforeEach void setUp() {
        s = new M4TestStack();
        user = s.newUser("13800004001");
        counselor = s.newCounselor("13900004001", "沈知微");
        seeded = s.seedServing(user, counselor, 50);
        sessionId = seeded.sessionId();
    }

    private Map<String, Object> body(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }

    private void expect(String code, org.junit.jupiter.api.function.Executable ex) {
        ApiException e = assertThrows(ApiException.class, ex);
        assertEquals(code, e.errorCode());
    }

    @Test void startCallOutsideServiceWindowRejected() {
        M4TestStack.Seeded p = s.seedConsult(user, counselor, "CONFIRMED", s.nowLocal().plusHours(1), 50, ImConversationRow.STATUS_PENDING);
        expect("CALL_OUTSIDE_SERVICE", () -> s.calls.startCall(user, p.sessionId(), body("callType", "VOICE")));
    }

    @Test void startCallOnEndedReadOnlySessionRejected() {
        M4TestStack.Seeded e = s.seedConsult(user, counselor, "CONFIRMED", s.nowLocal().minusHours(2), 50, ImConversationRow.STATUS_ENDED);
        expect("SESSION_READ_ONLY", () -> s.calls.startCall(user, e.sessionId(), body("callType", "VOICE")));
    }

    @Test void startCallOnPresaleRejected() {
        long presale = s.im3.seedPresale(user, counselor.id());
        expect("AUTH_FORBIDDEN", () -> s.calls.startCall(user, presale, body("callType", "VOICE")));
    }

    @Test void startCallInvalidCallTypeRejected() {
        expect("COMMON_PARAM_INVALID", () -> s.calls.startCall(user, sessionId, body("callType", "AUDIO")));
        expect("COMMON_PARAM_INVALID", () -> s.calls.startCall(user, sessionId, body()));
    }

    @Test void startCallNonParticipantRejected() {
        long stranger = s.newUser("13800004002");
        expect("AUTH_FORBIDDEN", () -> s.calls.startCall(stranger, sessionId, body("callType", "VOICE")));
    }

    @Test void startCallReturnsCallIdAndMockRtcToken() {
        Map<String, Object> out = s.calls.startCall(user, sessionId, body("callType", "VIDEO"));
        assertNotNull(out.get("callId"));
        assertFalse(String.valueOf(out.get("callId")).isBlank());
        String token = String.valueOf(out.get("rtcToken"));
        assertTrue(token.startsWith("mock-rtc-" + out.get("callId") + "-" + user));
        assertEquals("RINGING", out.get("status"));
        assertEquals("VIDEO", out.get("callType"));
        assertEquals("呼叫中", out.get("statusLabel"));
        assertEquals(60, out.get("ringTimeoutSeconds"));
        assertEquals(1, s.servingMapper.calls.size());
    }

    @Test void activeCallUniquenessPerOrder() {
        s.calls.startCall(user, sessionId, body("callType", "VOICE"));
        expect("COMMON_RATE_LIMITED", () -> s.calls.startCall(counselor.userId(), sessionId, body("callType", "VIDEO")));
    }

    @Test void acceptOnlyByCalleeAndHangupComputesBillable() {
        Map<String, Object> call = s.calls.startCall(user, sessionId, body("callType", "VOICE"));
        long callId = Long.parseLong(String.valueOf(call.get("callId")));
        expect("AUTH_FORBIDDEN", () -> s.calls.hangup(user, body("callId", callId, "action", "ACCEPT")));

        s.advanceSeconds(10);
        Map<String, Object> accepted = s.calls.hangup(counselor.userId(), body("callId", callId, "action", "ACCEPT"));
        assertEquals("ACCEPTED", accepted.get("status"));
        assertNotNull(accepted.get("answeredAt"));

        s.advanceSeconds(125);
        Map<String, Object> ended = s.calls.hangup(user, body("callId", callId, "action", "HANGUP"));
        assertEquals("ENDED", ended.get("status"));
        assertEquals("已结束", ended.get("statusLabel"));
        assertEquals(135, ended.get("durationSec"));
        assertEquals(125, ended.get("billableSec"));

        List<ImMessageRow> msgs = s.im3.imMapper.messagesOf(sessionId);
        ImMessageRow last = msgs.get(msgs.size() - 1);
        assertEquals(ImMessageRow.TYPE_CALL_RECORD, last.getType());
        assertEquals(ImMessageRow.ROLE_SYSTEM, last.getSenderRole());
        assertEquals("[通话记录]", com.ruoyi.zhishan.im.ImMessageService.displayText(last));
        assertTrue(last.getContent().contains("\"status\":\"ENDED\""));
        assertTrue(last.getContent().contains("\"billableSec\":125"));
    }

    @Test void rejectByCalleeNotBilled() {
        long callId = Long.parseLong(String.valueOf(s.calls.startCall(user, sessionId, body("callType", "VOICE")).get("callId")));
        s.advanceSeconds(8);
        Map<String, Object> rej = s.calls.hangup(counselor.userId(), body("callId", callId, "action", "REJECT"));
        assertEquals("REJECTED", rej.get("status"));
        assertEquals("对方已拒绝", rej.get("statusLabel"));
        assertEquals("对方已拒绝", rej.get("message"));
        assertEquals(0, rej.get("billableSec"));
        ImMessageRow last = s.im3.imMapper.messagesOf(sessionId).get(0);
        assertEquals(ImMessageRow.TYPE_CALL_RECORD, last.getType());
        assertTrue(last.getContent().contains("\"status\":\"REJECTED\""));
        assertTrue(last.getContent().contains("\"billableSec\":0"));
    }

    @Test void callerCancelByCalleeForbidden() {
        long callId = Long.parseLong(String.valueOf(s.calls.startCall(counselor.userId(), sessionId, body("callType", "VOICE")).get("callId")));
        // 主叫是咨询师时，用户是被叫；被叫不能 CANCEL
        expect("AUTH_FORBIDDEN", () -> s.calls.hangup(user, body("callId", callId, "action", "CANCEL")));
        Map<String, Object> out = s.calls.hangup(counselor.userId(), body("callId", callId, "action", "CANCEL"));
        assertEquals("CANCELED", out.get("status"));
        assertEquals(0, out.get("billableSec"));
    }

    @Test void ringTimeoutMarksMissedNotBilledAndAllowsNewCall() {
        long callId = Long.parseLong(String.valueOf(s.calls.startCall(user, sessionId, body("callType", "VOICE")).get("callId")));
        s.advanceSeconds(59);
        assertEquals(0, s.calls.scanRingTimeouts());
        s.advanceSeconds(1);
        assertEquals(1, s.calls.scanRingTimeouts());
        CallRecordRow row = s.servingMapper.findCall(callId);
        assertEquals("MISSED", row.getStatus());
        assertEquals("0", row.getBillableSec());
        assertEquals("对方无应答", com.ruoyi.zhishan.serving.CallService.view(row).get("statusLabel"));
        ImMessageRow last = s.im3.imMapper.messagesOf(sessionId).get(0);
        assertTrue(last.getContent().contains("\"status\":\"MISSED\""));
        // 第二通可正常发起
        Map<String, Object> second = s.calls.startCall(user, sessionId, body("callType", "VIDEO"));
        assertEquals("RINGING", second.get("status"));
    }

    @Test void acceptAfterRingTimeoutReturnsMissed() {
        long callId = Long.parseLong(String.valueOf(s.calls.startCall(user, sessionId, body("callType", "VOICE")).get("callId")));
        s.advanceSeconds(61);
        Map<String, Object> out = s.calls.hangup(counselor.userId(), body("callId", callId, "action", "ACCEPT"));
        assertEquals("MISSED", out.get("status"));
        assertEquals("对方无应答", out.get("message"));
        assertEquals("0", s.servingMapper.findCall(callId).getBillableSec());
    }

    @Test void hangupInvalidStateAndParams() {
        long callId = Long.parseLong(String.valueOf(s.calls.startCall(user, sessionId, body("callType", "VOICE")).get("callId")));
        expect("COMMON_PARAM_INVALID", () -> s.calls.hangup(counselor.userId(), body("action", "ACCEPT")));
        expect("COMMON_PARAM_INVALID", () -> s.calls.hangup(counselor.userId(), body("callId", callId, "action", "JUMP")));
        expect("COMMON_PARAM_INVALID", () -> s.calls.hangup(counselor.userId(), body("callId", 99999, "action", "ACCEPT")));
        expect("ORDER_STATE_CONFLICT", () -> s.calls.hangup(counselor.userId(), body("callId", callId, "action", "HANGUP")));
        s.calls.hangup(counselor.userId(), body("callId", callId, "action", "ACCEPT"));
        expect("ORDER_STATE_CONFLICT", () -> s.calls.hangup(counselor.userId(), body("callId", callId, "action", "ACCEPT")));
        s.calls.hangup(user, body("callId", callId, "action", "END"));
        expect("ORDER_STATE_CONFLICT", () -> s.calls.hangup(user, body("callId", callId, "action", "HANGUP")));
    }

    @Test void listCallsReturnsItemsTotalAndCursor() {
        for (int i = 0; i < 22; i++) {
            long callId = Long.parseLong(String.valueOf(s.calls.startCall(user, sessionId, body("callType", "VOICE")).get("callId")));
            s.calls.hangup(counselor.userId(), body("callId", callId, "action", "REJECT"));
        }
        Map<String, Object> page1 = s.calls.listCalls(user, sessionId, null);
        assertEquals(22, page1.get("total"));
        @SuppressWarnings("unchecked") List<Map<String, Object>> items = (List<Map<String, Object>>) page1.get("items");
        assertEquals(20, items.size());
        assertNotNull(page1.get("nextCursor"));
        Map<String, Object> page2 = s.calls.listCalls(user, sessionId, String.valueOf(page1.get("nextCursor")));
        @SuppressWarnings("unchecked") List<Map<String, Object>> items2 = (List<Map<String, Object>>) page2.get("items");
        assertEquals(2, items2.size());
        assertNull(page2.get("nextCursor"));
        expect("COMMON_PARAM_INVALID", () -> s.calls.listCalls(user, sessionId, "abc"));
        long stranger = s.newUser("13800004003");
        expect("AUTH_FORBIDDEN", () -> s.calls.listCalls(stranger, sessionId, null));
    }
}