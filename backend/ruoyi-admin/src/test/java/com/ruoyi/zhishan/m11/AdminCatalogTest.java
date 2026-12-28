package com.ruoyi.zhishan.m11;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.admin.AdminAuthFilter;
import com.ruoyi.zhishan.admin.AdminCatalogController;
import com.ruoyi.zhishan.admin.AdminCatalogService;
import com.ruoyi.zhishan.admin.AdminRoleRow;
import com.ruoyi.zhishan.admin.AdminService;
import com.ruoyi.zhishan.admin.AdminTokenService;
import com.ruoyi.zhishan.admin.AdminUserRow;
import com.ruoyi.zhishan.assessment.AssessmentDefinitionRow;
import com.ruoyi.zhishan.catalog.CounselorProductService;
import com.ruoyi.zhishan.catalog.ProductRow;
import com.ruoyi.zhishan.catalog.mapper.ProductMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.content.ContentItemRow;
import com.ruoyi.zhishan.content.ContentService;
import com.ruoyi.zhishan.content.mapper.ContentMapper;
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

/** M11-TK045 商品/内容/测评管理 L1/L2：强制下架、运营位、百科上下架、测评上下架、审计与权限。 */
class AdminCatalogTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T02:00:00Z"), ZoneOffset.UTC);
    private M11Fakes.AdminMapperFake mapper;
    private M11Fakes.AdminCatalogMapperFake catalog;
    private ContentService contentService;
    private CounselorProductService productService;
    private ContentMapper contentMapper;
    private ProductMapper productMapper;
    private AdminTokenService tokens;
    private MockMvc mvc;
    private AdminUserRow operator;
    private AdminUserRow reader;

    @BeforeEach void setUp() {
        mapper = new M11Fakes.AdminMapperFake();
        catalog = new M11Fakes.AdminCatalogMapperFake();
        contentService = mock(ContentService.class);
        productService = mock(CounselorProductService.class);
        contentMapper = mock(ContentMapper.class);
        productMapper = mock(ProductMapper.class);
        tokens = new AdminTokenService("test-secret-0123456789abcdef", CLOCK);
        AdminService admin = new AdminService(mapper, tokens, CLOCK);
        AdminCatalogService service = new AdminCatalogService(admin, contentService, productService,
                contentMapper, productMapper, catalog, CLOCK);
        mvc = MockMvcBuilders.standaloneSetup(new AdminCatalogController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AdminAuthFilter(tokens))
                .build();
        AdminRoleRow op = mapper.seedRole("OPERATOR", "运营",
                "[\"CONTENT_READ\",\"CONTENT_WRITE\",\"ASSESSMENT_READ\",\"ASSESSMENT_WRITE\"]");
        AdminRoleRow ro = mapper.seedRole("READER", "只读", "[\"CONTENT_READ\",\"ASSESSMENT_READ\"]");
        operator = mapper.seedAdmin("op01", "x", "运营甲", op, "ACTIVE");
        reader = mapper.seedAdmin("rd01", "x", "只读乙", ro, "ACTIVE");
    }

    private String tokenFor(AdminUserRow u) {
        return tokens.issue(u.getId(), u.getRoleCode());
    }

    @Test void forceOffShelfDelegatesValidatesAndAudits() throws Exception {
        ProductRow p = new ProductRow();
        p.setId(8L); p.setStatus("ON_SALE");
        when(productMapper.findById(8L)).thenReturn(p);
        when(productService.forceOffShelf(anyLong(), anyLong(), any(), any())).thenReturn(Map.of("status", "OFF_SHELF"));
        String body = mvc.perform(post("/admin/products/8/force-off-shelf")
                        .header("Authorization", "Bearer " + tokenFor(operator)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reasonCode\":\"COMPLIANCE\",\"note\":\"存在违规宣传内容\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("OFF_SHELF"))
                .andReturn().getResponse().getContentAsString();
        assertEquals(8, ((Number) JsonPath.read(body, "$.data.productId")).intValue());
        verify(productService).forceOffShelf(8L, operator.getId(), "COMPLIANCE", "存在违规宣传内容");
        assertTrue(mapper.audits.stream().anyMatch(a -> "PRODUCT_FORCE_OFF".equals(a.getAction())
                && "PRODUCT".equals(a.getTargetType()) && "8".equals(a.getTargetId())
                && a.getDetail().contains("COMPLIANCE")));

        // 原因缺失 → 业务服务 REVIEW_REASON_REQUIRED
        when(productService.forceOffShelf(eq(8L), anyLong(), isNull(), isNull()))
                .thenThrow(new ApiException(ErrorCode.REVIEW_REASON_REQUIRED, "请填写强制下架原因"));
        mvc.perform(post("/admin/products/8/force-off-shelf")
                        .header("Authorization", "Bearer " + tokenFor(operator)).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REVIEW_REASON_REQUIRED"));
        mvc.perform(post("/admin/products/999/force-off-shelf")
                        .header("Authorization", "Bearer " + tokenFor(operator)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"x\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("商品不存在"));
        mvc.perform(post("/admin/products/8/force-off-shelf")
                        .header("Authorization", "Bearer " + tokenFor(operator)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reasonCode\":\"" + "R".repeat(65) + "\",\"note\":\"x\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("reasonCode 不能超过 64 字"));
        // 只读角色 403
        mvc.perform(post("/admin/products/8/force-off-shelf")
                        .header("Authorization", "Bearer " + tokenFor(reader)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"x\"}"))
                .andExpect(status().isForbidden());
    }

    @Test void homeSlotsListAndUpdateWithAudit() throws Exception {
        when(contentService.adminListHomeSlots("s:20")).thenReturn(Map.of("items", List.of(), "total", 0));
        mvc.perform(get("/admin/home-slots?cursor=s:20").header("Authorization", "Bearer " + tokenFor(reader)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        verify(contentService).adminListHomeSlots("s:20");

        Map<String, Object> slot = new LinkedHashMap<>();
        slot.put("slotId", 5L); slot.put("title", "新首页位"); slot.put("status", "PUBLISHED"); slot.put("sort", 3);
        when(contentService.adminUpdateHomeSlot(eq(5L), anyMap())).thenReturn(slot);
        String body = mvc.perform(put("/admin/home-slots/5")
                        .header("Authorization", "Bearer " + tokenFor(operator)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"新首页位\",\"sort\":3,\"status\":\"PUBLISHED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.title").value("新首页位"))
                .andReturn().getResponse().getContentAsString();
        assertEquals(5, ((Number) JsonPath.read(body, "$.data.slotId")).intValue());
        assertTrue(mapper.audits.stream().anyMatch(a -> "CONTENT_STATUS".equals(a.getAction())
                && "HOME_SLOT".equals(a.getTargetType()) && a.getDetail().contains("HOME_SLOT_UPDATE")));
        // 只读角色不可改
        mvc.perform(put("/admin/home-slots/5").header("Authorization", "Bearer " + tokenFor(reader))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\"}"))
                .andExpect(status().isForbidden());
    }

    @Test void contentListAndStatusTransitionsWithAudit() throws Exception {
        ContentItemRow draft = new ContentItemRow();
        draft.setId(12L); draft.setStatus("DRAFT"); draft.setTitle("草稿");
        when(contentMapper.findContentById(12L)).thenReturn(draft);
        when(contentService.adminUpdateContentStatus(eq(12L), anyMap())).thenReturn(Map.of("contentId", 12L, "status", "PUBLISHED"));
        mvc.perform(post("/admin/contents/12/status").header("Authorization", "Bearer " + tokenFor(operator))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"PUBLISH\",\"reason\":\"审核通过\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PUBLISHED"));
        verify(contentService).adminUpdateContentStatus(eq(12L), argThat(m -> "PUBLISH".equals(m.get("action"))));
        assertTrue(mapper.audits.stream().anyMatch(a -> "CONTENT_STATUS".equals(a.getAction())
                && "CONTENT".equals(a.getTargetType()) && a.getDetail().contains("CONTENT_PUBLISH")));

        // DRAFT 不可下架 → 409
        mvc.perform(post("/admin/contents/12/status").header("Authorization", "Bearer " + tokenFor(operator))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"OFFLINE\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVIEW_STATE_CONFLICT"));
        // 已发布再发布 → 409
        draft.setStatus("PUBLISHED");
        mvc.perform(post("/admin/contents/12/status").header("Authorization", "Bearer " + tokenFor(operator))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"PUBLISH\"}"))
                .andExpect(status().isConflict());
        // 已发布下架 → 200 OFFLINE
        when(contentService.adminUpdateContentStatus(eq(12L), anyMap())).thenReturn(Map.of("contentId", 12L, "status", "OFFLINE"));
        mvc.perform(post("/admin/contents/12/status").header("Authorization", "Bearer " + tokenFor(operator))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"OFFLINE\",\"reason\":\"内容调整\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("OFFLINE"));
        // 非法 action / 不存在 / 超长 reason
        mvc.perform(post("/admin/contents/12/status").header("Authorization", "Bearer " + tokenFor(operator))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"DELETE\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("action 不合法"));
        mvc.perform(post("/admin/contents/999/status").header("Authorization", "Bearer " + tokenFor(operator))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"PUBLISH\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("内容不存在"));
        mvc.perform(post("/admin/contents/12/status").header("Authorization", "Bearer " + tokenFor(operator))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"PUBLISH\",\"reason\":\"" + "长".repeat(256) + "\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("reason 不能超过 255 字"));

        when(contentService.adminListContents("ARTICLE", "PUBLISHED", "c:20")).thenReturn(Map.of("items", List.of(), "total", 0));
        mvc.perform(get("/admin/contents?type=ARTICLE&status=PUBLISHED&cursor=c:20")
                        .header("Authorization", "Bearer " + tokenFor(reader)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        verify(contentService).adminListContents("ARTICLE", "PUBLISHED", "c:20");
    }

    @Test void assessmentListFiltersPagingAndDisclaimer() throws Exception {
        catalog.assessments.put(1L, def(1L, "情绪测评", 0L, "PUBLISHED", 1));
        catalog.assessments.put(2L, def(2L, "压力测评", 990L, "DRAFT", 2));
        String all = mvc.perform(get("/admin/assessments").header("Authorization", "Bearer " + tokenFor(reader)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(2, ((Number) JsonPath.read(all, "$.data.total")).intValue());
        assertEquals("情绪测评", JsonPath.read(all, "$.data.items[0].title"));
        assertEquals("9.90", JsonPath.read(all, "$.data.items[1].priceYuan"));
        assertEquals(Boolean.TRUE, JsonPath.read(all, "$.data.items[0].hasDisclaimer"));
        assertEquals(Boolean.FALSE, JsonPath.read(all, "$.data.hasMore"));
        String pub = mvc.perform(get("/admin/assessments?status=PUBLISHED").header("Authorization", "Bearer " + tokenFor(reader)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(1, ((Number) JsonPath.read(pub, "$.data.total")).intValue());
        assertEquals("1", JsonPath.read(pub, "$.data.items[0].assessmentId").toString());
        mvc.perform(get("/admin/assessments?status=BAD").header("Authorization", "Bearer " + tokenFor(reader)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("status 不合法"));
        mvc.perform(get("/admin/assessments?cursor=x:1").header("Authorization", "Bearer " + tokenFor(reader)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("cursor 不合法"));
    }

    @Test void assessmentStatusTransitionsAuditAndPermissions() throws Exception {
        catalog.assessments.put(2L, def(2L, "压力测评", 990L, "DRAFT", 2));
        String op = tokenFor(operator);
        mvc.perform(post("/admin/assessments/2/status").header("Authorization", "Bearer " + op)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"PUBLISH\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PUBLISHED"));
        assertEquals("PUBLISHED", catalog.assessments.get(2L).getStatus());
        assertTrue(mapper.audits.stream().anyMatch(a -> "ASSESSMENT".equals(a.getTargetType())
                && a.getDetail().contains("ASSESSMENT_PUBLISH")));
        // 下架必须填原因
        mvc.perform(post("/admin/assessments/2/status").header("Authorization", "Bearer " + op)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"OFFLINE\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REVIEW_REASON_REQUIRED"));
        mvc.perform(post("/admin/assessments/2/status").header("Authorization", "Bearer " + op)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"OFFLINE\",\"reason\":\"题目调整\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("OFFLINE"));
        assertEquals("OFFLINE", catalog.assessments.get(2L).getStatus());
        // 已下架再下架 409；非法 action；不存在
        mvc.perform(post("/admin/assessments/2/status").header("Authorization", "Bearer " + op)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"OFFLINE\",\"reason\":\"重复\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVIEW_STATE_CONFLICT"));
        mvc.perform(post("/admin/assessments/2/status").header("Authorization", "Bearer " + op)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"DELETE\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("action 不合法"));
        mvc.perform(post("/admin/assessments/999/status").header("Authorization", "Bearer " + op)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"PUBLISH\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.msg").value("测评不存在"));
        // 只读角色 403
        mvc.perform(post("/admin/assessments/2/status").header("Authorization", "Bearer " + tokenFor(reader))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"PUBLISH\"}"))
                .andExpect(status().isForbidden());
    }

    private static AssessmentDefinitionRow def(long id, String title, long priceCent, String status, int sort) {
        AssessmentDefinitionRow d = new AssessmentDefinitionRow();
        d.setId(id); d.setTitle(title); d.setPriceCent(priceCent); d.setQuestionCount(10);
        d.setEstimatedMinutes(5); d.setStatus(status); d.setSort(sort);
        d.setDisclaimer("本测评不替代专业医疗诊断");
        d.setCreatedAt(LocalDateTime.of(2026, 12, 20, 9, 0));
        d.setUpdatedAt(LocalDateTime.of(2026, 12, 20, 9, 0));
        return d;
    }
}
