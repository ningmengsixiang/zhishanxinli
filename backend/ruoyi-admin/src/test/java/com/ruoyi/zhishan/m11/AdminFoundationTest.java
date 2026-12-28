package com.ruoyi.zhishan.m11;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.admin.AdminController;
import com.ruoyi.zhishan.admin.AdminPasswordHasher;
import com.ruoyi.zhishan.admin.AdminRoleRow;
import com.ruoyi.zhishan.admin.AdminService;
import com.ruoyi.zhishan.admin.AdminTokenService;
import com.ruoyi.zhishan.admin.AdminUserRow;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.admin.AdminAuthFilter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M11 L1/L2：管理端底座（登录锁定/令牌/权限菜单/审计/管理员与角色 CRUD + RBAC 403）。 */
class AdminFoundationTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private M11Fakes.AdminMapperFake mapper;
    private AdminTokenService tokens;
    private AdminService service;
    private MockMvc mvc;
    private AdminRoleRow superRole;

    @BeforeEach void setUp() {
        mapper = new M11Fakes.AdminMapperFake();
        superRole = mapper.seedRole("SUPER_ADMIN", "超级管理员", "[\"*\"]");
        tokens = new AdminTokenService("test-secret-0123456789abcdef",
                Clock.fixed(Instant.parse("2026-12-28T02:00:00Z"), ZoneOffset.UTC));
        service = new AdminService(mapper, tokens, Clock.fixed(Instant.parse("2026-12-28T02:00:00Z"), ZoneOffset.UTC));
        mvc = MockMvcBuilders.standaloneSetup(new AdminController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AdminAuthFilter(tokens))
                .build();
    }

    private static String json(Object o) {
        try { return JSON.writeValueAsString(o); } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private AdminUserRow seedSuper() {
        return mapper.seedAdmin("admin", AdminPasswordHasher.hash("Admin@123456"), "超级管理员", superRole, "ACTIVE");
    }

    private String login(String loginName, String password, String captcha) throws Exception {
        String body = mvc.perform(post("/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("loginName", loginName, "password", password, "captcha", captcha))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.adminToken");
    }

    @Test void loginMeLogoutAuditAndUnauthForbidden() throws Exception {
        seedSuper();
        mvc.perform(get("/admin/auth/me")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        String token = login("admin", "Admin@123456", "8888");
        mvc.perform(get("/admin/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.admin.loginName").value("admin"))
                .andExpect(jsonPath("$.data.admin.permissions[0]").value("*"))
                .andExpect(jsonPath("$.data.menus[0]").value("工作台"));
        mvc.perform(post("/admin/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.loggedOut").value(true));
        mvc.perform(get("/admin/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        assertTrue(mapper.audits.stream().anyMatch(a -> "LOGIN".equals(a.getAction()) && "admin".equals(a.getAdminName())));
        assertTrue(mapper.audits.stream().anyMatch(a -> "LOGOUT".equals(a.getAction())));
        assertEquals(List.of("admin|true"), mapper.loginLogs);
    }

    @Test void fiveWrongPasswordsLockFor15Minutes() throws Exception {
        seedSuper();
        for (int i = 1; i <= 4; i++) {
            mvc.perform(post("/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(json(Map.of("loginName", "admin", "password", "wrong-pass", "captcha", "8888"))))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.msg").value("账号或密码错误"));
        }
        mvc.perform(post("/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("loginName", "admin", "password", "wrong-pass", "captcha", "8888"))))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.msg").value("账号已锁定 15 分钟"));
        mvc.perform(post("/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("loginName", "admin", "password", "Admin@123456", "captcha", "8888"))))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.msg").value("账号已锁定 15 分钟"));
        assertTrue(mapper.findAdminByLogin("admin").getLockedUntil().isAfter(java.time.LocalDateTime.of(2026, 12, 28, 10, 10)));
    }

    @Test void customerServiceHasNoConfigOrAuditPermission() throws Exception {
        AdminRoleRow cs = mapper.seedRole("CS", "客服", "[\"DASHBOARD_READ\",\"USER_READ\",\"CONTENT_READ\"]");
        mapper.seedAdmin("cs01", AdminPasswordHasher.hash("Cs@123456"), "客服", cs, "ACTIVE");
        String token = login("cs01", "Cs@123456", "8888");
        mvc.perform(get("/admin/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.admin.roleCode").value("CS"))
                .andExpect(jsonPath("$.data.menus.length()").value(3));
        mvc.perform(get("/admin/audit-logs").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(post("/admin/admins").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("loginName", "x1", "password", "Pass@1234", "displayName", "x", "roleCode", "CS"))))
                .andExpect(status().isForbidden());
    }

    @Test void adminAndRoleCrudWithAuditAndValidation() throws Exception {
        seedSuper();
        String token = login("admin", "Admin@123456", "8888");
        mvc.perform(post("/admin/admins").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("loginName", "op01", "password", "Oper@123456", "displayName", "运营一号", "roleCode", "SUPER_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.loginName").value("op01"))
                .andExpect(jsonPath("$.data.roleCode").value("SUPER_ADMIN"));
        mvc.perform(post("/admin/admins").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("loginName", "op01", "password", "Oper@123456", "displayName", "重复", "roleCode", "SUPER_ADMIN"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("登录名已存在"));
        mvc.perform(get("/admin/admins").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(2));
        long opId = mapper.findAdminByLogin("op01").getId();
        mvc.perform(post("/admin/admins/" + opId + "/status").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("status", "DISABLED", "reason", "离职"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("DISABLED"));
        long superId = mapper.findAdminByLogin("admin").getId();
        mvc.perform(post("/admin/admins/" + superId + "/status").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("status", "DISABLED"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("不能禁用当前登录账号"));
        mvc.perform(post("/admin/roles").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", "AUDITOR", "name", "审计员", "permissions", List.of("AUDIT_READ", "ADMIN_READ")))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.code").value("AUDITOR"));
        long roleId = mapper.findRoleByCode("AUDITOR").getId();
        mvc.perform(put("/admin/roles/" + roleId + "/permissions").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("permissions", List.of("AUDIT_READ")))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.permissions[0]").value("AUDIT_READ"));
        mvc.perform(get("/admin/roles").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(2));
        mvc.perform(get("/admin/audit-logs").header("Authorization", "Bearer " + token).param("action", "ROLE_UPDATE"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(4));
        mvc.perform(get("/admin/audit-logs").header("Authorization", "Bearer " + token).param("cursor", "bad"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("cursor 不合法"));
    }

    @Test void loginValidatesCaptchaAndRequiredFields() throws Exception {
        seedSuper();
        mvc.perform(post("/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("loginName", "admin", "password", "Admin@123456", "captcha", "0000"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("验证码错误"));
        mvc.perform(post("/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("loginName", "admin", "captcha", "8888"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        mvc.perform(post("/admin/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("loginName", "nobody", "password", "Admin@123456", "captcha", "8888"))))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.msg").value("账号或密码错误"));
    }
}