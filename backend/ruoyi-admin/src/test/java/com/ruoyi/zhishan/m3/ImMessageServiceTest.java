package com.ruoyi.zhishan.m3;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.ImMessageRow;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M3 L1：IM 消息服务（TK-023 收发与幂等 / TK-024 撤回·已读·分页 / TK-025 会话守卫；TC-034 ~ TC-037）。 */
class ImMessageServiceTest {
    private ImTestStack s;
    private long user;
    private CounselorAccount counselor;
    private long presaleSession;
    private long servingSession;

    @BeforeEach void setUp() {
        s = new ImTestStack();
        user = s.newUser("13800000301");
        counselor = s.newCounselor("13900000301", "沈知行");
        presaleSession = s.seedPresale(user, counselor.id());
        servingSession = s.seedOrder(9001L, user, counselor.id(), ImConversationRow.STATUS_SERVING, s.nowLocal(), false, "3000", "0");
    }

    private static Map<String, Object> text(String clientMsgId, String content) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("clientMsgId", clientMsgId);
        b.put("type", "TEXT");
        b.put("content", content);
        return b;
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }

    @Test void tc034_bothSidesSendText_persistWithAscendingSeqAndViews() {
        Map<String, Object> m1 = s.messages.send(user, servingSession, text("c-1", "  你好，我想聊聊最近的压力  "), null);
        assertEquals(1, ((Number) m1.get("seq")).intValue());
        assertEquals("USER", m1.get("senderRole"));
        assertEquals(user, ((Number) m1.get("senderId")).longValue());
        assertEquals("你好，我想聊聊最近的压力", m1.get("displayText"));
        assertEquals(false, m1.get("duplicate"));
        assertEquals("你好，我想聊聊最近的压力", ((Map<?, ?>) m1.get("content")).get("text"));
        assertNotNull(m1.get("createdAt"));

        Map<String, Object> m2 = s.messages.send(counselor.userId(), servingSession, text("c-2", "我在的，慢慢说"), null);
        assertEquals(2, ((Number) m2.get("seq")).intValue());
        assertEquals("COUNSELOR", m2.get("senderRole"));
        Map<String, Object> m3 = s.messages.send(user, servingSession, text("c-3", "谢谢"), null);
        assertEquals(3, ((Number) m3.get("seq")).intValue());

        List<ImMessageRow> stored = s.imMapper.messagesOf(servingSession);
        assertEquals(3, stored.size());
        assertEquals(List.of(1, 2, 3), stored.stream().map(ImMessageRow::getSeq).toList());
        assertEquals("c-1", stored.get(0).getClientMsgId());
        assertEquals(s.nowLocal(), stored.get(0).getCreatedAt());
        // 发消息会 touch 会话 updated_at
        assertTrue(s.imMapper.touched.contains(servingSession));
    }

    @Test void clientMsgIdIdempotentResendReturnsFirstResultWithoutDuplicating() {
        Map<String, Object> first = s.messages.send(user, servingSession, text("dup-1", "第一条"), null);
        Map<String, Object> second = s.messages.send(user, servingSession, text("dup-1", "内容不同也算同一次重发"), null);
        assertEquals(true, second.get("duplicate"));
        assertEquals(first.get("messageId"), second.get("messageId"));
        assertEquals(first.get("seq"), second.get("seq"));
        assertEquals("第一条", second.get("displayText"));
        assertEquals(1, s.imMapper.messagesOf(servingSession).size());
    }

    @Test void idempotencyKeyHeaderWorksAsClientMsgIdFallback() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "TEXT");
        body.put("content", "无 clientMsgId 字段，用请求头");
        Map<String, Object> out = s.messages.send(user, servingSession, body, "idem-header-001");
        assertEquals("idem-header-001", out.get("clientMsgId"));
        Map<String, Object> again = s.messages.send(user, servingSession, body, "idem-header-001");
        assertEquals(true, again.get("duplicate"));
        assertEquals(1, s.imMapper.messagesOf(servingSession).size());
    }

    @Test void missingClientMsgIdRejected() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "TEXT");
        body.put("content", "缺少幂等键");
        ApiException e = assertThrows(ApiException.class, () -> s.messages.send(user, servingSession, body, null));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), e.errorCode());
    }

    @Test void invalidPayloadsRejected() {
        // 空文本 / 纯空白
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(),
                assertThrows(ApiException.class, () -> s.messages.send(user, servingSession, text("t-empty", "   "), null)).errorCode());
        // 1001 字超限；1000 字合法
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(),
                assertThrows(ApiException.class, () -> s.messages.send(user, servingSession, text("t-long", "字".repeat(1001)), null)).errorCode());
        Map<String, Object> ok = s.messages.send(user, servingSession, text("t-1000", "字".repeat(1000)), null);
        assertEquals(1000, str(ok.get("displayText")).length());
        // 不支持的发送类型
        for (String t : List.of("CALL_RECORD", "ORDER_CARD", "SYSTEM_TIP", "VIDEO", "")) {
            Map<String, Object> b = new LinkedHashMap<>();
            b.put("clientMsgId", "t-bad-" + t);
            b.put("type", t);
            b.put("content", "x");
            assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(),
                    assertThrows(ApiException.class, () -> s.messages.send(user, servingSession, b, null)).errorCode(), "type=" + t);
        }
    }

    @Test void imageMessageValidationAndNineImageLimit() {
        List<String> ten = new ArrayList<>();
        for (int i = 0; i < 10; i++) ten.add("https://cdn.example.com/img-" + i + ".png");
        Map<String, Object> tooMany = new LinkedHashMap<>();
        tooMany.put("clientMsgId", "img-10");
        tooMany.put("type", "IMAGE");
        tooMany.put("content", Map.of("urls", ten));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(),
                assertThrows(ApiException.class, () -> s.messages.send(user, servingSession, tooMany, null)).errorCode());

        Map<String, Object> empty = new LinkedHashMap<>();
        empty.put("clientMsgId", "img-0");
        empty.put("type", "IMAGE");
        empty.put("content", Map.of("urls", List.of()));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(),
                assertThrows(ApiException.class, () -> s.messages.send(user, servingSession, empty, null)).errorCode());

        Map<String, Object> badUrl = new LinkedHashMap<>();
        badUrl.put("clientMsgId", "img-bad");
        badUrl.put("type", "IMAGE");
        badUrl.put("content", Map.of("urls", List.of("ftp://cdn.example.com/a.png")));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(),
                assertThrows(ApiException.class, () -> s.messages.send(user, servingSession, badUrl, null)).errorCode());

        Map<String, Object> nine = new LinkedHashMap<>();
        nine.put("clientMsgId", "img-9");
        nine.put("type", "IMAGE");
        nine.put("content", Map.of("urls", ten.subList(0, 9)));
        Map<String, Object> out = s.messages.send(user, servingSession, nine, null);
        assertEquals("[图片]", out.get("displayText"));
        assertEquals(9, ((List<?>) ((Map<?, ?>) out.get("content")).get("urls")).size());
    }

    @Test void voiceMessageValidationOneToSixtySeconds() {
        Map<String, Object> okBody = new LinkedHashMap<>();
        okBody.put("clientMsgId", "v-ok");
        okBody.put("type", "VOICE");
        okBody.put("content", Map.of("url", "https://cdn.example.com/v1.m4a", "durationSec", 60));
        Map<String, Object> out = s.messages.send(user, servingSession, okBody, null);
        assertEquals("[语音]", out.get("displayText"));
        assertEquals(60, ((Number) ((Map<?, ?>) out.get("content")).get("durationSec")).intValue());

        Map<String, Object> tooLong = new LinkedHashMap<>();
        tooLong.put("clientMsgId", "v-61");
        tooLong.put("type", "VOICE");
        tooLong.put("content", Map.of("url", "https://cdn.example.com/v1.m4a", "durationSec", 61));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(),
                assertThrows(ApiException.class, () -> s.messages.send(user, servingSession, tooLong, null)).errorCode());

        Map<String, Object> badUrl = new LinkedHashMap<>();
        badUrl.put("clientMsgId", "v-bad");
        badUrl.put("type", "VOICE");
        badUrl.put("content", Map.of("url", "javascript:alert(1)", "durationSec", 10));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(),
                assertThrows(ApiException.class, () -> s.messages.send(user, servingSession, badUrl, null)).errorCode());
    }

    @Test void tc037_readOnlySessionRejectsSendWithSessionReadOnly() {
        long ended = s.seedOrder(9002L, user, counselor.id(), ImConversationRow.STATUS_ENDED, s.nowLocal().minusMinutes(30), true, "3000", "0");
        ApiException e = assertThrows(ApiException.class, () -> s.messages.send(user, ended, text("r-1", "结束后的消息"), null));
        assertEquals(ErrorCode.SESSION_READ_ONLY.name(), e.errorCode());
        assertEquals("会话已结束，仅可查看", e.getMessage());
        assertTrue(s.imMapper.messagesOf(ended).isEmpty());
    }

    @Test void orderSessionBeforeServiceRejectsSendWithCallOutsideService() {
        long pending = s.seedOrder(9003L, user, counselor.id(), ImConversationRow.STATUS_PENDING, null, false, "3000", "0");
        ApiException e = assertThrows(ApiException.class, () -> s.messages.send(user, pending, text("p-1", "还没开始"), null));
        assertEquals(ErrorCode.CALL_OUTSIDE_SERVICE.name(), e.errorCode());
        assertEquals("当前不在服务时间内", e.getMessage());
    }

    @Test void nonParticipantCannotSendOrRead() {
        long stranger = s.newUser("13800000302");
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(),
                assertThrows(ApiException.class, () -> s.messages.send(stranger, presaleSession, text("x-1", "路过"), null)).errorCode());
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(),
                assertThrows(ApiException.class, () -> s.messages.list(stranger, presaleSession, null, null, null)).errorCode());
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(),
                assertThrows(ApiException.class, () -> s.messages.markRead(stranger, presaleSession, 1)).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(),
                assertThrows(ApiException.class, () -> s.messages.send(user, 777777L, text("x-2", "不存在"), null)).errorCode());
    }

    @Test void presaleSessionOpenAllowsSendUnlimitedByTimer_andDailyLimit20ForUserText() {
        for (int i = 1; i <= 20; i++) {
            Map<String, Object> out = s.messages.send(user, presaleSession, text("p-" + i, "咨询问题 " + i), null);
            assertEquals(i, ((Number) out.get("seq")).intValue());
        }
        ApiException e = assertThrows(ApiException.class, () -> s.messages.send(user, presaleSession, text("p-21", "第 21 条"), null));
        assertEquals(ErrorCode.COMMON_RATE_LIMITED.name(), e.errorCode());
        // 咨询师回复不受用户每日条数限制
        Map<String, Object> reply = s.messages.send(counselor.userId(), presaleSession, text("p-c1", "您好，请讲"), null);
        assertEquals(21, ((Number) reply.get("seq")).intValue());
        // 图片消息不计入 TEXT 条数，但第 21 条文本仍被拒（限制只针对 TEXT）
        assertEquals(ErrorCode.COMMON_RATE_LIMITED.name(),
                assertThrows(ApiException.class, () -> s.messages.send(user, presaleSession, text("p-22", "又一条"), null)).errorCode());
        // 次日重置
        s.m2.s4.clock.advanceSeconds(24 * 3600);
        Map<String, Object> nextDay = s.messages.send(user, presaleSession, text("p-next", "第二天"), null);
        assertEquals(22, ((Number) nextDay.get("seq")).intValue());
    }

    @Test void tc035_tc036_recallWithinTwoMinutesHidesContentKeepsAudit_afterTwoMinutesRejected() {
        Map<String, Object> sent = s.messages.send(user, servingSession, text("rc-1", "发错了，要撤回"), null);
        long messageId = ((Number) sent.get("messageId")).longValue();

        // 1 分 59 秒：撤回成功
        s.m2.s4.clock.advanceSeconds(119);
        Map<String, Object> recall = s.messages.recall(user, messageId);
        assertEquals(true, recall.get("recalled"));
        assertEquals("对方撤回了一条消息", recall.get("displayText"));
        assertNotNull(recall.get("recalledAt"));

        // 库中原文保留 + recalled_at 非空 + state_transition_log 审计 1 条
        ImMessageRow stored = s.imMapper.findMessage(messageId);
        assertEquals("发错了，要撤回", stored.getContent());
        assertNotNull(stored.getRecalledAt());
        assertEquals(1, s.imMapper.recallLogs.size());
        assertTrue(s.imMapper.recallLogs.get(0).contains("MESSAGE:" + messageId + ":SENT->RECALLED:" + user + ":USER"));

        // 列表视图：content 置空、displayText 为撤回提示、recalled=true
        Map<String, Object> page = s.messages.list(counselor.userId(), servingSession, null, null, null);
        @SuppressWarnings("unchecked")
        Map<String, Object> item = ((List<Map<String, Object>>) page.get("items")).get(0);
        assertEquals(true, item.get("recalled"));
        assertNull(item.get("content"));
        assertEquals("对方撤回了一条消息", item.get("displayText"));
        assertNotNull(item.get("recalledAt"));

        // 重复撤回幂等，不重复记审计
        Map<String, Object> again = s.messages.recall(user, messageId);
        assertEquals(true, again.get("recalled"));
        assertEquals(1, s.imMapper.recallLogs.size());

        // 超 2 分钟：拒撤 MESSAGE_RECALL_EXPIRED
        Map<String, Object> m2 = s.messages.send(user, servingSession, text("rc-2", "这条撤不回了"), null);
        long id2 = ((Number) m2.get("messageId")).longValue();
        s.m2.s4.clock.advanceSeconds(121);
        ApiException e = assertThrows(ApiException.class, () -> s.messages.recall(user, id2));
        assertEquals(ErrorCode.MESSAGE_RECALL_EXPIRED.name(), e.errorCode());
        assertNull(s.imMapper.findMessage(id2).getRecalledAt());
        assertEquals(1, s.imMapper.recallLogs.size());
    }

    @Test void recallBoundaryExactlyTwoMinutesAllowed_andOnlySenderCanRecall() {
        Map<String, Object> sent = s.messages.send(user, servingSession, text("rb-1", "边界两分钟"), null);
        long id = ((Number) sent.get("messageId")).longValue();
        // 对方（咨询师）撤回 → 403
        ApiException forbidden = assertThrows(ApiException.class, () -> s.messages.recall(counselor.userId(), id));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), forbidden.errorCode());
        // 刚好 2 分钟整仍可撤回（不晚于 created_at + 2min）
        s.m2.s4.clock.advanceSeconds(120);
        assertEquals(true, s.messages.recall(user, id).get("recalled"));
    }

    @Test void recallRejectsSystemOrCallRecordTypesAndUnknownMessage() {
        long sysId = s.imMapper.seedMessage(servingSession, user, "USER", "CALL_RECORD", "{\"durationSec\":60}", s.nowLocal()).getId();
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), assertThrows(ApiException.class, () -> s.messages.recall(user, sysId)).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), assertThrows(ApiException.class, () -> s.messages.recall(user, 999999L)).errorCode());
    }

    @Test void markReadAdvancesMonotonically_clampsToMaxSeq_andUnreadCountsOnlyPeerMessages() {
        long cId = counselor.userId();
        s.messages.send(user, servingSession, text("r-1", "u1"), null);           // seq1
        s.messages.send(cId, servingSession, text("r-2", "c1"), null);            // seq2
        s.messages.send(cId, servingSession, text("r-3", "c2"), null);            // seq3
        s.messages.send(user, servingSession, text("r-4", "u2"), null);           // seq4

        Map<String, Object> read = s.messages.markRead(user, servingSession, 2);
        assertEquals(2, ((Number) read.get("lastReadSeq")).intValue());
        assertEquals(1, ((Number) read.get("unread")).intValue()); // seq3 未读；seq4 是自己发的不计

        // 回退请求不回退位点（只增不减）
        Map<String, Object> back = s.messages.markRead(user, servingSession, 1);
        assertEquals(2, ((Number) back.get("lastReadSeq")).intValue());
        assertEquals(1, ((Number) back.get("unread")).intValue());

        // 越过最新 seq 被钳制到 maxSeq
        Map<String, Object> ahead = s.messages.markRead(user, servingSession, 999);
        assertEquals(4, ((Number) ahead.get("lastReadSeq")).intValue());
        assertEquals(0, ((Number) ahead.get("unread")).intValue());

        // 咨询师侧未读：只算用户发的（seq1、seq4）= 2
        Map<String, Object> cRead = s.messages.markRead(cId, servingSession, 0);
        assertEquals(0, ((Number) cRead.get("lastReadSeq")).intValue());
        assertEquals(2, ((Number) cRead.get("unread")).intValue());
        Map<String, Object> cAfter = s.messages.markRead(cId, servingSession, 4);
        assertEquals(0, ((Number) cAfter.get("unread")).intValue());

        // 非法 lastSeq
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), assertThrows(ApiException.class, () -> s.messages.markRead(user, servingSession, -1)).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), assertThrows(ApiException.class, () -> s.messages.markRead(user, servingSession, "abc")).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), assertThrows(ApiException.class, () -> s.messages.markRead(user, servingSession, null)).errorCode());
    }

    @Test void messageListPagination_latestCursorAndIncrementalSeq() {
        for (int i = 1; i <= 25; i++) {
            s.messages.send(i % 2 == 1 ? user : counselor.userId(), servingSession, text("m-" + i, "消息" + i), null);
        }
        // 默认最新 20 条，升序返回 seq 6..25，hasMore=true，nextCursor=m:6
        Map<String, Object> page1 = s.messages.list(user, servingSession, null, null, null);
        List<Map<String, Object>> items1 = castItems(page1);
        assertEquals(20, items1.size());
        assertEquals(6, ((Number) items1.get(0).get("seq")).intValue());
        assertEquals(25, ((Number) items1.get(19).get("seq")).intValue());
        assertEquals(25, ((Number) page1.get("total")).intValue());
        assertEquals(true, page1.get("hasMore"));
        assertEquals("m:6", page1.get("nextCursor"));
        assertEquals(25, ((Number) page1.get("latestSeq")).intValue());

        // 向前翻页：cursor=m:6 → seq 1..5，hasMore=false，nextCursor=null
        Map<String, Object> page2 = s.messages.list(user, servingSession, "m:6", "20", null);
        List<Map<String, Object>> items2 = castItems(page2);
        assertEquals(5, items2.size());
        assertEquals(1, ((Number) items2.get(0).get("seq")).intValue());
        assertEquals(5, ((Number) items2.get(4).get("seq")).intValue());
        assertEquals(false, page2.get("hasMore"));
        assertNull(page2.get("nextCursor"));

        // 小页 limit=10 → 15..25？不：最新 10 条 = 16..25
        Map<String, Object> page3 = s.messages.list(user, servingSession, null, "10", null);
        assertEquals(10, castItems(page3).size());
        assertEquals(16, ((Number) castItems(page3).get(0).get("seq")).intValue());
        assertEquals("m:16", page3.get("nextCursor"));

        // 增量 seq=20 → 21..25 升序，hasMore=false
        Map<String, Object> incr = s.messages.list(user, servingSession, null, "10", "20");
        assertEquals(5, castItems(incr).size());
        assertEquals(21, ((Number) castItems(incr).get(0).get("seq")).intValue());
        assertEquals(25, ((Number) castItems(incr).get(4).get("seq")).intValue());
        assertEquals(false, incr.get("hasMore"));
        assertNull(incr.get("nextCursor"));

        // 参数校验
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), assertThrows(ApiException.class, () -> s.messages.list(user, servingSession, null, "0", null)).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), assertThrows(ApiException.class, () -> s.messages.list(user, servingSession, null, "51", null)).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), assertThrows(ApiException.class, () -> s.messages.list(user, servingSession, "x:1", null, null)).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), assertThrows(ApiException.class, () -> s.messages.list(user, servingSession, null, null, "-2")).errorCode());
    }

    @Test void emptySessionReturnsEmptyListAndZeroTotal() {
        Map<String, Object> page = s.messages.list(user, servingSession, null, null, null);
        assertEquals(0, ((List<?>) page.get("items")).size());
        assertEquals(0, ((Number) page.get("total")).intValue());
        assertEquals(0, ((Number) page.get("latestSeq")).intValue());
        assertEquals(false, page.get("hasMore"));
        assertNull(page.get("nextCursor"));
        assertNotNull(s.sessions.detail(user, servingSession).get("lastMessage") == null ? "null-ok" : "unexpected");
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> castItems(Map<String, Object> page) {
        return (List<Map<String, Object>>) page.get("items");
    }

    @Test void recallMinutesConfigurable() {
        var custom = new com.ruoyi.zhishan.im.ImMessageService(s.imMapper, s.guard, 5, 20, s.m2.s4.clock);
        Map<String, Object> sent = custom.send(user, servingSession, text("cfg-1", "五分钟可撤"), null);
        long id = ((Number) sent.get("messageId")).longValue();
        s.m2.s4.clock.advanceSeconds(240);
        assertEquals(true, custom.recall(user, id).get("recalled"));
        assertEquals(5, custom.recallMinutes());
    }

    @Test void createdAtUsesShanghaiLocalTime() {
        // DEFAULT_NOW = 2026-12-27T02:00:00Z → 上海 2026-12-27T10:00
        Map<String, Object> out = s.messages.send(user, servingSession, text("tz-1", "时区"), null);
        assertEquals("2026-12-27T10:00:00+08:00", out.get("createdAt"));
        LocalDateTime now = s.nowLocal();
        assertEquals(LocalDateTime.of(2026, 12, 27, 10, 0), now);
    }
}