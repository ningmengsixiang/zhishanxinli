package com.ruoyi.zhishan.catalog;

import com.ruoyi.zhishan.catalog.mapper.CatalogMapper;
import com.ruoyi.zhishan.catalog.mapper.ProductMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.enums.ServiceMode;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.schedule.ScheduleSlotRow;
import com.ruoyi.zhishan.schedule.mapper.ScheduleMapper;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 用户侧咨询师目录服务（TK-011 列表/搜索/热门搜索 + TK-012 详情/关注/评价摘要）。
 * 口径：API-COUNSELOR-01/02/03/04，PRD 4.3.1–4.3.4，TC-007 / TC-008 / TC-088。
 * 可见口径：账号 ACTIVE + 实名认证通过 + 至少一项职业认证通过（与 CounselorCertificationService 的接单口径一致）。
 */
public final class CounselorCatalogService {
    public static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    public static final int PAGE_SIZE = 10;
    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    static final Set<String> SORTS = Set.of("RECOMMEND", "PRICE_ASC", "PRICE_DESC", "RATING_DESC", "EXPERIENCE_DESC");
    static final Set<String> QUICK_TAGS = Set.of("NOW_AVAILABLE", "TODAY_AVAILABLE", "PSYCHIATRIST", "OVERSEAS");
    static final List<String> DEFAULT_HOT = List.of("情绪压力", "焦虑情绪", "抑郁情绪", "睡眠问题", "婚姻家庭", "亲子教育", "职场压力", "自我成长");
    static final Set<String> TABS = Set.of("PROFILE", "SERVICES", "EVALUATIONS", "ALBUM");

    private final CatalogMapper catalog;
    private final ProductMapper products;
    private final ScheduleMapper schedule;
    private final Clock clock;

    public CounselorCatalogService(CatalogMapper catalog, ProductMapper products, ScheduleMapper schedule, Clock clock) {
        this.catalog = Objects.requireNonNull(catalog);
        this.products = Objects.requireNonNull(products);
        this.schedule = Objects.requireNonNull(schedule);
        this.clock = Objects.requireNonNull(clock);
    }

    /** API-COUNSELOR-01：咨询师列表与筛选（困扰分类 / 地区 / 方式 / 快捷标签 / 排序 / cursor）。 */
    public Map<String, Object> list(long userId, String category, String city, String mode, String quickTag,
                                    String sort, String cursor) {
        CatalogQuery q = baseQuery(sort, cursor);
        q.category = trimToNull(category, 30, "category");
        q.city = trimToNull(city, 30, "city");
        q.mode = normalizeMode(mode);
        q.quickTag = normalizeQuickTag(quickTag);
        return page(userId, q);
    }

    /** API-COUNSELOR-02-GET：咨询师搜索（记录搜索历史）。 */
    public Map<String, Object> search(long userId, String keyword, String type, String cursor) {
        String kw = keyword == null ? "" : keyword.trim();
        if (kw.isEmpty()) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请输入搜索关键词");
        if (kw.length() > 30) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "搜索关键词不能超过 30 字");
        String t = type == null || type.isBlank() ? "COUNSELOR" : type.trim().toUpperCase();
        if (!"COUNSELOR".equals(t)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "type 仅支持 COUNSELOR");
        CatalogQuery q = baseQuery(null, cursor);
        q.keyword = kw;
        catalog.insertSearchHistory(userId, kw, nowLocal());
        Map<String, Object> out = page(userId, q);
        out.put("keyword", kw);
        out.put("type", t);
        return out;
    }

    /** API-COUNSELOR-02-GET（热门搜索）：热门词 + 当前用户最近搜索历史。 */
    public Map<String, Object> hot(long userId) {
        LinkedHashSet<String> hot = new LinkedHashSet<>();
        for (String k : catalog.hotKeywords(8)) if (k != null && !k.isBlank()) hot.add(k.trim());
        for (String k : DEFAULT_HOT) if (hot.size() < 8) hot.add(k);
        LinkedHashSet<String> history = new LinkedHashSet<>();
        for (String k : catalog.recentKeywords(userId, 20)) {
            if (k != null && !k.isBlank() && history.size() < 10) history.add(k);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("hotKeywords", new ArrayList<>(hot));
        out.put("history", new ArrayList<>(history));
        return out;
    }

    /** API-COUNSELOR-03：咨询师详情（tab 数据 / 服务经验 / 可约摘要 / 评价摘要）。 */
    public Map<String, Object> detail(long userId, long counselorId, String tab) {
        CatalogRow row = visibleOrThrow(counselorId);
        String t = tab == null || tab.isBlank() ? "PROFILE" : tab.trim().toUpperCase();
        if (!TABS.contains(t)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "tab 仅支持 PROFILE / SERVICES / EVALUATIONS / ALBUM");
        LocalDateTime now = nowLocal();
        List<Map<String, Object>> svc = onSaleBrief(counselorId);
        List<String> certTypes = catalog.approvedCertTypes(counselorId);
        boolean followed = catalog.existsFollow(userId, counselorId) > 0;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", row.getId());
        out.put("name", row.getName());
        out.put("avatar", row.getAvatar());
        out.put("bio", row.getBio());
        out.put("city", row.getCity());
        out.put("district", row.getDistrict());
        out.put("titleTags", row.titleTagList());
        out.put("specialties", row.specialtyList());
        out.put("tags", row.tagList());
        out.put("rating", row.ratingValue());
        out.put("serviceCount", row.serviceCountValue());
        out.put("workStatus", row.getWorkStatus());
        out.put("presaleEnabled", row.presaleOn());
        out.put("followed", followed);
        out.put("followerCount", catalog.countFollowers(counselorId));
        out.put("canPresale", row.presaleOn() && !Objects.equals(row.getUserId(), userId));

        Map<String, Object> exp = new LinkedHashMap<>();
        exp.put("yearsExp", row.getYearsExp());
        exp.put("auditBadgeYear", row.getAuditBadgeYear());
        exp.put("serviceCount", row.serviceCountValue());
        exp.put("rating", row.ratingValue());
        exp.put("certTypes", certTypes);
        out.put("serviceExperience", exp);
        out.put("availability", availability(counselorId, now));
        out.put("nextSlots", slotBriefs(schedule.listNextAvailable(counselorId, now, 3)));
        out.put("services", svc);

        Map<String, Object> evalSummary = new LinkedHashMap<>();
        evalSummary.put("avgRating", row.ratingValue());
        evalSummary.put("count", null);
        evalSummary.put("note", "评价明细随评价模块（M2）接入");
        out.put("evaluationSummary", evalSummary);

        out.put("tab", t);
        out.put("tabData", tabData(t, row, svc, evalSummary, counselorId));
        return out;
    }

    /** API-COUNSELOR-04：关注（幂等）。 */
    public Map<String, Object> follow(long userId, long counselorId) {
        visibleOrThrow(counselorId);
        catalog.insertFollow(userId, counselorId, nowLocal());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("counselorId", counselorId);
        out.put("followed", true);
        out.put("followerCount", catalog.countFollowers(counselorId));
        return out;
    }

    /** API-COUNSELOR-04：取消关注（幂等）。 */
    public Map<String, Object> unfollow(long userId, long counselorId) {
        visibleOrThrow(counselorId);
        catalog.deleteFollow(userId, counselorId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("counselorId", counselorId);
        out.put("followed", false);
        out.put("followerCount", catalog.countFollowers(counselorId));
        return out;
    }

    /** 可见咨询师行；不存在或未认证返回 null（供商品等关联服务判断，不抛错）。 */
    public CatalogRow findVisibleOrNull(long counselorId) {
        return counselorId <= 0 ? null : catalog.findVisibleCounselor(counselorId);
    }

    /** 可见咨询师行；不存在或未认证 → COMMON_PARAM_INVALID（不暴露未认证咨询师）。 */
    public CatalogRow visibleOrThrow(long counselorId) {
        CatalogRow row = counselorId <= 0 ? null : catalog.findVisibleCounselor(counselorId);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询师不存在");
        return row;
    }

    public LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
    }

    // ---------- 内部 ----------

    private Map<String, Object> page(long userId, CatalogQuery q) {
        List<CatalogRow> rows = catalog.searchCounselors(q);
        long total = catalog.countCounselors(q);
        List<Map<String, Object>> items = new ArrayList<>();
        LocalDateTime now = q.now != null ? q.now : nowLocal();
        Set<Long> followed = new LinkedHashSet<>();
        if (userId > 0 && !rows.isEmpty()) {
            List<Long> ids = new ArrayList<>();
            for (CatalogRow r : rows) ids.add(r.getId());
            followed.addAll(catalog.followedIds(userId, ids));
        }
        for (CatalogRow r : rows) items.add(listItem(r, now, followed.contains(r.getId())));
        int end = q.offset + rows.size();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("nextCursor", rows.size() == q.limit && end < total ? encodeCursor(end) : null);
        return out;
    }

    private CatalogQuery baseQuery(String sort, String cursor) {
        CatalogQuery q = new CatalogQuery();
        String s = sort == null || sort.isBlank() ? "RECOMMEND" : sort.trim().toUpperCase();
        if (!SORTS.contains(s)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "sort 仅支持 RECOMMEND / PRICE_ASC / PRICE_DESC / RATING_DESC / EXPERIENCE_DESC");
        }
        q.sort = s;
        q.limit = PAGE_SIZE;
        q.offset = decodeCursor(cursor);
        q.now = nowLocal();
        q.nowPlus2h = q.now.plusHours(2);
        q.todayEnd = LocalDate.from(q.now).plusDays(1).atStartOfDay();
        return q;
    }

    private String normalizeMode(String mode) {
        if (mode == null || mode.isBlank()) return null;
        try {
            return ServiceMode.valueOf(mode.trim().toUpperCase()).name();
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "mode 仅支持 TEXT / VOICE / VIDEO / ONSITE");
        }
    }

    private String normalizeQuickTag(String quickTag) {
        if (quickTag == null || quickTag.isBlank()) return null;
        String tag = quickTag.trim().toUpperCase();
        if (!QUICK_TAGS.contains(tag)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "quickTag 仅支持 NOW_AVAILABLE / TODAY_AVAILABLE / PSYCHIATRIST / OVERSEAS");
        }
        return tag;
    }

    private static String trimToNull(String value, int maxLen, String field) {
        if (value == null || value.isBlank()) return null;
        String v = value.trim();
        if (v.length() > maxLen) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 不能超过 " + maxLen + " 字");
        return v;
    }

    private Map<String, Object> listItem(CatalogRow r, LocalDateTime now, boolean followed) {
        List<Map<String, Object>> svc = onSaleBrief(r.getId());
        LinkedHashSet<String> modes = new LinkedHashSet<>();
        Integer priceFrom = null;
        for (Map<String, Object> s : svc) {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> ms = (List<Map<String, Object>>) s.get("modes");
            for (Map<String, Object> m : ms) {
                Object mode = m.get("mode");
                if (mode != null) modes.add(String.valueOf(mode));
                Integer p = ProductRow.toInt(m.get("priceCent"));
                if (p != null && (priceFrom == null || p < priceFrom)) priceFrom = p;
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", r.getId());
        out.put("name", r.getName());
        out.put("avatar", r.getAvatar());
        out.put("titleTags", r.titleTagList());
        out.put("specialties", r.specialtyList());
        out.put("city", r.getCity());
        out.put("district", r.getDistrict());
        out.put("yearsExp", r.getYearsExp());
        out.put("auditBadgeYear", r.getAuditBadgeYear());
        out.put("rating", r.ratingValue());
        out.put("serviceCount", r.serviceCountValue());
        out.put("priceFromCent", priceFrom);
        out.put("modes", new ArrayList<>(modes));
        out.put("workStatus", r.getWorkStatus());
        out.put("presaleEnabled", r.presaleOn());
        out.put("followed", followed);
        out.put("availability", availability(r.getId(), now));
        return out;
    }

    private Map<String, Object> availability(long counselorId, LocalDateTime now) {
        ScheduleSlotRow next = schedule.nextAvailable(counselorId, now);
        Map<String, Object> out = new LinkedHashMap<>();
        if (next == null) {
            out.put("bookable", false);
            out.put("nextAvailableAt", null);
            out.put("nextSlotText", null);
            out.put("message", "暂无可约时间");
        } else {
            out.put("bookable", true);
            out.put("nextAvailableAt", next.getStartAt());
            out.put("nextSlotText", slotLabel(next.getStartAt(), now));
            out.put("message", null);
        }
        return out;
    }

    private List<Map<String, Object>> slotBriefs(List<ScheduleSlotRow> rows) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (ScheduleSlotRow s : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("date", s.getDate());
            m.put("startAt", s.getStartAt());
            m.put("endAt", s.getEndAt());
            m.put("startTime", s.getStartAt() == null ? null : s.getStartAt().format(HHMM));
            m.put("endTime", s.getEndAt() == null ? null : s.getEndAt().format(HHMM));
            out.add(m);
        }
        return out;
    }

    private List<Map<String, Object>> onSaleBrief(long counselorId) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (ProductRow p : products.listOnSaleByCounselor(counselorId)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("title", p.getTitle());
            m.put("category", p.getCategory());
            m.put("topicTags", CatalogRow.strList(p.getTopicTags()));
            m.put("modes", p.modeList());
            m.put("durationOptions", p.durationList());
            m.put("minDurationMin", p.getMinDurationMin());
            m.put("priceFromCent", p.minPriceCent());
            out.add(m);
        }
        return out;
    }

    private Object tabData(String tab, CatalogRow row, List<Map<String, Object>> svc,
                           Map<String, Object> evalSummary, long counselorId) {
        switch (tab) {
            case "SERVICES":
                return svc;
            case "EVALUATIONS":
                return evalSummary;
            case "ALBUM":
                return catalog.listAlbums(counselorId);
            default:
                Map<String, Object> profile = new LinkedHashMap<>();
                profile.put("bio", row.getBio());
                profile.put("titleTags", row.titleTagList());
                profile.put("specialties", row.specialtyList());
                profile.put("tags", row.tagList());
                profile.put("city", row.getCity());
                profile.put("district", row.getDistrict());
                profile.put("yearsExp", row.getYearsExp());
                profile.put("auditBadgeYear", row.getAuditBadgeYear());
                return profile;
        }
    }

    static String slotLabel(LocalDateTime slot, LocalDateTime now) {
        LocalDate d = slot.toLocalDate();
        LocalDate today = now.toLocalDate();
        String day;
        if (d.equals(today)) day = "今天";
        else if (d.equals(today.plusDays(1))) day = "明天";
        else day = String.format("%02d-%02d", d.getMonthValue(), d.getDayOfMonth());
        return day + " " + slot.format(HHMM);
    }

    static String encodeCursor(int offset) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("o:" + offset).getBytes(StandardCharsets.UTF_8));
    }

    static int decodeCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) return 0;
        try {
            String raw = new String(Base64.getUrlDecoder().decode(cursor.trim()), StandardCharsets.UTF_8);
            if (!raw.startsWith("o:")) throw new IllegalArgumentException("bad cursor");
            int offset = Integer.parseInt(raw.substring(2));
            if (offset < 0) throw new IllegalArgumentException("bad cursor");
            return offset;
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        }
    }

    /** 供测试与其他服务使用：解析 "YYYY-MM-DD" 日期。 */
    public static LocalDate parseDate(String value, String field) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 需为 YYYY-MM-DD 格式");
        }
    }
}