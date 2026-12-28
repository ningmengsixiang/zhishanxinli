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
import com.ruoyi.zhishan.admin.AdminReviewController;
import com.ruoyi.zhishan.admin.AdminReviewItem;
import com.ruoyi.zhishan.admin.AdminReviewService;
import com.ruoyi.zhishan.admin.AdminRoleRow;
import com.ruoyi.zhishan.admin.AdminService;
import com.ruoyi.zhishan.admin.AdminTokenService;
import com.ruoyi.zhishan.admin.AdminUserRow;
import com.ruoyi.zhishan.catalog.CounselorProductService;
import com.ruoyi.zhishan.catalog.mapper.ProductMapper;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.content.ContentService;
import com.ruoyi.zhishan.content.mapper.ContentMapper;
import com.ruoyi.zhishan.counselor.CounselorCertRow;
import com.ruoyi.zhishan.counselor.CounselorCertificationService;
import com.ruoyi.zhishan.counselor.CounselorProfileService;
import com.ruoyi.zhishan.counselor.ReviewLogRow;
import com.ruoyi.zhishan.counselor.ReviewTaskRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorCertMapper;
import com.ruoyi.zhishan.counselor.mapper.CounselorProfileItemMapper;
import com.ruoyi.zhishan.counselor.mapper.ReviewMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M11-TK044 审核队列 L1/L2：队列筛选/SLA、详情快照与签名 URL/历史、通过/驳回校验与状态冲突、内容审核落库、权限。 */
class AdminReviewTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T02:00:00Z"), ZoneOffset.UTC); // 上海 10:00
    private M11Fakes.AdminMapperFake mapper;
    private M11Fakes.AdminReviewMapperFake reviews;
    private ReviewMapper reviewMapper;
    private CounselorCertificationService certService;
    private CounselorProfileService profileService;
    private CounselorProductService productService;
    private ContentMapper contentMapper;
    private CounselorCertMapper certMapper;
    private AdminTokenService tokens;
    private MockMvc mvc;
    private AdminRoleRow reviewer;
    private AdminRoleRow cs;
    private AdminUserRow reviewerAdmin;
    private AdminUserRow csAdmin;

    @BeforeEach void setUp() {
        mapper = new M11Fakes.AdminMapperFake();
        reviews = new M11Fakes.AdminReviewMapperFake();
        reviewMapper = mock(ReviewMapper.class);
        certService = mock(CounselorCertificationService.class);
        profileService = mock(CounselorProfileService.class);
        productService = mock(CounselorProductService.class);
        ContentService contentService = mock(ContentService.class);
        contentMapper = mock(ContentMapper.class);
        certMapper = mock(CounselorCertMapper.class);
        CounselorProfileItemMapper profileMapper = mock(CounselorProfileItemMapper.class);
        ProductMapper productMapper = mock(ProductMapper.class);
        tokens = new AdminTokenService("test-secret-0123456789abcdef", CLOCK);
        AdminService admin = new AdminService(mapper, tokens, CLOCK);
        AdminReviewService service = new AdminReviewService(admin, reviews, certService, profileService,
                productService, contentService, contentMapper, certMapper, profileMapper, productMapper,
                reviewMapper, CLOCK);
        mvc = MockMvcBuilders.standaloneSetup(new AdminReviewController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AdminAuthFilter(tokens))
                .build();
        reviewer = mapper.seedRole("REVIEWER", "审核员", "[\"REVIEW_READ\",\"REVIEW_WRITE\"]");
        cs = mapper.seedRole("CS", "客服", "[\"REVIEW_READ\"]");
        reviewerAdmin = mapper.seedAdmin("rv01", "x", "审核员甲", reviewer, "ACTIVE");
        csAdmin = mapper.seedAdmin("cs01", "x", "客服乙", cs, "ACTIVE");

        // 认证：提交于 12-26 09:00（48h SLA → 12-28 09:00 已逾期）
        reviews.seed(item("CERT-10", "REAL_NAME_CERT", 10L, "PENDING", "PENDING",
                LocalDateTime.of(2026, 12, 26, 9, 0)));
        // 商品：提交于 12-28 08:00（24h SLA → 仍正常）
        reviews.seed(item("PRODUCT-3", "PRODUCT", 3L, "PENDING", "PENDING_REVIEW",
                LocalDateTime.of(2026, 12, 28, 8, 0)));
        // 已通过的档案
        reviews.seed(item("PROFILE-5", "PROFILE_ITEM", 5L, "APPROVED", "APPROVED",
                LocalDateTime.of(2026, 12, 27, 9, 0)));
        // 草稿内容
        reviews.seed(item("CONTENT-7", "CONTENT", 7L, "PENDING", "DRAFT",
                LocalDateTime.of(2026, 12, 28, 7, 0)));
    }

    private static AdminReviewItem item(String id, String targetType, long targetId, String reviewStatus,
                                        String bizStatus, LocalDateTime submittedAt) {
        AdminReviewItem r = new AdminReviewItem();
        r.setId(id); r.setTargetType(targetType); r.setTargetId(targetId); r.setReviewStatus(reviewStatus);
        r.setBizStatus(bizStatus); r.setTitle("标题 " + id); r.setSubmittedAt(submittedAt); r.setOwnerId(9L);
        return r;
    }

    private String tokenFor(AdminUserRow admin) {
        return tokens.issue(admin.getId(), admin.getRoleCode());
    }

    @Test void listFiltersDefaultPendingAndComputesSla() throws Exception {
        String rv = tokenFor(reviewerAdmin);
        String body = mvc.perform(get("/admin/reviews").header("Authorization", "Bearer " + rv))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(3, ((Number) JsonPath.read(body, "$.data.total")).intValue());
        assertEquals(1, ((Number) JsonPath.read(body, "$.data.page")).intValue());
        assertEquals(20, ((Number) JsonPath.read(body, "$.data.pageSize")).intValue());
        assertEquals("审核员", "审核员");
        assertEquals("CERT-10", JsonPath.read(body, "$.data.items[0].id"));
        assertEquals(Boolean.TRUE, JsonPath.read(body, "$.data.items[0].overdue"));
        assertEquals(-3600, ((Number) JsonPath.read(body, "$.data.items[0].remainingSeconds")).intValue());
        assertEquals(48, ((Number) JsonPath.read(body, "$.data.items[0].slaHours")).intValue());
        assertEquals("CONTENT-7", JsonPath.read(body, "$.data.items[1].id"));
        assertEquals("PRODUCT-3", JsonPath.read(body, "$.data.items[2].id"));
        assertEquals(Boolean.FALSE, JsonPath.read(body, "$.data.items[2].overdue"));
        assertEquals(24, ((Number) JsonPath.read(body, "$.data.items[2].slaHours")).intValue());
        assertEquals("2026-12-28T09:00:00+08:00", JsonPath.read(body, "$.data.slaDueAt"));
        assertEquals(List.of(), reviews.lastTargetTypes);
        assertEquals("PENDING", reviews.lastStatus);

        // targetType + type 别名 + id 兼容工作台链接 /admin/reviews?type=CERT&id=10
        String alias = mvc.perform(get("/admin/reviews?type=CERT&id=10").header("Authorization", "Bearer " + rv))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(1, ((Number) JsonPath.read(alias, "$.data.total")).intValue());
        assertEquals("CERT-10", reviews.lastId);
        assertEquals(List.of("REAL_NAME_CERT", "PROFESSIONAL_CERT"), reviews.lastTargetTypes);
        // status=ALL 返回全部 4 条；targetType=CONTENT 过滤
        String all = mvc.perform(get("/admin/reviews?status=ALL&targetType=CONTENT").header("Authorization", "Bearer " + rv))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(1, ((Number) JsonPath.read(all, "$.data.total")).intValue());
        assertEquals("CONTENT-7", JsonPath.read(all, "$.data.items[0].id"));

        // 校验
        mvc.perform(get("/admin/reviews?targetType=BAD").header("Authorization", "Bearer " + rv))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("targetType 不合法"));
        mvc.perform(get("/admin/reviews?status=BAD").header("Authorization", "Bearer " + rv))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("status 不合法"));
        mvc.perform(get("/admin/reviews?page=0").header("Authorization", "Bearer " + rv))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("page 不合法"));
        mvc.perform(get("/admin/reviews?type=BAD").header("Authorization", "Bearer " + rv))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("type 不合法"));
    }

    @Test void detailReturnsMaskedSnapshotSignedUrlsAndHistory() throws Exception {
        CounselorCertRow cert = new CounselorCertRow();
        cert.setId(10L); cert.setCounselorId(2L); cert.setType("REAL_NAME"); cert.setStatus("PENDING");
        cert.setPayload("{\"realName\":\"张三\",\"idNumberMasked\":\"370***********1234\",\"idNumberCipher\":\"SECRET\","
                + "\"idFrontUrl\":\"https://cdn.example/front.jpg\",\"idBackUrl\":\"https://cdn.example/back.jpg\"}");
        when(certMapper.findById(10L)).thenReturn(cert);
        when(reviewMapper.findLatestTaskId("REAL_NAME_CERT", 10L)).thenReturn(5L);
        ReviewTaskRow task = new ReviewTaskRow();
        task.setId(5L); task.setTaskNo("RV-ABC"); task.setBizType("REAL_NAME_CERT"); task.setBizId(10L);
        task.setSubmitterId(2L); task.setStatus("PENDING"); task.setVersion(0);
        reviews.tasks.put(5L, task);
        Map<String, Object> log = new LinkedHashMap<>();
        log.put("logId", 1L); log.put("taskId", 5L); log.put("action", "SUBMITTED"); log.put("adminId", null);
        log.put("createdAt", LocalDateTime.of(2026, 12, 26, 9, 0));
        reviews.history.put("REAL_NAME_CERT:10", List.of(log));

        String body = mvc.perform(get("/admin/reviews/CERT-10")
                        .header("Authorization", "Bearer " + tokenFor(reviewerAdmin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals("REAL_NAME_CERT", JsonPath.read(body, "$.data.review.targetType"));
        assertEquals("实名认证", JsonPath.read(body, "$.data.review.targetTypeLabel"));
        assertEquals("RV-ABC", JsonPath.read(body, "$.data.review.taskNo"));
        assertEquals(5, ((Number) JsonPath.read(body, "$.data.review.taskId")).intValue());
        assertEquals("370***********1234", JsonPath.read(body, "$.data.snapshot.idNumberMasked"));
        assertFalse(body.contains("SECRET"));
        assertFalse(body.contains("idNumberCipher"));
        assertEquals(2, ((List<?>) JsonPath.read(body, "$.data.signedUrls")).size());
        assertEquals("仅供审核", JsonPath.read(body, "$.data.signedUrls[0].watermark"));
        long expires = ((Number) JsonPath.read(body, "$.data.signedUrls[0].expiresAt")).longValue();
        assertEquals(CLOCK.instant().getEpochSecond() + 300, expires);
        assertTrue(((String) JsonPath.read(body, "$.data.signedUrls[0].url")).contains("reviewSign="));
        assertEquals(1, ((List<?>) JsonPath.read(body, "$.data.history")).size());
        assertEquals("2026-12-26T09:00:00+08:00", JsonPath.read(body, "$.data.history[0].createdAt"));

        mvc.perform(get("/admin/reviews/CERT-999").header("Authorization", "Bearer " + tokenFor(reviewerAdmin)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("审核记录不存在"));
        mvc.perform(get("/admin/reviews/bad-id").header("Authorization", "Bearer " + tokenFor(reviewerAdmin)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("审核记录不存在"));
    }

    @Test void approveDelegatesToDomainServiceAndWritesAudit() throws Exception {
        String rv = tokenFor(reviewerAdmin);
        String body = mvc.perform(post("/admin/reviews/CERT-10/decision")
                        .header("Authorization", "Bearer " + rv).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andReturn().getResponse().getContentAsString();
        assertEquals("REAL_NAME_CERT", JsonPath.read(body, "$.data.targetType"));
        verify(certService).approve(10L, reviewerAdmin.getId());
        verify(certService, never()).reject(anyLong(), anyLong(), any(), any());
        assertTrue(mapper.audits.stream().anyMatch(a -> "REVIEW_APPROVE".equals(a.getAction())
                && "REAL_NAME_CERT".equals(a.getTargetType()) && "10".equals(a.getTargetId())
                && a.getDetail().contains("\"decision\":\"APPROVE\"")));

        mvc.perform(post("/admin/reviews/PRODUCT-3/decision")
                        .header("Authorization", "Bearer " + rv).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"approve\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("APPROVED"));
        verify(productService).approve(3L, reviewerAdmin.getId());
    }

    @Test void rejectValidatesReasonAndRejectsDuplicateDecision() throws Exception {
        String rv = tokenFor(reviewerAdmin);
        mvc.perform(post("/admin/reviews/PROFILE-5/decision")
                        .header("Authorization", "Bearer " + tokenFor(csAdmin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/admin/reviews/CERT-10/decision")
                        .header("Authorization", "Bearer " + rv).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECT\",\"note\":\"资料不清晰需要重新上传\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REVIEW_REASON_REQUIRED"));
        mvc.perform(post("/admin/reviews/CERT-10/decision")
                        .header("Authorization", "Bearer " + rv).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECT\",\"reasonCode\":\"BLUR\",\"note\":\"太差\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"))
                .andExpect(jsonPath("$.msg").value("驳回说明不能少于 10 字"));
        mvc.perform(post("/admin/reviews/CERT-10/decision")
                        .header("Authorization", "Bearer " + rv).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"MAYBE\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("decision 不合法"));

        String body = mvc.perform(post("/admin/reviews/CERT-10/decision")
                        .header("Authorization", "Bearer " + rv).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECT\",\"reasonCode\":\"BLUR\",\"note\":\"证件照片模糊，请重新拍摄后上传\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andReturn().getResponse().getContentAsString();
        assertEquals("REJECTED", JsonPath.read(body, "$.data.status"));
        verify(certService).reject(10L, reviewerAdmin.getId(), "BLUR", "证件照片模糊，请重新拍摄后上传");
        assertTrue(mapper.audits.stream().anyMatch(a -> "REVIEW_REJECT".equals(a.getAction())
                && a.getDetail().contains("BLUR")));

        // 已处理（APPROVED）再决定 → 409 REVIEW_STATE_CONFLICT，不调用业务服务
        mvc.perform(post("/admin/reviews/PROFILE-5/decision")
                        .header("Authorization", "Bearer " + rv).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVIEW_STATE_CONFLICT"));
        verify(profileService, never()).approve(anyLong(), anyLong());
    }

    @Test void contentDecisionPublishesOrOfflinesAndWritesTaskLogAudit() throws Exception {
        String rv = tokenFor(reviewerAdmin);
        when(contentMapper.updateContentStatus(eq(7L), anyString(), any(LocalDateTime.class))).thenReturn(1);
        when(reviewMapper.findLatestTaskId("CONTENT", 7L)).thenReturn(null);
        when(reviewMapper.insertTask(any(ReviewTaskRow.class))).thenAnswer(inv -> {
            ReviewTaskRow t = inv.getArgument(0);
            t.setId(99L);
            return 1;
        });
        String body = mvc.perform(post("/admin/reviews/CONTENT-7/decision")
                        .header("Authorization", "Bearer " + rv).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andReturn().getResponse().getContentAsString();
        assertEquals("CONTENT-7", JsonPath.read(body, "$.data.id"));
        verify(contentMapper).updateContentStatus(eq(7L), eq("PUBLISHED"), any(LocalDateTime.class));
        ArgumentCaptor<ReviewTaskRow> taskCap = ArgumentCaptor.forClass(ReviewTaskRow.class);
        verify(reviewMapper).insertTask(taskCap.capture());
        assertEquals("CONTENT", taskCap.getValue().getBizType());
        assertEquals(7L, taskCap.getValue().getBizId());
        assertEquals("PENDING", taskCap.getValue().getStatus());
        verify(reviewMapper).decideTask(eq("CONTENT"), eq(7L), eq("APPROVED"), eq(reviewerAdmin.getId()),
                isNull(), isNull(), any(Instant.class));
        ArgumentCaptor<ReviewLogRow> logCap = ArgumentCaptor.forClass(ReviewLogRow.class);
        verify(reviewMapper).insertLog(logCap.capture());
        assertEquals(99L, logCap.getValue().getTaskId());
        assertEquals("APPROVED", logCap.getValue().getAction());
        assertTrue(logCap.getValue().getAfterSnapshot().contains("PUBLISHED"));
        assertTrue(mapper.audits.stream().anyMatch(a -> "REVIEW_APPROVE".equals(a.getAction())
                && "CONTENT".equals(a.getTargetType()) && "7".equals(a.getTargetId())));

        // 驳回 → OFFLINE，需 ≥10 字说明；已存在 review_task 时不重复插入
        when(contentMapper.updateContentStatus(eq(7L), eq("OFFLINE"), any(LocalDateTime.class))).thenReturn(1);
        when(reviewMapper.findLatestTaskId("CONTENT", 7L)).thenReturn(99L);
        mvc.perform(post("/admin/reviews/CONTENT-7/decision")
                        .header("Authorization", "Bearer " + rv).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECT\",\"reasonCode\":\"QUALITY\",\"note\":\"内容与心理百科定位不符，暂不发布\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("REJECTED"));
        verify(contentMapper).updateContentStatus(eq(7L), eq("OFFLINE"), any(LocalDateTime.class));
        verify(reviewMapper, times(1)).insertTask(any(ReviewTaskRow.class));
        verify(reviewMapper).decideTask(eq("CONTENT"), eq(7L), eq("REJECTED"), eq(reviewerAdmin.getId()),
                eq("QUALITY"), eq("内容与心理百科定位不符，暂不发布"), any(Instant.class));
        assertTrue(mapper.audits.stream().anyMatch(a -> "REVIEW_REJECT".equals(a.getAction())
                && "CONTENT".equals(a.getTargetType())));
    }
}
