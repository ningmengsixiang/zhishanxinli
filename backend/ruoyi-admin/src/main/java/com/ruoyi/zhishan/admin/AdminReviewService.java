package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.admin.mapper.AdminReviewMapper;
import com.ruoyi.zhishan.catalog.CounselorProductService;
import com.ruoyi.zhishan.catalog.ProductRow;
import com.ruoyi.zhishan.catalog.mapper.ProductMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.content.ContentItemRow;
import com.ruoyi.zhishan.content.ContentService;
import com.ruoyi.zhishan.content.mapper.ContentMapper;
import com.ruoyi.zhishan.counselor.CounselorCertRow;
import com.ruoyi.zhishan.counselor.CounselorCertificationService;
import com.ruoyi.zhishan.counselor.CounselorProfileItemRow;
import com.ruoyi.zhishan.counselor.CounselorProfileService;
import com.ruoyi.zhishan.counselor.ReviewLogRow;
import com.ruoyi.zhishan.counselor.ReviewTaskRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorCertMapper;
import com.ruoyi.zhishan.counselor.mapper.CounselorProfileItemMapper;
import com.ruoyi.zhishan.counselor.mapper.ReviewMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

/**
 * M11-TK044 审核队列（API-ADMIN-09~11）：
 * - 队列以业务表为唯一事实源（认证 / 专业信息 / 执业档案 / 商品 / 内容），与工作台待办口径一致；
 * - id 采用复合串 CERT-{id} / PROFILE-{id} / PRODUCT-{id} / CONTENT-{id}，详情与决定复用；
 * - 审核决定复用各业务域既有服务（认证/档案/商品），内容审核在本服务内落库并写 review_task/review_log；
 * - 驳回说明 ≥ 10 字；重复审核 409 REVIEW_STATE_CONFLICT；每次决定写管理员审计 REVIEW_APPROVE/REVIEW_REJECT。
 */
public class AdminReviewService {
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    public static final int PAGE_SIZE = 20;
    public static final int SIGNED_URL_TTL_SECONDS = 300;
    public static final List<String> TARGET_TYPES = List.of(
            "REAL_NAME_CERT", "PROFESSIONAL_CERT", "PROFILE_ITEM", "PRACTICE_ARCHIVE", "PRODUCT", "CONTENT");
    public static final List<String> STATUSES = List.of("PENDING", "APPROVED", "REJECTED", "ALL");
    private static final Map<String, String> TYPE_LABELS = Map.of(
            "REAL_NAME_CERT", "实名认证", "PROFESSIONAL_CERT", "职业认证", "PROFILE_ITEM", "专业信息",
            "PRACTICE_ARCHIVE", "执业档案", "PRODUCT", "咨询商品", "CONTENT", "心理百科内容");

    private final AdminService admin;
    private final AdminReviewMapper mapper;
    private final CounselorCertificationService certService;
    private final CounselorProfileService profileService;
    private final CounselorProductService productService;
    private final ContentService contentService;
    private final ContentMapper contentMapper;
    private final CounselorCertMapper certMapper;
    private final CounselorProfileItemMapper profileMapper;
    private final ProductMapper productMapper;
    private final ReviewMapper reviewMapper;
    private final Clock clock;

    public AdminReviewService(AdminService admin, AdminReviewMapper mapper,
                              CounselorCertificationService certService, CounselorProfileService profileService,
                              CounselorProductService productService, ContentService contentService,
                              ContentMapper contentMapper, CounselorCertMapper certMapper,
                              CounselorProfileItemMapper profileMapper, ProductMapper productMapper,
                              ReviewMapper reviewMapper, Clock clock) {
        this.admin = admin;
        this.mapper = mapper;
        this.certService = certService;
        this.profileService = profileService;
        this.productService = productService;
        this.contentService = contentService;
        this.contentMapper = contentMapper;
        this.certMapper = certMapper;
        this.profileMapper = profileMapper;
        this.productMapper = productMapper;
        this.reviewMapper = reviewMapper;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- API-ADMIN-09 队列

    public Map<String, Object> list(String targetTypeRaw, String statusRaw, String pageRaw,
                                    String typeRaw, String idRaw) {
        admin.requirePermission("REVIEW_READ");
        String targetType = up(targetTypeRaw);
        if (targetType != null && !TARGET_TYPES.contains(targetType)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "targetType 不合法");
        }
        String type = up(typeRaw);
        if (type != null && !List.of("CERT", "PROFILE", "PRODUCT", "CONTENT").contains(type)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "type 不合法");
        }
        if (targetType == null && type != null) {
            targetType = switch (type) {
                case "CERT" -> "CERT";
                case "PROFILE" -> "PROFILE";
                case "PRODUCT" -> "PRODUCT";
                default -> "CONTENT";
            };
        }
        List<String> targetTypes = new ArrayList<>();
        if (targetType != null) {
            switch (targetType) {
                case "CERT" -> { targetTypes.add("REAL_NAME_CERT"); targetTypes.add("PROFESSIONAL_CERT"); }
                case "PROFILE" -> { targetTypes.add("PROFILE_ITEM"); targetTypes.add("PRACTICE_ARCHIVE"); }
                default -> targetTypes.add(targetType);
            }
        }
        String status = up(statusRaw);
        if (status == null) status = "PENDING";
        if (!STATUSES.contains(status)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "status 不合法");
        String reviewStatus = "ALL".equals(status) ? null : status;
        int page = parsePage(pageRaw);

        String filterId = null;
        String idTrim = trim(idRaw);
        if (idTrim != null) {
            if (idTrim.matches("^(CERT|PROFILE|PRODUCT|CONTENT)-\\d+$")) {
                filterId = idTrim;
            } else if (idTrim.matches("^\\d+$") && type != null) {
                filterId = type + "-" + idTrim;
            } else {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "id 不合法");
            }
        }

        int total = mapper.countReviews(targetTypes, reviewStatus, filterId);
        int offset = (page - 1) * PAGE_SIZE;
        LocalDateTime now = nowLocal();
        List<Map<String, Object>> items = new ArrayList<>();
        LocalDateTime earliestDue = null;
        for (AdminReviewItem r : mapper.listReviews(targetTypes, reviewStatus, filterId, offset, PAGE_SIZE)) {
            Map<String, Object> m = itemView(r, now);
            items.add(m);
            if ("PENDING".equals(r.getReviewStatus()) && r.getSubmittedAt() != null) {
                LocalDateTime due = r.getSubmittedAt().plusHours(slaHours(r.getTargetType()));
                if (earliestDue == null || due.isBefore(earliestDue)) earliestDue = due;
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("page", page);
        out.put("pageSize", PAGE_SIZE);
        out.put("hasMore", offset + items.size() < total);
        out.put("slaDueAt", iso(earliestDue));
        out.put("generatedAt", iso(now));
        return out;
    }

    // ---------------------------------------------------------------- API-ADMIN-10 详情

    public Map<String, Object> detail(String idRaw) {
        admin.requirePermission("REVIEW_READ");
        String id = parseId(idRaw);
        AdminReviewItem item = mapper.findById(id);
        if (item == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "审核记录不存在");
        LocalDateTime now = nowLocal();
        Instant nowInstant = clock.instant();
        Long taskId = reviewMapper.findLatestTaskId(item.getTargetType(), item.getTargetId());
        ReviewTaskRow task = taskId == null ? null : mapper.findTask(taskId);

        Map<String, Object> review = new LinkedHashMap<>();
        review.put("id", item.getId());
        review.put("targetType", item.getTargetType());
        review.put("targetTypeLabel", TYPE_LABELS.getOrDefault(item.getTargetType(), item.getTargetType()));
        review.put("targetId", item.getTargetId());
        review.put("title", item.getTitle());
        review.put("status", item.getReviewStatus());
        review.put("bizStatus", item.getBizStatus());
        review.put("submittedAt", iso(item.getSubmittedAt()));
        review.put("slaDueAt", item.getSubmittedAt() == null ? null
                : iso(item.getSubmittedAt().plusHours(slaHours(item.getTargetType()))));
        review.put("reviewedAt", iso(item.getReviewedAt()));
        review.put("reasonCode", item.getReasonCode());
        review.put("reasonText", item.getReasonText());
        review.put("taskId", taskId);
        review.put("taskNo", task == null ? null : task.getTaskNo());
        review.put("assigneeAdminId", task == null ? null : task.getAssigneeAdminId());
        review.put("submitterId", task == null ? null : task.getSubmitterId());
        review.put("version", task == null ? null : task.getVersion());

        Map<String, Object> snapshot = snapshot(item);
        List<Map<String, Object>> signedUrls = new ArrayList<>();
        collectSignedUrls("", snapshot, signedUrls, nowInstant, taskId == null ? 0L : taskId, now);
        List<Map<String, Object>> history = new ArrayList<>();
        for (Map<String, Object> h : mapper.listHistory(item.getTargetType(), item.getTargetId())) {
            Map<String, Object> m = new LinkedHashMap<>(h);
            Object created = h.get("createdAt");
            if (created instanceof LocalDateTime ldt) m.put("createdAt", iso(ldt));
            history.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("review", review);
        out.put("snapshot", snapshot);
        out.put("signedUrls", signedUrls);
        out.put("history", history);
        return out;
    }

    // ---------------------------------------------------------------- API-ADMIN-11 决定

    @Transactional
    public Map<String, Object> decide(String idRaw, Map<String, Object> body, String traceId) {
        AdminContextHolder.AdminContext ctx = admin.requirePermission("REVIEW_WRITE");
        String id = parseId(idRaw);
        AdminReviewItem item = mapper.findById(id);
        if (item == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "审核记录不存在");
        Map<String, Object> b = body == null ? Map.of() : body;
        String decision = up(b.get("decision"));
        if (!"APPROVE".equals(decision) && !"REJECT".equals(decision)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "decision 不合法");
        }
        String reasonCode = trim(b.get("reasonCode"));
        String note = trim(b.get("note"));
        if ("REJECT".equals(decision)) {
            if (reasonCode == null || note == null) {
                throw new ApiException(ErrorCode.REVIEW_REASON_REQUIRED, "请填写驳回原因码与说明");
            }
            if (reasonCode.length() > 64) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "reasonCode 不能超过 64 字");
            if (note.length() < 10) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "驳回说明不能少于 10 字");
            if (note.length() > 500) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "驳回说明不能超过 500 字");
        } else {
            reasonCode = null;
            if (note != null && note.length() > 500) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "说明不能超过 500 字");
            }
        }
        if (!"PENDING".equals(item.getReviewStatus())) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "该记录已被处理，请刷新");
        }
        long adminId = ctx.adminId();
        long bizId = item.getTargetId();
        String finalStatus;
        switch (item.getTargetType()) {
            case "REAL_NAME_CERT", "PROFESSIONAL_CERT" -> {
                if ("APPROVE".equals(decision)) certService.approve(bizId, adminId);
                else certService.reject(bizId, adminId, reasonCode, note);
                finalStatus = "APPROVED";
            }
            case "PROFILE_ITEM", "PRACTICE_ARCHIVE" -> {
                if ("APPROVE".equals(decision)) profileService.approve(bizId, adminId);
                else profileService.reject(bizId, adminId, reasonCode, note);
                finalStatus = "APPROVED";
            }
            case "PRODUCT" -> {
                if ("APPROVE".equals(decision)) productService.approve(bizId, adminId);
                else productService.reject(bizId, adminId, reasonCode, note);
                finalStatus = "APPROVED";
            }
            case "CONTENT" -> {
                finalStatus = contentDecide(bizId, decision, adminId, reasonCode, note);
            }
            default -> throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "审核类型不合法");
        }
        finalStatus = "APPROVE".equals(decision) ? "APPROVED" : "REJECTED";
        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("targetType", item.getTargetType());
        audit.put("targetId", bizId);
        audit.put("decision", decision);
        audit.put("status", finalStatus);
        audit.put("reasonCode", reasonCode);
        audit.put("note", note);
        admin.recordAudit("APPROVE".equals(decision) ? "REVIEW_APPROVE" : "REVIEW_REJECT",
                item.getTargetType(), String.valueOf(bizId), JsonUtil.toJson(audit), traceId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", id);
        out.put("targetType", item.getTargetType());
        out.put("targetId", bizId);
        out.put("status", finalStatus);
        return out;
    }

    private String contentDecide(long bizId, String decision, long adminId, String reasonCode, String note) {
        Instant now = clock.instant();
        LocalDateTime nowLdt = LocalDateTime.ofInstant(now, SHANGHAI);
        String target = "APPROVE".equals(decision) ? "PUBLISHED" : "OFFLINE";
        if (contentMapper.updateContentStatus(bizId, target, nowLdt) == 0) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "该记录已被处理，请刷新");
        }
        Long taskId = reviewMapper.findLatestTaskId("CONTENT", bizId);
        if (taskId == null) {
            ReviewTaskRow task = new ReviewTaskRow();
            task.setTaskNo("RV-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT));
            task.setBizType("CONTENT");
            task.setBizId(bizId);
            task.setStatus("PENDING");
            reviewMapper.insertTask(task);
            taskId = task.getId();
        }
        reviewMapper.decideTask("CONTENT", bizId, "APPROVE".equals(decision) ? "APPROVED" : "REJECTED",
                adminId, reasonCode, note, now);
        ReviewLogRow log = new ReviewLogRow();
        log.setTaskId(taskId == null ? 0L : taskId);
        log.setAction("APPROVE".equals(decision) ? "APPROVED" : "REJECTED");
        log.setAdminId(adminId);
        log.setReasonCode(reasonCode);
        log.setReasonText(note);
        log.setBeforeSnapshot(JsonUtil.toJson(Map.of("contentId", bizId, "status", "DRAFT")));
        log.setAfterSnapshot(JsonUtil.toJson(Map.of("contentId", bizId, "status", target)));
        log.setCreatedAt(now);
        reviewMapper.insertLog(log);
        return "APPROVE".equals(decision) ? "APPROVED" : "REJECTED";
    }

    // ---------------------------------------------------------------- helpers

    private Map<String, Object> itemView(AdminReviewItem r, LocalDateTime now) {
        int sla = slaHours(r.getTargetType());
        LocalDateTime due = r.getSubmittedAt() == null ? null : r.getSubmittedAt().plusHours(sla);
        Long remaining = due == null ? null : Duration.between(now, due).getSeconds();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("targetType", r.getTargetType());
        m.put("targetTypeLabel", TYPE_LABELS.getOrDefault(r.getTargetType(), r.getTargetType()));
        m.put("targetId", r.getTargetId());
        m.put("title", r.getTitle());
        m.put("status", r.getReviewStatus());
        m.put("bizStatus", r.getBizStatus());
        m.put("submittedAt", iso(r.getSubmittedAt()));
        m.put("slaDueAt", iso(due));
        m.put("slaHours", sla);
        m.put("remainingSeconds", remaining);
        m.put("overdue", "PENDING".equals(r.getReviewStatus()) && remaining != null && remaining <= 0);
        m.put("ownerId", r.getOwnerId());
        return m;
    }

    private Map<String, Object> snapshot(AdminReviewItem item) {
        long id = item.getTargetId();
        Map<String, Object> snap = new LinkedHashMap<>();
        switch (item.getTargetType()) {
            case "REAL_NAME_CERT", "PROFESSIONAL_CERT" -> {
                CounselorCertRow c = certMapper.findById(id);
                if (c != null) {
                    snap = new LinkedHashMap<>(JsonUtil.toMap(c.getPayload()));
                    snap.remove("idNumberCipher");
                    snap.put("recordId", c.getId());
                    snap.put("counselorId", c.getCounselorId());
                    snap.put("certType", c.getType());
                    snap.put("status", c.getStatus());
                }
            }
            case "PROFILE_ITEM", "PRACTICE_ARCHIVE" -> {
                CounselorProfileItemRow p = profileMapper.findById(id);
                if (p != null) {
                    snap = new LinkedHashMap<>(JsonUtil.toMap(p.getPayload()));
                    snap.put("itemId", p.getId());
                    snap.put("counselorId", p.getCounselorId());
                    snap.put("category", p.getCategory());
                    snap.put("auditStatus", p.getAuditStatus());
                }
            }
            case "PRODUCT" -> {
                ProductRow p = productMapper.findById(id);
                if (p != null) {
                    snap.put("productId", p.getId());
                    snap.put("counselorId", p.getCounselorId());
                    snap.put("category", p.getCategory());
                    snap.put("title", p.getTitle());
                    snap.put("topicTags", p.getTopicTags());
                    snap.put("description", p.getDescription());
                    snap.put("minDurationMin", p.getMinDurationMin());
                    snap.put("modes", p.getModes());
                    snap.put("durationOptions", p.getDurationOptions());
                    snap.put("status", p.getStatus());
                }
            }
            case "CONTENT" -> {
                ContentItemRow c = contentMapper.findContentById(id);
                if (c != null) {
                    snap.put("contentId", c.getId());
                    snap.put("type", c.getType());
                    snap.put("title", c.getTitle());
                    snap.put("summary", c.getSummary());
                    snap.put("coverUrl", c.getCoverUrl());
                    snap.put("bodyUrl", c.getBodyUrl());
                    snap.put("durationMin", c.getDurationMin());
                    snap.put("category", c.getCategory());
                    snap.put("status", c.getStatus());
                }
            }
            default -> { }
        }
        return snap;
    }

    private void collectSignedUrls(String field, Object value, List<Map<String, Object>> out,
                                   Instant now, long taskId, LocalDateTime nowLdt) {
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                collectSignedUrls(String.valueOf(e.getKey()), e.getValue(), out, now, taskId, nowLdt);
            }
        } else if (value instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof String s && isUrlField(field) && looksLikeUrl(s)) addSigned(field, s, out, now, taskId);
                else if (o instanceof Map<?, ?> || o instanceof List<?>) collectSignedUrls(field, o, out, now, taskId, nowLdt);
            }
        } else if (value instanceof String s && isUrlField(field) && looksLikeUrl(s)) {
            addSigned(field, s, out, now, taskId);
        }
    }

    private void addSigned(String field, String rawUrl, List<Map<String, Object>> out, Instant now, long taskId) {
        long expires = now.getEpochSecond() + SIGNED_URL_TTL_SECONDS;
        String sign = Integer.toHexString((rawUrl + ":" + taskId + ":" + now.getEpochSecond()).hashCode());
        String url = rawUrl + (rawUrl.contains("?") ? "&" : "?") + "reviewSign=" + sign + "&expires=" + expires
                + "&watermark=" + "仅供审核";
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("field", field);
        m.put("url", url);
        m.put("expiresAt", expires);
        m.put("watermark", "仅供审核");
        out.add(m);
    }

    private static boolean isUrlField(String field) {
        String f = field == null ? "" : field;
        return f.endsWith("Url") || f.endsWith("url") || f.equals("certImages") || f.toLowerCase(Locale.ROOT).contains("image");
    }

    private static boolean looksLikeUrl(String s) {
        return s.startsWith("http://") || s.startsWith("https://") || s.startsWith("/");
    }

    private static int slaHours(String targetType) {
        return "REAL_NAME_CERT".equals(targetType) || "PROFESSIONAL_CERT".equals(targetType) ? 48 : 24;
    }

    private static String parseId(String raw) {
        String id = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (!id.matches("^(CERT|PROFILE|PRODUCT|CONTENT)-\\d+$")) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "审核记录不存在");
        }
        return id;
    }

    private static int parsePage(String raw) {
        String p = raw == null ? null : raw.trim();
        if (p == null || p.isEmpty()) return 1;
        try {
            int n = Integer.parseInt(p);
            if (n < 1) throw new NumberFormatException();
            return n;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "page 不合法");
        }
    }

    private LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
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
