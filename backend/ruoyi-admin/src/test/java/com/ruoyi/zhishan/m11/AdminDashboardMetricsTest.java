package com.ruoyi.zhishan.m11;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ruoyi.zhishan.admin.AdminAuthFilter;
import com.ruoyi.zhishan.admin.AdminDashboardController;
import com.ruoyi.zhishan.admin.AdminDashboardService;
import com.ruoyi.zhishan.admin.AdminPasswordHasher;
import com.ruoyi.zhishan.admin.AdminRoleRow;
import com.ruoyi.zhishan.admin.AdminService;
import com.ruoyi.zhishan.admin.AdminTokenService;
import com.ruoyi.zhishan.admin.AdminUserRow;
import com.ruoyi.zhishan.admin.mapper.AdminDashboardMetricsMapper;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M11-TK050 运营数据看板 L1/L2：区间/筛选校验、指标口径、五类专项看板与角色数据范围裁剪（API-ADMIN-03 扩展）。 */
class AdminDashboardMetricsTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T02:00:00Z"), ZoneOffset.UTC); // 上海 10:00
    private M11Fakes.AdminMapperFake mapper;
    private M11Fakes.AdminDashboardMapperFake dash;
    private AdminDashboardMetricsMapper metrics;
    private AdminTokenService tokens;
    private MockMvc mvc;
    private AdminRoleRow operatorRole;
    private AdminRoleRow financeRole;
    private AdminRoleRow viewerRole;
    private AdminRoleRow superRole;

    @BeforeEach void setUp() {
        mapper = new M11Fakes.AdminMapperFake();
        dash = new M11Fakes.AdminDashboardMapperFake();
        metrics = Mockito.mock(AdminDashboardMetricsMapper.class);
        operatorRole = mapper.seedRole("OPERATOR", "运营", "[\"DASHBOARD_READ\",\"USER_READ\",\"COUNSELOR_READ\",\"REVIEW_READ\",\"ORDER_READ\",\"TICKET_READ\",\"EXPORT\"]");
        financeRole = mapper.seedRole("FINANCE", "财务", "[\"DASHBOARD_READ\",\"ORDER_READ\",\"WITHDRAWAL_READ\",\"RECONCILIATION_READ\",\"EXPORT\"]");
        viewerRole = mapper.seedRole("VIEWER", "只读看板", "[\"DASHBOARD_READ\"]");
        superRole = mapper.seedRole("SUPER_ADMIN", "超级管理员", "[\"*\"]");
        tokens = new AdminTokenService("test-secret-0123456789abcdef", CLOCK);
        AdminService admin = new AdminService(mapper, tokens, CLOCK);
        AdminDashboardService service = new AdminDashboardService(admin, dash, metrics, CLOCK);
        mvc = MockMvcBuilders.standaloneSetup(new AdminDashboardController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AdminAuthFilter(tokens))
                .build();
        dash.todayOrders = 5;
        dash.todayPaidCent = 12345;
        dash.onlineCounselors = 2;
        dash.onlineListeners = 1;

        when(metrics.orderStats(any(), any(), any(), any(), any())).thenReturn(map(
                "totalOrders", 10L, "gmvCent", 100000L, "canceledOrders", 1L, "consultOrders", 6L, "listeningOrders", 4L));
        when(metrics.paidStats(any(), any(), any(), any(), any())).thenReturn(map("paidOrderCount", 4L, "paidAmountCent", 80000L));
        when(metrics.refundStats(any(), any(), any(), any(), any())).thenReturn(map("refundCount", 1L, "refundAmountCent", 5000L));
        when(metrics.commissionCent(any(), any(), any(), any(), any())).thenReturn(8000L);
        when(metrics.ordersByType(any(), any(), any(), any(), any())).thenReturn(List.of(
                map("dim", "CONSULT", "cnt", 6L, "amountCent", 60000L), map("dim", "LISTENING", "cnt", 4L, "amountCent", 40000L)));
        when(metrics.ordersByStatus(any(), any(), any(), any(), any())).thenReturn(List.of(
                map("dim", "COMPLETED", "cnt", 5L, "amountCent", 50000L)));
        when(metrics.ordersByServiceMode(any(), any(), any(), any(), any())).thenReturn(List.of(
                map("dim", "TEXT", "cnt", 3L, "amountCent", 30000L), map("dim", "UNKNOWN", "cnt", 1L, "amountCent", 1000L)));
        when(metrics.listeningDispatchStats(any(), any(), any())).thenReturn(map(
                "totalDispatches", 5L, "accepted", 3L, "failedTimeout", 1L, "canceled", 0L, "waiting", 1L, "avgAcceptSeconds", 12.0));
        when(metrics.counselorSnapshot()).thenReturn(map("totalCounselors", 15L));
        when(metrics.counselorCertStats(any(), any())).thenReturn(map(
                "certApps", 4L, "certApproved", 3L, "certRejected", 1L, "certPending", 0L));
        when(metrics.avgDispatchAcceptSeconds(any(), any())).thenReturn(25.5);
        when(metrics.topCounselors(any(), any(), any(), any(), any())).thenReturn(List.of(
                map("counselorId", 7L, "counselorName", "林咨询师", "orderCount", 3L, "paidAmountCent", 30000L, "rating", "4.8")));
        when(metrics.evaluationStats(any(), any(), any(), any(), any())).thenReturn(map(
                "total", 4L, "avgRating", 4.25, "goodCount", 3L));
        when(metrics.evaluationDistribution(any(), any(), any(), any(), any())).thenReturn(List.of(
                map("rating", 5, "cnt", 2L), map("rating", 4, "cnt", 1L), map("rating", 2, "cnt", 1L)));
        when(metrics.complaintStats(any(), any())).thenReturn(map("total", 2L, "resolvedCount", 1L, "openCount", 1L));
        when(metrics.complaintsByType(any(), any())).thenReturn(List.of(map("dim", "SERVICE", "cnt", 2L)));
        when(metrics.withdrawalStats(any(), any())).thenReturn(map("paidCent", 12000L, "paidCount", 3L, "failedCount", 1L));
        when(metrics.reconDiffSummary(any(), any(), any())).thenReturn(map("diffCount", 1L, "diffAmountCent", 500L));
    }

    private String tokenFor(String login, AdminRoleRow role) {
        AdminUserRow u = mapper.seedAdmin(login, AdminPasswordHasher.hash("Pass@1234"), login, role, "ACTIVE");
        return tokens.issue(u.getId(), role.getCode());
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }

    @Test void validatesRangeAndFiltersAndPassesBounds() throws Exception {
        String op = tokenFor("op1", operatorRole);
        mvc.perform(get("/admin/dashboard?range=BAD").header("Authorization", "Bearer " + op))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        mvc.perform(get("/admin/dashboard?range=7D&bizType=BAD").header("Authorization", "Bearer " + op))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/admin/dashboard?serviceMode=HOLO").header("Authorization", "Bearer " + op))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/admin/dashboard?channel=APP").header("Authorization", "Bearer " + op))
                .andExpect(status().isBadRequest());
        // CUSTOM 校验：缺 from/to、from>to、to 晚于今天、跨度超过 366 天
        mvc.perform(get("/admin/dashboard?range=CUSTOM").header("Authorization", "Bearer " + op))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/admin/dashboard?range=CUSTOM&from=2026-12-30&to=2026-12-28").header("Authorization", "Bearer " + op))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/admin/dashboard?range=CUSTOM&from=2026-12-01&to=2026-12-29").header("Authorization", "Bearer " + op))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/admin/dashboard?range=CUSTOM&from=2025-01-01&to=2026-12-28").header("Authorization", "Bearer " + op))
                .andExpect(status().isBadRequest());

        // 7D 默认：上海今天 2026-12-28，区间 2026-12-22 00:00 ~ 2026-12-29 00:00
        mvc.perform(get("/admin/dashboard?range=7D").header("Authorization", "Bearer " + op))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.range.key").value("7D"))
                .andExpect(jsonPath("$.data.range.label").value("近 7 日"))
                .andExpect(jsonPath("$.data.range.fromDate").value("2026-12-22"))
                .andExpect(jsonPath("$.data.range.toDate").value("2026-12-28"))
                .andExpect(jsonPath("$.data.filters.bizType").value("ALL"))
                .andExpect(jsonPath("$.data.filters.serviceMode").value("ALL"))
                .andExpect(jsonPath("$.data.filters.channel").value("ALL"));
        verify(metrics).orderStats(eq(LocalDateTime.of(2026, 12, 22, 0, 0)), eq(LocalDateTime.of(2026, 12, 29, 0, 0)),
                eq(null), eq(null), eq(null));

        // CUSTOM + 业务类型/服务方式/支付渠道筛选，参数规范化为大写并透传 Mapper
        mvc.perform(get("/admin/dashboard?range=CUSTOM&from=2026-12-01&to=2026-12-15&bizType=consult&serviceMode=video&channel=alipay")
                        .header("Authorization", "Bearer " + op))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.range.fromDate").value("2026-12-01"))
                .andExpect(jsonPath("$.data.range.toDate").value("2026-12-15"))
                .andExpect(jsonPath("$.data.filters.bizType").value("CONSULT"))
                .andExpect(jsonPath("$.data.filters.serviceMode").value("VIDEO"))
                .andExpect(jsonPath("$.data.filters.channel").value("ALIPAY"))
                .andExpect(jsonPath("$.data.metrics.gmvCent").value(100000));
        ArgumentCaptor<LocalDateTime> fromCap = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(metrics).paidStats(fromCap.capture(), eq(LocalDateTime.of(2026, 12, 16, 0, 0)),
                eq("CONSULT"), eq("VIDEO"), eq("ALIPAY"));
        assertEquals(LocalDateTime.of(2026, 12, 1, 0, 0), fromCap.getValue());
        // 默认 TODAY
        mvc.perform(get("/admin/dashboard").header("Authorization", "Bearer " + op))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.range.key").value("TODAY"))
                .andExpect(jsonPath("$.data.range.fromDate").value("2026-12-28"))
                .andExpect(jsonPath("$.data.range.toDate").value("2026-12-28"));
    }

    @Test void operatorSeesMetricsAndBoardsWithFinanceRestricted() throws Exception {
        String op = tokenFor("op2", operatorRole);
        String body = mvc.perform(get("/admin/dashboard?range=7D&bizType=ALL&serviceMode=ALL&channel=ALL")
                        .header("Authorization", "Bearer " + op))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.metrics.gmvCent").value(100000))
                .andExpect(jsonPath("$.data.metrics.paidAmountCent").value(80000))
                .andExpect(jsonPath("$.data.metrics.paidOrderCount").value(4))
                .andExpect(jsonPath("$.data.metrics.avgOrderValueCent").value(20000))
                .andExpect(jsonPath("$.data.metrics.cancelRate").value(0.1))
                .andExpect(jsonPath("$.data.metrics.refundRate").value(0.0625))
                .andExpect(jsonPath("$.data.metrics.refundCount").value(1))
                .andExpect(jsonPath("$.data.metrics.consultOrderCount").value(6))
                .andExpect(jsonPath("$.data.metrics.listeningOrderCount").value(4))
                .andExpect(jsonPath("$.data.metrics.onlineCounselors").value(2))
                .andExpect(jsonPath("$.data.metrics.onlineListeners").value(1))
                .andExpect(jsonPath("$.data.metrics.listeningAcceptRate").value(0.6))
                .andExpect(jsonPath("$.data.metrics.avgFirstResponseSeconds").value(12.0))
                .andExpect(jsonPath("$.data.metrics.avgRating").value(4.25))
                .andExpect(jsonPath("$.data.metrics.goodReviewRate").value(0.75))
                .andExpect(jsonPath("$.data.metrics.withdrawalSuccessRate").doesNotExist())
                .andExpect(jsonPath("$.data.metrics.complaintCount").value(2))
                .andExpect(jsonPath("$.data.metrics.complaintRate").value(0.2))
                .andExpect(jsonPath("$.data.boards.orders.byType[0].value").value("CONSULT"))
                .andExpect(jsonPath("$.data.boards.orders.byType[0].label").value("咨询订单"))
                .andExpect(jsonPath("$.data.boards.orders.byStatus[0].label").value("已完成"))
                .andExpect(jsonPath("$.data.boards.orders.byServiceMode[1].label").value("未指定"))
                .andExpect(jsonPath("$.data.boards.counselors.totalCounselors").value(15))
                .andExpect(jsonPath("$.data.boards.counselors.certApprovalRate").value(0.75))
                .andExpect(jsonPath("$.data.boards.counselors.avgResponseSeconds").value(25.5))
                .andExpect(jsonPath("$.data.boards.counselors.topCounselors[0].counselorName").value("林咨询师"))
                .andExpect(jsonPath("$.data.boards.listening.totalDispatches").value(5))
                .andExpect(jsonPath("$.data.boards.listening.successRate").value(0.6))
                .andExpect(jsonPath("$.data.boards.listening.timeoutRate").value(0.2))
                .andExpect(jsonPath("$.data.boards.evaluationsComplaints.evaluation.total").value(4))
                .andExpect(jsonPath("$.data.boards.evaluationsComplaints.evaluation.distribution[0].rating").value(1))
                .andExpect(jsonPath("$.data.boards.evaluationsComplaints.evaluation.distribution[4].count").value(2))
                .andExpect(jsonPath("$.data.boards.evaluationsComplaints.complaint.total").value(2))
                .andExpect(jsonPath("$.data.boards.evaluationsComplaints.complaint.closedRate").value(0.5))
                .andExpect(jsonPath("$.data.boards.evaluationsComplaints.complaint.byType[0].label").value("服务问题"))
                .andExpect(jsonPath("$.data.boards.finance").doesNotExist())
                .andExpect(jsonPath("$.data.restrictedBoards[0]").value("finance"))
                .andExpect(jsonPath("$.data.metricDefinitions.gmvCent").exists())
                .andExpect(jsonPath("$.data.metricDefinitions.channel").exists())
                // 旧字段向后兼容
                .andExpect(jsonPath("$.data.overview.todayOrders").value(5))
                .andExpect(jsonPath("$.data.todos").isArray())
                .andReturn().getResponse().getContentAsString();
        assertTrue(body.contains("\"definitions\"") || body.contains("\"metricDefinitions\""));
        assertTrue(body.contains("客户端渠道"));
        // 运营不触发财务/对账 Mapper
        verify(metrics, Mockito.never()).reconDiffSummary(any(), any(), any());
        verify(metrics, Mockito.never()).commissionCent(any(), any(), any(), any(), any());
        verify(metrics, Mockito.never()).withdrawalStats(any(), any());
    }

    @Test void financeAndMinimalRoleTrimDataScope() throws Exception {
        String fin = tokenFor("fin2", financeRole);
        mvc.perform(get("/admin/dashboard?range=30D&channel=WECHAT").header("Authorization", "Bearer " + fin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.range.fromDate").value("2026-11-29"))
                .andExpect(jsonPath("$.data.range.toDate").value("2026-12-28"))
                .andExpect(jsonPath("$.data.boards.finance.incomeCent").value(80000))
                .andExpect(jsonPath("$.data.boards.finance.commissionCent").value(8000))
                .andExpect(jsonPath("$.data.boards.finance.refundCent").value(5000))
                .andExpect(jsonPath("$.data.boards.finance.withdrawalCent").value(12000))
                .andExpect(jsonPath("$.data.boards.finance.reconDiffCount").value(1))
                .andExpect(jsonPath("$.data.boards.finance.reconDiffAmountCent").value(500))
                .andExpect(jsonPath("$.data.boards.finance.restrictedParts").doesNotExist())
                .andExpect(jsonPath("$.data.boards.counselors").doesNotExist())
                .andExpect(jsonPath("$.data.boards.orders").exists())
                .andExpect(jsonPath("$.data.boards.listening").exists())
                .andExpect(jsonPath("$.data.boards.evaluationsComplaints.evaluation").exists())
                .andExpect(jsonPath("$.data.boards.evaluationsComplaints.complaint").doesNotExist())
                .andExpect(jsonPath("$.data.boards.evaluationsComplaints.restrictedParts[0]").value("complaint"))
                .andExpect(jsonPath("$.data.restrictedBoards[0]").value("counselors"))
                .andExpect(jsonPath("$.data.metrics.onlineCounselors").doesNotExist())
                .andExpect(jsonPath("$.data.metrics.newUsers").doesNotExist())
                .andExpect(jsonPath("$.data.metrics.complaintCount").doesNotExist())
                .andExpect(jsonPath("$.data.metrics.withdrawalSuccessRate").value(0.75));
        verify(metrics).reconDiffSummary(LocalDate.of(2026, 11, 29), LocalDate.of(2026, 12, 28), "WECHAT");
        verify(metrics, Mockito.never()).counselorCertStats(any(), any());
        verify(metrics, Mockito.never()).complaintStats(any(), any());

        // 仅 DASHBOARD_READ：无任何业务读权限 → 全部专项看板裁剪，仅返回 range/空 boards
        String viewer = tokenFor("viewer2", viewerRole);
        mvc.perform(get("/admin/dashboard?range=7D").header("Authorization", "Bearer " + viewer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.boards").isEmpty())
                .andExpect(jsonPath("$.data.restrictedBoards.length()").value(5))
                .andExpect(jsonPath("$.data.metrics.range").value("7D"))
                .andExpect(jsonPath("$.data.metrics.gmvCent").doesNotExist())
                .andExpect(jsonPath("$.data.metrics.withdrawalSuccessRate").doesNotExist());
    }

    @Test void zeroDenominatorsYieldZeroNotNaN() throws Exception {
        // 无数据场景：分母为 0 时比率为 0、不为 NaN/null
        when(metrics.orderStats(any(), any(), any(), any(), any())).thenReturn(map(
                "totalOrders", 0L, "gmvCent", 0L, "canceledOrders", 0L, "consultOrders", 0L, "listeningOrders", 0L));
        when(metrics.paidStats(any(), any(), any(), any(), any())).thenReturn(map("paidOrderCount", 0L, "paidAmountCent", 0L));
        when(metrics.refundStats(any(), any(), any(), any(), any())).thenReturn(map("refundCount", 0L, "refundAmountCent", 0L));
        when(metrics.listeningDispatchStats(any(), any(), any())).thenReturn(map(
                "totalDispatches", 0L, "accepted", 0L, "failedTimeout", 0L, "canceled", 0L, "waiting", 0L, "avgAcceptSeconds", 0.0));
        when(metrics.evaluationStats(any(), any(), any(), any(), any())).thenReturn(map("total", 0L, "avgRating", 0.0, "goodCount", 0L));
        when(metrics.counselorCertStats(any(), any())).thenReturn(map(
                "certApps", 0L, "certApproved", 0L, "certRejected", 0L, "certPending", 0L));
        when(metrics.withdrawalStats(any(), any())).thenReturn(map("paidCent", 0L, "paidCount", 0L, "failedCount", 0L));
        when(metrics.complaintStats(any(), any())).thenReturn(map("total", 0L, "resolvedCount", 0L, "openCount", 0L));
        String sup = tokenFor("sup3", superRole);
        String body = mvc.perform(get("/admin/dashboard?range=7D").header("Authorization", "Bearer " + sup))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.metrics.avgOrderValueCent").value(0))
                .andExpect(jsonPath("$.data.metrics.cancelRate").value(0.0))
                .andExpect(jsonPath("$.data.metrics.refundRate").value(0.0))
                .andExpect(jsonPath("$.data.metrics.listeningAcceptRate").value(0.0))
                .andExpect(jsonPath("$.data.metrics.goodReviewRate").value(0.0))
                .andExpect(jsonPath("$.data.metrics.withdrawalSuccessRate").value(0.0))
                .andExpect(jsonPath("$.data.metrics.complaintRate").value(0.0))
                .andExpect(jsonPath("$.data.boards.counselors.certApprovalRate").value(0.0))
                .andExpect(jsonPath("$.data.boards.listening.timeoutRate").value(0.0))
                .andExpect(jsonPath("$.data.boards.evaluationsComplaints.complaint.closedRate").value(0.0))
                .andReturn().getResponse().getContentAsString();
        assertFalse(body.contains("NaN"));
        assertFalse(body.contains("Infinity"));
    }
}