package com.ruoyi.zhishan.m11;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.admin.AdminAuthFilter;
import com.ruoyi.zhishan.admin.AdminDashboardController;
import com.ruoyi.zhishan.admin.AdminDashboardService;
import com.ruoyi.zhishan.admin.AdminPasswordHasher;
import com.ruoyi.zhishan.admin.AdminRoleRow;
import com.ruoyi.zhishan.admin.AdminService;
import com.ruoyi.zhishan.admin.AdminTokenService;
import com.ruoyi.zhishan.admin.AdminUserRow;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M11-TK042 工作台 L1/L2：待办聚合/SLA 置顶/权限裁剪/过滤校验（API-ADMIN-03）。 */
class AdminDashboardTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T02:00:00Z"), ZoneOffset.UTC); // 上海 10:00
    private M11Fakes.AdminMapperFake mapper;
    private M11Fakes.AdminDashboardMapperFake dash;
    private AdminTokenService tokens;
    private MockMvc mvc;
    private AdminRoleRow superRole;

    @BeforeEach void setUp() {
        mapper = new M11Fakes.AdminMapperFake();
        dash = new M11Fakes.AdminDashboardMapperFake();
        superRole = mapper.seedRole("SUPER_ADMIN", "超级管理员", "[\"*\"]");
        tokens = new AdminTokenService("test-secret-0123456789abcdef", CLOCK);
        AdminService admin = new AdminService(mapper, tokens, CLOCK);
        AdminDashboardService service = new AdminDashboardService(admin, dash, CLOCK);
        mvc = MockMvcBuilders.standaloneSetup(new AdminDashboardController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AdminAuthFilter(tokens))
                .build();
        dash.todayOrders = 5;
        dash.todayPaidCent = 12345;
        dash.todayRefundCent = 500;
        dash.todayNewUsers = 3;
        dash.onlineCounselors = 2;
        dash.onlineListeners = 1;
        dash.certs.add(dash.todo(1, "REAL_NAME", LocalDateTime.of(2026, 12, 25, 9, 0), null)); // 超期
        dash.profiles.add(dash.todo(2, "TRAINING", LocalDateTime.of(2026, 12, 28, 7, 0), null)); // 剩 14h 正常
        dash.products.add(dash.todo(3, "首次咨询", LocalDateTime.of(2026, 12, 27, 20, 30), null)); // 剩 10.5h 正常
        dash.contents.add(dash.todo(4, "焦虑自助指南", LocalDateTime.of(2026, 12, 27, 11, 30), null)); // 剩 1.5h 紧急
        dash.withdrawals.add(dash.todo(5, "WD-001", LocalDateTime.of(2026, 12, 28, 8, 0), null));
        dash.refunds.add(dash.todo(6, "RF-001", LocalDateTime.of(2026, 12, 28, 9, 30), null));
        dash.dispatches.add(dash.todo(7, "订单 #99", LocalDateTime.of(2026, 12, 27, 9, 59, 50),
                LocalDateTime.of(2026, 12, 27, 10, 0, 10))); // 超期
    }

    private String tokenFor(String login, AdminRoleRow role) {
        AdminUserRow u = mapper.seedAdmin(login, AdminPasswordHasher.hash("Pass@1234"), login, role, "ACTIVE");
        return tokens.issue(u.getId(), role.getCode());
    }

    @Test void superAdminGetsAllOverviewTodosSortedAndSummary() throws Exception {
        String token = tokenFor("admin", superRole);
        String body = mvc.perform(get("/admin/dashboard").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overview.todayOrders").value(5))
                .andExpect(jsonPath("$.data.overview.todayPaidAmountCent").value(12345))
                .andExpect(jsonPath("$.data.overview.todayPaidAmountYuan").value("123.45"))
                .andExpect(jsonPath("$.data.overview.todayRefundAmountCent").value(500))
                .andExpect(jsonPath("$.data.overview.todayNewUsers").value(3))
                .andExpect(jsonPath("$.data.overview.onlineCounselors").value(2))
                .andExpect(jsonPath("$.data.overview.onlineListeners").value(1))
                .andExpect(jsonPath("$.data.todos.length()").value(7))
                .andExpect(jsonPath("$.data.todoSummary.CERT").value(1))
                .andExpect(jsonPath("$.data.todoSummary.TICKET").value(0))
                .andExpect(jsonPath("$.data.todoSummary.total").value(7))
                .andExpect(jsonPath("$.data.todoSummary.overdueCount").value(2))
                .andExpect(jsonPath("$.data.todoSummary.urgentCount").value(3))
                .andReturn().getResponse().getContentAsString();
        // 超期置顶：CERT(12-25) → DISPATCH(12-27 09:59:50) → URGENT CONTENT → 其余 NORMAL
        assertEquals("OVERDUE", JsonPath.read(body, "$.data.todos[0].urgency"));
        assertEquals("CERT", JsonPath.read(body, "$.data.todos[0].type"));
        assertEquals("/admin/reviews?type=CERT&id=1", JsonPath.read(body, "$.data.todos[0].link"));
        assertEquals("DISPATCH", JsonPath.read(body, "$.data.todos[1].type"));
        assertEquals("OVERDUE", JsonPath.read(body, "$.data.todos[1].urgency"));
        assertEquals("CONTENT", JsonPath.read(body, "$.data.todos[2].type"));
        assertEquals("URGENT", JsonPath.read(body, "$.data.todos[2].urgency"));
        assertTrue(((Number) JsonPath.read(body, "$.data.todos[0].remainingSeconds")).longValue() < 0);
        assertEquals(List.of("ORDER_QUERY", "REVIEW_QUEUE", "TICKET_CREATE", "WITHDRAWAL_REVIEW",
                        "ACCESS_APPLY", "CONFIG_VIEW"),
                ((List<?>) JsonPath.read(body, "$.data.entries")).stream()
                        .map(o -> ((Map<?, ?>) o).get("key")).toList());
    }

    @Test void typeAndUrgencyFiltersAndValidation() throws Exception {
        String token = tokenFor("admin", superRole);
        String refundOnly = mvc.perform(get("/admin/dashboard?type=refund").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.todos.length()").value(1))
                .andExpect(jsonPath("$.data.todos[0].type").value("REFUND"))
                .andExpect(jsonPath("$.data.todos[0].link").value("/admin/refunds/6"))
                .andReturn().getResponse().getContentAsString();
        assertEquals("REFUND", JsonPath.read(refundOnly, "$.data.todos[0].type"));
        mvc.perform(get("/admin/dashboard?urgency=OVERDUE").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.todos.length()").value(2))
                .andExpect(jsonPath("$.data.todos[0].overdue").value(true))
                .andExpect(jsonPath("$.data.todos[1].overdue").value(true));
        mvc.perform(get("/admin/dashboard?urgency=NORMAL").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.todos.length()").value(4));
        mvc.perform(get("/admin/dashboard?urgency=URGENT").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.todos.length()").value(3));
        mvc.perform(get("/admin/dashboard?type=NOPE").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("type 不合法"));
        mvc.perform(get("/admin/dashboard?urgency=HIGH").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("urgency 不合法"));
    }

    @Test void financeRoleOnlySeesFinanceMetricsAndAuthorizedTodos() throws Exception {
        AdminRoleRow fin = mapper.seedRole("FINANCE", "财务",
                "[\"DASHBOARD_READ\",\"ORDER_READ\",\"WITHDRAWAL_READ\",\"WITHDRAWAL_REVIEW\",\"RECONCILIATION_READ\",\"EXPORT\"]");
        String token = tokenFor("fin01", fin);
        String body = mvc.perform(get("/admin/dashboard").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overview.todayOrders").value(5))
                .andExpect(jsonPath("$.data.overview.todayPaidAmountCent").value(12345))
                .andExpect(jsonPath("$.data.overview.todayRefundAmountCent").value(500))
                .andExpect(jsonPath("$.data.overview.todayNewUsers").doesNotExist())
                .andExpect(jsonPath("$.data.overview.onlineCounselors").doesNotExist())
                .andExpect(jsonPath("$.data.overview.onlineListeners").doesNotExist())
                .andExpect(jsonPath("$.data.todoSummary.CERT").doesNotExist())
                .andExpect(jsonPath("$.data.todoSummary.CONTENT").doesNotExist())
                .andExpect(jsonPath("$.data.todoSummary.WITHDRAWAL").value(1))
                .andExpect(jsonPath("$.data.todoSummary.REFUND").value(1))
                .andExpect(jsonPath("$.data.todoSummary.DISPATCH").value(1))
                .andExpect(jsonPath("$.data.todos.length()").value(3))
                .andReturn().getResponse().getContentAsString();
        assertEquals(List.of("ORDER_QUERY", "WITHDRAWAL_REVIEW"),
                ((List<?>) JsonPath.read(body, "$.data.entries")).stream()
                        .map(o -> ((Map<?, ?>) o).get("key")).toList());
    }

    @Test void reviewerRoleOnlySeesReviewQueuesAndCounselorMetrics() throws Exception {
        AdminRoleRow reviewer = mapper.seedRole("REVIEWER", "审核员",
                "[\"DASHBOARD_READ\",\"REVIEW_READ\",\"CONTENT_READ\",\"COUNSELOR_READ\"]");
        String token = tokenFor("rv01", reviewer);
        mvc.perform(get("/admin/dashboard").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overview.todayOrders").doesNotExist())
                .andExpect(jsonPath("$.data.overview.todayNewUsers").doesNotExist())
                .andExpect(jsonPath("$.data.overview.onlineCounselors").value(2))
                .andExpect(jsonPath("$.data.overview.onlineListeners").value(1))
                .andExpect(jsonPath("$.data.todoSummary.CERT").value(1))
                .andExpect(jsonPath("$.data.todoSummary.PROFILE").value(1))
                .andExpect(jsonPath("$.data.todoSummary.PRODUCT").value(1))
                .andExpect(jsonPath("$.data.todoSummary.CONTENT").value(1))
                .andExpect(jsonPath("$.data.todoSummary.WITHDRAWAL").doesNotExist())
                .andExpect(jsonPath("$.data.todoSummary.REFUND").doesNotExist())
                .andExpect(jsonPath("$.data.todos.length()").value(4))
                .andExpect(jsonPath("$.data.entries.length()").value(1))
                .andExpect(jsonPath("$.data.entries[0].key").value("REVIEW_QUEUE"));
    }

    @Test void requiresDashboardPermissionAndAuthentication() throws Exception {
        mvc.perform(get("/admin/dashboard")).andExpect(status().isForbidden());
        AdminRoleRow reviewer = mapper.seedRole("NO_DASH", "无工作台",
                "[\"REVIEW_READ\",\"CONTENT_READ\",\"COUNSELOR_READ\"]");
        String token = tokenFor("nd01", reviewer);
        mvc.perform(get("/admin/dashboard").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.msg").value("无权执行该操作"));
    }
}
