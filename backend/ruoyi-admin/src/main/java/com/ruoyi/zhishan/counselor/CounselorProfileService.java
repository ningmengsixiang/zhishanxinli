package com.ruoyi.zhishan.counselor;

import com.ruoyi.zhishan.account.AccountProfileService;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.auth.AccessGuard;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.mapper.CounselorProfileItemMapper;
import com.ruoyi.zhishan.counselor.mapper.ReviewMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * 咨询师专业信息 / 执业档案 / 受训体验督导统计（TK-009；API-COUNSELOR-13-GET / PATCH；PRD 5.8–5.10、5.15）。
 * - 10 个专业信息模块 + 执业档案（介绍寄语场地 / 基本信息 / 个人头衔）统一落 counselor_profile_item（category + payload JSON）。
 * - 需审核条目：保存即 PENDING + 生成 review_task；审核通过才计入主页展示与统计；驳回需原因码+说明，可修改后重提。
 * - 条目越权校验：按条目归属咨询师 → AccessGuard.requireOwner(ctx, owner.userId())，越权 403 AUTH_FORBIDDEN。
 */
public final class CounselorProfileService {
    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";
    private static final Set<String> GENDERS = Set.of("MALE", "FEMALE", "UNKNOWN");
    private static final Set<String> TRAINING_FORMS = Set.of("ONLINE", "OFFLINE");
    private static final Set<String> TERM_TYPES = Set.of("LONG_TERM", "SHORT_TERM");
    private static final Set<String> CONSULT_TYPES = Set.of("INDIVIDUAL", "GROUP", "FAMILY");
    private static final Set<String> SUPERVISION_TYPES = Set.of("INDIVIDUAL", "GROUP");
    private static final List<String> SPECIALTY_LIST_KEYS = List.of(
            "specialtyGroups", "audience", "styles", "services", "schools", "languages");

    private final CounselorAccountService accounts;
    private final CounselorProfileItemMapper items;
    private final ReviewMapper reviews;
    private final Clock clock;

    public CounselorProfileService(CounselorAccountService accounts, CounselorProfileItemMapper items,
                                   ReviewMapper reviews, Clock clock) {
        this.accounts = Objects.requireNonNull(accounts);
        this.items = Objects.requireNonNull(items);
        this.reviews = Objects.requireNonNull(reviews);
        this.clock = Objects.requireNonNull(clock);
    }

    /** API-COUNSELOR-13-GET：专业信息 / 执业档案 / 数据卡聚合；category 可选（仅返回该分类 section）。 */
    public Map<String, Object> get(long userId, String categoryFilter) {
        CounselorAccount counselor = accounts.ensureForUser(userId);
        ProfileCategory only = null;
        if (categoryFilter != null && !categoryFilter.isBlank()) {
            only = ProfileCategory.parse(categoryFilter);
            if (only == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "category 不合法");
        }
        List<CounselorProfileItemRow> rows = items.findByCounselor(counselor.id());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("counselor", counselorView(counselor));
        out.put("completeness", completeness(rows));
        out.put("sections", sections(rows, only));
        Stats stats = stats(rows);
        out.put("stats", stats.toMap());
        out.put("dataCards", dataCards(stats));
        out.put("homepage", homepage(counselor, rows));
        out.put("my", my(counselor));
        return out;
    }

    /** API-COUNSELOR-13-PATCH：保存 / 修改条目（body: {category, id?, payload}）。 */
    public Map<String, Object> save(AuthContext ctx, Map<String, Object> req) {
        CounselorAccount counselor = accounts.ensureForUser(ctx.userId());
        Map<String, Object> body = req == null ? Map.of() : req;
        ProfileCategory category = ProfileCategory.parse(str(body.get("category")));
        if (category == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "category 不合法");
        Object rawPayload = body.get("payload");
        if (!(rawPayload instanceof Map<?, ?> rawMap)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "payload 不能为空");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> normalized = validate(category, (Map<String, Object>) rawMap);
        String payloadJson = JsonUtil.toJson(normalized);
        if (payloadJson.length() > 65536) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "条目内容过大");
        Long itemId = longOrNull(body.get("id"));
        Instant now = clock.instant();
        String status = category.audited() ? PENDING : APPROVED;
        CounselorProfileItemRow saved;

        if (category.single()) {
            CounselorProfileItemRow existing = firstOf(items.findByCounselor(counselor.id()), category);
            if (existing != null) {
                requireEditable(existing);
                items.updateContent(existing.getId(), payloadJson, status, now);
                saved = copyOf(existing, payloadJson, status, now);
            } else {
                saved = newRow(counselor.id(), category, payloadJson, status, 0, now);
                items.insert(saved);
            }
        } else if (itemId != null) {
            CounselorProfileItemRow existing = items.findById(itemId);
            if (existing == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "条目不存在");
            AccessGuard.requireOwner(ctx, accounts.byId(existing.getCounselorId()).userId());
            if (!category.name().equals(existing.getCategory())) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "条目分类不匹配");
            }
            requireEditable(existing);
            items.updateContent(existing.getId(), payloadJson, status, now);
            saved = copyOf(existing, payloadJson, status, now);
        } else {
            List<CounselorProfileItemRow> rows = items.findByCounselor(counselor.id());
            int sort = 0;
            for (CounselorProfileItemRow row : rows) if (category.name().equals(row.getCategory())) sort++;
            saved = newRow(counselor.id(), category, payloadJson, status, sort, now);
            items.insert(saved);
        }

        if (category == ProfileCategory.PRACTICE_INTRO) {
            String avatar = textOrNull(normalized.get("avatar"));
            String intro = textOrNull(normalized.get("intro"));
            String nextBio = normalized.containsKey("intro") ? (intro == null ? "" : intro) : counselor.bio();
            accounts.updateBasics(counselor.id(), counselor.name(),
                    avatar != null ? avatar : counselor.avatar(), nextBio);
        }
        if (category == ProfileCategory.SPECIALTY) {
            accounts.updateSpecialties(counselor.id(), stringList(normalized.get("specialties")));
        }
        if (category.audited()) {
            String bizType = category.practiceArchive()
                    ? "PRACTICE_ARCHIVE" : "PROFILE_ITEM";
            createReviewTask(bizType, saved.getId(), ctx.userId(), payloadJson);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("item", itemView(saved));
        out.put("completeness", completeness(items.findByCounselor(counselor.id())));
        return out;
    }

    /** 审核通过（审核动作；仅 PENDING 可审；通过后个人头衔 / 基本信息回写 counselor，计入主页展示与统计）。 */
    public Map<String, Object> approve(long itemId, long adminId) {
        return decideItem(itemId, adminId, APPROVED, null, null);
    }

    /** 驳回（原因码 + 说明必填；可修改后重提）。 */
    public Map<String, Object> reject(long itemId, long adminId, String reasonCode, String reasonText) {
        if (reasonCode == null || reasonCode.isBlank() || reasonText == null || reasonText.isBlank()) {
            throw new ApiException(ErrorCode.REVIEW_REASON_REQUIRED, "请填写驳回原因码与说明");
        }
        return decideItem(itemId, adminId, REJECTED, reasonCode.trim(), reasonText.trim());
    }

    private Map<String, Object> decideItem(long itemId, long adminId, String decision, String reasonCode, String reasonText) {
        CounselorProfileItemRow row = items.findById(itemId);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "条目不存在");
        if (!PENDING.equals(row.getAuditStatus())) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "该记录已被处理，请刷新");
        }
        Instant now = clock.instant();
        int updated = items.decide(itemId, decision, reasonText, reasonCode, now);
        if (updated == 0) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "该记录已被处理，请刷新");
        ProfileCategory category = ProfileCategory.parse(row.getCategory());
        String bizType = category != null && category.practiceArchive() ? "PRACTICE_ARCHIVE" : "PROFILE_ITEM";
        reviews.decideTask(bizType, itemId, decision, adminId, reasonCode, reasonText, now);
        Long taskId = reviews.findLatestTaskId(bizType, itemId);
        ReviewLogRow log = new ReviewLogRow();
        log.setTaskId(taskId == null ? 0L : taskId);
        log.setAction(decision);
        log.setAdminId(adminId);
        log.setReasonCode(reasonCode);
        log.setReasonText(reasonText);
        log.setBeforeSnapshot(JsonUtil.toJson(Map.of("itemId", itemId, "status", PENDING)));
        log.setAfterSnapshot(JsonUtil.toJson(Map.of("itemId", itemId, "status", decision)));
        log.setCreatedAt(now);
        reviews.insertLog(log);

        if (APPROVED.equals(decision) && category != null) {
            Map<String, Object> payload = JsonUtil.toMap(row.getPayload());
            if (category == ProfileCategory.PRACTICE_TITLES) {
                accounts.updateTitleTags(row.getCounselorId(), stringList(payload.get("titles")));
            }
            if (category == ProfileCategory.PRACTICE_BASIC) {
                String realName = textOrNull(payload.get("realName"));
                CounselorAccount current = accounts.byId(row.getCounselorId());
                if (realName != null) {
                    accounts.updateBasics(current.id(), realName, current.avatar(), current.bio());
                }
                String ageRange = textOrNull(payload.get("ageRange"));
                if (ageRange == null) ageRange = ageRangeFromBirthday(textOrNull(payload.get("birthday")));
                accounts.updateProfileBasics(current.id(), realName != null ? realName : current.name(),
                        textOrNull(payload.get("gender")), ageRange, textOrNull(payload.get("education")),
                        textOrNull(payload.get("location")), textOrNull(payload.get("yearsExp")));
            }
        }
        CounselorProfileItemRow decided = copyOf(row, row.getPayload(), decision, now);
        decided.setRejectReason(reasonText);
        decided.setReasonCode(reasonCode);
        return itemView(decided);
    }

    // ---------- 响应构建 ----------

    private Map<String, Object> counselorView(CounselorAccount c) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", c.id());
        out.put("name", c.name());
        out.put("avatar", c.avatar());
        out.put("gender", c.gender());
        out.put("bio", c.bio());
        out.put("city", c.city());
        out.put("titleTags", c.titleTags());
        out.put("specialties", c.specialties());
        return out;
    }

    private Map<String, Object> sections(List<CounselorProfileItemRow> rows, ProfileCategory only) {
        Map<String, Object> sections = new LinkedHashMap<>();
        for (ProfileCategory category : ProfileCategory.values()) {
            if (only != null && category != only) continue;
            List<Map<String, Object>> list = new ArrayList<>();
            for (CounselorProfileItemRow row : rows) {
                if (category.name().equals(row.getCategory())) list.add(itemView(row));
            }
            Map<String, Object> section = new LinkedHashMap<>();
            section.put("category", category.name());
            section.put("label", category.label());
            section.put("audited", category.audited());
            section.put("single", category.single());
            section.put("items", list);
            sections.put(category.name(), section);
        }
        return sections;
    }

    private Map<String, Object> itemView(CounselorProfileItemRow row) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", row.getId());
        out.put("category", row.getCategory());
        out.put("status", row.getAuditStatus());
        out.put("payload", JsonUtil.toMap(row.getPayload()));
        out.put("rejectReason", row.getRejectReason());
        out.put("rejectReasonCode", row.getReasonCode());
        out.put("createdAt", row.getCreatedAt() == null ? null : row.getCreatedAt().toString());
        out.put("updatedAt", row.getUpdatedAt() == null ? null : row.getUpdatedAt().toString());
        return out;
    }

    private int completeness(List<CounselorProfileItemRow> rows) {
        int filled = 0;
        for (ProfileCategory category : ProfileCategory.values()) {
            if (!category.module()) continue;
            boolean has;
            if (category == ProfileCategory.SPECIALTY) {
                CounselorProfileItemRow row = firstOf(rows, category);
                has = row != null && APPROVED.equals(row.getAuditStatus())
                        && !stringList(JsonUtil.toMap(row.getPayload()).get("specialties")).isEmpty();
            } else {
                has = rows.stream().anyMatch(r -> category.name().equals(r.getCategory())
                        && !REJECTED.equals(r.getAuditStatus()));
            }
            if (has) filled++;
        }
        return filled * 10;
    }

    private Map<String, Object> homepage(CounselorAccount c, List<CounselorProfileItemRow> rows) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("titleTags", c.titleTags());
        out.put("specialties", c.specialties());
        out.put("intro", c.bio());
        CounselorProfileItemRow intro = firstOf(rows, ProfileCategory.PRACTICE_INTRO);
        Map<String, Object> introPayload = intro == null ? Map.of() : JsonUtil.toMap(intro.getPayload());
        out.put("message", introPayload.get("message"));
        Map<String, Object> venue = new LinkedHashMap<>();
        venue.put("venueType", introPayload.get("venueType"));
        venue.put("venueRegion", introPayload.get("venueRegion"));
        venue.put("venueAddress", introPayload.get("venueAddress"));
        out.put("venue", venue);
        return out;
    }

    private Map<String, Object> my(CounselorAccount c) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("avatar", c.avatar());
        out.put("name", c.name());
        out.put("fansCount", 0);
        out.put("viewCount", 0);
        List<Map<String, Object>> entries = new ArrayList<>();
        entries.add(entry("REAL_NAME_CERT", "身份认证"));
        entries.add(entry("ALBUM", "我的相册"));
        entries.add(entry("CUSTOMER_SERVICE", "联系客服"));
        entries.add(entry("FEEDBACK", "意见反馈"));
        entries.add(entry("ABOUT", "关于我们"));
        out.put("entries", entries);
        return out;
    }

    private static Map<String, Object> entry(String key, String label) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("label", label);
        return m;
    }

    private Stats stats(List<CounselorProfileItemRow> rows) {
        Stats s = new Stats();
        for (CounselorProfileItemRow row : rows) {
            if (!APPROVED.equals(row.getAuditStatus())) continue;
            ProfileCategory category = ProfileCategory.parse(row.getCategory());
            if (category == null) continue;
            Map<String, Object> p = JsonUtil.toMap(row.getPayload());
            double h = toDouble(p.get("hours"));
            switch (category) {
                case TRAINING -> {
                    s.training += h;
                    String term = textOrNull(p.get("termType"));
                    if ("LONG_TERM".equals(term)) s.trainingLong += h;
                    if ("SHORT_TERM".equals(term)) s.trainingShort += h;
                }
                case PERSONAL_EXPERIENCE -> s.personal += h;
                case SUPERVISION -> {
                    s.supervision += h;
                    String type = textOrNull(p.get("supervisionType"));
                    if ("INDIVIDUAL".equals(type)) s.supervisionIndividual += h;
                    if ("GROUP".equals(type)) s.supervisionGroup += h;
                }
                case CONSULTING_EXPERIENCE -> s.certifiedService += h;
                default -> { }
            }
        }
        return s;
    }

    private static final class Stats {
        double training;
        double trainingLong;
        double trainingShort;
        double personal;
        double supervision;
        double supervisionIndividual;
        double supervisionGroup;
        double certifiedService;
        double platformService;

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("serviceHours", num(platformService));
            m.put("serviceConsultHours", num(0));
            m.put("serviceListenHours", num(0));
            m.put("certifiedServiceHours", num(certifiedService));
            m.put("trainingHours", num(training));
            m.put("trainingLongTermHours", num(trainingLong));
            m.put("trainingShortTermHours", num(trainingShort));
            m.put("supervisionHours", num(supervision));
            m.put("supervisionIndividualHours", num(supervisionIndividual));
            m.put("supervisionGroupHours", num(supervisionGroup));
            m.put("personalExperienceHours", num(personal));
            return m;
        }
    }

    private List<Map<String, Object>> dataCards(Stats s) {
        List<Map<String, Object>> cards = new ArrayList<>();
        cards.add(card("SERVICE_HOURS", "服务时长", num(s.platformService), "小时"));
        cards.add(card("TRAINING_HOURS", "专业受训", num(s.training), "小时"));
        cards.add(card("SUPERVISION_HOURS", "督导时长", num(s.supervision), "小时"));
        cards.add(card("PERSONAL_EXPERIENCE_HOURS", "个人体验", num(s.personal), "小时"));
        return cards;
    }

    private static Map<String, Object> card(String key, String label, Object value, String unit) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("label", label);
        m.put("value", value);
        m.put("unit", unit);
        return m;
    }

    // ---------- 条目辅助 ----------

    private CounselorProfileItemRow newRow(long counselorId, ProfileCategory category, String payload,
                                           String status, int sort, Instant now) {
        CounselorProfileItemRow row = new CounselorProfileItemRow();
        row.setCounselorId(counselorId);
        row.setCategory(category.name());
        row.setPayload(payload);
        row.setAuditStatus(status);
        row.setSort(sort);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        return row;
    }

    private CounselorProfileItemRow copyOf(CounselorProfileItemRow src, String payload, String status, Instant now) {
        CounselorProfileItemRow row = new CounselorProfileItemRow();
        row.setId(src.getId());
        row.setCounselorId(src.getCounselorId());
        row.setCategory(src.getCategory());
        row.setPayload(payload);
        row.setAuditStatus(status);
        row.setSort(src.getSort());
        row.setCreatedAt(src.getCreatedAt());
        row.setUpdatedAt(now);
        return row;
    }

    private static void requireEditable(CounselorProfileItemRow row) {
        if (PENDING.equals(row.getAuditStatus())) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "该条目审核中，暂不可修改");
        }
    }

    private static CounselorProfileItemRow firstOf(List<CounselorProfileItemRow> rows, ProfileCategory category) {
        if (rows == null) return null;
        for (CounselorProfileItemRow row : rows) if (category.name().equals(row.getCategory())) return row;
        return null;
    }

    private void createReviewTask(String bizType, long bizId, long submitterId, String snapshot) {
        ReviewTaskRow task = new ReviewTaskRow();
        task.setTaskNo("RV-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        task.setBizType(bizType);
        task.setBizId(bizId);
        task.setSubmitterId(submitterId);
        task.setStatus(PENDING);
        task.setSnapshot(snapshot);
        reviews.insertTask(task);
    }

    // ---------- payload 校验 ----------

    private Map<String, Object> validate(ProfileCategory category, Map<String, Object> payload) {
        Map<String, Object> p = new LinkedHashMap<>(payload);
        switch (category) {
            case QUALIFICATION -> {
                reqText(p, "name", "资质名称", 50);
                reqText(p, "certNo", "资质编号", 64);
                reqText(p, "issuedAt", "发证时间", 20);
                reqText(p, "issuer", "发证机构", 60);
                images(p, "images", 1, 9);
            }
            case EDUCATION -> {
                reqText(p, "school", "毕业院校", 60);
                reqText(p, "degree", "学历", 20);
                reqText(p, "studyForm", "学历形式", 20);
                reqText(p, "major", "所学专业", 60);
                reqText(p, "startAt", "开始时间", 20);
                reqText(p, "endAt", "结束时间", 20);
                reqText(p, "certNo", "证书编号", 64);
                images(p, "images", 0, 9);
            }
            case HONOR -> {
                reqText(p, "name", "荣誉名称", 60);
                reqText(p, "issuer", "颁发机构", 60);
                reqText(p, "issuedAt", "发证时间", 20);
                images(p, "images", 1, 9);
            }
            case TRAINING -> {
                reqText(p, "organizer", "主办机构", 60);
                reqText(p, "name", "培训名称", 80);
                oneOf(p, "form", "培训形式", TRAINING_FORMS);
                reqText(p, "startAt", "开始时间", 20);
                reqText(p, "endAt", "结束时间", 20);
                hours(p);
                reqText(p, "teacher", "培训老师", 50);
                images(p, "images", 1, 9);
                if (p.get("termType") != null) oneOf(p, "termType", "长程/短程", TERM_TYPES);
            }
            case CONSULTING_EXPERIENCE -> {
                oneOf(p, "consultType", "咨询类型", CONSULT_TYPES);
                reqText(p, "startAt", "开始时间", 20);
                reqText(p, "endAt", "结束时间", 20);
                hours(p);
                reqText(p, "address", "咨询地址", 120);
                reqText(p, "witness", "证明人", 30);
                String phone = reqText(p, "witnessPhone", "证明人电话", 20);
                if (!phone.matches("[0-9+\\- ]{7,20}")) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "证明人电话格式不正确");
                }
                images(p, "images", 1, 9);
            }
            case SUPERVISION -> {
                oneOf(p, "supervisionType", "督导类型", SUPERVISION_TYPES);
                reqText(p, "startAt", "开始时间", 20);
                reqText(p, "endAt", "结束时间", 20);
                hours(p);
                reqText(p, "supervisor", "督导师", 30);
                reqText(p, "supervisorQualification", "督导师资质", 50);
                reqText(p, "supervisorNo", "督导师编号", 50);
                images(p, "images", 1, 9);
            }
            case WORK_EXPERIENCE -> {
                reqText(p, "position", "职位名称", 50);
                reqText(p, "nature", "工作性质", 30);
                reqText(p, "status", "工作状态", 30);
                reqText(p, "organization", "所在机构", 80);
                reqText(p, "department", "所在科室", 50);
                reqText(p, "content", "工作内容", 500);
                reqText(p, "startAt", "开始时间", 20);
                reqText(p, "endAt", "结束时间", 20);
                images(p, "images", 0, 9);
            }
            case PERSONAL_EXPERIENCE -> {
                reqText(p, "content", "体验内容", 300);
                reqText(p, "startAt", "开始时间", 20);
                reqText(p, "endAt", "结束时间", 20);
                hours(p);
                reqText(p, "leader", "带领者", 30);
                reqText(p, "leaderQualification", "带领者资质", 50);
                reqText(p, "leaderOrientation", "带领者取向", 50);
                images(p, "images", 1, 9);
            }
            case PATENT -> {
                reqText(p, "type", "类型", 30);
                reqText(p, "description", "描述", 500);
                images(p, "images", 1, 9);
            }
            case SPECIALTY -> validateSpecialty(p);
            case PRACTICE_INTRO -> validatePracticeIntro(p);
            case PRACTICE_BASIC -> validatePracticeBasic(p);
            case PRACTICE_TITLES -> validatePracticeTitles(p);
            default -> throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "category 不合法");
        }
        return p;
    }

    private void validateSpecialty(Map<String, Object> p) {
        for (String key : p.keySet()) {
            if (!"specialties".equals(key) && !SPECIALTY_LIST_KEYS.contains(key)) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "擅长领域不支持的字段：" + key);
            }
        }
        Object raw = p.get("specialties");
        if (!(raw instanceof List<?> list)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "specialties 需为标签数组");
        }
        if (list.size() > 12) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "擅长领域标签最多 12 个");
        p.put("specialties", normalizeStringList(list, 20, "擅长领域标签"));
        for (String key : SPECIALTY_LIST_KEYS) {
            if (!p.containsKey(key) || p.get(key) == null) continue;
            if (!(p.get(key) instanceof List<?> values)) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, key + " 需为标签数组");
            }
            if (values.size() > 30) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, key + " 标签不超过 30 个");
            p.put(key, normalizeStringList(values, 30, key));
        }
    }

    private void validatePracticeIntro(Map<String, Object> p) {
        Set<String> allowed = Set.of("avatar", "intro", "message", "venueType", "venueRegion", "venueAddress");
        for (String key : p.keySet()) {
            if (!allowed.contains(key)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "执业档案不支持的字段：" + key);
        }
        if (p.isEmpty()) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "执业档案内容不能为空");
        if (p.containsKey("avatar")) p.put("avatar", optText(p.get("avatar"), "头像", 255));
        if (p.containsKey("intro")) p.put("intro", optText(p.get("intro"), "个人介绍", 500));
        if (p.containsKey("message")) p.put("message", optText(p.get("message"), "咨询师寄语", 500));
        if (p.containsKey("venueType")) p.put("venueType", optText(p.get("venueType"), "咨询场地类型", 20));
        if (p.containsKey("venueRegion")) p.put("venueRegion", optText(p.get("venueRegion"), "所在地区", 50));
        if (p.containsKey("venueAddress")) p.put("venueAddress", optText(p.get("venueAddress"), "详细地址", 200));
    }

    private void validatePracticeBasic(Map<String, Object> p) {
        Set<String> allowed = Set.of("realName", "gender", "birthday", "maritalStatus", "ethnicity",
                "wechat", "email", "location", "education", "yearsExp", "ageRange");
        for (String key : p.keySet()) {
            if (!allowed.contains(key)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "基本信息不支持的字段：" + key);
        }
        String realName = reqText(p, "realName", "姓名", 30);
        if (realName.length() < 2) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "姓名需为 2-30 个字符");
        oneOf(p, "gender", "性别", GENDERS);
        String birthday = optText(p.get("birthday"), "生日", 10);
        if (birthday != null) {
            try {
                LocalDate.parse(birthday);
            } catch (DateTimeParseException e) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "生日格式应为 yyyy-MM-dd");
            }
            p.put("birthday", birthday);
        }
        p.put("maritalStatus", optText(p.get("maritalStatus"), "婚姻状况", 20));
        p.put("ethnicity", optText(p.get("ethnicity"), "民族", 20));
        p.put("wechat", optText(p.get("wechat"), "微信号", 50));
        String email = optText(p.get("email"), "邮箱", 100);
        if (email != null && !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "邮箱格式不正确");
        }
        p.put("email", email);
        p.put("location", optText(p.get("location"), "所在地", 60));
        p.put("education", optText(p.get("education"), "学历", 30));
        p.put("yearsExp", optText(p.get("yearsExp"), "从业年限", 20));
        String ageRange = optText(p.get("ageRange"), "年龄段", 20);
        if (ageRange != null && !AccountProfileService.AGE_RANGES.contains(ageRange)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "年龄段取值不合法");
        }
        p.put("ageRange", ageRange);
    }

    private static String ageRangeFromBirthday(String birthday) {
        if (birthday == null) return null;
        try {
            int age = java.time.Period.between(LocalDate.parse(birthday), LocalDate.now()).getYears();
            if (age < 18) return "BELOW_18";
            if (age <= 25) return "AGE_18_25";
            if (age <= 35) return "AGE_26_35";
            if (age <= 45) return "AGE_36_45";
            if (age <= 55) return "AGE_46_55";
            return "ABOVE_55";
        } catch (Exception e) {
            return null;
        }
    }

    private void validatePracticeTitles(Map<String, Object> p) {
        Set<String> allowed = Set.of("titles");
        for (String key : p.keySet()) {
            if (!allowed.contains(key)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "个人头衔不支持的字段：" + key);
        }
        Object raw = p.get("titles");
        if (!(raw instanceof List<?> list) || list.isEmpty() || list.size() > 3) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "个人头衔最多添加 3 个");
        }
        p.put("titles", normalizeStringList(list, 20, "个人头衔"));
    }

    private static List<String> normalizeStringList(List<?> list, int maxLen, String label) {
        List<String> out = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof String s) || s.isBlank() || s.trim().length() > maxLen) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "不合法");
            }
            out.add(s.trim());
        }
        return out;
    }

    private static String reqText(Map<String, Object> p, String key, String label, int max) {
        Object raw = p.get(key);
        if (!(raw instanceof String s) || s.isBlank()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "不能为空");
        }
        String value = s.trim();
        if (value.length() > max) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "长度不能超过 " + max + " 个字符");
        p.put(key, value);
        return value;
    }

    private static String optText(Object raw, String label, int max) {
        if (raw == null) return null;
        if (!(raw instanceof String s)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "格式不合法");
        String value = s.trim();
        if (value.isEmpty()) return null;
        if (value.length() > max) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "长度不能超过 " + max + " 个字符");
        return value;
    }

    private static void oneOf(Map<String, Object> p, String key, String label, Set<String> allowed) {
        Object raw = p.get(key);
        if (!(raw instanceof String s) || !allowed.contains(s.trim())) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "取值不合法");
        }
        p.put(key, s.trim());
    }

    private static void hours(Map<String, Object> p) {
        Object raw = p.get("hours");
        double value;
        if (raw instanceof Number n) {
            value = n.doubleValue();
        } else if (raw instanceof String s) {
            try {
                value = Double.parseDouble(s.trim());
            } catch (NumberFormatException e) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "时长（hours）需为数字");
            }
        } else {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "时长（hours）不能为空");
        }
        if (Double.isNaN(value) || Double.isInfinite(value) || value <= 0 || value > 100000) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "时长（hours）需大于 0 且不超过 100000");
        }
        p.put("hours", value == Math.rint(value) ? (Object) (long) value : (Object) value);
    }

    private static void images(Map<String, Object> p, String key, int min, int max) {
        Object raw = p.get(key);
        if (raw == null) {
            if (min > 0) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "证明材料至少上传 " + min + " 张");
            return;
        }
        if (!(raw instanceof List<?> list) || list.size() > max || list.size() < min) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "证明材料需为 " + min + "-" + max + " 张图片");
        }
        List<String> urls = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof String s) || s.isBlank() || s.length() > 255) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "证明材料图片地址不合法");
            }
            urls.add(s.trim());
        }
        p.put(key, urls);
    }

    // ---------- 通用小工具 ----------

    private static String str(Object v) { return v == null ? null : String.valueOf(v); }

    private static String textOrNull(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    private static Long longOrNull(Object v) {
        if (v == null) return null;
        if (v instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "id 格式不合法");
        }
    }

    private static List<String> stringList(Object raw) {
        if (!(raw instanceof List<?> list)) return new ArrayList<>();
        List<String> out = new ArrayList<>();
        for (Object o : list) if (o != null) out.add(String.valueOf(o));
        return out;
    }

    private static double toDouble(Object raw) {
        if (raw instanceof Number n) return n.doubleValue();
        if (raw instanceof String s) {
            try {
                return Double.parseDouble(s.trim());
            } catch (NumberFormatException e) {
                return 0d;
            }
        }
        return 0d;
    }

    private static Object num(double value) {
        return value == Math.rint(value) ? (Object) (long) value : (Object) value;
    }
}