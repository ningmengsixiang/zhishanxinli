package com.ruoyi.zhishan.m11;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.zhishan.admin.AdminAuthFilter;
import com.ruoyi.zhishan.admin.AdminConfigController;
import com.ruoyi.zhishan.admin.AdminConfigItemRow;
import com.ruoyi.zhishan.admin.AdminConfigService;
import com.ruoyi.zhishan.admin.AdminConfigVersionRow;
import com.ruoyi.zhishan.admin.AdminRoleRow;
import com.ruoyi.zhishan.admin.AdminService;
import com.ruoyi.zhishan.admin.AdminTokenService;
import com.ruoyi.zhishan.admin.AdminUserRow;
import com.ruoyi.zhishan.admin.mapper.AdminConfigMapper;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M11-TK049 系统配置 L1/L2：分组读取/权限、草稿校验不生效、免复核直发、涉敏双人复核与同人拦截、回滚生成新版本。 */
class AdminConfigTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T02:00:00Z"), ZoneOffset.UTC);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final LocalDateTime BASE = LocalDateTime.of(2026, 12, 28, 9, 0, 0);

    private M11Fakes.AdminMapperFake adminMapper;
    private ConfigMapperFake mapper;
    private AdminTokenService tokens;
    private AdminConfigService service;
    private MockMvc mvc;
    private String opToken;
    private String superToken;
    private String riskToken;
    private String csToken;
    private String finToken;

    @BeforeEach void setUp() {
        adminMapper = new M11Fakes.AdminMapperFake();
        mapper = new ConfigMapperFake();
        tokens = new AdminTokenService("test-secret-0123456789abcdef", CLOCK);
        AdminService admin = new AdminService(adminMapper, tokens, CLOCK);
        service = new AdminConfigService(admin, mapper, adminMapper, CLOCK);
        mvc = MockMvcBuilders.standaloneSetup(new AdminConfigController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AdminAuthFilter(tokens))
                .build();

        AdminRoleRow superRole = adminMapper.seedRole("SUPER_ADMIN", "超级管理员", "[\"*\"]");
        AdminRoleRow opRole = adminMapper.seedRole("OPERATOR", "运营",
                "[\"DASHBOARD_READ\",\"CONFIG_READ\",\"CONFIG_WRITE\",\"CONFIG_PUBLISH\"]");
        AdminRoleRow riskRole = adminMapper.seedRole("RISK", "风控",
                "[\"DASHBOARD_READ\",\"CONFIG_READ\",\"CONFIG_REVIEW\"]");
        AdminRoleRow csRole = adminMapper.seedRole("CS", "客服", "[\"ORDER_READ\"]");
        AdminRoleRow finRole = adminMapper.seedRole("FINANCE", "财务", "[\"DASHBOARD_READ\",\"EXPORT\"]");
        AdminUserRow op = adminMapper.seedAdmin("op01", "x", "运营乙", opRole, "ACTIVE");
        AdminUserRow sup = adminMapper.seedAdmin("super01", "x", "超管甲", superRole, "ACTIVE");
        AdminUserRow risk = adminMapper.seedAdmin("risk01", "x", "风控己", riskRole, "ACTIVE");
        AdminUserRow cs = adminMapper.seedAdmin("cs01", "x", "客服甲", csRole, "ACTIVE");
        AdminUserRow fin = adminMapper.seedAdmin("fin01", "x", "财务丙", finRole, "ACTIVE");
        opToken = tokens.issue(op.getId(), op.getRoleCode());
        superToken = tokens.issue(sup.getId(), sup.getRoleCode());
        riskToken = tokens.issue(risk.getId(), risk.getRoleCode());
        csToken = tokens.issue(cs.getId(), cs.getRoleCode());
        finToken = tokens.issue(fin.getId(), fin.getRoleCode());

        mapper.seedItem("consult.pay_timeout_minutes", "trade", "待付款支付有效期（分钟）", "15", "INT", 0, "新创建订单");
        mapper.seedItem("withdrawal.min_amount_cent", "settlement", "最低提现金额（分）", "1000", "INT", 1, "结算与提现");
        mapper.seedItem("promotion.enabled", "promotion", "优惠券 / 红包功能开关（占位）", "false", "BOOL", 1, "营销（占位）");
        mapper.seedItem("extra_time.supported_minutes", "service", "可选加时时长（分钟）", "[15,30]", "JSON", 1, "服务计时");
        mapper.seedItem("admin.config.dual_review", "admin", "系统配置发布双人复核开关", "true", "BOOL", 1, "管理后台");
    }

    @Test
    void listGroupsPublishedSnapshotPlaceholderAndPermissions() throws Exception {
        String body = mvc.perform(get("/admin/configs").header("Authorization", "Bearer " + opToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(5))
                .andExpect(jsonPath("$.data.couponPlaceholder.enabled").value(false))
                .andExpect(jsonPath("$.data.couponPlaceholder.status").value("PLACEHOLDER"))
                .andExpect(jsonPath("$.data.versionDraft").value(""))
                .andExpect(jsonPath("$.data.groups[0].group").value("trade"))
                .andExpect(jsonPath("$.data.groups[0].label").value("交易"))
                .andReturn().getResponse().getContentAsString();
        String snapshot = JSON.readTree(body).path("data").path("config").asText();
        assertEquals("15", JSON.readTree(snapshot).path("consult.pay_timeout_minutes").asText());
        assertTrue(body.contains("优惠券 / 红包配置为占位"));
        assertTrue(body.contains("\"groupLabel\":\"营销占位\""));
        assertTrue(body.contains("\"statusLabel\":\"已发布\""));
        assertTrue(body.contains("\"updatedByName\":\"系统初始化\""));
        // 风控可读（用于复核）；客服 / 财务无权访问系统配置
        mvc.perform(get("/admin/configs").header("Authorization", "Bearer " + riskToken))
                .andExpect(status().isOk());
        mvc.perform(get("/admin/configs").header("Authorization", "Bearer " + csToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(get("/admin/configs").header("Authorization", "Bearer " + finToken))
                .andExpect(status().isForbidden());
        // API-001 契约上的 value/reason 查询参数被忽略，不影响读取
        mvc.perform(get("/admin/configs?value=x&reason=y").header("Authorization", "Bearer " + opToken))
                .andExpect(status().isOk());
    }

    @Test
    void saveDraftValidatesValueAndDoesNotChangePublished() throws Exception {
        String body = mvc.perform(put("/admin/configs/consult.pay_timeout_minutes").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("value", "20", "reason", "调整支付超时"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.config").value("consult.pay_timeout_minutes"))
                .andExpect(jsonPath("$.data.draft.versionNo").value(2))
                .andExpect(jsonPath("$.data.draft.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.draft.approvalStatus").value("NONE"))
                .andExpect(jsonPath("$.data.draft.submittedByName").value("运营乙"))
                .andExpect(jsonPath("$.data.draft.changeReason").value("调整支付超时"))
                .andReturn().getResponse().getContentAsString();
        assertFalse(JSON.readTree(body).path("data").path("versionDraft").asText().isEmpty());
        // 草稿不生效：线上值仍为 15
        AdminConfigItemRow item = mapper.findConfigByKey("consult.pay_timeout_minutes");
        assertEquals("15", item.getValue());
        assertEquals(1, item.getCurrentVersion());
        // 支持用数字 id 保存草稿；类型校验
        mvc.perform(put("/admin/configs/" + item.getId()).header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("value", "25", "reason", "再次调整"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.draft.versionNo").value(3));
        mvc.perform(put("/admin/configs/consult.pay_timeout_minutes").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("value", "abc", "reason", "坏值"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        mvc.perform(put("/admin/configs/consult.pay_timeout_minutes").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("value", "-1", "reason", "负数"))))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/admin/configs/promotion.enabled").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("value", "yes", "reason", "非布尔"))))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/admin/configs/extra_time.supported_minutes").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("value", "{bad-json", "reason", "坏JSON"))))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/admin/configs/consult.pay_timeout_minutes").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("value", "20"))))
                .andExpect(status().isBadRequest()); // 缺修改原因
        mvc.perform(put("/admin/configs/no.such.key").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("value", "1", "reason", "x"))))
                .andExpect(status().isBadRequest());
        // 风控只能查看与复核，不可改配置值；客服不可访问
        mvc.perform(put("/admin/configs/consult.pay_timeout_minutes").header("Authorization", "Bearer " + riskToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("value", "20", "reason", "风控改值"))))
                .andExpect(status().isForbidden());
        mvc.perform(put("/admin/configs/consult.pay_timeout_minutes").header("Authorization", "Bearer " + csToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("value", "20", "reason", "客服改值"))))
                .andExpect(status().isForbidden());
        // 草稿不写 CONFIG_PUBLISH 审计（无 CONFIG_DRAFT 固定枚举）；暂停发布无审计
        assertTrue(adminMapper.audits.stream().noneMatch(a -> "CONFIG_PUBLISH".equals(a.getAction())));
    }

    @Test
    void publishNonReviewConfigDirectlyAndAudits() throws Exception {
        long draftId = saveDraft("consult.pay_timeout_minutes", "20", "调整支付超时", opToken);
        String res = mvc.perform(post("/admin/configs/consult.pay_timeout_minutes/publish").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draftId),
                                "decision", "SUBMIT", "reason", "上线20分钟"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value("2"))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.approvalStatus").value("APPROVED"))
                .andExpect(jsonPath("$.data.value").value("20"))
                .andExpect(jsonPath("$.data.item.value").value("20"))
                .andExpect(jsonPath("$.data.decision").value("SUBMIT"))
                .andReturn().getResponse().getContentAsString();
        assertEquals(2, mapper.findVersionById(draftId).getVersionNo());
        AdminConfigItemRow item = mapper.findConfigByKey("consult.pay_timeout_minutes");
        assertEquals("20", item.getValue());
        assertEquals(2, item.getCurrentVersion());
        assertEquals("运营乙", item.getUpdatedByName());
        // CONFIG_PUBLISH 审计
        var audit = adminMapper.audits.stream().filter(a -> "CONFIG_PUBLISH".equals(a.getAction())).findFirst().orElse(null);
        assertNotNull(audit);
        assertEquals("CONFIG", audit.getTargetType());
        assertEquals("consult.pay_timeout_minutes", audit.getTargetId());
        assertTrue(audit.getDetail().contains("\"decision\":\"SUBMIT\""));
        assertTrue(audit.getDetail().contains("\"prevValue\":\"15\""));
        assertTrue(audit.getDetail().contains("\"value\":\"20\""));
        // 重复发布同一版本 / 非法 decision / 不存在版本
        mvc.perform(post("/admin/configs/consult.pay_timeout_minutes/publish").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draftId),
                                "decision", "SUBMIT", "reason", "重复"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFIG_VERSION_CONFLICT"));
        mvc.perform(post("/admin/configs/consult.pay_timeout_minutes/publish").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draftId),
                                "decision", "BOGUS", "reason", "非法"))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/admin/configs/consult.pay_timeout_minutes/publish").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", "99999",
                                "decision", "SUBMIT", "reason", "不存在"))))
                .andExpect(status().isBadRequest());
        // 风控无 CONFIG_PUBLISH 不能发起；客服无权限
        long draft2 = saveDraft("consult.pay_timeout_minutes", "30", "再调", opToken);
        mvc.perform(post("/admin/configs/consult.pay_timeout_minutes/publish").header("Authorization", "Bearer " + riskToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draft2),
                                "decision", "SUBMIT", "reason", "风控发起"))))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/configs/consult.pay_timeout_minutes/publish").header("Authorization", "Bearer " + csToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draft2),
                                "decision", "SUBMIT", "reason", "客服发起"))))
                .andExpect(status().isForbidden());
        assertTrue(res.contains("consult.pay_timeout_minutes"));
    }

    @Test
    void reviewRequiredConfigPendingReviewRejectAndSameReviewerBlocked() throws Exception {
        // 1) 运营保存并提交涉敏配置（最低提现金额）→ 202 CONFIG_APPROVAL_REQUIRED，线上值不变
        long draftId = saveDraft("withdrawal.min_amount_cent", "2000", "提高最低提现", opToken);
        mvc.perform(post("/admin/configs/withdrawal.min_amount_cent/publish").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draftId),
                                "decision", "SUBMIT", "reason", "提高最低提现"))))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.code").value("CONFIG_APPROVAL_REQUIRED"));
        assertEquals("1000", mapper.findConfigByKey("withdrawal.min_amount_cent").getValue());
        AdminConfigVersionRow pending = mapper.findVersionById(draftId);
        assertEquals("DRAFT", pending.getStatus());
        assertEquals("PENDING_REVIEW", pending.getApprovalStatus());
        // 重复提交 / 跳过复核直接发布均冲突
        mvc.perform(post("/admin/configs/withdrawal.min_amount_cent/publish").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draftId),
                                "decision", "SUBMIT", "reason", "重复提交"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFIG_VERSION_CONFLICT"));
        // 待复核版本出现在版本表中，versionDraft 指向它
        String listBody = mvc.perform(get("/admin/configs").header("Authorization", "Bearer " + riskToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.versionDraft").value(String.valueOf(draftId)))
                .andReturn().getResponse().getContentAsString();
        assertTrue(listBody.contains("\"approvalStatusLabel\":\"待复核\""));
        // 2) 运营无 CONFIG_REVIEW 不能复核；风控驳回需原因
        mvc.perform(post("/admin/configs/withdrawal.min_amount_cent/publish").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draftId),
                                "decision", "APPROVE", "reason", "自审"))))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/configs/withdrawal.min_amount_cent/publish").header("Authorization", "Bearer " + riskToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draftId),
                                "decision", "REJECT"))))
                .andExpect(status().isBadRequest()); // 缺复核原因
        mvc.perform(post("/admin/configs/withdrawal.min_amount_cent/publish").header("Authorization", "Bearer " + riskToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draftId),
                                "decision", "REJECT", "reason", "金额调整缺少依据"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.approvalStatus").value("REJECTED"))
                .andExpect(jsonPath("$.data.reviewNote").value("金额调整缺少依据"));
        AdminConfigVersionRow rejected = mapper.findVersionById(draftId);
        assertEquals("REJECTED", rejected.getApprovalStatus());
        assertEquals("REVIEW_REJECTED", "REVIEW_" + rejected.getApprovalStatus());
        assertEquals("风控己", rejected.getReviewedByName());
        assertEquals("1000", mapper.findConfigByKey("withdrawal.min_amount_cent").getValue());
        // 已驳回草稿不可再提交
        mvc.perform(post("/admin/configs/withdrawal.min_amount_cent/publish").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draftId),
                                "decision", "SUBMIT", "reason", "尝试重提"))))
                .andExpect(status().isConflict());
        // 3) 超管保存并提交新版 → 202；超管自己复核 → 403 AUTH_FORBIDDEN（同人不可复核）；风控复核通过 → 生效 + 审计
        long draft2 = saveDraft("withdrawal.min_amount_cent", "3000", "再次调整最低提现", superToken);
        mvc.perform(post("/admin/configs/withdrawal.min_amount_cent/publish").header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draft2),
                                "decision", "SUBMIT", "reason", "再次调整最低提现"))))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.code").value("CONFIG_APPROVAL_REQUIRED"));
        mvc.perform(post("/admin/configs/withdrawal.min_amount_cent/publish").header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draft2),
                                "decision", "APPROVE", "reason", "自己通过"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(post("/admin/configs/withdrawal.min_amount_cent/publish").header("Authorization", "Bearer " + riskToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draft2),
                                "decision", "APPROVE", "reason", "依据充分，通过"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value("3"))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.approvalStatus").value("APPROVED"))
                .andExpect(jsonPath("$.data.item.value").value("3000"));
        AdminConfigItemRow item = mapper.findConfigByKey("withdrawal.min_amount_cent");
        assertEquals("3000", item.getValue());
        assertEquals(3, item.getCurrentVersion());
        assertEquals("风控己", item.getUpdatedByName());
        AdminConfigVersionRow approved = mapper.findVersionById(draft2);
        assertEquals("APPROVED", approved.getApprovalStatus());
        assertEquals("风控己", approved.getReviewedByName());
        assertEquals("超管甲", approved.getSubmittedByName());
        assertNotNull(approved.getPublishedAt());
        var audit = adminMapper.audits.stream()
                .filter(a -> "CONFIG_PUBLISH".equals(a.getAction()) && "withdrawal.min_amount_cent".equals(a.getTargetId()))
                .findFirst().orElse(null);
        assertNotNull(audit);
        assertTrue(audit.getDetail().contains("\"decision\":\"APPROVE\""));
        assertTrue(audit.getDetail().contains("\"needReview\":true"));
        assertTrue(audit.getDetail().contains("依据充分，通过"));
    }

    @Test
    void rollbackGeneratesNewVersionKeepsHistoryAndAudits() throws Exception {
        // V1=15 已发布；保存草稿 20 并由运营发布 → V2；再回滚到 V1 → 生成 V3=15，V2 标记 ROLLED_BACK
        long draftId = saveDraft("consult.pay_timeout_minutes", "20", "调整到20分钟", opToken);
        mvc.perform(post("/admin/configs/consult.pay_timeout_minutes/publish").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draftId),
                                "decision", "SUBMIT", "reason", "上线20分钟"))))
                .andExpect(status().isOk());
        assertEquals("20", mapper.findConfigByKey("consult.pay_timeout_minutes").getValue());
        // 下一版本为草稿但未被发布，不可回滚到草稿
        long draft3 = saveDraft("consult.pay_timeout_minutes", "25", "草稿25", opToken);
        mvc.perform(post("/admin/configs/consult.pay_timeout_minutes/rollback").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", String.valueOf(draft3), "reason", "回滚草稿"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFIG_VERSION_CONFLICT"));
        // 回滚到 V1（字符串 "V1"）→ 新版本 V4=15 生效
        mvc.perform(post("/admin/configs/consult.pay_timeout_minutes/rollback").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", "V1", "decision", "ROLLBACK", "reason", "恢复15分钟"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value("4"))
                .andExpect(jsonPath("$.data.versionNo").value(4))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.value").value("15"))
                .andExpect(jsonPath("$.data.rollbackFromVersion").value(1))
                .andExpect(jsonPath("$.data.item.value").value("15"))
                .andExpect(jsonPath("$.data.item.currentVersion").value(4));
        AdminConfigItemRow item = mapper.findConfigByKey("consult.pay_timeout_minutes");
        assertEquals("15", item.getValue());
        assertEquals(4, item.getCurrentVersion());
        assertEquals("运营乙", item.getUpdatedByName());
        // 历史版本保留：V1 仍 PUBLISHED；V2 标记 ROLLED_BACK；V3 草稿；V4 回滚新版本 PUBLISHED
        assertEquals(4, mapper.listVersions("consult.pay_timeout_minutes").size());
        assertEquals("PUBLISHED", mapper.findVersionByKeyAndNo("consult.pay_timeout_minutes", 1).getStatus());
        assertEquals("ROLLED_BACK", mapper.findVersionByKeyAndNo("consult.pay_timeout_minutes", 2).getStatus());
        assertEquals("DRAFT", mapper.findVersionByKeyAndNo("consult.pay_timeout_minutes", 3).getStatus());
        AdminConfigVersionRow v4 = mapper.findVersionByKeyAndNo("consult.pay_timeout_minutes", 4);
        assertEquals("PUBLISHED", v4.getStatus());
        assertEquals(1, v4.getRollbackFromVersion());
        assertEquals("恢复15分钟", v4.getChangeReason());
        // CONFIG_ROLLBACK 审计
        var audit = adminMapper.audits.stream().filter(a -> "CONFIG_ROLLBACK".equals(a.getAction())).findFirst().orElse(null);
        assertNotNull(audit);
        assertEquals("consult.pay_timeout_minutes", audit.getTargetId());
        assertTrue(audit.getDetail().contains("\"fromVersion\":2"));
        assertTrue(audit.getDetail().contains("\"toVersion\":1"));
        assertTrue(audit.getDetail().contains("\"newVersion\":4"));
        // 回滚到当前版本 → 409；缺原因/非法 decision → 400；风控无 CONFIG_PUBLISH → 403
        mvc.perform(post("/admin/configs/consult.pay_timeout_minutes/rollback").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", "4", "reason", "回滚当前"))))
                .andExpect(status().isConflict());
        mvc.perform(post("/admin/configs/consult.pay_timeout_minutes/rollback").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", "1"))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/admin/configs/consult.pay_timeout_minutes/rollback").header("Authorization", "Bearer " + opToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", "1", "decision", "BOGUS", "reason", "x"))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/admin/configs/consult.pay_timeout_minutes/rollback").header("Authorization", "Bearer " + riskToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("versionId", "1", "reason", "风控回滚"))))
                .andExpect(status().isForbidden());
    }

    private long saveDraft(String key, String value, String reason, String token) throws Exception {
        String body = mvc.perform(put("/admin/configs/" + key).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("value", value, "reason", reason))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(JSON.readTree(body).path("data").path("versionDraft").asText());
    }

    /** 内存版 AdminConfigMapper：模拟 config_item / config_version 只追加与行锁分配版本号。 */
    static final class ConfigMapperFake implements AdminConfigMapper {
        final Map<String, AdminConfigItemRow> items = new LinkedHashMap<>();
        final Map<Long, AdminConfigVersionRow> versions = new LinkedHashMap<>();
        final AtomicLong itemSeq = new AtomicLong(0);
        final AtomicLong versionSeq = new AtomicLong(0);

        void seedItem(String key, String group, String name, String value, String type, int needReview, String scope) {
            AdminConfigItemRow r = new AdminConfigItemRow();
            r.setId(itemSeq.incrementAndGet());
            r.setConfigKey(key);
            r.setConfigGroup(group);
            r.setConfigName(name);
            r.setValue(value);
            r.setDefaultValue(value);
            r.setValueType(type);
            r.setNeedReview(needReview);
            r.setScope(scope);
            r.setCurrentVersion(1);
            r.setUpdatedBy(1L);
            r.setUpdatedByName("系统初始化");
            r.setPublishedAt(BASE);
            r.setCreatedAt(BASE);
            r.setUpdatedAt(BASE);
            items.put(key, r);
            AdminConfigVersionRow v = new AdminConfigVersionRow();
            v.setId(versionSeq.incrementAndGet());
            v.setConfigKey(key);
            v.setVersionNo(1);
            v.setValue(value);
            v.setStatus("PUBLISHED");
            v.setApprovalStatus("APPROVED");
            v.setSubmittedBy(1L);
            v.setSubmittedByName("系统初始化");
            v.setSubmittedAt(BASE);
            v.setReviewedBy(1L);
            v.setReviewedByName("系统初始化");
            v.setReviewedAt(BASE);
            v.setPublishedBy(1L);
            v.setPublishedByName("系统初始化");
            v.setPublishedAt(BASE);
            v.setChangeReason("系统初始化默认配置");
            v.setCreatedAt(BASE);
            versions.put(v.getId(), v);
        }

        private AdminConfigItemRow copyItem(AdminConfigItemRow r) {
            if (r == null) return null;
            AdminConfigItemRow c = new AdminConfigItemRow();
            c.setId(r.getId()); c.setConfigKey(r.getConfigKey()); c.setConfigGroup(r.getConfigGroup());
            c.setConfigName(r.getConfigName()); c.setValue(r.getValue()); c.setDefaultValue(r.getDefaultValue());
            c.setValueType(r.getValueType()); c.setNeedReview(r.getNeedReview()); c.setScope(r.getScope());
            c.setCurrentVersion(r.getCurrentVersion()); c.setUpdatedBy(r.getUpdatedBy());
            c.setUpdatedByName(r.getUpdatedByName()); c.setPublishedAt(r.getPublishedAt());
            c.setCreatedAt(r.getCreatedAt()); c.setUpdatedAt(r.getUpdatedAt());
            return c;
        }

        private AdminConfigVersionRow copyVersion(AdminConfigVersionRow r) {
            if (r == null) return null;
            AdminConfigVersionRow c = new AdminConfigVersionRow();
            c.setId(r.getId()); c.setConfigKey(r.getConfigKey()); c.setVersionNo(r.getVersionNo());
            c.setValue(r.getValue()); c.setStatus(r.getStatus()); c.setApprovalStatus(r.getApprovalStatus());
            c.setSubmittedBy(r.getSubmittedBy()); c.setSubmittedByName(r.getSubmittedByName()); c.setSubmittedAt(r.getSubmittedAt());
            c.setReviewedBy(r.getReviewedBy()); c.setReviewedByName(r.getReviewedByName()); c.setReviewedAt(r.getReviewedAt());
            c.setReviewNote(r.getReviewNote()); c.setPublishedBy(r.getPublishedBy()); c.setPublishedByName(r.getPublishedByName());
            c.setPublishedAt(r.getPublishedAt()); c.setChangeReason(r.getChangeReason());
            c.setRollbackFromVersion(r.getRollbackFromVersion()); c.setCreatedAt(r.getCreatedAt());
            return c;
        }

        @Override public List<AdminConfigItemRow> listConfigs() {
            List<AdminConfigItemRow> out = new ArrayList<>();
            for (AdminConfigItemRow r : items.values()) out.add(copyItem(r));
            return out;
        }
        @Override public AdminConfigItemRow findConfigById(long id) {
            return items.values().stream().filter(r -> r.getId() == id).findFirst().map(this::copyItem).orElse(null);
        }
        @Override public AdminConfigItemRow findConfigByKey(String key) { return copyItem(items.get(key)); }
        @Override public Long lockConfigByKey(String key) { return items.containsKey(key) ? items.get(key).getId() : null; }
        @Override public List<AdminConfigVersionRow> listAllVersions() {
            List<AdminConfigVersionRow> out = new ArrayList<>();
            for (AdminConfigVersionRow v : versions.values()) out.add(copyVersion(v));
            out.sort(Comparator.comparing(AdminConfigVersionRow::getConfigKey).thenComparing(Comparator.comparing(AdminConfigVersionRow::getVersionNo).reversed()));
            return out;
        }
        @Override public List<AdminConfigVersionRow> listVersions(String key) {
            List<AdminConfigVersionRow> out = new ArrayList<>();
            for (AdminConfigVersionRow v : versions.values()) if (key.equals(v.getConfigKey())) out.add(copyVersion(v));
            out.sort(Comparator.comparing(AdminConfigVersionRow::getVersionNo).reversed());
            return out;
        }
        @Override public AdminConfigVersionRow findVersionById(long id) { return copyVersion(versions.get(id)); }
        @Override public AdminConfigVersionRow findVersionByKeyAndNo(String key, int no) {
            return versions.values().stream().filter(v -> key.equals(v.getConfigKey()) && v.getVersionNo() == no)
                    .findFirst().map(this::copyVersion).orElse(null);
        }
        @Override public int findMaxVersionNo(String key) {
            return versions.values().stream().filter(v -> key.equals(v.getConfigKey()))
                    .mapToInt(AdminConfigVersionRow::getVersionNo).max().orElse(0);
        }
        @Override public int insertVersion(AdminConfigVersionRow row) {
            if (row.getId() == null) row.setId(versionSeq.incrementAndGet());
            versions.put(row.getId(), copyVersion(row));
            return 1;
        }
        @Override public int updateVersion(AdminConfigVersionRow row) {
            versions.put(row.getId(), copyVersion(row));
            return 1;
        }
        @Override public int markVersionRolledBack(long id) {
            AdminConfigVersionRow v = versions.get(id);
            if (v == null || !"PUBLISHED".equals(v.getStatus())) return 0;
            v.setStatus("ROLLED_BACK");
            return 1;
        }
        @Override public int updateConfigPublished(String key, String value, int versionNo, Long updatedBy,
                                                   String updatedByName, LocalDateTime publishedAt, LocalDateTime updatedAt) {
            AdminConfigItemRow r = items.get(key);
            if (r == null) return 0;
            r.setValue(value);
            r.setCurrentVersion(versionNo);
            r.setUpdatedBy(updatedBy);
            r.setUpdatedByName(updatedByName);
            r.setPublishedAt(publishedAt);
            r.setUpdatedAt(updatedAt);
            return 1;
        }
    }
}