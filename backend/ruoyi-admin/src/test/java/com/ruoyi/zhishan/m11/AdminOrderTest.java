package com.ruoyi.zhishan.m11;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.admin.AdminAuthFilter;
import com.ruoyi.zhishan.admin.AdminDispatchRow;
import com.ruoyi.zhishan.admin.AdminOrderController;
import com.ruoyi.zhishan.admin.AdminOrderRow;
import com.ruoyi.zhishan.admin.AdminOrderService;
import com.ruoyi.zhishan.admin.AdminRoleRow;
import com.ruoyi.zhishan.admin.AdminService;
import com.ruoyi.zhishan.admin.AdminTokenService;
import com.ruoyi.zhishan.admin.AdminUserRow;
import com.ruoyi.zhishan.admin.mapper.AdminOrderMapper;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.evaluation.mapper.EvaluationMapper;
import com.ruoyi.zhishan.order.PaymentRecordRow;
import com.ruoyi.zhishan.order.RefundGateway;
import com.ruoyi.zhishan.order.RefundOrderRow;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.order.mapper.PaymentMapper;
import com.ruoyi.zhishan.order.mapper.RefundMapper;
import com.ruoyi.zhishan.serving.mapper.ServiceSessionMapper;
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

/** M11-TK046 订单/退款/派单管理 L1/L2：查询详情、小额直退、大额双人复核/同人拦截、驳回、派单监管、权限。 */
class AdminOrderTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T02:00:00Z"), ZoneOffset.UTC);
    private M11Fakes.AdminMapperFake adminMapper;
    private AdminOrderMapper mapper;
    private OrderMapper orders;
    private PaymentMapper payments;
    private RefundMapper refunds;
    private AdminTokenService tokens;
    private MockMvc mvc;
    private AdminUserRow cs;
    private AdminUserRow risk;
    private AdminUserRow finance;
    private AdminUserRow reviewer;
    private final Map<Long, RefundOrderRow> refundStore = new LinkedHashMap<>();
    private final AtomicLong refundSeq = new AtomicLong(70);
    private AdminOrderRow currentOrder;
    private RefundGateway gateway;

    @BeforeEach void setUp() {
        adminMapper = new M11Fakes.AdminMapperFake();
        mapper = mock(AdminOrderMapper.class);
        orders = mock(OrderMapper.class);
        payments = mock(PaymentMapper.class);
        refunds = mock(RefundMapper.class);
        EvaluationMapper evaluations = mock(EvaluationMapper.class);
        ServiceSessionMapper sessions = mock(ServiceSessionMapper.class);
        CounselorMapper counselors = mock(CounselorMapper.class);
        PhoneCipher phoneCipher = mock(PhoneCipher.class);
        gateway = mock(RefundGateway.class);
        when(phoneCipher.decrypt(anyString())).thenReturn("13800001234");
        when(gateway.refund(anyString(), anyString(), anyLong()))
                .thenAnswer(inv -> RefundGateway.RefundResult.ok("CHNRF-" + inv.getArgument(0)));
        tokens = new AdminTokenService("test-secret-0123456789abcdef", CLOCK);
        AdminService admin = new AdminService(adminMapper, tokens, CLOCK);
        AdminOrderService service = new AdminOrderService(admin, mapper, orders, payments, refunds, evaluations,
                sessions, counselors, gateway, phoneCipher, CLOCK, 50000L, 0.5);
        mvc = MockMvcBuilders.standaloneSetup(new AdminOrderController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AdminAuthFilter(tokens))
                .build();
        AdminRoleRow csRole = adminMapper.seedRole("CS", "客服", "[\"ORDER_READ\"]");
        AdminRoleRow riskRole = adminMapper.seedRole("RISK", "风控", "[\"ORDER_READ\",\"REFUND_REVIEW\"]");
        AdminRoleRow finRole = adminMapper.seedRole("FINANCE", "财务", "[\"ORDER_READ\",\"REFUND_REVIEW\"]");
        AdminRoleRow revRole = adminMapper.seedRole("REVIEWER", "审核员", "[\"REVIEW_READ\"]");
        cs = adminMapper.seedAdmin("cs01", "x", "客服甲", csRole, "ACTIVE");
        risk = adminMapper.seedAdmin("risk01", "x", "风控乙", riskRole, "ACTIVE");
        finance = adminMapper.seedAdmin("fin01", "x", "财务丙", finRole, "ACTIVE");
        reviewer = adminMapper.seedAdmin("rev01", "x", "审核丁", revRole, "ACTIVE");

        currentOrder = serviceOrder(5L, "ORD20261228000005", "CONSULT", "PENDING_CONSULT", 30000L);
        when(mapper.listServiceOrders(any(), any(), any())).thenAnswer(inv -> {
            List<AdminOrderRow> list = new ArrayList<>();
            if (currentOrder != null) list.add(currentOrder);
            return list;
        });
        when(mapper.listAssessmentOrders(any(), any())).thenReturn(List.of());
        when(mapper.findServiceOrder(5L)).thenAnswer(inv -> currentOrder);
        when(mapper.findAssessmentOrder(anyLong())).thenAnswer(inv -> {
            long id = inv.getArgument(0);
            if (id == 9L) {
                AdminOrderRow r = new AdminOrderRow();
                r.setOrderId(9L); r.setOrderNo("ASM20261228000009"); r.setType("ASSESSMENT"); r.setStatus("IN_PROGRESS");
                r.setUserId(2L); r.setUserNickname("测评用户"); r.setAssessmentId(3L); r.setAssessmentTitle("情绪测评");
                r.setPaidAmountCent(990L); r.setTotalAmountCent(990L); r.setPayChannel("WECHAT"); r.setPaymentNo("ASMPAY9");
                r.setPaidAt(LocalDateTime.of(2026, 12, 28, 9, 0)); r.setCreatedAt(LocalDateTime.of(2026, 12, 28, 9, 0));
                return r;
            }
            return null;
        });
        when(mapper.insertRefund(any())).thenAnswer(inv -> {
            RefundOrderRow r = inv.getArgument(0);
            r.setId(refundSeq.incrementAndGet());
            refundStore.put(r.getId(), r);
            return 1;
        });
        when(refunds.updateRefundNo(anyLong(), anyString(), any())).thenAnswer(inv -> {
            RefundOrderRow r = refundStore.get(inv.getArgument(0));
            if (r != null) r.setRefundNo(inv.getArgument(1));
            return 1;
        });
        when(refunds.assignReviewer(anyLong(), anyBoolean(), anyLong(), anyString(), any())).thenAnswer(inv -> {
            RefundOrderRow r = refundStore.get(inv.getArgument(0));
            if (r != null) { r.setNeedSecondReview(inv.getArgument(1)); r.setFirstReviewerId(inv.getArgument(2)); r.setReviewStage(inv.getArgument(3)); }
            return 1;
        });
        when(refunds.findById(anyLong())).thenAnswer(inv -> refundStore.get(inv.getArgument(0)));
        when(refunds.moveAdminStatus(anyLong(), anyString(), anyString(), anyString(), any(), any(), any())).thenAnswer(inv -> {
            RefundOrderRow r = refundStore.get(inv.getArgument(0));
            if (r == null || !inv.getArgument(1).equals(r.getStatus())) return 0;
            r.setStatus(inv.getArgument(2)); r.setReviewStage(inv.getArgument(3));
            if (inv.getArgument(4) != null) r.setSecondReviewerId(inv.getArgument(4));
            if (inv.getArgument(5) != null) r.setChannelRefundNo(inv.getArgument(5));
            r.setUpdatedAt(inv.getArgument(6));
            return 1;
        });
        when(refunds.countPending(anyLong(), anyString())).thenAnswer(inv -> refundStore.values().stream()
                .anyMatch(r -> inv.getArgument(1).equals(r.getOrderType()) && ((Number) inv.getArgument(0)).longValue() == r.getOrderId()
                        && "PENDING_REVIEW".equals(r.getStatus())) ? 1 : 0);
        when(refunds.sumRefunded(anyLong(), anyString())).thenAnswer(inv -> refundStore.values().stream()
                .filter(r -> inv.getArgument(1).equals(r.getOrderType()) && ((Number) inv.getArgument(0)).longValue() == r.getOrderId()
                        && "REFUNDED".equals(r.getStatus()))
                .mapToLong(r -> r.getAmountCent() == null ? 0 : r.getAmountCent()).sum());
        when(refunds.listByOrderAndType(anyLong(), anyString())).thenAnswer(inv -> refundStore.values().stream()
                .filter(r -> inv.getArgument(1).equals(r.getOrderType()) && ((Number) inv.getArgument(0)).longValue() == r.getOrderId()).toList());
        PaymentRecordRow pay = new PaymentRecordRow();
        pay.setId(33L); pay.setPaymentNo("PAY20261228000033"); pay.setOrderId(5L); pay.setChannel("WECHAT");
        pay.setAmountCent(30000L); pay.setStatus("SUCCESS"); pay.setPaidAt(LocalDateTime.of(2026, 12, 28, 8, 0));
        when(payments.findSuccessByOrder(anyLong())).thenReturn(pay);
        when(payments.findLatestByOrder(anyLong())).thenReturn(pay);
        when(mapper.listTimeline(anyString(), anyLong())).thenReturn(List.of());
        when(sessions.listRecordsByOrder(anyLong())).thenReturn(List.of());
        when(orders.insertTransitionLog(anyString(), anyLong(), any(), any(), any(), any(), any(), any())).thenReturn(1);
        when(orders.insertNotification(any())).thenReturn(1);
    }

    private static AdminOrderRow serviceOrder(Long id, String no, String type, String status, long paid) {
        AdminOrderRow r = new AdminOrderRow();
        r.setOrderId(id); r.setOrderNo(no); r.setType(type); r.setStatus(status);
        r.setUserId(1L); r.setUserNickname("小善"); r.setUserPhoneCipher("cipher"); r.setCounselorId(6L); r.setCounselorName("咨询师甲");
        r.setProductId(3L); r.setServiceMode("TEXT"); r.setQuantity("1"); r.setUsedCount("0");
        r.setUnitPriceCent(paid); r.setTotalAmountCent(paid); r.setDiscountCent(0L); r.setPaidAmountCent(paid);
        r.setCommissionRateBp(2000); r.setCounselorIncomeCent(paid * 80 / 100); r.setPayChannel("WECHAT");
        r.setPaidAt(LocalDateTime.of(2026, 12, 28, 8, 0)); r.setRefundStatus("NONE");
        r.setCreatedAt(LocalDateTime.of(2026, 12, 28, 7, 0)); r.setUpdatedAt(LocalDateTime.of(2026, 12, 28, 8, 0));
        return r;
    }

    private String tokenFor(AdminUserRow u) { return tokens.issue(u.getId(), u.getRoleCode()); }

    @Test void orderListFiltersPhoneMaskedAndDetail() throws Exception {
        String body = mvc.perform(get("/admin/orders?type=CONSULT&phoneSuffix=1234&page=1")
                        .header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andReturn().getResponse().getContentAsString();
        assertEquals("5", JsonPath.read(body, "$.data.items[0].orderId"));
        assertEquals("138****1234", JsonPath.read(body, "$.data.items[0].phoneMasked"));
        assertEquals("待咨询", JsonPath.read(body, "$.data.items[0].statusLabel"));
        assertEquals("300.00", JsonPath.read(body, "$.data.items[0].paidAmountYuan"));
        mvc.perform(get("/admin/orders?phoneSuffix=9999").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(get("/admin/orders?type=BAD").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("type 不合法"));
        mvc.perform(get("/admin/orders?status=BAD").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("status 不合法"));
        mvc.perform(get("/admin/orders?phoneSuffix=12").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("phoneSuffix 不合法"));
        mvc.perform(get("/admin/orders?page=0").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("page 不合法"));
        mvc.perform(get("/admin/orders").header("Authorization", "Bearer " + tokenFor(reviewer)))
                .andExpect(status().isForbidden());

        String detail = mvc.perform(get("/admin/orders/5").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals("ORD20261228000005", JsonPath.read(detail, "$.data.order.orderNo"));
        assertEquals("PAY20261228000033", JsonPath.read(detail, "$.data.payment.paymentNo"));
        assertEquals(0, ((List<?>) JsonPath.read(detail, "$.data.order.refunds")).size());
        assertNotNull(JsonPath.read(detail, "$.data.records"));
        assertNull(JsonPath.read(detail, "$.data.evaluation"));
        // 测评订单：A9 前缀
        String asm = mvc.perform(get("/admin/orders/A9").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals("ASSESSMENT", JsonPath.read(asm, "$.data.order.type"));
        assertEquals("未完成", JsonPath.read(asm, "$.data.order.statusLabel"));
        assertEquals("ASMPAY9", JsonPath.read(asm, "$.data.payment.paymentNo"));
        mvc.perform(get("/admin/orders/999").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("订单不存在"));
    }

    @Test void smallRefundAutoEffectiveWithValidations() throws Exception {
        String out = mvc.perform(post("/admin/refunds").header("Authorization", "Bearer " + tokenFor(cs))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"5\",\"responsibility\":\"COUNSELOR\",\"refundType\":\"PARTIAL\",\"amountCent\":10000,\"reason\":\"服务态度问题\",\"attachments\":[\"https://cdn/a.png\"]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals("REFUNDED", JsonPath.read(out, "$.data.status"));
        assertEquals(Boolean.FALSE, JsonPath.read(out, "$.data.needSecondReview"));
        verify(gateway).refund(anyString(), eq("WECHAT"), eq(10000L));
        verify(mapper).markServiceOrderRefunded(eq(5L), eq("ADMIN_REFUND"), eq("服务态度问题"), any());
        assertTrue(adminMapper.audits.stream().anyMatch(a -> "REFUND_APPLY".equals(a.getAction()) && "REFUND".equals(a.getTargetType())));
        

        // 校验：原因缺失 / 金额超可退 / 全额不等 / 责任方非法
        mvc.perform(post("/admin/refunds").header("Authorization", "Bearer " + tokenFor(cs)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"5\",\"responsibility\":\"USER\",\"refundType\":\"PARTIAL\",\"amountCent\":100}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("请填写退款原因"));
        mvc.perform(post("/admin/refunds").header("Authorization", "Bearer " + tokenFor(cs)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"5\",\"responsibility\":\"USER\",\"refundType\":\"PARTIAL\",\"amountCent\":30001,\"reason\":\"超\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("退款金额不能超过可退金额"));
        mvc.perform(post("/admin/refunds").header("Authorization", "Bearer " + tokenFor(cs)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"5\",\"responsibility\":\"USER\",\"refundType\":\"FULL\",\"amountCent\":15000,\"reason\":\"部分\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("全额退款金额须等于可退金额"));
        mvc.perform(post("/admin/refunds").header("Authorization", "Bearer " + tokenFor(cs)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"5\",\"responsibility\":\"BAD\",\"refundType\":\"PARTIAL\",\"amountCent\":100,\"reason\":\"x\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("responsibility 不合法"));
        currentOrder.setStatus("REFUNDED"); currentOrder.setRefundStatus("REFUNDED");
        // 订单已退款后再申请 → 409
        mvc.perform(post("/admin/refunds").header("Authorization", "Bearer " + tokenFor(cs)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"5\",\"responsibility\":\"USER\",\"refundType\":\"PARTIAL\",\"amountCent\":100,\"reason\":\"重复\"}"))
                .andExpect(status().isConflict());
    }

    @Test void largeRefundNeedsSecondReviewAndSameReviewerBlocked() throws Exception {
        currentOrder = serviceOrder(5L, "ORD20261228000005", "CONSULT", "PENDING_CONSULT", 100000L);
        String create = mvc.perform(post("/admin/refunds").header("Authorization", "Bearer " + tokenFor(risk))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"5\",\"responsibility\":\"PLATFORM\",\"refundType\":\"PARTIAL\",\"amountCent\":50000,\"reason\":\"纠纷仲裁\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals("PENDING_REVIEW", JsonPath.read(create, "$.data.status"));
        assertEquals(Boolean.TRUE, JsonPath.read(create, "$.data.needSecondReview"));
        int refundId = (int) JsonPath.read(create, "$.data.refundId");
        verify(gateway, never()).refund(anyString(), anyString(), anyLong());
        // 再次申请待审核冲突
        mvc.perform(post("/admin/refunds").header("Authorization", "Bearer " + tokenFor(cs)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"5\",\"responsibility\":\"USER\",\"refundType\":\"PARTIAL\",\"amountCent\":100,\"reason\":\"重复申请\"}"))
                .andExpect(status().isConflict());
        // 发起人自审 → 409 REFUND_SAME_REVIEWER
        mvc.perform(post("/admin/refunds/" + refundId + "/review").header("Authorization", "Bearer " + tokenFor(risk))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\",\"reasonCode\":\"OK\",\"note\":\"同意\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("REFUND_SAME_REVIEWER"));
        // 财务复核通过 → 渠道退款完成
        String approve = mvc.perform(post("/admin/refunds/" + refundId + "/review").header("Authorization", "Bearer " + tokenFor(finance))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\",\"reasonCode\":\"OK\",\"note\":\"同意退款\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals("REFUNDED", JsonPath.read(approve, "$.data.status"));
        assertEquals(finance.getId().intValue(), ((Number) JsonPath.read(approve, "$.data.secondReviewerId")).intValue());
        verify(gateway).refund(anyString(), eq("WECHAT"), eq(50000L));
        verify(mapper).markServiceOrderRefunded(eq(5L), eq("ADMIN_REFUND"), eq("纠纷仲裁"), any());
        assertTrue(adminMapper.audits.stream().anyMatch(a -> "REFUND_REVIEW".equals(a.getAction())
                && a.getDetail().contains("APPROVE") && a.getDetail().contains("REFUNDED")));
        // 已处理再复核 → 409
        mvc.perform(post("/admin/refunds/" + refundId + "/review").header("Authorization", "Bearer " + tokenFor(finance))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isConflict());
    }

    @Test void rejectClosesWithoutChannelRefund() throws Exception {
        currentOrder = serviceOrder(5L, "ORD20261228000005", "CONSULT", "PENDING_CONSULT", 100000L);
        String create = mvc.perform(post("/admin/refunds").header("Authorization", "Bearer " + tokenFor(risk))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"5\",\"responsibility\":\"USER\",\"refundType\":\"FULL\",\"amountCent\":100000,\"reason\":\"全额退款\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int refundId = (int) JsonPath.read(create, "$.data.refundId");
        // 驳回缺原因 → 400 REVIEW_REASON_REQUIRED
        mvc.perform(post("/admin/refunds/" + refundId + "/review").header("Authorization", "Bearer " + tokenFor(finance))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"REJECT\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REVIEW_REASON_REQUIRED"));
        // 非法 decision / 不存在
        mvc.perform(post("/admin/refunds/" + refundId + "/review").header("Authorization", "Bearer " + tokenFor(finance))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"MAYBE\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("decision 不合法"));
        mvc.perform(post("/admin/refunds/9999/review").header("Authorization", "Bearer " + tokenFor(finance))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("退款单不存在"));
        String reject = mvc.perform(post("/admin/refunds/" + refundId + "/review").header("Authorization", "Bearer " + tokenFor(finance))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECT\",\"reasonCode\":\"NO_EVIDENCE\",\"note\":\"无证据证明需退款\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals("REJECTED", JsonPath.read(reject, "$.data.status"));
        verify(gateway, never()).refund(anyString(), anyString(), anyLong());
        verify(mapper, never()).markServiceOrderRefunded(anyLong(), anyString(), anyString(), any());
        assertTrue(adminMapper.audits.stream().anyMatch(a -> "REFUND_REVIEW".equals(a.getAction())
                && a.getDetail().contains("REJECT") && a.getDetail().contains("NO_EVIDENCE")));
    }

    @Test void dispatchRecordsFiltersAbnormalAndValidation() throws Exception {
        AdminDispatchRow row = new AdminDispatchRow();
        row.setDispatchId(11L); row.setOrderId(5L); row.setOrderNo("ORD20261228000005"); row.setCounselorId(6L);
        row.setCounselorName("倾听师甲"); row.setStatus("FAILED_TIMEOUT"); row.setFailReason("接单超时");
        row.setCreatedAt(LocalDateTime.of(2026, 12, 28, 9, 0));
        row.setTimeoutAt(LocalDateTime.of(2026, 12, 28, 9, 1));
        when(mapper.countDispatchRecords(eq("FAILED_TIMEOUT"), eq(6L), any())).thenReturn(1);
        when(mapper.listDispatchRecords(eq("FAILED_TIMEOUT"), eq(6L), any(), eq(0), eq(20))).thenReturn(List.of(row));
        String out = mvc.perform(get("/admin/dispatch-records?status=FAILED_TIMEOUT&counselorId=6&timeRange=7D&page=1")
                        .header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(1, ((Number) JsonPath.read(out, "$.data.total")).intValue());
        assertEquals("接单失败：超时接单", JsonPath.read(out, "$.data.items[0].statusLabel"));
        assertEquals(Boolean.TRUE, JsonPath.read(out, "$.data.items[0].abnormal"));
        assertEquals(60, ((Number) JsonPath.read(out, "$.data.items[0].waitSeconds")).intValue());
        mvc.perform(get("/admin/dispatch-records?status=BAD").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("status 不合法"));
        mvc.perform(get("/admin/dispatch-records?counselorId=abc").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("counselorId 不合法"));
        mvc.perform(get("/admin/dispatch-records?timeRange=1Y").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("timeRange 不合法"));
        mvc.perform(get("/admin/dispatch-records").header("Authorization", "Bearer " + tokenFor(reviewer)))
                .andExpect(status().isForbidden());
    }
}
