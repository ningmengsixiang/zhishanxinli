package com.ruoyi.zhishan.admin;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.zhishan.admin.mapper.AdminConfigMapper;
import com.ruoyi.zhishan.admin.mapper.AdminMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.error.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;

/**
 * M11-TK049 系统配置分组、草稿 / 发布 / 双人复核 / 版本 / 回滚、优惠券占位（API-ADMIN-28~29）。
 * - 读取（CONFIG_READ）：按分组返回配置当前值、默认值、类型、作用范围、是否需复核、修改人、生效时间与全部版本历史；
 *   顶部同时返回已发布快照（config，JSON 字符串）与最新草稿版本 id（versionDraft）及优惠券占位（promotion.enabled 默认关闭）。
 * - 保存草稿（CONFIG_WRITE，SUPER_ADMIN / OPERATOR）：校验值类型与修改原因，生成新的 DRAFT 版本（只追加），线上值不变。
 * - 发布 / 复核（POST publish，body: versionId, decision, reason）：
 *   decision=SUBMIT（CONFIG_PUBLISH）：无需复核的配置直接生效并写 CONFIG_PUBLISH 审计；
 *   need_review=1（涉及资金 / 计时 / 留存 / 审核开关，或 admin.config.dual_review=true 且该配置需复核）进入 PENDING_REVIEW，
 *   线上值不变，返回 HTTP 202 CONFIG_APPROVAL_REQUIRED（事务 noRollbackFor 保留待复核记录）；
 *   decision=APPROVE / REJECT（CONFIG_REVIEW，V17 授予 RISK；SUPER_ADMIN 拥有全部权限）：
 *   复核人不可与提交人相同（403 AUTH_FORBIDDEN）；APPROVE 生效并写 CONFIG_PUBLISH 审计，REJECT 仅记录复核结论不改线上值。
 * - 回滚（POST rollback，body: versionId, reason）：以历史 PUBLISHED 版本内容生成新版本并生效（不删除历史），
 *   当前版本标记 ROLLED_BACK，写 CONFIG_ROLLBACK 审计。
 * - 首次发布 / 回滚仅影响之后的新请求与新订单；历史订单按订单快照，不追溯。
 */
public class AdminConfigService {
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final ObjectMapper JSON = new ObjectMapper();

    public static final String PERM_READ = "CONFIG_READ";
    public static final String PERM_WRITE = "CONFIG_WRITE";
    public static final String PERM_PUBLISH = "CONFIG_PUBLISH";
    public static final String PERM_REVIEW = "CONFIG_REVIEW";
    public static final String DUAL_REVIEW_SWITCH_KEY = "admin.config.dual_review";

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_PUBLISHED = "PUBLISHED";
    public static final String STATUS_ROLLED_BACK = "ROLLED_BACK";
    public static final String APPROVAL_NONE = "NONE";
    public static final String APPROVAL_PENDING = "PENDING_REVIEW";
    public static final String APPROVAL_APPROVED = "APPROVED";
    public static final String APPROVAL_REJECTED = "REJECTED";

    public static final String DECISION_SUBMIT = "SUBMIT";
    public static final String DECISION_APPROVE = "APPROVE";
    public static final String DECISION_REJECT = "REJECT";

    private static final Map<String, String> GROUPS = new LinkedHashMap<>();
    static {
        GROUPS.put("trade", "交易");
        GROUPS.put("service", "服务计时");
        GROUPS.put("message", "消息");
        GROUPS.put("dispatch", "派单");
        GROUPS.put("evaluation", "评价");
        GROUPS.put("settlement", "结算与提现");
        GROUPS.put("retention", "留存与内容审核");
        GROUPS.put("promotion", "营销占位");
        GROUPS.put("admin", "管理后台");
    }

    private final AdminService admin;
    private final AdminConfigMapper mapper;
    private final AdminMapper adminMapper;
    private final Clock clock;

    public AdminConfigService(AdminService admin, AdminConfigMapper mapper, AdminMapper adminMapper, Clock clock) {
        this.admin = admin;
        this.mapper = mapper;
        this.adminMapper = adminMapper;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ API-ADMIN-28-GET

    /** 配置分组读取：线上生效值、默认值、修改人、生效时间、版本历史；附优惠券占位（默认关闭，不参与本期结算）。 */
    public Map<String, Object> listConfigs() {
        admin.requirePermission(PERM_READ);
        List<AdminConfigItemRow> items = mapper.listConfigs();
        List<AdminConfigVersionRow> allVersions = mapper.listAllVersions();
        Map<String, List<AdminConfigVersionRow>> byKey = new LinkedHashMap<>();
        if (allVersions != null) {
            for (AdminConfigVersionRow v : allVersions) {
                byKey.computeIfAbsent(v.getConfigKey(), k -> new ArrayList<>()).add(v);
            }
        }
        List<Map<String, Object>> itemViews = new ArrayList<>();
        Map<String, Object> published = new LinkedHashMap<>();
        Map<String, List<Map<String, Object>>> grouped = new LinkedHashMap<>();
        Long latestDraftId = null;
        LocalDateTime latestDraftAt = null;
        for (String g : GROUPS.keySet()) grouped.put(g, new ArrayList<>());
        if (items != null) {
            for (AdminConfigItemRow item : items) {
                List<AdminConfigVersionRow> versions = byKey.getOrDefault(item.getConfigKey(), List.of());
                Map<String, Object> view = itemView(item, versions);
                itemViews.add(view);
                published.put(item.getConfigKey(), item.getValue());
                grouped.computeIfAbsent(item.getConfigGroup(), k -> new ArrayList<>()).add(view);
                for (AdminConfigVersionRow v : versions) {
                    if (STATUS_DRAFT.equals(v.getStatus())) {
                        LocalDateTime at = v.getCreatedAt();
                        if (latestDraftId == null || (at != null && (latestDraftAt == null || at.isAfter(latestDraftAt)))
                                || (at != null && latestDraftAt != null && at.isEqual(latestDraftAt) && v.getId() > latestDraftId)) {
                            latestDraftId = v.getId();
                            latestDraftAt = at;
                        }
                    }
                }
            }
        }
        List<Map<String, Object>> groups = new ArrayList<>();
        for (Map.Entry<String, List<Map<String, Object>>> e : grouped.entrySet()) {
            Map<String, Object> g = new LinkedHashMap<>();
            g.put("group", e.getKey());
            g.put("label", GROUPS.getOrDefault(e.getKey(), e.getKey()));
            g.put("items", e.getValue());
            groups.add(g);
        }
        Map<String, Object> coupon = new LinkedHashMap<>();
        coupon.put("enabled", false);
        coupon.put("status", "PLACEHOLDER");
        coupon.put("note", "优惠券 / 红包配置为占位，功能开关默认关闭，不参与本期结算");
        coupon.put("fields", List.of("name", "type", "faceValueOrDiscount", "threshold", "scope", "validity", "totalQuota", "perUserLimit"));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("config", JsonUtil.toJson(published));
        out.put("versionDraft", latestDraftId == null ? "" : String.valueOf(latestDraftId));
        out.put("total", itemViews.size());
        out.put("groups", groups);
        out.put("items", itemViews);
        out.put("couponPlaceholder", coupon);
        return out;
    }

    // ------------------------------------------------------------------ API-ADMIN-28-PUT

    /** 保存草稿：生成新的 DRAFT 版本（只追加），线上值不变；修改原因必填。 */
    @Transactional
    public Map<String, Object> saveDraft(String idRaw, Map<String, Object> body) {
        AdminContextHolder.AdminContext ctx = admin.requirePermission(PERM_WRITE);
        AdminConfigItemRow cfg = resolveConfig(idRaw);
        Map<String, Object> b = body == null ? Map.of() : body;
        String value = normalizeValue(cfg.getValueType(), b.get("value"));
        String reason = requireReason(b.get("reason"));
        mapper.lockConfigByKey(cfg.getConfigKey());
        int nextNo = mapper.findMaxVersionNo(cfg.getConfigKey()) + 1;
        Operator op = operator(ctx);
        LocalDateTime now = now();
        AdminConfigVersionRow draft = new AdminConfigVersionRow();
        draft.setConfigKey(cfg.getConfigKey());
        draft.setVersionNo(nextNo);
        draft.setValue(value);
        draft.setStatus(STATUS_DRAFT);
        draft.setApprovalStatus(APPROVAL_NONE);
        draft.setSubmittedBy(op.id());
        draft.setSubmittedByName(op.displayName());
        draft.setSubmittedAt(now);
        draft.setChangeReason(reason);
        draft.setCreatedAt(now);
        mapper.insertVersion(draft);

        AdminConfigVersionRow saved = draft.getId() == null ? draft : mapper.findVersionById(draft.getId());
        if (saved == null) saved = draft;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("config", cfg.getConfigKey());
        out.put("versionDraft", saved.getId() == null ? "" : String.valueOf(saved.getId()));
        out.put("item", itemView(cfg, mapper.listVersions(cfg.getConfigKey())));
        out.put("draft", versionView(saved));
        return out;
    }

    // ------------------------------------------------------------------ API-ADMIN-29-POST publish

    /** 发布 / 复核：decision ∈ SUBMIT / APPROVE / REJECT；涉资金 / 计时 / 留存 / 审核开关需风控合规复核。 */
    @Transactional(noRollbackFor = ApiException.class)
    public Map<String, Object> publish(String idRaw, Map<String, Object> body, String traceId) {
        Map<String, Object> b = body == null ? Map.of() : body;
        String decision = up(b.get("decision"));
        if (!DECISION_SUBMIT.equals(decision) && !DECISION_APPROVE.equals(decision) && !DECISION_REJECT.equals(decision)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "decision 不合法");
        }
        AdminContextHolder.AdminContext ctx = DECISION_SUBMIT.equals(decision)
                ? admin.requirePermission(PERM_PUBLISH) : admin.requirePermission(PERM_REVIEW);
        AdminConfigItemRow cfg = resolveConfig(idRaw);
        String versionRaw = trimToNull(str(b.get("versionId")));
        if (versionRaw == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写 versionId");
        String reason = requireReason(b.get("reason"));
        mapper.lockConfigByKey(cfg.getConfigKey());
        AdminConfigVersionRow version = resolveVersion(cfg, versionRaw);
        if (version == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "配置版本不存在");
        Operator op = operator(ctx);
        LocalDateTime now = now();

        if (DECISION_SUBMIT.equals(decision)) {
            if (!STATUS_DRAFT.equals(version.getStatus())
                    || APPROVAL_PENDING.equals(version.getApprovalStatus())
                    || APPROVAL_REJECTED.equals(version.getApprovalStatus())) {
                throw new ApiException(ErrorCode.CONFIG_VERSION_CONFLICT);
            }
            if (version.getVersionNo() == null || version.getVersionNo() != mapper.findMaxVersionNo(cfg.getConfigKey())) {
                throw new ApiException(ErrorCode.CONFIG_VERSION_CONFLICT);
            }
            if (requiresReview(cfg)) {
                version.setApprovalStatus(APPROVAL_PENDING);
                version.setSubmittedBy(op.id());
                version.setSubmittedByName(op.displayName());
                version.setSubmittedAt(now);
                version.setChangeReason(reason);
                version.setReviewNote(null);
                mapper.updateVersion(version);
                throw new ApiException(ErrorCode.CONFIG_APPROVAL_REQUIRED);
            }
            return applyPublish(cfg, version, "SUBMIT", op, reason, null, null, now, traceId);
        }

        // APPROVE / REJECT：仅待复核草稿可被复核；复核人不得与提交人相同
        if (!STATUS_DRAFT.equals(version.getStatus()) || !APPROVAL_PENDING.equals(version.getApprovalStatus())) {
            throw new ApiException(ErrorCode.CONFIG_VERSION_CONFLICT);
        }
        if (version.getSubmittedBy() != null && version.getSubmittedBy() == ctx.adminId()) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "复核人不可与提交人相同");
        }
        if (DECISION_REJECT.equals(decision)) {
            version.setApprovalStatus(APPROVAL_REJECTED);
            version.setReviewedBy(op.id());
            version.setReviewedByName(op.displayName());
            version.setReviewedAt(now);
            version.setReviewNote(reason);
            mapper.updateVersion(version);
            Map<String, Object> out = resultBase(cfg, version);
            out.put("decision", DECISION_REJECT);
            out.put("reviewNote", reason);
            return out;
        }
        return applyPublish(cfg, version, "APPROVE", op, reason, op, reason, now, traceId);
    }

    // ------------------------------------------------------------------ API-ADMIN-29-POST rollback

    /** 回滚：以历史 PUBLISHED 版本内容生成新版本并生效（不删除历史）；当前版本标记 ROLLED_BACK；写 CONFIG_ROLLBACK 审计。 */
    @Transactional
    public Map<String, Object> rollback(String idRaw, Map<String, Object> body, String traceId) {
        AdminContextHolder.AdminContext ctx = admin.requirePermission(PERM_PUBLISH);
        AdminConfigItemRow cfg = resolveConfig(idRaw);
        Map<String, Object> b = body == null ? Map.of() : body;
        String versionRaw = trimToNull(str(b.get("versionId")));
        if (versionRaw == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写 versionId");
        String decisionOpt = up(b.get("decision"));
        if (decisionOpt != null && !"ROLLBACK".equals(decisionOpt) && !"CONFIRM".equals(decisionOpt) && !"APPROVE".equals(decisionOpt)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "decision 不合法");
        }
        String reason = requireReason(b.get("reason"));
        mapper.lockConfigByKey(cfg.getConfigKey());
        AdminConfigVersionRow target = resolveVersion(cfg, versionRaw);
        if (target == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "配置版本不存在");
        if (!STATUS_PUBLISHED.equals(target.getStatus())
                || (target.getVersionNo() != null && target.getVersionNo().equals(cfg.getCurrentVersion()))) {
            throw new ApiException(ErrorCode.CONFIG_VERSION_CONFLICT, "只能回滚至历史已发布版本");
        }
        Operator op = operator(ctx);
        LocalDateTime now = now();
        int prevNo = cfg.getCurrentVersion() == null ? 0 : cfg.getCurrentVersion();
        String prevValue = cfg.getValue();
        AdminConfigVersionRow current = prevNo > 0 ? mapper.findVersionByKeyAndNo(cfg.getConfigKey(), prevNo) : null;
        if (current != null && STATUS_PUBLISHED.equals(current.getStatus())) {
            mapper.markVersionRolledBack(current.getId());
            current.setStatus(STATUS_ROLLED_BACK);
        }
        int nextNo = mapper.findMaxVersionNo(cfg.getConfigKey()) + 1;
        AdminConfigVersionRow fresh = new AdminConfigVersionRow();
        fresh.setConfigKey(cfg.getConfigKey());
        fresh.setVersionNo(nextNo);
        fresh.setValue(target.getValue());
        fresh.setStatus(STATUS_PUBLISHED);
        fresh.setApprovalStatus(APPROVAL_APPROVED);
        fresh.setSubmittedBy(op.id());
        fresh.setSubmittedByName(op.displayName());
        fresh.setSubmittedAt(now);
        fresh.setReviewNote("回滚生成新版本");
        fresh.setPublishedBy(op.id());
        fresh.setPublishedByName(op.displayName());
        fresh.setPublishedAt(now);
        fresh.setChangeReason(reason);
        fresh.setRollbackFromVersion(target.getVersionNo());
        fresh.setCreatedAt(now);
        mapper.insertVersion(fresh);
        AdminConfigVersionRow saved = fresh.getId() == null ? fresh : mapper.findVersionById(fresh.getId());
        if (saved == null) saved = fresh;
        mapper.updateConfigPublished(cfg.getConfigKey(), saved.getValue(), nextNo, op.id(), op.displayName(), now, now);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("configKey", cfg.getConfigKey());
        detail.put("decision", "ROLLBACK");
        detail.put("fromVersion", prevNo);
        detail.put("toVersion", target.getVersionNo());
        detail.put("newVersion", nextNo);
        detail.put("versionId", saved.getId());
        detail.put("prevValue", prevValue);
        detail.put("value", saved.getValue());
        detail.put("reason", reason);
        admin.recordAudit("CONFIG_ROLLBACK", "CONFIG", cfg.getConfigKey(), JsonUtil.toJson(detail), traceId);

        AdminConfigItemRow updatedCfg = copyConfigWith(cfg, saved.getValue(), nextNo, op.id(), op.displayName(), now, now);
        Map<String, Object> out = resultBase(updatedCfg, saved);
        out.put("decision", "ROLLBACK");
        out.put("rollbackFromVersion", target.getVersionNo());
        return out;
    }

    // ------------------------------------------------------------------ helpers

    private Map<String, Object> applyPublish(AdminConfigItemRow cfg, AdminConfigVersionRow version, String decision,
                                             Operator op, String reviewNote, Operator reviewer, String approveReason,
                                             LocalDateTime now, String traceId) {
        String prevValue = cfg.getValue();
        int prevVersion = cfg.getCurrentVersion() == null ? 0 : cfg.getCurrentVersion();
        if (APPROVAL_PENDING.equals(version.getApprovalStatus()) && reviewer != null) {
            version.setReviewedBy(reviewer.id());
            version.setReviewedByName(reviewer.displayName());
            version.setReviewedAt(now);
            version.setReviewNote(approveReason);
        } else {
            version.setSubmittedBy(op.id());
            version.setSubmittedByName(op.displayName());
            version.setSubmittedAt(version.getSubmittedAt() == null ? now : version.getSubmittedAt());
            if (!DECISION_SUBMIT.equals(decision)) {
                version.setReviewedBy(op.id());
                version.setReviewedByName(op.displayName());
                version.setReviewedAt(now);
                version.setReviewNote(reviewNote);
            } else {
                version.setReviewNote("无需复核，直接发布");
            }
        }
        version.setStatus(STATUS_PUBLISHED);
        version.setApprovalStatus(APPROVAL_APPROVED);
        version.setPublishedBy(op.id());
        version.setPublishedByName(op.displayName());
        version.setPublishedAt(now);
        if (version.getChangeReason() == null || version.getChangeReason().isBlank()) version.setChangeReason(reviewNote);
        mapper.updateVersion(version);
        mapper.updateConfigPublished(cfg.getConfigKey(), version.getValue(), version.getVersionNo(), op.id(),
                op.displayName(), now, now);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("configKey", cfg.getConfigKey());
        detail.put("decision", decision);
        detail.put("versionId", version.getId());
        detail.put("versionNo", version.getVersionNo());
        detail.put("prevVersion", prevVersion);
        detail.put("prevValue", prevValue);
        detail.put("value", version.getValue());
        detail.put("needReview", requiresReview(cfg));
        detail.put("reason", reviewNote);
        detail.put("submittedBy", version.getSubmittedBy());
        detail.put("reviewedBy", version.getReviewedBy());
        detail.put("rollbackFromVersion", version.getRollbackFromVersion());
        admin.recordAudit("CONFIG_PUBLISH", "CONFIG", cfg.getConfigKey(), JsonUtil.toJson(detail), traceId);

        AdminConfigItemRow updatedCfg = copyConfigWith(cfg, version.getValue(), version.getVersionNo(), op.id(),
                op.displayName(), now, now);
        Map<String, Object> out = resultBase(updatedCfg, version);
        out.put("decision", decision);
        out.put("prevValue", prevValue);
        out.put("prevVersion", prevVersion);
        return out;
    }

    private Map<String, Object> resultBase(AdminConfigItemRow cfg, AdminConfigVersionRow version) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("version", version.getVersionNo() == null ? null : String.valueOf(version.getVersionNo()));
        out.put("versionId", version.getId());
        out.put("versionNo", version.getVersionNo());
        out.put("config", cfg.getConfigKey());
        out.put("configKey", cfg.getConfigKey());
        out.put("configName", cfg.getConfigName());
        out.put("value", version.getValue());
        out.put("status", version.getStatus());
        out.put("statusLabel", statusLabel(version.getStatus()));
        out.put("approvalStatus", version.getApprovalStatus());
        out.put("approvalStatusLabel", approvalLabel(version.getApprovalStatus()));
        out.put("reviewNote", version.getReviewNote());
        out.put("publishedAt", ts(version.getPublishedAt()));
        out.put("currentVersion", cfg.getCurrentVersion());
        out.put("item", itemView(cfg, null));
        out.put("versionDetail", versionView(version));
        return out;
    }

    private boolean requiresReview(AdminConfigItemRow cfg) {
        if (cfg.getNeedReview() == null || cfg.getNeedReview() != 1) return false;
        AdminConfigItemRow sw = mapper.findConfigByKey(DUAL_REVIEW_SWITCH_KEY);
        return sw == null || !"false".equalsIgnoreCase(String.valueOf(sw.getValue()).trim());
    }

    private AdminConfigItemRow resolveConfig(String idRaw) {
        String raw = trimToNull(idRaw);
        if (raw == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "配置项不存在");
        AdminConfigItemRow cfg = null;
        if (raw.chars().allMatch(Character::isDigit)) {
            try {
                cfg = mapper.findConfigById(Long.parseLong(raw));
            } catch (NumberFormatException ignored) {
                cfg = null;
            }
        }
        if (cfg == null) cfg = mapper.findConfigByKey(raw);
        if (cfg == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "配置项不存在");
        return cfg;
    }

    /** versionId 支持版本行 id 或版本号（如 "3" / "V3"）；在同配置项范围内解析，避免跨配置误用。 */
    private AdminConfigVersionRow resolveVersion(AdminConfigItemRow cfg, String raw) {
        String t = trimToNull(raw);
        if (t == null) return null;
        String numeric = t;
        if (t.length() > 1 && (t.charAt(0) == 'V' || t.charAt(0) == 'v')) numeric = t.substring(1);
        Integer n = null;
        if (!numeric.isEmpty() && numeric.chars().allMatch(Character::isDigit)) {
            try {
                n = Integer.parseInt(numeric);
            } catch (NumberFormatException ignored) {
                n = null;
            }
        }
        if (n != null) {
            AdminConfigVersionRow byId = mapper.findVersionById(n.longValue());
            if (byId != null && cfg.getConfigKey().equals(byId.getConfigKey())) return byId;
            return mapper.findVersionByKeyAndNo(cfg.getConfigKey(), n);
        }
        return null;
    }

    private Map<String, Object> itemView(AdminConfigItemRow r, List<AdminConfigVersionRow> versions) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("configId", r.getId());
        m.put("configKey", r.getConfigKey());
        m.put("configName", r.getConfigName());
        m.put("group", r.getConfigGroup());
        m.put("groupLabel", GROUPS.getOrDefault(r.getConfigGroup(), r.getConfigGroup()));
        m.put("value", r.getValue());
        m.put("defaultValue", r.getDefaultValue());
        m.put("valueType", r.getValueType());
        m.put("needReview", r.getNeedReview() != null && r.getNeedReview() == 1);
        m.put("scope", r.getScope());
        m.put("currentVersion", r.getCurrentVersion());
        m.put("updatedBy", r.getUpdatedBy());
        m.put("updatedByName", r.getUpdatedByName());
        m.put("publishedAt", ts(r.getPublishedAt()));
        m.put("createdAt", ts(r.getCreatedAt()));
        m.put("updatedAt", ts(r.getUpdatedAt()));
        if (versions != null) {
            List<Map<String, Object>> vs = new ArrayList<>();
            for (AdminConfigVersionRow v : versions) vs.add(versionView(v));
            m.put("versions", vs);
        }
        return m;
    }

    private Map<String, Object> versionView(AdminConfigVersionRow v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("versionId", v.getId());
        m.put("configKey", v.getConfigKey());
        m.put("versionNo", v.getVersionNo());
        m.put("value", v.getValue());
        m.put("status", v.getStatus());
        m.put("statusLabel", statusLabel(v.getStatus()));
        m.put("approvalStatus", v.getApprovalStatus());
        m.put("approvalStatusLabel", approvalLabel(v.getApprovalStatus()));
        m.put("submittedBy", v.getSubmittedBy());
        m.put("submittedByName", v.getSubmittedByName());
        m.put("submittedAt", ts(v.getSubmittedAt()));
        m.put("reviewedBy", v.getReviewedBy());
        m.put("reviewedByName", v.getReviewedByName());
        m.put("reviewedAt", ts(v.getReviewedAt()));
        m.put("reviewNote", v.getReviewNote());
        m.put("publishedBy", v.getPublishedBy());
        m.put("publishedByName", v.getPublishedByName());
        m.put("publishedAt", ts(v.getPublishedAt()));
        m.put("changeReason", v.getChangeReason());
        m.put("rollbackFromVersion", v.getRollbackFromVersion());
        m.put("createdAt", ts(v.getCreatedAt()));
        return m;
    }

    private String normalizeValue(String typeRaw, Object raw) {
        if (raw == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写配置值");
        String s;
        if (raw instanceof Map<?, ?> || raw instanceof List<?>) {
            s = JsonUtil.toJson(raw);
        } else {
            s = String.valueOf(raw).trim();
        }
        if (s.isEmpty()) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写配置值");
        if (s.length() > 1000) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "配置值过长");
        String type = typeRaw == null ? "STRING" : typeRaw.toUpperCase(Locale.ROOT);
        switch (type) {
            case "INT": {
                long n;
                try {
                    n = Long.parseLong(s);
                } catch (NumberFormatException e) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "配置值必须为非负整数");
                }
                if (n < 0 || n > 1_000_000_000L) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "配置值必须为非负整数");
                }
                return String.valueOf(n);
            }
            case "BOOL": {
                String low = s.toLowerCase(Locale.ROOT);
                if (!"true".equals(low) && !"false".equals(low)) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "配置值必须为 true 或 false");
                }
                return low;
            }
            case "JSON": {
                try {
                    JSON.readTree(s);
                } catch (Exception e) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "配置值必须为合法 JSON");
                }
                return s;
            }
            default:
                return s;
        }
    }

    private static String requireReason(Object raw) {
        String reason = trimToNull(str(raw));
        if (reason == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写修改原因");
        if (reason.length() > 500) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "修改原因不能超过500字");
        return reason;
    }

    private Operator operator(AdminContextHolder.AdminContext ctx) {
        AdminUserRow a = adminMapper.findAdminById(ctx.adminId());
        String login = a == null || a.getLoginName() == null ? "admin" : a.getLoginName();
        String display = a == null || a.getDisplayName() == null || a.getDisplayName().isBlank() ? login : a.getDisplayName();
        return new Operator(ctx.adminId(), login, display);
    }

    private static AdminConfigItemRow copyConfigWith(AdminConfigItemRow cfg, String value, int versionNo, long by,
                                                     String byName, LocalDateTime publishedAt, LocalDateTime updatedAt) {
        AdminConfigItemRow r = new AdminConfigItemRow();
        r.setId(cfg.getId());
        r.setConfigKey(cfg.getConfigKey());
        r.setConfigGroup(cfg.getConfigGroup());
        r.setConfigName(cfg.getConfigName());
        r.setValue(value);
        r.setDefaultValue(cfg.getDefaultValue());
        r.setValueType(cfg.getValueType());
        r.setNeedReview(cfg.getNeedReview());
        r.setScope(cfg.getScope());
        r.setCurrentVersion(versionNo);
        r.setUpdatedBy(by);
        r.setUpdatedByName(byName);
        r.setPublishedAt(publishedAt);
        r.setCreatedAt(cfg.getCreatedAt());
        r.setUpdatedAt(updatedAt);
        return r;
    }

    private static String statusLabel(String status) {
        if (STATUS_DRAFT.equals(status)) return "草稿";
        if (STATUS_PUBLISHED.equals(status)) return "已发布";
        if (STATUS_ROLLED_BACK.equals(status)) return "已回滚";
        return status;
    }

    private static String approvalLabel(String approval) {
        if (approval == null || APPROVAL_NONE.equals(approval)) return "未提交复核";
        if (APPROVAL_PENDING.equals(approval)) return "待复核";
        if (APPROVAL_APPROVED.equals(approval)) return "已通过";
        if (APPROVAL_REJECTED.equals(approval)) return "已驳回";
        return approval;
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
    }

    private static String ts(LocalDateTime t) {
        return t == null ? null : t.toString();
    }

    private static String str(Object raw) {
        return raw == null ? null : String.valueOf(raw);
    }

    private static String up(Object raw) {
        String t = trimToNull(str(raw));
        return t == null ? null : t.toUpperCase(Locale.ROOT);
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private record Operator(long id, String loginName, String displayName) { }
}