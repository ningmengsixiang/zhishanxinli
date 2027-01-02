package com.ruoyi.zhishan.visit;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.visit.mapper.VisitorMapper;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * 来访管理服务（TK-054 / API-COUNSELOR-16 / TC-095；PRD 5.5、6.14）：
 * - 仅当前咨询师可访问；只返回与本咨询师有服务关系的来访者（Mapper 统一过滤未支付关系）；
 * - 列表：keyword（昵称/来访者ID）、progress（履约进度）、lastService（距上一次服务）、tag（快捷标签）、
 *   sort（排序）、cursor（v:&lt;offset&gt;，pageSize=20）；卡片含昵称、总订单数、业务类型标签、履约进度、距上次服务、快捷标签；
 * - 主页：同一 GET /counselor/visitors 传 visitorId（或 userId 别名），返回资料、统计、订单历史、咨询记录、评价；
 *   非当前咨询师的有服务关系来访者统一 404（不泄露对象是否存在）；非咨询师 403。
 */
public class VisitorService {
    public static final int PAGE_SIZE = 20;
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private static final String[] PROGRESS_KEYS = {"PENDING_SERVICE", "SERVING", "PENDING_EVALUATE", "COMPLETED", "CLOSED"};
    private static final Map<String, String> PROGRESS_LABELS = new LinkedHashMap<>();
    private static final String[] SORTS = {"LAST_SERVICE_DESC", "LAST_SERVICE_ASC", "TOTAL_ORDERS_DESC", "TOTAL_ORDERS_ASC", "LAST_ORDER_DESC"};
    private static final String[] LAST_SERVICE_KEYS = {"ALL", "7D", "30D", "ABOVE_30D", "NEVER"};
    private static final Map<String, String> QUICK_TAG_LABELS = new LinkedHashMap<>();

    static {
        PROGRESS_LABELS.put("PENDING_SERVICE", "待服务");
        PROGRESS_LABELS.put("SERVING", "服务中");
        PROGRESS_LABELS.put("PENDING_EVALUATE", "待评价");
        PROGRESS_LABELS.put("COMPLETED", "已完成");
        PROGRESS_LABELS.put("CLOSED", "已结束");
        QUICK_TAG_LABELS.put("IN_SERVICE", "服务中");
        QUICK_TAG_LABELS.put("PENDING_SERVICE", "待服务");
        QUICK_TAG_LABELS.put("REPEAT_VISITOR", "复购来访");
        QUICK_TAG_LABELS.put("NEW_VISITOR", "新来访");
        QUICK_TAG_LABELS.put("RECENT_SERVICE", "近30天服务");
        QUICK_TAG_LABELS.put("LONG_TIME_NO_SEE", "久未见");
        QUICK_TAG_LABELS.put("NEVER_COMPLETED", "未完成服务");
    }

    private final VisitorMapper mapper;
    private final CounselorMapper counselors;
    private final Clock clock;

    public VisitorService(VisitorMapper mapper, CounselorMapper counselors, Clock clock) {
        this.mapper = Objects.requireNonNull(mapper);
        this.counselors = Objects.requireNonNull(counselors);
        this.clock = Objects.requireNonNull(clock);
    }

    /** 列表 / 主页统一入口：visitorId 非空为来访主页，否则为来访列表。 */
    public Map<String, Object> visitors(long counselorUserId, Long visitorId, String keyword, String progress,
                                        String lastService, String tag, String sort, String cursor) {
        CounselorRow me = requireCounselor(counselorUserId);
        if (visitorId != null) return detail(me.getId(), visitorId);

        String kw = keyword == null ? null : keyword.trim();
        if (kw != null && kw.isEmpty()) kw = null;
        if (kw != null && kw.length() > 50) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "keyword 不能超过 50 字");
        String progressKey = normalize(progress, "progress", "ALL", PROGRESS_KEYS);
        String lastKey = normalize(lastService, "lastService", "ALL", LAST_SERVICE_KEYS);
        String tagKey = normalize(tag, "tag", "ALL", QUICK_TAG_LABELS.keySet().toArray(String[]::new));
        String sortKey = normalize(sort, "sort", "LAST_SERVICE_DESC", SORTS);
        int offset = parseCursor(cursor);
        LocalDateTime now = nowLocal();
        LocalDate today = now.toLocalDate();

        List<VisitorAggregateRow> all = mapper.aggregateVisitors(me.getId());
        Map<String, Integer> tagCounts = new LinkedHashMap<>();
        tagCounts.put("ALL", all.size());
        for (String key : QUICK_TAG_LABELS.keySet()) tagCounts.put(key, 0);
        for (VisitorAggregateRow r : all) {
            for (String key : tags(r, today)) tagCounts.merge(key, 1, Integer::sum);
        }

        List<VisitorAggregateRow> filtered = new ArrayList<>();
        for (VisitorAggregateRow r : all) {
            if (kw != null && !matchesKeyword(r, kw)) continue;
            if (!"ALL".equals(progressKey) && !progressKey.equals(progressKey(r))) continue;
            if (!"ALL".equals(lastKey) && !matchesLastService(r, today, lastKey)) continue;
            if (!"ALL".equals(tagKey) && !tags(r, today).contains(tagKey)) continue;
            filtered.add(r);
        }
        filtered.sort(comparator(sortKey));

        int total = filtered.size();
        int from = Math.min(offset, total);
        int to = Math.min(from + PAGE_SIZE, total);
        List<Map<String, Object>> items = new ArrayList<>();
        for (VisitorAggregateRow r : filtered.subList(from, to)) items.add(item(r, today));

        Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("keyword", kw);
        filters.put("progress", progressKey);
        filters.put("lastService", lastKey);
        filters.put("tag", tagKey);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("pageSize", PAGE_SIZE);
        out.put("nextCursor", to < total ? "v:" + to : null);
        out.put("sort", sortKey);
        out.put("filters", filters);
        out.put("quickTags", quickTagViews(tagCounts));
        return out;
    }

    private Map<String, Object> detail(long counselorId, long visitorId) {
        if (visitorId <= 0) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "visitorId 不合法");
        VisitorAggregateRow row = null;
        for (VisitorAggregateRow r : mapper.aggregateVisitors(counselorId)) {
            if (r.getVisitorId() == visitorId) { row = r; break; }
        }
        if (row == null) throw ApiException.hiddenNotFound();
        LocalDateTime now = nowLocal();
        LocalDate today = now.toLocalDate();

        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("nickname", row.getNickname());
        profile.put("avatar", row.getAvatar());
        profile.put("gender", row.getGender());
        profile.put("city", row.getCity());
        profile.put("ageRange", row.getAgeRange());

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalOrders", row.getTotalOrders());
        stats.put("consultOrders", row.getConsultOrders());
        stats.put("listeningOrders", row.getListeningOrders());
        stats.put("completedOrders", row.getCompletedOrders());
        stats.put("servingOrders", row.getServingOrders());
        stats.put("pendingOrders", row.getPendingOrders());
        stats.put("pendingEvaluateOrders", row.getPendingEvaluateOrders());
        stats.put("canceledOrders", row.getCanceledOrders());
        stats.put("refundedOrders", row.getRefundedOrders());
        stats.put("totalPaidCent", row.getTotalPaidCent());
        stats.put("bizTypes", bizTypes(row));
        stats.put("bizTypeLabels", bizTypeLabels(row));

        List<Map<String, Object>> orders = new ArrayList<>();
        for (VisitorOrderRow o : mapper.listVisitorOrders(counselorId, visitorId)) orders.add(orderView(o));
        List<Map<String, Object>> records = new ArrayList<>();
        for (VisitorRecordRow r : mapper.listVisitorRecords(counselorId, visitorId)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("recordId", r.getRecordId());
            m.put("orderId", r.getOrderId());
            m.put("submittedAt", iso(r.getSubmittedAt()));
            records.add(m);
        }
        List<Map<String, Object>> evaluations = new ArrayList<>();
        for (VisitorEvaluationRow e : mapper.listVisitorEvaluations(counselorId, visitorId)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("evaluationId", e.getEvaluationId());
            m.put("orderId", e.getOrderId());
            m.put("rating", e.getRating());
            m.put("tags", JsonUtil.toList(e.getTags()));
            m.put("content", e.getContent());
            m.put("anonymous", e.getAnonymousFlag() == 1);
            m.put("createdAt", iso(e.getCreatedAt()));
            evaluations.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("visitorId", visitorId);
        out.put("profile", profile);
        out.put("stats", stats);
        out.put("progress", progressKey(row));
        out.put("progressLabel", PROGRESS_LABELS.get(progressKey(row)));
        out.put("lastServiceAt", iso(row.getLastServiceAt()));
        out.put("lastServiceDays", lastServiceDays(row, today));
        out.put("lastServiceLabel", lastServiceLabel(row, today));
        out.put("lastOrderAt", iso(row.getLastOrderAt()));
        out.put("quickTags", tagViews(row, today));
        out.put("orders", orders);
        out.put("records", records);
        out.put("evaluations", evaluations);
        out.put("generatedAt", ISO.format(now.atZone(SHANGHAI)));
        return out;
    }

    private CounselorRow requireCounselor(long userId) {
        CounselorRow me = counselors.findByUserId(userId);
        if (me == null) throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅咨询师可访问来访管理");
        return me;
    }

    private Map<String, Object> item(VisitorAggregateRow r, LocalDate today) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("visitorId", r.getVisitorId());
        m.put("userId", r.getVisitorId());
        m.put("nickname", r.getNickname());
        m.put("avatar", r.getAvatar());
        m.put("gender", r.getGender());
        m.put("city", r.getCity());
        m.put("ageRange", r.getAgeRange());
        m.put("totalOrders", r.getTotalOrders());
        m.put("bizTypes", bizTypes(r));
        m.put("bizTypeLabels", bizTypeLabels(r));
        m.put("consultOrders", r.getConsultOrders());
        m.put("listeningOrders", r.getListeningOrders());
        m.put("completedOrders", r.getCompletedOrders());
        m.put("servingOrders", r.getServingOrders());
        m.put("pendingOrders", r.getPendingOrders());
        m.put("pendingEvaluateOrders", r.getPendingEvaluateOrders());
        m.put("canceledOrders", r.getCanceledOrders());
        m.put("refundedOrders", r.getRefundedOrders());
        m.put("progress", progressKey(r));
        m.put("progressLabel", PROGRESS_LABELS.get(progressKey(r)));
        m.put("lastServiceAt", iso(r.getLastServiceAt()));
        m.put("lastServiceDays", lastServiceDays(r, today));
        m.put("lastServiceLabel", lastServiceLabel(r, today));
        m.put("lastOrderAt", iso(r.getLastOrderAt()));
        m.put("quickTags", tagViews(r, today));
        return m;
    }

    private Map<String, Object> orderView(VisitorOrderRow o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orderId", o.getOrderId());
        m.put("orderNo", o.getOrderNo());
        m.put("type", o.getType());
        m.put("typeLabel", "LISTENING".equals(o.getType()) ? "在线倾听" : "心理咨询");
        m.put("serviceMode", o.getServiceMode());
        m.put("serviceModeLabel", serviceModeLabel(o.getServiceMode()));
        m.put("status", o.getStatus());
        m.put("statusLabel", statusLabel(o.getStatus()));
        m.put("refundStatus", o.getRefundStatus());
        m.put("paidAmountCent", o.getPaidAmountCent());
        m.put("createdAt", iso(o.getCreatedAt()));
        m.put("paidAt", iso(o.getPaidAt()));
        m.put("completedAt", iso(o.getCompletedAt()));
        m.put("evaluationRating", o.getEvaluationRating());
        return m;
    }

    private static String statusLabel(String status) {
        if (status == null) return null;
        return switch (status) {
            case "PENDING_PAY" -> "待付款";
            case "PENDING_CONFIRM" -> "待确认";
            case "PENDING_CONSULT" -> "待咨询";
            case "PENDING_SERVE" -> "待服务";
            case "SERVING" -> "服务中";
            case "PENDING_EVALUATE" -> "待评价";
            case "COMPLETED" -> "已完成";
            case "CANCELED" -> "已取消";
            case "REFUNDED" -> "已退款";
            default -> status;
        };
    }

    private static String serviceModeLabel(String mode) {
        if (mode == null) return null;
        return switch (mode) {
            case "TEXT" -> "图文";
            case "VOICE" -> "语音";
            case "VIDEO" -> "视频";
            default -> mode;
        };
    }

    private static List<String> bizTypes(VisitorAggregateRow r) {
        List<String> list = new ArrayList<>();
        if (r.getConsultOrders() > 0) list.add("CONSULT");
        if (r.getListeningOrders() > 0) list.add("LISTENING");
        return list;
    }

    private static List<String> bizTypeLabels(VisitorAggregateRow r) {
        List<String> list = new ArrayList<>();
        if (r.getConsultOrders() > 0) list.add("心理咨询");
        if (r.getListeningOrders() > 0) list.add("在线倾听");
        return list;
    }

    /** 履约进度：按当前最需要跟进的履约状态优先。 */
    static String progressKey(VisitorAggregateRow r) {
        if (r.getServingOrders() > 0) return "SERVING";
        if (r.getPendingOrders() > 0) return "PENDING_SERVICE";
        if (r.getPendingEvaluateOrders() > 0) return "PENDING_EVALUATE";
        if (r.getCompletedOrders() > 0) return "COMPLETED";
        return "CLOSED";
    }

    static List<String> tags(VisitorAggregateRow r, LocalDate today) {
        List<String> tags = new ArrayList<>();
        if (r.getServingOrders() > 0) tags.add("IN_SERVICE");
        if (r.getPendingOrders() > 0) tags.add("PENDING_SERVICE");
        if (r.getTotalOrders() == 1) tags.add("NEW_VISITOR");
        if (r.getTotalOrders() >= 2) tags.add("REPEAT_VISITOR");
        Integer days = lastServiceDays(r, today);
        if (days == null) tags.add("NEVER_COMPLETED");
        else if (days <= 30) tags.add("RECENT_SERVICE");
        else tags.add("LONG_TIME_NO_SEE");
        return tags;
    }

    static Integer lastServiceDays(VisitorAggregateRow r, LocalDate today) {
        if (r.getLastServiceAt() == null) return null;
        long d = ChronoUnit.DAYS.between(r.getLastServiceAt().toLocalDate(), today);
        return d < 0 ? 0 : (int) d;
    }

    private static String lastServiceLabel(VisitorAggregateRow r, LocalDate today) {
        Integer days = lastServiceDays(r, today);
        if (days == null) return "暂无服务记录";
        if (days == 0) return "今天";
        return days + "天前";
    }

    private static boolean matchesKeyword(VisitorAggregateRow r, String kw) {
        if (kw.chars().allMatch(Character::isDigit)) {
            if (String.valueOf(r.getVisitorId()).equals(kw)) return true;
        }
        return r.getNickname() != null && r.getNickname().toLowerCase(Locale.ROOT).contains(kw.toLowerCase(Locale.ROOT));
    }

    private static boolean matchesLastService(VisitorAggregateRow r, LocalDate today, String key) {
        Integer days = lastServiceDays(r, today);
        return switch (key) {
            case "NEVER" -> days == null;
            case "7D" -> days != null && days <= 7;
            case "30D" -> days != null && days <= 30;
            case "ABOVE_30D" -> days != null && days > 30;
            default -> true;
        };
    }

    private static Comparator<VisitorAggregateRow> comparator(String sort) {
        Comparator<VisitorAggregateRow> byServiceAsc = Comparator.comparing(VisitorAggregateRow::getLastServiceAt,
                Comparator.nullsLast(Comparator.naturalOrder()));
        Comparator<VisitorAggregateRow> byServiceDesc = Comparator.comparing(VisitorAggregateRow::getLastServiceAt,
                Comparator.nullsLast(Comparator.reverseOrder()));
        Comparator<VisitorAggregateRow> byOrderAsc = Comparator.comparing(VisitorAggregateRow::getLastOrderAt,
                Comparator.nullsLast(Comparator.naturalOrder()));
        Comparator<VisitorAggregateRow> byOrderDesc = Comparator.comparing(VisitorAggregateRow::getLastOrderAt,
                Comparator.nullsLast(Comparator.reverseOrder()));
        Comparator<VisitorAggregateRow> base = switch (sort) {
            case "LAST_SERVICE_ASC" -> byServiceAsc.thenComparing(byOrderAsc);
            case "TOTAL_ORDERS_DESC" -> Comparator.comparingLong(VisitorAggregateRow::getTotalOrders).reversed();
            case "TOTAL_ORDERS_ASC" -> Comparator.comparingLong(VisitorAggregateRow::getTotalOrders);
            case "LAST_ORDER_DESC" -> byOrderDesc;
            default -> byServiceDesc.thenComparing(byOrderDesc);
        };
        return base.thenComparingLong(VisitorAggregateRow::getVisitorId);
    }

    private List<Map<String, Object>> quickTagViews(Map<String, Integer> counts) {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(tagCount("ALL", "全部", counts.getOrDefault("ALL", 0)));
        for (Map.Entry<String, String> e : QUICK_TAG_LABELS.entrySet()) {
            list.add(tagCount(e.getKey(), e.getValue(), counts.getOrDefault(e.getKey(), 0)));
        }
        return list;
    }

    private static Map<String, Object> tagCount(String key, String label, int count) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("label", label);
        m.put("count", count);
        return m;
    }

    private List<Map<String, Object>> tagViews(VisitorAggregateRow r, LocalDate today) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (String key : tags(r, today)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("key", key);
            m.put("label", QUICK_TAG_LABELS.get(key));
            list.add(m);
        }
        return list;
    }

    private static String normalize(String raw, String field, String def, String[] allowed) {
        if (raw == null || raw.isBlank()) return def;
        String v = raw.trim().toUpperCase(Locale.ROOT);
        for (String a : allowed) if (a.equals(v)) return v;
        throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 取值不合法");
    }

    private static int parseCursor(String raw) {
        if (raw == null || raw.isBlank()) return 0;
        String s = raw.trim();
        if (!s.startsWith("v:")) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 格式不合法");
        try {
            int n = Integer.parseInt(s.substring(2));
            if (n < 0) throw new NumberFormatException();
            return n;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 格式不合法");
        }
    }

    private static String iso(LocalDateTime t) {
        return t == null ? null : ISO.format(t.atZone(SHANGHAI));
    }

    private LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
    }
}
