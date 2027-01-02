package com.ruoyi.zhishan.m4;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.ImMessageRow;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M4 L1：加时服务（TK-029；API-SESSION-10 / 11；TC-EXT-01 / TC-EXT-02）。 */
class ExtraTimeServiceTest {
    private M4TestStack s;
    private long user;
    private CounselorAccount counselor;
    private M4TestStack.Seeded seeded;

    @BeforeEach void setUp() {
        s = new M4TestStack();
        user = s.newUser("13800004201");
        counselor = s.newCounselor("13900004201", "叶疏桐");
        seeded = s.seedServing(user, counselor, 50);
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

    @Test void requestCreatesPendingWithAmountAndExpiry() {
        Map<String, Object> out = s.extraTime.request(user, seeded.sessionId(), body("minutes", 15));
        assertNotNull(out.get("requestId"));
        assertEquals(15, out.get("minutes"));
        assertEquals(1500L, out.get("amountCent"));
        assertEquals("PENDING", out.get("status"));
        assertNotNull(out.get("expiresAt"));
        List<ImMessageRow> msgs = s.im3.imMapper.messagesOf(seeded.sessionId());
        assertEquals(1, msgs.size());
        assertEquals(ImMessageRow.TYPE_SYSTEM_TIP, msgs.get(0).getType());
        assertTrue(msgs.get(0).getContent().contains("加时"));
        assertTrue(msgs.get(0).getContent().contains("15 分钟"));
    }

    @Test void request30MinutesChargesDouble() {
        Map<String, Object> out = s.extraTime.request(counselor.userId(), seeded.sessionId(), body("minutes", 30));
        assertEquals(30, out.get("minutes"));
        assertEquals(3000L, out.get("amountCent"));
    }

    @Test void requestValidatesMinutesAndServiceState() {
        expect("COMMON_PARAM_INVALID", () -> s.extraTime.request(user, seeded.sessionId(), body("minutes", 20)));
        expect("COMMON_PARAM_INVALID", () -> s.extraTime.request(user, seeded.sessionId(), body()));
        M4TestStack.Seeded pending = s.seedConsult(user, counselor, "CONFIRMED", s.nowLocal().plusHours(1), 50, ImConversationRow.STATUS_PENDING);
        expect("CALL_OUTSIDE_SERVICE", () -> s.extraTime.request(user, pending.sessionId(), body("minutes", 15)));
        M4TestStack.Seeded ended = s.seedConsult(user, counselor, "CONFIRMED", s.nowLocal().minusHours(2), 50, ImConversationRow.STATUS_ENDED);
        expect("SESSION_READ_ONLY", () -> s.extraTime.request(user, ended.sessionId(), body("minutes", 15)));
        long stranger = s.newUser("13800004202");
        expect("AUTH_FORBIDDEN", () -> s.extraTime.request(stranger, seeded.sessionId(), body("minutes", 15)));
        long presale = s.im3.seedPresale(user, counselor.id());
        expect("COMMON_PARAM_INVALID", () -> s.extraTime.request(user, presale, body("minutes", 15)));
    }

    @Test void duplicatePendingRequestConflict() {
        s.extraTime.request(user, seeded.sessionId(), body("minutes", 15));
        expect("EXTRA_TIME_STATE_CONFLICT", () -> s.extraTime.request(counselor.userId(), seeded.sessionId(), body("minutes", 30)));
    }

    @Test void acceptExtendsDurationAndRecordsFee() {
        Map<String, Object> req = s.extraTime.request(user, seeded.sessionId(), body("minutes", 15));
        long requestId = Long.parseLong(String.valueOf(req.get("requestId")));
        // 发起人不能响应自己的申请
        expect("AUTH_FORBIDDEN", () -> s.extraTime.respond(user, requestId, body("accept", true)));
        Map<String, Object> out = s.extraTime.respond(counselor.userId(), requestId, body("accept", true));
        assertEquals("ACCEPTED", out.get("status"));
        assertEquals(1500L, out.get("amountCent"));
        assertNotNull(out.get("respondedAt"));
        ImConversationRow c = s.conv(seeded.sessionId());
        assertEquals("900", c.getExtraDurationSec());
        assertEquals(50 * 60 + 900, out.get("remainingSec"));
        List<ImMessageRow> msgs = s.im3.imMapper.messagesOf(seeded.sessionId());
        ImMessageRow last = msgs.get(msgs.size() - 1);
        assertEquals(ImMessageRow.TYPE_SYSTEM_TIP, last.getType());
        assertTrue(last.getContent().contains("加时成功"));
        assertTrue(last.getContent().contains("15 分钟"));
        // 已处理的申请再次响应冲突
        expect("EXTRA_TIME_STATE_CONFLICT", () -> s.extraTime.respond(counselor.userId(), requestId, body("accept", false)));
    }

    @Test void rejectKeepsOriginalDuration() {
        long requestId = Long.parseLong(String.valueOf(s.extraTime.request(user, seeded.sessionId(), body("minutes", 30)).get("requestId")));
        Map<String, Object> out = s.extraTime.respond(counselor.userId(), requestId, body("accept", false));
        assertEquals("REJECTED", out.get("status"));
        assertEquals("0", s.conv(seeded.sessionId()).getExtraDurationSec());
        List<ImMessageRow> msgs = s.im3.imMapper.messagesOf(seeded.sessionId());
        assertTrue(msgs.get(msgs.size() - 1).getContent().contains("拒绝加时"));
    }

    @Test void respondValidatesAcceptFlagAndParticipant() {
        long requestId = Long.parseLong(String.valueOf(s.extraTime.request(user, seeded.sessionId(), body("minutes", 15)).get("requestId")));
        expect("COMMON_PARAM_INVALID", () -> s.extraTime.respond(counselor.userId(), requestId, body()));
        expect("COMMON_PARAM_INVALID", () -> s.extraTime.respond(counselor.userId(), 99999, body("accept", true)));
        long stranger = s.newUser("13800004203");
        expect("AUTH_FORBIDDEN", () -> s.extraTime.respond(stranger, requestId, body("accept", true)));
    }

    @Test void timeoutScanExpiresPending() {
        long requestId = Long.parseLong(String.valueOf(s.extraTime.request(user, seeded.sessionId(), body("minutes", 15)).get("requestId")));
        s.advanceSeconds(119);
        assertEquals(0, s.extraTime.scanTimeouts());
        s.advanceSeconds(1); // 120s 到期
        assertEquals(1, s.extraTime.scanTimeouts());
        assertEquals("EXPIRED", s.servingMapper.findExtra(requestId).getStatus());
        List<ImMessageRow> msgs = s.im3.imMapper.messagesOf(seeded.sessionId());
        assertTrue(msgs.get(msgs.size() - 1).getContent().contains("超时"));
        assertEquals(0, s.extraTime.scanTimeouts());
        // 超时后再次响应 → 冲突
        expect("EXTRA_TIME_STATE_CONFLICT", () -> s.extraTime.respond(counselor.userId(), requestId, body("accept", true)));
        // 过期后再发起新申请：旧 PENDING 自动置 EXPIRED，新申请成功
        Map<String, Object> again = s.extraTime.request(user, seeded.sessionId(), body("minutes", 30));
        assertEquals("PENDING", again.get("status"));
    }

    @Test void respondWhenSessionEndedConflict() {
        long requestId = Long.parseLong(String.valueOf(s.extraTime.request(user, seeded.sessionId(), body("minutes", 15)).get("requestId")));
        // 会话到期自动结束
        s.advanceSeconds(3006);
        s.timer.scanServiceExpire();
        expect("EXTRA_TIME_STATE_CONFLICT", () -> s.extraTime.respond(counselor.userId(), requestId, body("accept", true)));
    }
}