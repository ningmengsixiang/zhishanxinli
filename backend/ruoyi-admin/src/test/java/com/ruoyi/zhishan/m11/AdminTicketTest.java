package com.ruoyi.zhishan.m11;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.admin.AdminAccessRequestRow;
import com.ruoyi.zhishan.admin.AdminAuthFilter;
import com.ruoyi.zhishan.admin.AdminRoleRow;
import com.ruoyi.zhishan.admin.AdminService;
import com.ruoyi.zhishan.admin.AdminTicketController;
import com.ruoyi.zhishan.admin.AdminTicketRow;
import com.ruoyi.zhishan.admin.AdminTicketService;
import com.ruoyi.zhishan.admin.AdminTokenService;
import com.ruoyi.zhishan.admin.AdminUserRow;
import com.ruoyi.zhishan.admin.TicketEventRow;
import com.ruoyi.zhishan.admin.mapper.AdminTicketMapper;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.im.ImMessageRow;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M11-TK047 工单与会话调阅 L1/L2：工单状态机/回复通知、调阅申请校验、审批自审拦截/过期、只读水印查看与访问日志。 */
class AdminTicketTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T02:00:00Z"), ZoneOffset.UTC);
    private M11Fakes.AdminMapperFake adminMapper;
    private AdminTicketMapper mapper;
    private OrderMapper orders;
    private AdminTokenService tokens;
    private MockMvc mvc;
    private AdminUserRow cs;
    private AdminUserRow risk1;
    private AdminUserRow risk2;
    private AdminUserRow operator;
    private AdminUserRow reviewer;
    private final Map<Long, AdminTicketRow> ticketStore = new LinkedHashMap<>();
    private final Map<Long, List<TicketEventRow>> eventStore = new LinkedHashMap<>();
    private final Map<Long, AdminAccessRequestRow> accessStore = new LinkedHashMap<>();
    private final AtomicLong ticketSeq = new AtomicLong(100);
    private final AtomicLong eventSeq = new AtomicLong(500);
    private final AtomicLong accessSeq = new AtomicLong(70);
    private final List<Map<String, Object>> accessLogs = new ArrayList<>();
    private final List<Object> notifications = new ArrayList<>();
    private List<ImMessageRow> messages = new ArrayList<>();

    @BeforeEach void setUp() {
        adminMapper = new M11Fakes.AdminMapperFake();
        mapper = mock(AdminTicketMapper.class);
        orders = mock(OrderMapper.class);
        tokens = new AdminTokenService("test-secret-0123456789abcdef", CLOCK);
        AdminService admin = new AdminService(adminMapper, tokens, CLOCK);
        AdminTicketService service = new AdminTicketService(admin, mapper, adminMapper, orders, CLOCK, 24, 72, 24);
        mvc = MockMvcBuilders.standaloneSetup(new AdminTicketController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AdminAuthFilter(tokens))
                .build();
        AdminRoleRow csRole = adminMapper.seedRole("CS", "客服", "[\"TICKET_READ\",\"TICKET_WRITE\",\"ACCESS_APPLY\"]");
        AdminRoleRow riskRole = adminMapper.seedRole("RISK", "风控", "[\"ACCESS_APPLY\",\"ACCESS_REVIEW\"]");
        AdminRoleRow opRole = adminMapper.seedRole("OPERATOR", "运营", "[\"TICKET_READ\"]");
        AdminRoleRow revRole = adminMapper.seedRole("REVIEWER", "审核员", "[\"REVIEW_READ\"]");
        cs = adminMapper.seedAdmin("cs01", "x", "客服甲", csRole, "ACTIVE");
        risk1 = adminMapper.seedAdmin("risk01", "x", "风控乙", riskRole, "ACTIVE");
        risk2 = adminMapper.seedAdmin("risk02", "x", "风控丙", riskRole, "ACTIVE");
        operator = adminMapper.seedAdmin("op01", "x", "运营丁", opRole, "ACTIVE");
        reviewer = adminMapper.seedAdmin("rev01", "x", "审核戊", revRole, "ACTIVE");

        // 工单内存存储 + Mapper 行为
        seedTicket(100L, "TK20261228000100", 1L, 55L, 77L, "OPEN", "退款纠纷");
        when(mapper.findTicketById(anyLong())).thenAnswer(inv -> ticketStore.get(((Number) inv.getArgument(0)).longValue()));
        when(mapper.findTicketByNo(anyString())).thenAnswer(inv -> ticketStore.values().stream()
                .filter(t -> inv.getArgument(0).equals(t.getTicketNo())).findFirst().orElse(null));
        when(mapper.listTickets(any(), any(), any(), any(), anyInt(), anyInt())).thenAnswer(inv ->
                new ArrayList<>(ticketStore.values()));
        when(mapper.countTickets(any(), any(), any(), any())).thenAnswer(inv -> ticketStore.size());
        when(mapper.listTicketEvents(anyLong())).thenAnswer(inv -> eventStore.getOrDefault(((Number) inv.getArgument(0)).longValue(), new ArrayList<>()));
        when(mapper.insertTicketEvent(any())).thenAnswer(inv -> {
            TicketEventRow e = inv.getArgument(0);
            e.setId(eventSeq.incrementAndGet());
            eventStore.computeIfAbsent(e.getTicketId(), k -> new ArrayList<>()).add(e);
            return 1;
        });
        when(mapper.acceptTicket(anyLong(), anyLong(), any())).thenAnswer(inv -> {
            AdminTicketRow t = ticketStore.get(((Number) inv.getArgument(0)).longValue());
            if (t == null || !"OPEN".equals(t.getStatus())) return 0;
            t.setStatus("PROCESSING"); t.setHandlerAdminId(((Number) inv.getArgument(1)).longValue()); t.setHandlerName("客服甲");
            t.setFirstRespondedAt(inv.getArgument(2)); return 1;
        });
        when(mapper.resolveTicket(anyLong(), anyLong(), anyString(), any(), any())).thenAnswer(inv -> {
            AdminTicketRow t = ticketStore.get(((Number) inv.getArgument(0)).longValue());
            if (t == null || !"PROCESSING".equals(t.getStatus())) return 0;
            t.setStatus("RESOLVED"); t.setHandlerAdminId(((Number) inv.getArgument(1)).longValue());
            t.setConclusion(inv.getArgument(2)); if (inv.getArgument(3) != null) { t.setReplyText(inv.getArgument(3)); t.setRepliedAt(inv.getArgument(4)); }
            t.setResolvedAt(inv.getArgument(4)); return 1;
        });
        when(mapper.rejectTicket(anyLong(), anyLong(), anyString(), any(), any())).thenAnswer(inv -> {
            AdminTicketRow t = ticketStore.get(((Number) inv.getArgument(0)).longValue());
            if (t == null || !"PROCESSING".equals(t.getStatus())) return 0;
            t.setStatus("REJECTED"); t.setHandlerAdminId(((Number) inv.getArgument(1)).longValue());
            t.setConclusion(inv.getArgument(2)); if (inv.getArgument(3) != null) { t.setReplyText(inv.getArgument(3)); t.setRepliedAt(inv.getArgument(4)); }
            t.setResolvedAt(inv.getArgument(4)); return 1;
        });
        when(mapper.closeTicket(anyLong(), anyString(), anyLong(), any(), any())).thenAnswer(inv -> {
            AdminTicketRow t = ticketStore.get(((Number) inv.getArgument(0)).longValue());
            String from = inv.getArgument(1);
            if (t == null || !from.equals(t.getStatus()) || "PROCESSING".equals(from) || "CLOSED".equals(from)) return 0;
            t.setStatus("CLOSED"); t.setHandlerAdminId(((Number) inv.getArgument(2)).longValue());
            if (inv.getArgument(3) != null) { t.setReplyText(inv.getArgument(3)); t.setRepliedAt(inv.getArgument(4)); }
            t.setClosedAt(inv.getArgument(4)); return 1;
        });
        when(mapper.replyTicket(anyLong(), anyLong(), anyString(), any())).thenAnswer(inv -> {
            AdminTicketRow t = ticketStore.get(((Number) inv.getArgument(0)).longValue());
            if (t == null || "CLOSED".equals(t.getStatus())) return 0;
            t.setReplyText(inv.getArgument(2)); t.setRepliedAt(inv.getArgument(3));
            if (t.getHandlerAdminId() == null) t.setHandlerAdminId(((Number) inv.getArgument(1)).longValue());
            return 1;
        });
        when(orders.insertNotification(any())).thenAnswer(inv -> { notifications.add(inv.getArgument(0)); return 1; });

        // 调阅申请 / 会话 / 消息内存行为
        when(mapper.countServiceOrder(55L)).thenReturn(1);
        when(mapper.countServiceOrder(999L)).thenReturn(0);
        when(mapper.findOrderConversationId(55L)).thenReturn(77L);
        when(mapper.findConversationOrderId(77L)).thenReturn(55L);
        when(mapper.findConversationOrderId(88L)).thenReturn(66L);
        when(mapper.countPendingAccess(anyLong(), anyLong())).thenAnswer(inv -> {
            long ticketId = ((Number) inv.getArgument(0)).longValue();
            long orderId = ((Number) inv.getArgument(1)).longValue();
            return accessStore.values().stream().anyMatch(r -> r.getTicketId() == ticketId && r.getOrderId() == orderId
                    && "REQUESTED".equals(r.getStatus())) ? 1 : 0;
        });
        when(mapper.insertAccessRequest(any())).thenAnswer(inv -> {
            AdminAccessRequestRow r = inv.getArgument(0);
            r.setId(accessSeq.incrementAndGet());
            accessStore.put(r.getId(), r);
            return 1;
        });
        when(mapper.updateAccessRequestNo(anyLong(), anyString(), any())).thenAnswer(inv -> {
            AdminAccessRequestRow r = accessStore.get(((Number) inv.getArgument(0)).longValue());
            if (r != null) r.setRequestNo(inv.getArgument(1));
            return 1;
        });
        when(mapper.findAccessById(anyLong())).thenAnswer(inv -> accessStore.get(((Number) inv.getArgument(0)).longValue()));
        when(mapper.findAccessByNo(anyString())).thenAnswer(inv -> accessStore.values().stream()
                .filter(r -> inv.getArgument(0).equals(r.getRequestNo())).findFirst().orElse(null));
        when(mapper.approveAccessRequest(anyLong(), anyLong(), any(), any(), any())).thenAnswer(inv -> {
            AdminAccessRequestRow r = accessStore.get(((Number) inv.getArgument(0)).longValue());
            if (r == null || !"REQUESTED".equals(r.getStatus())) return 0;
            r.setStatus("APPROVED"); r.setApproverId(((Number) inv.getArgument(1)).longValue());
            r.setReviewNote(inv.getArgument(2)); r.setApprovedAt(inv.getArgument(4));
            r.setExpiresAt(inv.getArgument(3)); return 1;
        });
        when(mapper.rejectAccessRequest(anyLong(), anyLong(), any(), any())).thenAnswer(inv -> {
            AdminAccessRequestRow r = accessStore.get(((Number) inv.getArgument(0)).longValue());
            if (r == null || !"REQUESTED".equals(r.getStatus())) return 0;
            r.setStatus("REJECTED"); r.setApproverId(((Number) inv.getArgument(1)).longValue());
            r.setReviewNote(inv.getArgument(2)); return 1;
        });
        when(mapper.markAccessExpired(anyLong(), any())).thenAnswer(inv -> {
            AdminAccessRequestRow r = accessStore.get(((Number) inv.getArgument(0)).longValue());
            if (r == null || !"APPROVED".equals(r.getStatus())) return 0;
            r.setStatus("EXPIRED"); return 1;
        });
        when(mapper.insertAccessLog(anyLong(), anyLong(), anyLong(), anyString(), any(), any(), any(), any(), any()))
                .thenAnswer(inv -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("requestId", inv.getArgument(0)); m.put("adminId", inv.getArgument(1));
                    m.put("sessionId", inv.getArgument(2)); m.put("action", inv.getArgument(3));
                    m.put("seqFrom", inv.getArgument(4)); m.put("seqTo", inv.getArgument(5));
                    m.put("ip", inv.getArgument(6)); m.put("ua", inv.getArgument(7));
                    accessLogs.add(m); return 1;
                });
        messages = new ArrayList<>();
        when(mapper.listMessagesForAccess(anyLong(), any())).thenAnswer(inv -> new ArrayList<>(messages));
    }

    private void seedTicket(long id, String no, Long userId, Long orderId, Long sessionId, String status, String type) {
        AdminTicketRow t = new AdminTicketRow();
        t.setId(id); t.setTicketNo(no); t.setUserId(userId); t.setUserNickname("小善");
        t.setSourceType("USER_COMPLAINT"); t.setOrderId(orderId); t.setSessionId(sessionId);
        t.setType(type); t.setTitle("投诉标题"); t.setContent("投诉描述");
        t.setStatus(status);
        t.setSlaFirstResponseAt(LocalDateTime.of(2026, 12, 29, 10, 0));
        t.setSlaResolveAt(LocalDateTime.of(2026, 12, 31, 10, 0));
        t.setCreatedAt(LocalDateTime.of(2026, 12, 28, 10, 0));
        t.setUpdatedAt(LocalDateTime.of(2026, 12, 28, 10, 0));
        ticketStore.put(id, t);
    }

    private String tokenFor(AdminUserRow u) { return tokens.issue(u.getId(), u.getRoleCode()); }

    private ImMessageRow msg(long id, int seq, String type, String content) {
        ImMessageRow m = new ImMessageRow();
        m.setId(id); m.setSessionId(77L); m.setSeq(seq); m.setSenderId(1L); m.setSenderRole("USER");
        m.setType(type); m.setContent(content); m.setCreatedAt(LocalDateTime.of(2026, 12, 28, 9, 0).plusMinutes(seq));
        return m;
    }

    @Test void ticketListAndActionsStateMachineWithReplyNotification() throws Exception {
        String list = mvc.perform(get("/admin/tickets?status=OPEN&type=REFUND_DISPUTE&sourceType=USER_COMPLAINT&orderId=55&page=1")
                        .header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andReturn().getResponse().getContentAsString();
        assertEquals("待处理", JsonPath.read(list, "$.data.items[0].statusLabel"));
        assertEquals("退款纠纷", JsonPath.read(list, "$.data.items[0].typeLabel"));
        assertEquals("用户投诉", JsonPath.read(list, "$.data.items[0].sourceLabel"));
        assertEquals(Boolean.FALSE, JsonPath.read(list, "$.data.items[0].firstResponseOverdue"));
        mvc.perform(get("/admin/tickets?status=BAD").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("status 不合法"));
        mvc.perform(get("/admin/tickets?type=BAD").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("type 不合法"));
        mvc.perform(get("/admin/tickets?sourceType=BAD").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("sourceType 不合法"));
        mvc.perform(get("/admin/tickets?orderId=abc").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("orderId 不合法"));
        mvc.perform(get("/admin/tickets?page=0").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("page 不合法"));
        mvc.perform(get("/admin/tickets").header("Authorization", "Bearer " + tokenFor(reviewer)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/tickets/100/actions").header("Authorization", "Bearer " + tokenFor(operator))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"ACCEPT\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/tickets/100/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"BAD\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("action 不合法"));
        mvc.perform(post("/admin/tickets/100/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"RESOLVE\",\"conclusion\":\"X\",\"note\":\"Y\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVIEW_STATE_CONFLICT"));
        String accept = mvc.perform(post("/admin/tickets/100/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"ACCEPT\",\"note\":\"已接单\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.ticket.status").value("PROCESSING"))
                .andReturn().getResponse().getContentAsString();
        assertEquals("客服甲", JsonPath.read(accept, "$.data.ticket.handlerName"));
        assertEquals("已接单", JsonPath.read(accept, "$.data.ticket.events[0].content"));
        mvc.perform(post("/admin/tickets/100/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"RESOLVE\",\"conclusion\":\"已补偿\",\"note\":\"\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("请填写处理结论与处理记录"));
        String resolved = mvc.perform(post("/admin/tickets/100/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"RESOLVE\",\"conclusion\":\"已补偿\",\"note\":\"协调退款\",\"reply\":\"已为您处理退款\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.ticket.status").value("RESOLVED"))
                .andReturn().getResponse().getContentAsString();
        assertEquals("已为您处理退款", JsonPath.read(resolved, "$.data.ticket.reply"));
        assertEquals(2, ((List<?>) JsonPath.read(resolved, "$.data.ticket.events")).size());
        assertEquals(1, notifications.size());
        assertEquals("TICKET_RESULT", ((com.ruoyi.zhishan.order.NotificationRow) notifications.get(0)).getType());
        String closed = mvc.perform(post("/admin/tickets/100/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"CLOSE\",\"note\":\"用户确认办结\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.ticket.status").value("CLOSED"))
                .andReturn().getResponse().getContentAsString();
        assertEquals(3, ((List<?>) JsonPath.read(closed, "$.data.ticket.events")).size());
        mvc.perform(post("/admin/tickets/100/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"REPLY\",\"reply\":\"迟到的回复\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/admin/tickets/99999/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"ACCEPT\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("工单不存在"));
    }

    @Test void ticketRejectRequiresReasonAndPublishesStateConflict() throws Exception {
        seedTicket(101L, "TK20261228000101", 2L, null, null, "OPEN", "SERVICE_ATTITUDE");
        mvc.perform(post("/admin/tickets/101/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"REJECT\",\"conclusion\":\"不成立\",\"note\":\"x\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/admin/tickets/101/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"ACCEPT\"}")).andExpect(status().isOk());
        mvc.perform(post("/admin/tickets/101/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"REJECT\",\"conclusion\":\"不成立\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REVIEW_REASON_REQUIRED"));
        String rejected = mvc.perform(post("/admin/tickets/101/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"REJECT\",\"conclusion\":\"不成立\",\"note\":\"证据不足\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.ticket.status").value("REJECTED"))
                .andReturn().getResponse().getContentAsString();
        assertEquals("已驳回", JsonPath.read(rejected, "$.data.ticket.statusLabel"));
        assertEquals(1, notifications.size());
        mvc.perform(post("/admin/tickets/101/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"CLOSE\",\"note\":\"重复关闭\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.ticket.status").value("CLOSED"));
        // OPEN → CLOSED 允许（无效工单）；CLOSE 需说明原因
        seedTicket(102L, "TK20261228000102", null, null, null, "OPEN", "OTHER");
        mvc.perform(post("/admin/tickets/102/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"CLOSE\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("请填写关闭原因"));
        mvc.perform(post("/admin/tickets/102/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"CLOSE\",\"note\":\"重复工单\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.ticket.status").value("CLOSED"));
        mvc.perform(post("/admin/tickets/102/actions").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"REPLY\",\"reply\":\"x\"}"))
                .andExpect(status().isConflict());
    }

    @Test void accessApplyValidationAndDuplicatePendingGuard() throws Exception {
        Map<String, Object> ok = new LinkedHashMap<>();
        ok.put("ticketId", "TK20261228000100"); ok.put("orderId", "55"); ok.put("reason", "处理投诉需核对沟通记录");
        ok.put("scope", "TEXT,IMAGE,CALL"); ok.put("timeRange", "7D");
        String out = mvc.perform(post("/admin/conversation-access").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content(body(ok)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("REQUESTED"))
                .andExpect(jsonPath("$.data.sessionId").value(77))
                .andReturn().getResponse().getContentAsString();
        long requestId = ((Number) JsonPath.read(out, "$.data.requestId")).longValue();
        assertTrue(((String) JsonPath.read(out, "$.data.requestNo")).startsWith("AR20261228"));
        assertEquals(List.of("TEXT", "IMAGE", "CALL"), JsonPath.read(out, "$.data.scope"));
        assertEquals("REQUESTED", jpaStatus(requestId));
        // 重复待审批 409
        mvc.perform(post("/admin/conversation-access").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content(body(ok)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.msg").value("该工单存在待审批的调阅申请"));
        // 权限：运营无 ACCESS_APPLY，审核员无任何权限
        mvc.perform(post("/admin/conversation-access").header("Authorization", "Bearer " + tokenFor(operator))
                        .contentType(MediaType.APPLICATION_JSON).content(body(ok)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/conversation-access").header("Authorization", "Bearer " + tokenFor(reviewer))
                        .contentType(MediaType.APPLICATION_JSON).content(body(ok)))
                .andExpect(status().isForbidden());
        // 参数校验
        Map<String, Object> bad = new LinkedHashMap<>(ok); bad.put("ticketId", "99999");
        mvc.perform(post("/admin/conversation-access").header("Authorization", "Bearer " + tokenFor(risk1))
                        .contentType(MediaType.APPLICATION_JSON).content(body(bad)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("工单不存在"));
        bad = new LinkedHashMap<>(ok); bad.put("orderId", "999"); bad.put("ticketId", "100");
        mvc.perform(post("/admin/conversation-access").header("Authorization", "Bearer " + tokenFor(risk1))
                        .contentType(MediaType.APPLICATION_JSON).content(body(bad)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("订单不存在"));
        bad = new LinkedHashMap<>(ok); bad.put("ticketId", "101");
        seedTicket(103L, "TK20261228000103", 1L, 66L, 88L, "OPEN", "OTHER");
        bad.put("ticketId", "103");
        mvc.perform(post("/admin/conversation-access").header("Authorization", "Bearer " + tokenFor(risk1))
                        .contentType(MediaType.APPLICATION_JSON).content(body(bad)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("订单与工单不匹配"));
        bad.put("ticketId", "100"); bad.put("orderId", "55"); bad.put("scope", "TEXT,VIDEO");
        mvc.perform(post("/admin/conversation-access").header("Authorization", "Bearer " + tokenFor(risk1))
                        .contentType(MediaType.APPLICATION_JSON).content(body(bad)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("scope 不合法"));
        bad.put("scope", "ALL"); bad.put("timeRange", "1Y");
        mvc.perform(post("/admin/conversation-access").header("Authorization", "Bearer " + tokenFor(risk1))
                        .contentType(MediaType.APPLICATION_JSON).content(body(bad)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("timeRange 不合法"));
        bad.put("timeRange", "ALL"); bad.put("reason", "");
        mvc.perform(post("/admin/conversation-access").header("Authorization", "Bearer " + tokenFor(risk1))
                        .contentType(MediaType.APPLICATION_JSON).content(body(bad)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("请填写调阅原因"));
    }

    private String jpaStatus(long requestId) { return accessStore.get(requestId).getStatus(); }

    @Test void accessReviewSelfBlockRejectReasonIdempotencyAndExpiry() throws Exception {
        Map<String, Object> apply = new LinkedHashMap<>();
        apply.put("ticketId", "100"); apply.put("orderId", "55"); apply.put("reason", "核对会话");
        apply.put("scope", "TEXT"); apply.put("timeRange", "24H");
        String riskApply = mvc.perform(post("/admin/conversation-access").header("Authorization", "Bearer " + tokenFor(risk1))
                        .contentType(MediaType.APPLICATION_JSON).content(body(apply)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long reqId = ((Number) JsonPath.read(riskApply, "$.data.requestId")).longValue();
        // 客服无 ACCESS_REVIEW
        mvc.perform(post("/admin/conversation-access/" + reqId + "/review").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isForbidden());
        // 申请人自审 403 AUTH_FORBIDDEN
        mvc.perform(post("/admin/conversation-access/" + reqId + "/review").header("Authorization", "Bearer " + tokenFor(risk1))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"))
                .andExpect(jsonPath("$.msg").value("申请人不可审批本人调阅申请"));
        // 非法 decision / 不存在
        mvc.perform(post("/admin/conversation-access/" + reqId + "/review").header("Authorization", "Bearer " + tokenFor(risk2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"MAYBE\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("decision 不合法"));
        mvc.perform(post("/admin/conversation-access/99999/review").header("Authorization", "Bearer " + tokenFor(risk2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("调阅申请不存在"));
        // 另一风控通过 → APPROVED + 24h
        String approve = mvc.perform(post("/admin/conversation-access/" + reqId + "/review").header("Authorization", "Bearer " + tokenFor(risk2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\",\"note\":\"范围合理\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andReturn().getResponse().getContentAsString();
        assertEquals("2026-12-29T10:00:00+08:00", JsonPath.read(approve, "$.data.expiresAt"));
        // 重复审批 409
        mvc.perform(post("/admin/conversation-access/" + reqId + "/review").header("Authorization", "Bearer " + tokenFor(risk2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVIEW_STATE_CONFLICT"));
        // 已过期：惰性置 EXPIRED 并返回 410
        accessStore.get(reqId).setExpiresAt(LocalDateTime.of(2026, 12, 28, 9, 0));
        mvc.perform(get("/admin/conversations/77/messages?requestId=" + reqId)
                        .header("Authorization", "Bearer " + tokenFor(risk1)).header("User-Agent", "JUnit"))
                .andExpect(status().isGone()).andExpect(jsonPath("$.code").value("ACCESS_EXPIRED"));
        assertEquals("EXPIRED", accessStore.get(reqId).getStatus());
        // 新申请 → 驳回缺原因 400，驳回后不可查看（403 ACCESS_NOT_APPROVED）
        seedTicket(104L, "TK20261228000104", 1L, 55L, 77L, "OPEN", "OTHER");
        apply.put("ticketId", "104");
        String second = mvc.perform(post("/admin/conversation-access").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content(body(apply)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long req2 = ((Number) JsonPath.read(second, "$.data.requestId")).longValue();
        mvc.perform(post("/admin/conversation-access/" + req2 + "/review").header("Authorization", "Bearer " + tokenFor(risk2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"REJECT\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REVIEW_REASON_REQUIRED"));
        mvc.perform(post("/admin/conversation-access/" + req2 + "/review").header("Authorization", "Bearer " + tokenFor(risk2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"REJECT\",\"note\":\"范围过大\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.expiresAt").doesNotExist());
        mvc.perform(get("/admin/conversations/77/messages?requestId=" + req2)
                        .header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_NOT_APPROVED"));
    }

    @Test void messagesViewWatermarkScopeSanitizesMediaAndWritesAccessLog() throws Exception {
        messages.add(msg(1L, 1, ImMessageRow.TYPE_TEXT, "老师您好"));
        messages.add(msg(2L, 2, ImMessageRow.TYPE_IMAGE, "{\"urls\":[\"https://cdn.example.com/raw/image.png\"]}"));
        messages.add(msg(3L, 3, ImMessageRow.TYPE_VOICE, "{\"url\":\"https://cdn.example.com/raw/voice.mp3\",\"durationSec\":12}"));
        messages.add(msg(4L, 4, ImMessageRow.TYPE_TEXT, "已撤回原文"));
        messages.get(3).setRecalledAt(LocalDateTime.of(2026, 12, 28, 9, 30));
        Map<String, Object> apply = new LinkedHashMap<>();
        apply.put("ticketId", "100"); apply.put("orderId", "55"); apply.put("reason", "核实投诉");
        apply.put("scope", "TEXT,IMAGE"); apply.put("timeRange", "ALL");
        String created = mvc.perform(post("/admin/conversation-access").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON).content(body(apply)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long reqId = ((Number) JsonPath.read(created, "$.data.requestId")).longValue();
        // 未审批不可查看
        mvc.perform(get("/admin/conversations/77/messages?requestId=" + reqId).header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_NOT_APPROVED"));
        // 审批通过
        mvc.perform(post("/admin/conversation-access/" + reqId + "/review").header("Authorization", "Bearer " + tokenFor(risk2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isOk());
        // 缺 requestId / 错误会话 / 非申请人 / 无权限角色
        mvc.perform(get("/admin/conversations/77/messages").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("调阅申请不存在"));
        mvc.perform(get("/admin/conversations/88/messages?requestId=" + reqId).header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_NOT_APPROVED"));
        mvc.perform(get("/admin/conversations/77/messages?requestId=" + reqId).header("Authorization", "Bearer " + tokenFor(risk2)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.msg").value("仅申请人可查看调阅内容"));
        mvc.perform(get("/admin/conversations/77/messages?requestId=" + reqId).header("Authorization", "Bearer " + tokenFor(operator)))
                .andExpect(status().isForbidden());
        // 申请人只读查看：TEXT + IMAGE（VOICE 不在 scope；撤回原文保留且 recalled=true）
        String view = mvc.perform(get("/admin/conversations/77/messages?requestId=" + reqId)
                        .header("Authorization", "Bearer " + tokenFor(cs))
                        .header("User-Agent", "JUnitBrowser/1.0").header("X-Forwarded-For", "10.0.0.8, 127.0.0.1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.readOnly").value(true))
                .andExpect(jsonPath("$.data.messages.length()").value(3))
                .andReturn().getResponse().getContentAsString();
        assertTrue(((String) JsonPath.read(view, "$.data.watermarkToken")).startsWith("WM."));
        assertTrue(((String) JsonPath.read(view, "$.data.watermarkText")).contains("客服甲(cs01)"));
        assertEquals("老师您好", JsonPath.read(view, "$.data.messages[0].content"));
        String imageContent = JsonPath.read(view, "$.data.messages[1].content");
        assertTrue(imageContent.contains("WATERMARK_ONLY") && imageContent.contains("\"imageCount\":1"), imageContent);
        assertFalse(view.contains("https://cdn.example.com"), view);
        assertEquals(Boolean.TRUE, JsonPath.read(view, "$.data.messages[2].recalled"));
        assertEquals("已撤回原文", JsonPath.read(view, "$.data.messages[2].content"));
        assertEquals(1, accessLogs.size());
        assertEquals("VIEW", accessLogs.get(0).get("action"));
        assertEquals(1, accessLogs.get(0).get("seqFrom"));
        assertEquals(4, accessLogs.get(0).get("seqTo"));
        assertEquals("10.0.0.8", accessLogs.get(0).get("ip"));
        assertEquals("JUnitBrowser/1.0", accessLogs.get(0).get("ua"));
    }

    private static String body(Object v) {
        try { return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(v); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
}