package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.admin.mapper.AdminCatalogMapper;
import com.ruoyi.zhishan.assessment.AssessmentDefinitionRow;
import com.ruoyi.zhishan.catalog.CounselorProductService;
import com.ruoyi.zhishan.catalog.mapper.ProductMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.content.ContentItemRow;
import com.ruoyi.zhishan.content.ContentService;
import com.ruoyi.zhishan.content.mapper.ContentMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;

/**
 * M11-TK045 商品 / 内容 / 测评管理（API-ADMIN-12~15）：
 * - 商品强制下架复用 CounselorProductService.forceOffShelf（ON_SALE→OFF_SHELF，既有订单不改）；
 * - 首页运营位与百科内容复用 ContentService 既有服务层，补权限（CONTENT_READ/CONTENT_WRITE）与审计；
 * - 测评管理读取/上下架 assessment_definition（PUBLISH/OFFLINE，下架需原因，状态冲突 409）；
 * - 每次写操作记录管理员审计（PRODUCT_FORCE_OFF / CONTENT_STATUS）。
 */
public class AdminCatalogService {
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    public static final int PAGE_SIZE = 20;
    public static final List<String> ASSESSMENT_STATUSES = List.of("DRAFT", "PUBLISHED", "OFFLINE", "ALL");

    private final AdminService admin;
    private final ContentService contentService;
    private final CounselorProductService productService;
    private final ContentMapper contentMapper;
    private final ProductMapper productMapper;
    private final AdminCatalogMapper mapper;
    private final Clock clock;

    public AdminCatalogService(AdminService admin, ContentService contentService,
                               CounselorProductService productService, ContentMapper contentMapper,
                               ProductMapper productMapper, AdminCatalogMapper mapper, Clock clock) {
        this.admin = admin;
        this.contentService = contentService;
        this.productService = productService;
        this.contentMapper = contentMapper;
        this.productMapper = productMapper;
        this.mapper = mapper;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- API-ADMIN-12 商品强制下架

    @Transactional
    public Map<String, Object> forceOffShelf(long productId, Map<String, Object> body, String traceId) {
        AdminContextHolder.AdminContext ctx = admin.requirePermission("CONTENT_WRITE");
        Map<String, Object> b = body == null ? Map.of() : body;
        String reasonCode = trim(b.get("reasonCode"));
        String note = trim(b.get("note"));
        if (reasonCode != null && reasonCode.length() > 64) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "reasonCode 不能超过 64 字");
        }
        if (note != null && note.length() > 255) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "note 不能超过 255 字");
        }
        if (productMapper.findById(productId) == null) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "商品不存在");
        }
        productService.forceOffShelf(productId, ctx.adminId(), reasonCode, note);
        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("productId", productId);
        audit.put("reasonCode", reasonCode);
        audit.put("note", note);
        audit.put("status", "OFF_SHELF");
        admin.recordAudit("PRODUCT_FORCE_OFF", "PRODUCT", String.valueOf(productId),
                JsonUtil.toJson(audit), traceId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("productId", productId);
        out.put("status", "OFF_SHELF");
        return out;
    }

    // ---------------------------------------------------------------- API-ADMIN-13 首页运营位

    public Map<String, Object> listHomeSlots(String cursor) {
        admin.requirePermission("CONTENT_READ");
        return contentService.adminListHomeSlots(cursor);
    }

    @Transactional
    public Map<String, Object> updateHomeSlot(long id, Map<String, Object> body, String traceId) {
        admin.requirePermission("CONTENT_WRITE");
        Map<String, Object> slot = contentService.adminUpdateHomeSlot(id, body);
        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("subAction", "HOME_SLOT_UPDATE");
        audit.put("slotId", id);
        audit.put("title", slot.get("title"));
        audit.put("status", slot.get("status"));
        audit.put("sort", slot.get("sort"));
        audit.put("startAt", slot.get("startAt"));
        audit.put("endAt", slot.get("endAt"));
        admin.recordAudit("CONTENT_STATUS", "HOME_SLOT", String.valueOf(id), JsonUtil.toJson(audit), traceId);
        return slot;
    }

    // ---------------------------------------------------------------- API-ADMIN-14 百科内容

    public Map<String, Object> listContents(String type, String status, String cursor) {
        admin.requirePermission("CONTENT_READ");
        return contentService.adminListContents(type, status, cursor);
    }

    @Transactional
    public Map<String, Object> updateContentStatus(long id, Map<String, Object> body, String traceId) {
        admin.requirePermission("CONTENT_WRITE");
        ContentItemRow row = contentMapper.findContentById(id);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "内容不存在");
        Map<String, Object> b = body == null ? Map.of() : body;
        String action = up(b.get("action"));
        if (!"PUBLISH".equals(action) && !"OFFLINE".equals(action)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "action 不合法");
        }
        String reason = trim(b.get("reason"));
        if (reason != null && reason.length() > 255) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "reason 不能超过 255 字");
        }
        String current = row.getStatus();
        if ("PUBLISH".equals(action) && "PUBLISHED".equals(current)) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "内容状态不允许该操作");
        }
        if ("OFFLINE".equals(action) && !"PUBLISHED".equals(current)) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "内容状态不允许该操作");
        }
        Map<String, Object> updated = contentService.adminUpdateContentStatus(id, body);
        String status = String.valueOf(updated.get("status"));
        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("subAction", "PUBLISH".equals(action) ? "CONTENT_PUBLISH" : "CONTENT_OFFLINE");
        audit.put("contentId", id);
        audit.put("before", current);
        audit.put("status", status);
        audit.put("reason", reason);
        admin.recordAudit("CONTENT_STATUS", "CONTENT", String.valueOf(id), JsonUtil.toJson(audit), traceId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("contentId", id);
        out.put("status", status);
        return out;
    }

    // ---------------------------------------------------------------- API-ADMIN-15 测评管理

    public Map<String, Object> listAssessments(String statusRaw, String cursorRaw) {
        admin.requirePermission("ASSESSMENT_READ");
        String status = up(statusRaw);
        if (status == null) status = "ALL";
        if (!ASSESSMENT_STATUSES.contains(status)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "status 不合法");
        }
        String filter = "ALL".equals(status) ? null : status;
        int offset = parseCursor(cursorRaw);
        int total = mapper.countAssessments(filter);
        List<Map<String, Object>> items = new ArrayList<>();
        for (AssessmentDefinitionRow d : mapper.listAssessments(filter, offset, PAGE_SIZE)) items.add(assessmentView(d));
        int nextOffset = offset + items.size();
        boolean hasMore = nextOffset < total;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("pageSize", PAGE_SIZE);
        out.put("hasMore", hasMore);
        out.put("nextCursor", hasMore ? "a:" + nextOffset : null);
        return out;
    }

    @Transactional
    public Map<String, Object> updateAssessmentStatus(long id, Map<String, Object> body, String traceId) {
        admin.requirePermission("ASSESSMENT_WRITE");
        AssessmentDefinitionRow row = mapper.findAssessment(id);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "测评不存在");
        Map<String, Object> b = body == null ? Map.of() : body;
        String action = up(b.get("action"));
        if (!"PUBLISH".equals(action) && !"OFFLINE".equals(action)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "action 不合法");
        }
        String reason = trim(b.get("reason"));
        if ("OFFLINE".equals(action) && reason == null) {
            throw new ApiException(ErrorCode.REVIEW_REASON_REQUIRED, "请填写下架原因");
        }
        if (reason != null && reason.length() > 255) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "reason 不能超过 255 字");
        }
        String current = row.getStatus();
        if ("PUBLISH".equals(action) && "PUBLISHED".equals(current)) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "测评状态不允许该操作");
        }
        if ("OFFLINE".equals(action) && !"PUBLISHED".equals(current)) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "测评状态不允许该操作");
        }
        String target = "PUBLISH".equals(action) ? "PUBLISHED" : "OFFLINE";
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
        if (mapper.updateAssessmentStatus(id, target, current, now) == 0) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "测评状态不允许该操作");
        }
        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("subAction", "PUBLISH".equals(action) ? "ASSESSMENT_PUBLISH" : "ASSESSMENT_OFFLINE");
        audit.put("assessmentId", id);
        audit.put("before", current);
        audit.put("status", target);
        audit.put("reason", reason);
        admin.recordAudit("CONTENT_STATUS", "ASSESSMENT", String.valueOf(id), JsonUtil.toJson(audit), traceId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("assessmentId", id);
        out.put("status", target);
        return out;
    }

    // ---------------------------------------------------------------- helpers

    private Map<String, Object> assessmentView(AssessmentDefinitionRow d) {
        Map<String, Object> m = new LinkedHashMap<>();
        long priceCent = d.getPriceCent() == null ? 0L : d.getPriceCent();
        m.put("assessmentId", d.getId());
        m.put("title", d.getTitle());
        m.put("description", d.getDescription());
        m.put("priceCent", priceCent);
        m.put("priceYuan", String.format(Locale.ROOT, "%.2f", priceCent / 100.0));
        m.put("questionCount", d.getQuestionCount() == null ? 0 : d.getQuestionCount());
        m.put("estimatedMinutes", d.getEstimatedMinutes() == null ? 0 : d.getEstimatedMinutes());
        m.put("status", d.getStatus());
        String disclaimer = d.getDisclaimer();
        m.put("disclaimer", disclaimer);
        m.put("hasDisclaimer", disclaimer != null && !disclaimer.isBlank());
        m.put("sort", d.getSort() == null ? 0 : d.getSort());
        m.put("createdAt", iso(d.getCreatedAt()));
        m.put("updatedAt", iso(d.getUpdatedAt()));
        return m;
    }

    private static int parseCursor(String raw) {
        String c = raw == null ? null : raw.trim();
        if (c == null || c.isEmpty()) return 0;
        if (!c.matches("^a:\\d+$")) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        try {
            return Integer.parseInt(c.substring(2));
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        }
    }

    private static String iso(LocalDateTime ldt) {
        return ldt == null ? null : ldt.atZone(SHANGHAI).format(ISO);
    }

    private static String trim(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    private static String up(Object v) {
        String s = trim(v);
        return s == null ? null : s.toUpperCase(Locale.ROOT);
    }
}
