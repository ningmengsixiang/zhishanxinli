package com.ruoyi.zhishan.feedback;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.feedback.mapper.FeedbackMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** TK-056 意见反馈与关于我们单测（L1）：提交校验与落库、反馈记录/进度、关于我们字段、联系方式脱敏。 */
class FeedbackServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T02:00:00Z"), ZoneOffset.UTC);
    private FeedbackMapper mapper;
    private FeedbackService service;
    private final List<FeedbackTicketRow> stored = new ArrayList<>();

    @BeforeEach void setUp() {
        mapper = mock(FeedbackMapper.class);
        stored.clear();
        when(mapper.findUserNickname(anyLong())).thenReturn("小明");
        doAnswer(inv -> {
            FeedbackTicketRow row = inv.getArgument(0);
            row.setId(601L);
            stored.add(row);
            return 1;
        }).when(mapper).insertFeedbackTicket(any());
        when(mapper.listEvents(anyLong())).thenReturn(List.of());
        service = new FeedbackService(mapper, CLOCK, 24, 72);
    }

    @Test void submitFeedbackStoresTicketAndReturnsMaskedContact() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "FEEDBACK");
        body.put("content", "希望增加夜间模式");
        body.put("images", List.of("https://cdn.example.com/a.png", "https://cdn.example.com/b.png"));
        body.put("name", "张女士");
        body.put("contact", "13800001234");
        Map<String, Object> out = service.submit(5L, body);

        ArgumentCaptor<FeedbackTicketRow> cap = ArgumentCaptor.forClass(FeedbackTicketRow.class);
        verify(mapper).insertFeedbackTicket(cap.capture());
        FeedbackTicketRow row = cap.getValue();
        assertEquals(5L, row.getUserId());
        assertEquals("USER_FEEDBACK", row.getSourceType());
        assertEquals("OTHER", row.getType());
        assertEquals("意见反馈", row.getTitle());
        assertEquals("希望增加夜间模式", row.getContent());
        assertTrue(row.getTicketNo().startsWith("FB"));
        assertEquals("张女士", row.getContactName());
        assertEquals("13800001234", row.getContactContact());
        assertEquals("OPEN", row.getStatus());
        assertTrue(row.getAttachments().contains("a.png"));
        verify(mapper).insertSubmitEvent(eq(601L), eq(5L), eq("希望增加夜间模式"), anyString(), any());

        assertEquals(601L, out.get("feedbackId"));
        assertEquals("FEEDBACK", out.get("type"));
        assertEquals("意见反馈", out.get("typeLabel"));
        assertEquals("待处理", out.get("statusLabel"));
        assertEquals("138****1234", out.get("contactMasked"));
        assertFalse(String.valueOf(out).contains("13800001234"));
        assertEquals(2, ((List<?>) out.get("images")).size());
        assertEquals(true, out.get("success"));
        assertEquals("提交成功", out.get("message"));
        assertEquals(1, ((List<?>) out.get("progress")).size());
        assertEquals("OPEN", ((Map<?, ?>) ((List<?>) out.get("progress")).get(0)).get("status"));
    }

    @Test void submitComplaintSuggestionDefaultsNameAndValidatesFields() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "COMPLAINT_SUGGESTION");
        body.put("content", "客服响应较慢，建议优化排队提示");
        body.put("contact", "user@example.com");
        Map<String, Object> out = service.submit(8L, body);
        ArgumentCaptor<FeedbackTicketRow> cap = ArgumentCaptor.forClass(FeedbackTicketRow.class);
        verify(mapper).insertFeedbackTicket(cap.capture());
        assertEquals("USER_SUGGESTION", cap.getValue().getSourceType());
        assertEquals("投诉建议", cap.getValue().getTitle());
        assertEquals("小明", cap.getValue().getContactName());
        assertEquals("投诉建议", out.get("typeLabel"));
        assertEquals("u***r@example.com", out.get("contactMasked"));
        assertEquals(0, ((List<?>) out.get("images")).size());

        assertInvalid(Map.of(), "反馈内容不能为空");
        assertInvalid(Map.of("content", "x".repeat(1001)), "反馈内容不能超过 1000 字");
        assertInvalid(Map.of("content", "ok", "type", "BAD"), "type 需为 FEEDBACK 或 COMPLAINT_SUGGESTION");
        assertInvalid(Map.of("content", "ok", "images", List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10")), "图片最多 9 张");
        assertInvalid(Map.of("content", "ok", "name", "名".repeat(51)), "姓名不能超过 50 字");
        assertInvalid(Map.of("content", "ok", "contact", "c".repeat(101)), "联系方式不能超过 100 字");
        verify(mapper, times(1)).insertFeedbackTicket(any());
    }

    private void assertInvalid(Map<String, Object> body, String expectedMsg) {
        ApiException ex = assertThrows(ApiException.class, () -> service.submit(5L, body));
        assertEquals("COMMON_PARAM_INVALID", ex.errorCode());
        assertEquals(expectedMsg, ex.getMessage());
    }

    @Test void listAndDetailShowProgressAndHideOthersRecords() {
        FeedbackTicketRow open = row(601L, "USER_FEEDBACK", "OPEN", "待处理");
        FeedbackTicketRow done = row(602L, "USER_SUGGESTION", "RESOLVED", "已解决");
        done.setFirstRespondedAt(LocalDateTime.of(2026, 12, 28, 10, 5));
        done.setResolvedAt(LocalDateTime.of(2026, 12, 28, 10, 30));
        done.setReplyText("已为您处理");
        done.setConclusion("感谢反馈");
        when(mapper.countByUser(5L)).thenReturn(2);
        when(mapper.listByUser(5L, 0, 20)).thenReturn(List.of(done, open));
        when(mapper.listEvents(601L)).thenReturn(List.of());
        when(mapper.listEvents(602L)).thenReturn(List.of());

        Map<String, Object> list = service.list(5L, null);
        assertEquals(2, list.get("total"));
        assertEquals(1, list.get("page"));
        assertEquals(20, list.get("pageSize"));
        assertEquals(false, list.get("hasMore"));
        List<?> items = (List<?>) list.get("items");
        Map<?, ?> first = (Map<?, ?>) items.get(0);
        assertEquals("RESOLVED", first.get("status"));
        assertEquals("已解决", first.get("statusLabel"));
        assertEquals("已为您处理", first.get("reply"));
        assertEquals("感谢反馈", first.get("conclusion"));
        assertEquals(3, ((List<?>) first.get("progress")).size());

        FeedbackTicketRow only = row(602L, "USER_SUGGESTION", "RESOLVED", "已解决");
        only.setContactContact("13800001234");
        when(mapper.findOwned(602L, 5L)).thenReturn(only);
        when(mapper.listEvents(602L)).thenReturn(List.of());
        Map<String, Object> detail = service.detail(5L, "602");
        assertEquals("138****1234", detail.get("contactMasked"));
        assertFalse(String.valueOf(detail).contains("13800001234"));

        when(mapper.findOwned(999L, 5L)).thenReturn(null);
        ApiException notFound = assertThrows(ApiException.class, () -> service.detail(5L, "999"));
        assertEquals(404, notFound.httpStatus());
        assertEquals("资源不存在", notFound.getMessage());
        ApiException badPage = assertThrows(ApiException.class, () -> service.list(5L, "0"));
        assertEquals("COMMON_PARAM_INVALID", badPage.errorCode());
        ApiException badId = assertThrows(ApiException.class, () -> service.detail(5L, "abc"));
        assertEquals("COMMON_PARAM_INVALID", badId.errorCode());
    }

    private FeedbackTicketRow row(long id, String sourceType, String status, String statusLabel) {
        FeedbackTicketRow r = new FeedbackTicketRow();
        r.setId(id);
        r.setTicketNo("FB20261228100000123456");
        r.setUserId(5L);
        r.setSourceType(sourceType);
        r.setType("OTHER");
        r.setTitle("意见反馈");
        r.setContent("内容" + id);
        r.setStatus(status);
        r.setContactName("张女士");
        r.setCreatedAt(LocalDateTime.of(2026, 12, 28, 10, 0));
        r.setUpdatedAt(LocalDateTime.of(2026, 12, 28, 10, 0));
        r.setSlaFirstResponseAt(LocalDateTime.of(2026, 12, 29, 10, 0));
        r.setSlaResolveAt(LocalDateTime.of(2026, 12, 31, 10, 0));
        return r;
    }

    @Test void aboutReturnsBrandContactWorkdaysVersionAndHelpEntries() {
        Map<String, Object> out = service.about(5L);
        assertEquals("智善心理", out.get("brandName"));
        assertEquals("心理咨询 V1.0", out.get("version"));
        assertEquals("0537-2215666", out.get("servicePhone"));
        assertEquals("工作日 9:00–17:00", out.get("workdays"));
        assertNotNull(out.get("logoUrl"));
        assertTrue(String.valueOf(out.get("brandIntro")).contains("心理咨询"));
        Map<?, ?> cancel = (Map<?, ?>) out.get("cancelAccountEntry");
        assertEquals("注销您的账号", cancel.get("label"));
        assertEquals("POST /api/v1/app/users/me/cancel", cancel.get("endpoint"));
        List<?> help = (List<?>) out.get("helpEntries");
        assertTrue(help.size() >= 4);
        assertTrue(String.valueOf(help).contains("帮助中心"));
        assertTrue(String.valueOf(help).contains("联系客服"));
    }

    @Test void maskContactHandlesPhoneEmailAndShortInput() {
        assertEquals("138****1234", FeedbackService.maskContact("13800001234"));
        assertEquals("u***r@example.com", FeedbackService.maskContact("user@example.com"));
        assertEquals("**", FeedbackService.maskContact("ab"));
        assertEquals("a***c", FeedbackService.maskContact("abc"));
        assertNull(FeedbackService.maskContact(" "));
    }
}