package com.ruoyi.zhishan.m3;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.im.ImConversationRow;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M3 L1：IM 会话查询服务（TK-022 会话列表 / TK-024 未读数 / TK-025 守卫与状态；API-SESSION-01 / 02）。 */
class ImSessionServiceTest {
    private ImTestStack s;
    private long user;
    private CounselorAccount counselor;
    private long presaleSession;
    private long servingSession;

    @BeforeEach void setUp() {
        s = new ImTestStack();
        user = s.newUser("13800000311");
        counselor = s.newCounselor("13900000311", "陆清和");
        presaleSession = s.seedPresale(user, counselor.id());
        servingSession = s.seedOrder(9001L, user, counselor.id(), ImConversationRow.STATUS_SERVING,
                s.nowLocal(), false, "3000", "0");
    }

    private static Map<String, Object> text(String id, String content) {
        return Map.of("clientMsgId", id, "type", "TEXT", "content", content);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> items(Map<String, Object> page) {
        return (List<Map<String, Object>>) page.get("items");
    }

    @Test void listIncludesUserAndCounselorSideSessions_sortedByUpdatedAtDesc_withCounts() {
        // 给售前会话发一条消息，使其 updated_at 晚于订单会话
        s.m2.s4.clock.advanceSeconds(5);
        s.messages.send(counselor.userId(), presaleSession, text("l-1", "您好"), null);

        Map<String, Object> userPage = s.sessions.list(user, null, null);
        assertEquals(2, ((Number) userPage.get("total")).intValue());
        assertEquals(2, items(userPage).size());
        assertEquals(presaleSession, ((Number) items(userPage).get(0).get("sessionId")).longValue());
        assertEquals(servingSession, ((Number) items(userPage).get(1).get("sessionId")).longValue());
        assertEquals("ALL", userPage.get("type"));
        assertEquals(20, ((Number) userPage.get("pageSize")).intValue());
        Map<?, ?> counts = (Map<?, ?>) userPage.get("counts");
        assertEquals(1, ((Number) counts.get("ORDER")).intValue());
        assertEquals(1, ((Number) counts.get("PRESALE")).intValue());

        Map<String, Object> first = items(userPage).get(0);
        assertEquals("PRESALE", first.get("type"));
        assertEquals("售前私聊", first.get("typeLabel"));
        assertEquals(counselor.name(), first.get("title"));
        assertEquals(counselor.name(), ((Map<?, ?>) first.get("peer")).get("name"));
        assertEquals("COUNSELOR", first.get("peerRole"));
        assertEquals("USER", first.get("viewerRole"));
        assertEquals("OPEN", first.get("status"));
        assertEquals("私聊中", first.get("statusLabel"));
        assertEquals(false, first.get("readOnly"));
        assertNull(first.get("remainingSec"));
        assertEquals(1, ((Number) first.get("unread")).intValue());
        assertEquals("您好", ((Map<?, ?>) first.get("lastMessage")).get("displayText"));
        assertEquals(true, first.get("inputEnabled"));
        assertNull(first.get("inputDisabledReason"));

        // 咨询师侧同样能看到这两个会话，且看用户视角的 peer
        Map<String, Object> counselorPage = s.sessions.list(counselor.userId(), null, null);
        assertEquals(2, ((Number) counselorPage.get("total")).intValue());
        Map<String, Object> cFirst = items(counselorPage).get(0);
        assertEquals("COUNSELOR", cFirst.get("viewerRole"));
        assertEquals("USER", cFirst.get("peerRole"));
        assertEquals("用户0311", ((Map<?, ?>) cFirst.get("peer")).get("name"));
        // 咨询师自己发的消息不算未读
        assertEquals(0, ((Number) cFirst.get("unread")).intValue());
    }

    @Test void typeFilterAndUnknownTypeRejected() {
        Map<String, Object> orders = s.sessions.list(user, "order", null);
        assertEquals(1, ((Number) orders.get("total")).intValue());
        assertEquals("ORDER", orders.get("type"));
        assertEquals(servingSession, ((Number) items(orders).get(0).get("sessionId")).longValue());
        Map<String, Object> presale = s.sessions.list(user, "PRESALE", null);
        assertEquals(1, ((Number) presale.get("total")).intValue());
        assertEquals(presaleSession, ((Number) items(presale).get(0).get("sessionId")).longValue());
        assertEquals(2, ((Number) s.sessions.list(user, "all", null).get("total")).intValue());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), assertThrows(ApiException.class, () -> s.sessions.list(user, "UNKNOWN", null)).errorCode());
    }

    @Test void listPaginationPageSize20_nextCursorAndBadCursor() {
        for (int i = 0; i < 23; i++) {
            CounselorAccount c = s.newCounselor("1390000" + String.format("%04d", 400 + i), "咨询师" + i);
            s.seedPresale(user, c.id());
        }
        // 23 + 2 = 25 个会话
        Map<String, Object> p1 = s.sessions.list(user, null, null);
        assertEquals(25, ((Number) p1.get("total")).intValue());
        assertEquals(20, items(p1).size());
        assertEquals("s:20", p1.get("nextCursor"));

        Map<String, Object> p2 = s.sessions.list(user, null, "s:20");
        assertEquals(5, items(p2).size());
        assertNull(p2.get("nextCursor"));

        // 不同页无重复
        long overlap = items(p2).stream().map(m -> ((Number) m.get("sessionId")).longValue())
                .filter(id -> items(p1).stream().anyMatch(x -> ((Number) x.get("sessionId")).longValue() == id)).count();
        assertEquals(0, overlap);

        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), assertThrows(ApiException.class, () -> s.sessions.list(user, null, "m:1")).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), assertThrows(ApiException.class, () -> s.sessions.list(user, null, "s:-1")).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), assertThrows(ApiException.class, () -> s.sessions.list(user, null, "s:abc")).errorCode());
    }

    @Test void unreadTotalAggregatesAndDropsAfterMarkRead() {
        s.messages.send(counselor.userId(), servingSession, text("u-1", "c1"), null);
        s.messages.send(counselor.userId(), servingSession, text("u-2", "c2"), null);
        s.messages.send(user, servingSession, text("u-3", "u1"), null);
        s.messages.send(user, presaleSession, text("u-4", "u2"), null);
        s.messages.send(counselor.userId(), presaleSession, text("u-5", "c3"), null);

        Map<String, Object> before = s.sessions.list(user, null, null);
        assertEquals(3, ((Number) before.get("unreadTotal")).intValue()); // 2 (serving) + 1 (presale)

        s.messages.markRead(user, servingSession, 3);
        Map<String, Object> after = s.sessions.list(user, null, null);
        assertEquals(1, ((Number) after.get("unreadTotal")).intValue());
        Map<String, Object> servingItem = items(after).stream()
                .filter(m -> ((Number) m.get("sessionId")).longValue() == servingSession).findFirst().orElseThrow();
        assertEquals(0, ((Number) servingItem.get("unread")).intValue());
        assertEquals(3, ((Number) servingItem.get("lastReadSeq")).intValue());

        // 咨询师侧 unreadTotal：serving 用户发了 1 条 + presale 用户发了 1 条 = 2
        assertEquals(2, ((Number) s.sessions.list(counselor.userId(), null, null).get("unreadTotal")).intValue());
    }

    @Test void detailOrderServing_remainingSecCountsDownWithExtraTime() {
        // base 3000s，已过 600s → 2400
        s.m2.s4.clock.advanceSeconds(600);
        Map<String, Object> d = s.sessions.detail(user, servingSession);
        assertEquals(servingSession, ((Number) d.get("sessionId")).longValue());
        assertEquals("ORDER", d.get("type"));
        assertEquals("订单会话", d.get("typeLabel"));
        assertEquals("SERVING", d.get("status"));
        assertEquals("服务中", d.get("statusLabel"));
        assertEquals(false, d.get("readOnly"));
        assertEquals(2400, ((Number) d.get("remainingSec")).intValue());
        assertEquals(true, d.get("inputEnabled"));
        assertNull(d.get("inputDisabledReason"));
        assertEquals(2, ((Number) d.get("recallMinutes")).intValue());
        assertEquals("USER", d.get("viewerRole"));
        assertEquals(counselor.name(), ((Map<?, ?>) d.get("peer")).get("name"));
        assertEquals(0, ((Number) d.get("unread")).intValue());
        assertTrue(((Number) d.get("latestSeq")).intValue() >= 0);

        // 加时 900s → 2400 + 900
        s.conv(servingSession).setExtraDurationSec("900");
        assertEquals(3300, ((Number) s.sessions.detail(user, servingSession).get("remainingSec")).intValue());

        // 超过总时长 → 钳制到 0，不出现负数
        s.m2.s4.clock.advanceSeconds(4000);
        assertEquals(0, ((Number) s.sessions.detail(user, servingSession).get("remainingSec")).intValue());
    }

    @Test void remainingSecFallsBackToOrderSnapshotDurationWhenBaseMissing() {
        long orderId = s.realOrder(user, counselor.id(), "TEXT", 50);
        long sid = s.seedOrder(orderId, user, counselor.id(), ImConversationRow.STATUS_SERVING, s.nowLocal(), false, null, null);
        s.m2.s4.clock.advanceSeconds(120);
        Map<String, Object> d = s.sessions.detail(user, sid);
        assertEquals(50 * 60 - 120, ((Number) d.get("remainingSec")).intValue());
        Map<?, ?> order = (Map<?, ?>) d.get("order");
        assertNotNull(order);
        assertEquals(orderId, ((Number) order.get("orderId")).longValue());
        assertNotNull(order.get("orderNo"));
        assertEquals("图文咨询", order.get("productTitle"));
        assertEquals(50, ((Number) order.get("durationMin")).intValue());
        assertEquals("TEXT", order.get("serviceMode"));
        assertEquals("图文", order.get("serviceModeLabel"));
        assertNotNull(order.get("statusLabel"));
    }

    @Test void detailPendingNotStartedInputDisabled_endedReadOnlyZeroRemaining() {
        long pending = s.seedOrder(9002L, user, counselor.id(), ImConversationRow.STATUS_PENDING, null, false, "3000", "0");
        Map<String, Object> pd = s.sessions.detail(user, pending);
        assertNull(pd.get("remainingSec"));
        assertEquals(false, pd.get("inputEnabled"));
        assertEquals("服务尚未开始", pd.get("inputDisabledReason"));
        assertEquals("待服务", pd.get("statusLabel"));

        long ended = s.seedOrder(9003L, user, counselor.id(), ImConversationRow.STATUS_ENDED, s.nowLocal().minusMinutes(10), true, "3000", "0");
        Map<String, Object> ed = s.sessions.detail(user, ended);
        assertEquals(0, ((Number) ed.get("remainingSec")).intValue());
        assertEquals(true, ed.get("readOnly"));
        assertEquals(false, ed.get("inputEnabled"));
        assertEquals("会话已结束，仅可查看", ed.get("inputDisabledReason"));
        assertEquals("已结束", ed.get("statusLabel"));
    }

    @Test void detailForbiddenForNonParticipant_andInvalidForMissingSession() {
        long stranger = s.newUser("13800000312");
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), assertThrows(ApiException.class, () -> s.sessions.detail(stranger, servingSession)).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), assertThrows(ApiException.class, () -> s.sessions.detail(user, 123456L)).errorCode());
        // 另一个咨询师的会话不归当前咨询师
        CounselorAccount other = s.newCounselor("13900000312", "另一位");
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), assertThrows(ApiException.class, () -> s.sessions.detail(other.userId(), servingSession)).errorCode());
    }

    @Test void detailShowsLastMessageSummaryAndRecallHint() {
        Map<String, Object> sent = s.messages.send(counselor.userId(), servingSession, text("lm-1", "最后一条"), null);
        s.messages.recall(counselor.userId(), ((Number) sent.get("messageId")).longValue());
        Map<String, Object> d = s.sessions.detail(user, servingSession);
        Map<?, ?> last = (Map<?, ?>) d.get("lastMessage");
        assertNotNull(last);
        assertEquals(true, last.get("recalled"));
        assertEquals("对方撤回了一条消息", last.get("displayText"));
        assertEquals("COUNSELOR", last.get("senderRole"));
    }
}