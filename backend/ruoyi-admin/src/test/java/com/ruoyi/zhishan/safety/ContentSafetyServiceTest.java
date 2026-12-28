package com.ruoyi.zhishan.safety;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.SessionGuard;
import com.ruoyi.zhishan.safety.mapper.SafetyMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** TK-055 内容安全单测（L1）：词库 / 开关 / 危机事件 / 站外拦截 / 投诉举报校验 / 留存清理。 */
class ContentSafetyServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T02:00:00Z"), ZoneOffset.UTC);
    private SafetyMapper mapper;
    private SessionGuard guard;
    private ContentSafetyService service;
    private final Map<String, String> config = new LinkedHashMap<>();

    @BeforeEach void setUp() {
        mapper = mock(SafetyMapper.class);
        guard = mock(SessionGuard.class);
        config.clear();
        config.put("moderation.text", "true");
        config.put("moderation.image_ocr", "false");
        config.put("moderation.voice_asr", "false");
        config.put("retention.months", "6");
        when(mapper.findConfigValue(anyString())).thenAnswer(inv -> config.get(inv.getArgument(0, String.class)));
        service = new ContentSafetyService(mapper, guard, CLOCK);
    }

    @Test void lexicon_detectsCrisisOffsiteSensitiveAndMasksExcerpt() {
        ModerationLexicon.Match crisis = ModerationLexicon.detect("我最近总是想自杀，撑不下去了");
        assertEquals("CRISIS", crisis.eventType());
        assertEquals("CRISIS_KEYWORD", crisis.ruleCode());
        assertTrue(crisis.crisis());
        assertFalse(crisis.blocked());

        ModerationLexicon.Match phone = ModerationLexicon.detect("有事打我电话 13800001234");
        assertEquals("OFF_SITE", phone.eventType());
        assertEquals("OFF_SITE_PHONE", phone.ruleCode());
        assertFalse(phone.excerpt().contains("13800001234"));
        assertTrue(phone.excerpt().contains("[手机号已脱敏]"));

        ModerationLexicon.Match wechat = ModerationLexicon.detect("请加我微信 abc_12345 聊");
        assertEquals("OFF_SITE", wechat.eventType());
        assertFalse(wechat.excerpt().contains("abc_12345"));
        assertEquals("OFF_SITE", ModerationLexicon.detect("扫二维码联系我").eventType());
        assertEquals("SENSITIVE", ModerationLexicon.detect("来玩网络赌博吧").eventType());
        assertNull(ModerationLexicon.detect("今天压力有点大，想聊一聊"));
        assertNull(ModerationLexicon.detect("你好"));
    }

    @Test void screenSwitchOffAndDefaultsMatchPrd73() {
        assertNull(service.screen("USER", "TEXT", "今天有点累"), "普通文本通过");
        Map<String, Object> sw = service.moderationSwitches();
        assertEquals(true, sw.get("moderation.text"));
        assertEquals(false, sw.get("moderation.image_ocr"));
        assertEquals(false, sw.get("moderation.voice_asr"));
        assertEquals(6, sw.get("retention.months"));
        assertEquals("CRISIS", service.screen("USER", "TEXT", "我想自杀").eventType(), "默认开启文本过滤");
        assertNull(service.screen("USER", "IMAGE", "我想自杀"), "仅 TEXT 过滤");
        config.put("moderation.text", "false");
        assertNull(service.screen("USER", "TEXT", "我想自杀"), "关闭开关后不拦截不提示");
    }

    @Test void recordCrisisEventAndCrisisCard() {
        doAnswer(inv -> { inv.getArgument(0, ContentSafetyEventRow.class).setId(31L); return 1; })
                .when(mapper).insertEvent(any());
        ContentSafetyService.Screening s = service.screen("USER", "TEXT", "我真的不想活了");
        long id = service.record(s, 9L, 77L, 5L, "USER", 1001L, 5L, "我真的不想活了");
        assertEquals(31L, id);
        ArgumentCaptor<ContentSafetyEventRow> cap = ArgumentCaptor.forClass(ContentSafetyEventRow.class);
        verify(mapper).insertEvent(cap.capture());
        ContentSafetyEventRow row = cap.getValue();
        assertEquals("CRISIS", row.getEventType());
        assertEquals("ALLOW_WITH_CRISIS_CARD", row.getAction());
        assertEquals("OPEN", row.getStatus());
        assertEquals(1001L, row.getMessageId());
        assertEquals(77L, row.getOrderId());
        assertEquals("USER", row.getSenderRole());
        assertFalse(row.getContentExcerpt().contains("13800001234"));

        ContentSafetyEventRow saved = new ContentSafetyEventRow();
        saved.setId(31L);
        saved.setCreatedAt(java.time.LocalDateTime.of(2026, 12, 28, 10, 0));
        when(mapper.findLatestCrisisEvent(9L)).thenReturn(saved);
        Map<String, Object> card = service.crisisCardForSession(9L);
        assertEquals("CRISIS_INTERVENTION", card.get("type"));
        assertEquals(31L, card.get("eventId"));
        assertTrue(String.valueOf(card).contains("12356"));
        assertTrue(card.containsKey("helpEntry"));
        assertNull(service.crisisCardForSession(10L));
    }

    @Test void recordBlockedEventKeepsViolationForReview() {
        ContentSafetyService.Screening s = service.screen("COUNSELOR", "TEXT", "加我微信 abc_12345");
        assertEquals("OFF_SITE", s.eventType());
        assertTrue(s.blocked());
        service.recordBlocked(s, 9L, 77L, 6L, "COUNSELOR", 5L, "加我微信 abc_12345");
        ArgumentCaptor<ContentSafetyEventRow> cap = ArgumentCaptor.forClass(ContentSafetyEventRow.class);
        verify(mapper).insertEvent(cap.capture());
        ContentSafetyEventRow row = cap.getValue();
        assertEquals("OFF_SITE", row.getEventType());
        assertEquals("BLOCK", row.getAction());
        assertNull(row.getMessageId());
        assertEquals("COUNSELOR", row.getSenderRole());
        assertEquals(5L, row.getTargetUserId());
        assertEquals("OPEN", row.getStatus());
    }

    @Test void submitComplaintValidatesAndPersistsTicket() {
        ImConversationRow conv = new ImConversationRow();
        conv.setId(9L); conv.setOrderId(77L); conv.setUserId(5L);
        when(guard.requireParticipant(5L, 9L)).thenReturn(new SessionGuard.Participant(conv, "USER", null));
        when(mapper.countUserComplaintsSince(eq(5L), any())).thenReturn(0);
        doAnswer(inv -> { inv.getArgument(0, ComplaintTicketRow.class).setId(501L); return 1; })
                .when(mapper).insertComplaintTicket(any());

        ApiException missing = assertThrows(ApiException.class, () -> service.submitComplaint(5L, 9L, Map.of()));
        assertEquals("COMMON_PARAM_INVALID", missing.errorCode());
        assertThrows(ApiException.class, () -> service.submitComplaint(5L, 9L, Map.of("reason", "咨询师引导站外", "type", "BAD")));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("reason", "咨询师在会话中发送微信号引导站外交易");
        body.put("evidence", List.of("消息 seq 3", "截图 1"));
        body.put("sourceType", "USER_REPORT");
        Map<String, Object> out = service.submitComplaint(5L, 9L, body);
        assertEquals(501L, out.get("ticketId"));
        assertTrue(String.valueOf(out.get("ticketNo")).startsWith("TC20261228100000"));
        assertEquals("USER_REPORT", out.get("sourceType"));
        assertEquals("CONTENT_VIOLATION", out.get("type"));
        assertEquals("OPEN", out.get("status"));
        assertEquals("会话举报", out.get("title"));
        assertEquals(77L, out.get("orderId"));
        assertEquals("2026-12-29T10:00:00+08:00", out.get("slaFirstResponseAt"));
        assertEquals("2026-12-31T10:00:00+08:00", out.get("slaResolveAt"));

        ArgumentCaptor<ComplaintTicketRow> cap = ArgumentCaptor.forClass(ComplaintTicketRow.class);
        verify(mapper).insertComplaintTicket(cap.capture());
        assertEquals("咨询师在会话中发送微信号引导站外交易", cap.getValue().getContent());
        assertTrue(cap.getValue().getAttachments().contains("截图 1"));
        verify(mapper).insertTicketEvent(eq(501L), eq(5L), anyString(), contains("截图 1"), any());

        when(mapper.countUserComplaintsSince(eq(5L), any())).thenReturn(10);
        ApiException limited = assertThrows(ApiException.class, () -> service.submitComplaint(5L, 9L, Map.of("reason", "再次投诉")));
        assertEquals("COMMON_RATE_LIMITED", limited.errorCode());
    }

    @Test void cleanupRetentionUsesAtLeastSixMonthsAndDeletesExpiredOnly() {
        config.put("retention.months", "3");
        when(mapper.deleteMessagesBefore(any())).thenReturn(4);
        when(mapper.deleteCallRecordsBefore(any())).thenReturn(2);
        Map<String, Object> out = service.cleanupRetention();
        assertEquals(6, out.get("retentionMonths"));
        assertEquals("2026-06-28T10:00:00+08:00", out.get("cutoff"));
        assertEquals(4, out.get("messagesDeleted"));
        assertEquals(2, out.get("callRecordsDeleted"));
        verify(mapper).deleteMessagesBefore(java.time.LocalDateTime.of(2026, 6, 28, 10, 0));
        verify(mapper).deleteCallRecordsBefore(java.time.LocalDateTime.of(2026, 6, 28, 10, 0));
        config.put("retention.months", "12");
        assertEquals(12, service.retentionMonths());
    }
}