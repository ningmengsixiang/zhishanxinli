package com.ruoyi.zhishan.m11;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.admin.AdminAccountController;
import com.ruoyi.zhishan.admin.AdminAccountService;
import com.ruoyi.zhishan.admin.AdminAppUserRow;
import com.ruoyi.zhishan.admin.AdminAuthFilter;
import com.ruoyi.zhishan.admin.AdminPasswordHasher;
import com.ruoyi.zhishan.admin.AdminRoleRow;
import com.ruoyi.zhishan.admin.AdminService;
import com.ruoyi.zhishan.admin.AdminTokenService;
import com.ruoyi.zhishan.admin.AdminUserRow;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import com.ruoyi.zhishan.counselor.CounselorRow;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M11-TK043 用户与咨询师管理 L1/L2：脱敏列表/详情/冻结解冻/限制接单/权限与校验（API-ADMIN-04~08）。 */
class AdminAccountTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T02:00:00Z"), ZoneOffset.UTC);
    private static final PhoneCipher CIPHER = PhoneCipher.fromKeyText("admin-account-test-key");
    private M11Fakes.AdminMapperFake mapper;
    private M11Fakes.AdminAccountMapperFake accounts;
    private AdminTokenService tokens;
    private MockMvc mvc;
    private AdminRoleRow operator;
    private AdminRoleRow reviewer;

    @BeforeEach void setUp() {
        mapper = new M11Fakes.AdminMapperFake();
        accounts = new M11Fakes.AdminAccountMapperFake();
        tokens = new AdminTokenService("test-secret-0123456789abcdef", CLOCK);
        AdminService admin = new AdminService(mapper, tokens, CLOCK);
        AdminAccountService service = new AdminAccountService(admin, accounts, CIPHER, CLOCK);
        mvc = MockMvcBuilders.standaloneSetup(new AdminAccountController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AdminAuthFilter(tokens))
                .build();
        operator = mapper.seedRole("OPERATOR", "运营", "[\"USER_READ\",\"USER_WRITE\",\"COUNSELOR_READ\"]");
        reviewer = mapper.seedRole("REVIEWER", "审核员", "[\"COUNSELOR_READ\"]");

        AdminAppUserRow u1 = user(1, "张三", "济宁", "ACTIVE", "13800001234");
        AdminAppUserRow u2 = user(2, "李四", "临沂", "FROZEN", "13911112222");
        accounts.users.add(u1); accounts.users.add(u2);
        accounts.userOrders.put(1L, List.of(Map.of("orderId", 10L, "orderNo", "ORD-10", "status", "PAID")));
        accounts.userAssessments.put(1L, List.of(Map.of("assessmentOrderId", 20L, "orderNo", "ASM-20", "status", "COMPLETED")));
        accounts.userEvaluations.put(1L, List.of(Map.of("evaluationId", 30L, "rating", 5)));
        accounts.userLogs.put(1L, List.of(Map.of("logId", 40L, "result", "SUCCESS")));

        CounselorRow c = new CounselorRow();
        c.setId(1L); c.setUserId(1L); c.setName("王咨询"); c.setCity("济宁"); c.setRating("4.8"); c.setServiceCount("12");
        c.setWorkStatus("ONLINE"); c.setAccountStatus("ACTIVE"); c.setEducation("本科"); c.setYearsExp("5");
        accounts.counselors.add(c);
        accounts.certBriefs.put(1L, List.of(Map.of("type", "REAL_NAME", "status", "APPROVED")));
        accounts.certs.put(1L, List.of(Map.of("certId", 1L, "certType", "REAL_NAME", "status", "APPROVED")));
        accounts.profileItems.put(1L, List.of(Map.of("itemId", 2L, "category", "TRAINING", "auditStatus", "PENDING")));
        accounts.products.put(1L, List.of(Map.of("productId", 3L, "title", "首次咨询", "status", "ON_SALE")));
        accounts.counselorOrderCounts.put(1L, 2);
        accounts.counselorOrders.put(1L, List.of(Map.of("orderId", 11L, "orderNo", "ORD-11", "status", "PAID")));
        accounts.evaluationCounts.put(1L, 4);
        accounts.avgRatings.put(1L, 4.75);
        accounts.counselorEvaluations.put(1L, List.of(Map.of("evaluationId", 31L, "rating", 5)));
        Map<String, Object> wallet = new LinkedHashMap<>();
        wallet.put("platformBalanceCent", 9900); wallet.put("wechatBalanceCent", 0); wallet.put("frozenCent", 500);
        accounts.wallets.put(1L, wallet);
    }

    private AdminAppUserRow user(long id, String nickname, String city, String status, String phone) {
        AdminAppUserRow u = new AdminAppUserRow();
        u.setId(id); u.setNickname(nickname); u.setCity(city); u.setStatus(status);
        u.setPhoneCipher(CIPHER.encrypt(phone));
        u.setLastLoginAt(LocalDateTime.of(2026, 12, 27, 9, 0));
        u.setRegisteredAt(LocalDateTime.of(2026, 12, 20, 9, 0));
        return u;
    }

    private String tokenFor(String login, AdminRoleRow role) {
        AdminUserRow u = mapper.seedAdmin(login, AdminPasswordHasher.hash("Pass@1234"), login, role, "ACTIVE");
        return tokens.issue(u.getId(), role.getCode());
    }

    private String json(Object o) throws Exception {
        return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(o);
    }

    @Test void userListIsMaskedAndFilterable() throws Exception {
        String token = tokenFor("op1", operator);
        String body = mvc.perform(get("/admin/users").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].phoneMasked").value("138****1234"))
                .andExpect(jsonPath("$.data.items[1].phoneMasked").value("139****2222"))
                .andReturn().getResponse().getContentAsString();
        assertFalse(body.contains("13911112222"));
        assertFalse(body.contains("phoneCipher"));
        assertFalse(body.contains("phoneHash"));
        mvc.perform(get("/admin/users?phoneSuffix=1234").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].userId").value(1));
        mvc.perform(get("/admin/users?keyword=李四").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].nickname").value("李四"));
        mvc.perform(get("/admin/users?status=frozen").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1));
        mvc.perform(get("/admin/users?phoneSuffix=ab").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("phoneSuffix 不合法"));
        mvc.perform(get("/admin/users?status=BAD").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("status 不合法"));
        mvc.perform(get("/admin/users?page=0").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("page 不合法"));
    }

    @Test void userDetailFreezeUnfreezeWritesAudit() throws Exception {
        String token = tokenFor("op2", operator);
        mvc.perform(get("/admin/users/1").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.phoneMasked").value("138****1234"))
                .andExpect(jsonPath("$.data.orders.total").value(1))
                .andExpect(jsonPath("$.data.assessments.total").value(1))
                .andExpect(jsonPath("$.data.evaluations.total").value(1))
                .andExpect(jsonPath("$.data.loginLogs.length()").value(1));
        mvc.perform(get("/admin/users/999").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("用户不存在"));

        mvc.perform(post("/admin/users/1/status").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("action", "FREEZE", "reasonCode", "FRAUD", "reasonNote", "涉嫌违规"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("FROZEN"));
        assertEquals("FROZEN", accounts.findUserById(1).getStatus());
        assertEquals("FRAUD:涉嫌违规", accounts.findUserById(1).getFrozenReason());
        assertTrue(mapper.audits.stream().anyMatch(a -> "USER_FREEZE".equals(a.getAction())
                && a.getDetail().contains("\"before\":\"ACTIVE\"") && a.getDetail().contains("\"after\":\"FROZEN\"")));
        // 重复冻结冲突
        mvc.perform(post("/admin/users/1/status").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("action", "FREEZE", "reasonCode", "FRAUD", "reasonNote", "再次"))))
                .andExpect(status().isConflict());
        mvc.perform(post("/admin/users/1/status").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("action", "UNFREEZE", "reasonCode", "APPEAL", "reasonNote", "复核通过"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("ACTIVE"));
        assertEquals("ACTIVE", accounts.findUserById(1).getStatus());
        assertNull(accounts.findUserById(1).getFrozenReason());
        assertTrue(mapper.audits.stream().anyMatch(a -> "USER_UNFREEZE".equals(a.getAction())));
        // 原因必填 / action 非法
        mvc.perform(post("/admin/users/1/status").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("action", "FREEZE", "reasonCode", "FRAUD"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("reasonNote 不能为空"));
        mvc.perform(post("/admin/users/1/status").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("action", "BAN"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("action 不合法"));
        mvc.perform(post("/admin/users/1/status").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test void counselorListDetailAndFilters() throws Exception {
        String token = tokenFor("op3", operator);
        String list = mvc.perform(get("/admin/counselors?certType=REAL_NAME&accountStatus=ACTIVE")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].counselorId").value(1))
                .andExpect(jsonPath("$.data.items[0].certs[0].type").value("REAL_NAME"))
                .andReturn().getResponse().getContentAsString();
        assertFalse(list.contains("13800001234"));
        mvc.perform(get("/admin/counselors?certType=BAD").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("certType 不合法"));
        mvc.perform(get("/admin/counselors?accountStatus=BAD").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("accountStatus 不合法"));
        mvc.perform(get("/admin/counselors/1").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tabs.length()").value(7))
                .andExpect(jsonPath("$.data.certs.length()").value(1))
                .andExpect(jsonPath("$.data.profileItems.length()").value(1))
                .andExpect(jsonPath("$.data.products.length()").value(1))
                .andExpect(jsonPath("$.data.orders.total").value(2))
                .andExpect(jsonPath("$.data.evaluations.total").value(4))
                .andExpect(jsonPath("$.data.evaluations.averageRating").value(4.75))
                .andExpect(jsonPath("$.data.wallet.platformBalanceCent").value(9900));
        mvc.perform(get("/admin/counselors/999").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("咨询师不存在"));
    }

    @Test void counselorRestrictUnrestrictFreezeWritesAudit() throws Exception {
        String token = tokenFor("op4", operator);
        mvc.perform(post("/admin/counselors/1/restrict").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("action", "RESTRICT", "reasonCode", "QUALITY", "reasonNote", "投诉过多"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.accountStatus").value("RESTRICTED"));
        assertEquals("RESTRICTED", accounts.findCounselorById(1).getAccountStatus());
        assertTrue(mapper.audits.stream().anyMatch(a -> "COUNSELOR_RESTRICT".equals(a.getAction())
                && a.getDetail().contains("\"subAction\":\"RESTRICT\"")
                && a.getDetail().contains("\"before\":\"ACTIVE\"") && a.getDetail().contains("\"after\":\"RESTRICTED\"")));
        mvc.perform(post("/admin/counselors/1/restrict").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("action", "RESTRICT", "reasonCode", "X", "reasonNote", "Y"))))
                .andExpect(status().isConflict());
        mvc.perform(post("/admin/counselors/1/restrict").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("action", "UNRESTRICT", "reasonCode", "APPEAL", "reasonNote", "整改完成"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.accountStatus").value("ACTIVE"));
        mvc.perform(post("/admin/counselors/1/restrict").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("action", "FREEZE", "reasonCode", "RISK", "reasonNote", "风控冻结"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.accountStatus").value("FROZEN"));
        mvc.perform(post("/admin/counselors/1/restrict").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("action", "UNFREEZE", "reasonCode", "APPEAL", "reasonNote", "解冻"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.accountStatus").value("ACTIVE"));
        mvc.perform(post("/admin/counselors/999/restrict").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("action", "RESTRICT", "reasonCode", "X", "reasonNote", "Y"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("咨询师不存在"));
    }

    @Test void permissionsEnforced() throws Exception {
        mvc.perform(get("/admin/users")).andExpect(status().isForbidden());
        String rv = tokenFor("rv1", reviewer);
        mvc.perform(get("/admin/users").header("Authorization", "Bearer " + rv)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/counselors").header("Authorization", "Bearer " + rv)).andExpect(status().isOk());
        mvc.perform(post("/admin/counselors/1/restrict").header("Authorization", "Bearer " + rv)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("action", "RESTRICT", "reasonCode", "X", "reasonNote", "Y"))))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.msg").value("无权执行该操作"));
    }
}
