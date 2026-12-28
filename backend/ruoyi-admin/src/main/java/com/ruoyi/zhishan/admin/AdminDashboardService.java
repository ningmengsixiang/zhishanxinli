package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.admin.mapper.AdminDashboardMapper;
import com.ruoyi.zhishan.admin.mapper.AdminDashboardMetricsMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.money.MoneyCalc;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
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

/**
 * M11 管理工作台（TK-042 / API-ADMIN-03）：待办聚合 + 今日概览指标 + 快捷入口。
 * - 需 DASHBOARD_READ；指标按当前角色权限裁剪：ORDER_READ→订单/支付/退款，USER_READ→新增用户，
 *   COUNSELOR_READ→在线咨询师/倾听师；待办按 REVIEW_READ/CONTENT_READ/TICKET_READ/WITHDRAWAL_READ/ORDER_READ 裁剪。
 * - 待办按 SLA 置顶标红：OVERDUE（剩余≤0）→ URGENT（剩余≤20% SLA）→ NORMAL；支持 type / urgency 过滤。
 * - 工单表由 TK-047 落地，当前 TICKET 分组计数为 0（不伪造数据）。
 */
public class AdminDashboardService {
    public static final List<String> RANGES = List.of("TODAY", "7D", "30D", "CUSTOM");
    public static final List<String> BIZ_TYPES = List.of("CONSULT", "LISTENING");
    public static final List<String> SERVICE_MODES = List.of("TEXT", "VOICE", "VIDEO");
    public static final List<String> CHANNELS = List.of("WECHAT", "ALIPAY");
    private static final Map<String, String> ORDER_STATUS_LABELS = new LinkedHashMap<>();
    private static final Map<String, String> BIZ_LABELS = Map.of("CONSULT", "咨询订单", "LISTENING", "倾听订单");
    private static final Map<String, String> MODE_LABELS = Map.of("TEXT", "图文", "VOICE", "语音", "VIDEO", "视频", "UNKNOWN", "未指定");
    private static final Map<String, String> CHANNEL_LABELS = Map.of("WECHAT", "微信支付", "ALIPAY", "支付宝");
    private static final Map<String, String> TICKET_TYPE_LABELS = Map.of(
            "SERVICE", "服务问题", "REFUND", "退款问题", "COUNSELOR", "咨询师问题", "OTHER", "其他");

    static {
        ORDER_STATUS_LABELS.put("PENDING_PAY", "待支付");
        ORDER_STATUS_LABELS.put("PENDING_CONSULT", "待确认");
        ORDER_STATUS_LABELS.put("PENDING_SERVE", "待服务");
        ORDER_STATUS_LABELS.put("SERVING", "服务中");
        ORDER_STATUS_LABELS.put("PENDING_EVALUATE", "待评价");
        ORDER_STATUS_LABELS.put("COMPLETED", "已完成");
        ORDER_STATUS_LABELS.put("CANCELED", "已取消");
        ORDER_STATUS_LABELS.put("REFUNDED", "已退款");
    }
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private static final int LIST_LIMIT = 100;
    private static final int MAX_TODOS = 50;

    private static final Map<String, String> TYPE_LABELS = new LinkedHashMap<>();
    private static final Map<String, Integer> SLA_HOURS = new LinkedHashMap<>();
    private static final Map<String, String> TARGET_TYPES = new LinkedHashMap<>();
    public static final List<String> TYPES = List.of(
            "CERT", "PROFILE", "PRODUCT", "CONTENT", "TICKET", "WITHDRAWAL", "REFUND", "DISPATCH");
    public static final List<String> URGENCIES = List.of("ALL", "URGENT", "OVERDUE", "NORMAL");

    static {
        TYPE_LABELS.put("CERT", "认证审核");
        TYPE_LABELS.put("PROFILE", "专业信息/档案审核");
        TYPE_LABELS.put("PRODUCT", "咨询商品审核");
        TYPE_LABELS.put("CONTENT", "内容审核");
        TYPE_LABELS.put("TICKET", "投诉举报工单");
        TYPE_LABELS.put("WITHDRAWAL", "提现审核");
        TYPE_LABELS.put("REFUND", "退款复核");
        TYPE_LABELS.put("DISPATCH", "异常派单");
        SLA_HOURS.put("CERT", 48);
        SLA_HOURS.put("PROFILE", 24);
        SLA_HOURS.put("PRODUCT", 24);
        SLA_HOURS.put("CONTENT", 24);
        SLA_HOURS.put("TICKET", 24);
        SLA_HOURS.put("WITHDRAWAL", 24);
        SLA_HOURS.put("REFUND", 24);
        SLA_HOURS.put("DISPATCH", 24);
        TARGET_TYPES.put("CERT", "COUNSELOR_CERT");
        TARGET_TYPES.put("PROFILE", "COUNSELOR_PROFILE_ITEM");
        TARGET_TYPES.put("PRODUCT", "COUNSELOR_PRODUCT");
        TARGET_TYPES.put("CONTENT", "CONTENT_ITEM");
        TARGET_TYPES.put("TICKET", "TICKET");
        TARGET_TYPES.put("WITHDRAWAL", "WITHDRAWAL");
        TARGET_TYPES.put("REFUND", "REFUND_ORDER");
        TARGET_TYPES.put("DISPATCH", "DISPATCH_RECORD");
    }

    private final AdminService admin;
    private final AdminDashboardMapper mapper;
    private final AdminDashboardMetricsMapper metricsMapper;
    private final Clock clock;

    /** 兼容旧装配（TK-042 单测 / 无指标扩展场景）：不输出 metrics / boards。 */
    public AdminDashboardService(AdminService admin, AdminDashboardMapper mapper, Clock clock) {
        this(admin, mapper, null, clock);
    }

    public AdminDashboardService(AdminService admin, AdminDashboardMapper mapper, AdminDashboardMetricsMapper metricsMapper, Clock clock) {
        this.admin = admin;
        this.mapper = mapper;
        this.metricsMapper = metricsMapper;
        this.clock = clock;
    }

    public Map<String, Object> dashboard(String typeRaw, String urgencyRaw) {
        return dashboard(typeRaw, urgencyRaw, null, null, null, null, null, null);
    }

    public Map<String, Object> dashboard(String typeRaw, String urgencyRaw, String rangeRaw, String fromRaw, String toRaw,
                                         String bizTypeRaw, String serviceModeRaw, String channelRaw) {
        admin.requirePermission("DASHBOARD_READ");
        String type = up(typeRaw);
        if (type != null && !TYPES.contains(type)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "type 不合法");
        }
        String urgency = up(urgencyRaw);
        if (urgency == null) urgency = "ALL";
        if (!URGENCIES.contains(urgency)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "urgency 不合法");
        }

        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
        LocalDate today = now.toLocalDate();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();

        boolean canOrder = can("ORDER_READ");
        boolean canUser = can("USER_READ");
        boolean canCounselor = can("COUNSELOR_READ");
        boolean canReview = can("REVIEW_READ");
        boolean canContent = can("CONTENT_READ");
        boolean canTicket = can("TICKET_READ");
        boolean canWithdrawal = can("WITHDRAWAL_READ");

        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("date", today.toString());
        if (canOrder) {
            overview.put("todayOrders", mapper.countTodayOrders(dayStart, dayEnd));
            long paid = mapper.sumTodayPaidCent(dayStart, dayEnd);
            overview.put("todayPaidAmountCent", paid);
            overview.put("todayPaidAmountYuan", MoneyCalc.centToYuan(paid));
            long refund = mapper.sumTodayRefundCent(dayStart, dayEnd);
            overview.put("todayRefundAmountCent", refund);
            overview.put("todayRefundAmountYuan", MoneyCalc.centToYuan(refund));
        }
        if (canUser) overview.put("todayNewUsers", mapper.countTodayNewUsers(dayStart, dayEnd));
        if (canCounselor) {
            overview.put("onlineCounselors", mapper.countOnlineCounselors());
            overview.put("onlineListeners", mapper.countOnlineListeners());
        }

        List<Map<String, Object>> allTodos = new ArrayList<>();
        Map<String, Object> summary = new LinkedHashMap<>();
        int allUrgent = 0;
        int allOverdue = 0;
        if (canReview) {
            int c = mapper.countPendingCerts();
            summary.put("CERT", c);
            addRows(allTodos, "CERT", mapper.listPendingCerts(LIST_LIMIT), now);
            int p = mapper.countPendingProfileItems();
            summary.put("PROFILE", p);
            addRows(allTodos, "PROFILE", mapper.listPendingProfileItems(LIST_LIMIT), now);
            int prod = mapper.countPendingProducts();
            summary.put("PRODUCT", prod);
            addRows(allTodos, "PRODUCT", mapper.listPendingProducts(LIST_LIMIT), now);
        }
        if (canContent) {
            int cnt = mapper.countDraftContents();
            summary.put("CONTENT", cnt);
            addRows(allTodos, "CONTENT", mapper.listDraftContents(LIST_LIMIT), now);
        }
        if (canTicket) {
            summary.put("TICKET", 0);
        }
        if (canWithdrawal) {
            int cnt = mapper.countPendingWithdrawals();
            summary.put("WITHDRAWAL", cnt);
            addRows(allTodos, "WITHDRAWAL", mapper.listPendingWithdrawals(LIST_LIMIT), now);
        }
        if (canOrder) {
            int cnt = mapper.countPendingRefunds();
            summary.put("REFUND", cnt);
            addRows(allTodos, "REFUND", mapper.listPendingRefunds(LIST_LIMIT), now);
            int disp = mapper.countAbnormalDispatches(now);
            summary.put("DISPATCH", disp);
            addRows(allTodos, "DISPATCH", mapper.listAbnormalDispatches(now, LIST_LIMIT), now);
        }
        for (Map<String, Object> t : allTodos) {
            if (Boolean.TRUE.equals(t.get("overdue"))) allOverdue++;
            if (Boolean.TRUE.equals(t.get("urgent"))) allUrgent++;
        }
        summary.put("total", allTodos.size());
        summary.put("urgentCount", allUrgent);
        summary.put("overdueCount", allOverdue);

        List<Map<String, Object>> todos = new ArrayList<>();
        for (Map<String, Object> t : allTodos) {
            if (type != null && !type.equals(t.get("type"))) continue;
            String u = String.valueOf(t.get("urgency"));
            if ("URGENT".equals(urgency) && "NORMAL".equals(u)) continue;
            if ("OVERDUE".equals(urgency) && !"OVERDUE".equals(u)) continue;
            if ("NORMAL".equals(urgency) && !"NORMAL".equals(u)) continue;
            todos.add(t);
        }
        todos.sort(Comparator
                .comparingInt((Map<String, Object> m) -> urgencyRank(String.valueOf(m.get("urgency"))))
                .thenComparing(m -> String.valueOf(m.get("submittedAt"))));
        if (todos.size() > MAX_TODOS) todos = new ArrayList<>(todos.subList(0, MAX_TODOS));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("overview", overview);
        out.put("todos", todos);
        out.put("todoSummary", summary);
        out.put("entries", entries(canOrder, canReview, canTicket, canWithdrawal, can("ACCESS_APPLY"), can("CONFIG_READ")));
        out.put("generatedAt", iso(now));
        if (metricsMapper != null) {
            appendMetricsAndBoards(out, now.toLocalDate(), rangeRaw, fromRaw, toRaw, bizTypeRaw, serviceModeRaw, channelRaw,
                    canOrder, canUser, canCounselor, canTicket, canWithdrawal);
        }
        return out;
    }

    // ============================================================ TK-050 指标口径与专项看板

    private static final class RangeSpec {
        final String key; final String label; final LocalDate fromDate; final LocalDate toDate;
        final LocalDateTime from; final LocalDateTime to;
        RangeSpec(String key, String label, LocalDate fromDate, LocalDate toDate) {
            this.key = key; this.label = label; this.fromDate = fromDate; this.toDate = toDate;
            this.from = fromDate.atStartOfDay(); this.to = toDate.plusDays(1).atStartOfDay();
        }
    }

    private void appendMetricsAndBoards(Map<String, Object> out, LocalDate today, String rangeRaw, String fromRaw, String toRaw,
                                        String bizTypeRaw, String serviceModeRaw, String channelRaw,
                                        boolean canOrder, boolean canUser, boolean canCounselor, boolean canTicket,
                                        boolean canWithdrawal) {
        String range = up(rangeRaw);
        if (range == null) range = "TODAY";
        if (!RANGES.contains(range)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "range 不合法");
        LocalDate fromDate; LocalDate toDate;
        if ("CUSTOM".equals(range)) {
            LocalDate f = parseDate(fromRaw); LocalDate t = parseDate(toRaw);
            if (f == null || t == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "自定义区间需提供 from 和 to（yyyy-MM-dd）");
            if (f.isAfter(t)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "from 不能晚于 to");
            if (t.isAfter(today)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "to 不能晚于当前日期");
            if (ChronoUnit.DAYS.between(f, t) + 1 > 366) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "自定义区间不能超过 366 天");
            fromDate = f; toDate = t;
        } else {
            int days = "TODAY".equals(range) ? 1 : ("7D".equals(range) ? 7 : 30);
            fromDate = today.minusDays(days - 1L); toDate = today;
        }
        String rangeLabel = switch (range) {
            case "7D" -> "近 7 日"; case "30D" -> "近 30 日"; case "CUSTOM" -> "自定义区间"; default -> "今日"; };
        RangeSpec spec = new RangeSpec(range, rangeLabel, fromDate, toDate);

        String bizType = option(bizTypeRaw, BIZ_TYPES, "bizType 不合法");
        String serviceMode = option(serviceModeRaw, SERVICE_MODES, "serviceMode 不合法");
        String channel = option(channelRaw, CHANNELS, "channel 不合法");

        Map<String, Object> rangeView = new LinkedHashMap<>();
        rangeView.put("key", spec.key); rangeView.put("label", spec.label);
        rangeView.put("fromDate", spec.fromDate.toString()); rangeView.put("toDate", spec.toDate.toString());
        rangeView.put("fromAt", iso(spec.from)); rangeView.put("toAt", iso(spec.to));
        Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("range", spec.key); filters.put("bizType", bizType == null ? "ALL" : bizType);
        filters.put("serviceMode", serviceMode == null ? "ALL" : serviceMode);
        filters.put("channel", channel == null ? "ALL" : channel);
        filters.put("fromDate", spec.fromDate.toString()); filters.put("toDate", spec.toDate.toString());

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("range", spec.key);
        Map<String, Object> boards = new LinkedHashMap<>();
        List<String> restricted = new ArrayList<>();

        // ---- 订单口径（下单 created_at / 支付 paid_at / 退款 REFUNDED updated_at）----
        long totalOrders = 0, gmvCent = 0, canceledOrders = 0, consultOrders = 0, listeningOrders = 0;
        long paidOrders = 0, paidAmountCent = 0, refundCount = 0, refundAmountCent = 0;
        Map<String, Object> evalStats = null;
        if (canOrder) {
            Map<String, Object> os = metricsMapper.orderStats(spec.from, spec.to, bizType, serviceMode, channel);
            totalOrders = lng(os, "totalOrders"); gmvCent = lng(os, "gmvCent"); canceledOrders = lng(os, "canceledOrders");
            consultOrders = lng(os, "consultOrders"); listeningOrders = lng(os, "listeningOrders");
            Map<String, Object> ps = metricsMapper.paidStats(spec.from, spec.to, bizType, serviceMode, channel);
            paidOrders = lng(ps, "paidOrderCount"); paidAmountCent = lng(ps, "paidAmountCent");
            Map<String, Object> rs = metricsMapper.refundStats(spec.from, spec.to, bizType, serviceMode, channel);
            refundCount = lng(rs, "refundCount"); refundAmountCent = lng(rs, "refundAmountCent");
            long avgOrder = paidOrders > 0 ? Math.round((double) paidAmountCent / paidOrders) : 0L;
            metrics.put("gmvCent", gmvCent); metrics.put("gmvYuan", MoneyCalc.centToYuan(gmvCent));
            metrics.put("paidAmountCent", paidAmountCent); metrics.put("paidAmountYuan", MoneyCalc.centToYuan(paidAmountCent));
            metrics.put("paidOrderCount", paidOrders);
            metrics.put("avgOrderValueCent", avgOrder); metrics.put("avgOrderValueYuan", MoneyCalc.centToYuan(avgOrder));
            metrics.put("orderTotalCount", totalOrders);
            metrics.put("canceledOrderCount", canceledOrders);
            metrics.put("cancelRate", ratio(canceledOrders, totalOrders));
            metrics.put("refundRate", ratio(refundAmountCent, paidAmountCent));
            metrics.put("refundAmountCent", refundAmountCent); metrics.put("refundAmountYuan", MoneyCalc.centToYuan(refundAmountCent));
            metrics.put("refundCount", refundCount);
            metrics.put("consultOrderCount", consultOrders);
            metrics.put("listeningOrderCount", listeningOrders);

            evalStats = metricsMapper.evaluationStats(spec.from, spec.to, bizType, serviceMode, channel);
            metrics.put("avgRating", round((dbl(evalStats, "avgRating")), 2));
            metrics.put("goodReviewRate", ratio(lng(evalStats, "goodCount"), lng(evalStats, "total")));
            metrics.put("reviewCount", lng(evalStats, "total"));

            // 订单看板（按业务类型 / 状态 / 服务方式）
            Map<String, Object> ob = new LinkedHashMap<>();
            ob.put("totalOrders", totalOrders); ob.put("gmvCent", gmvCent); ob.put("gmvYuan", MoneyCalc.centToYuan(gmvCent));
            ob.put("paidOrderCount", paidOrders); ob.put("paidAmountCent", paidAmountCent);
            ob.put("paidAmountYuan", MoneyCalc.centToYuan(paidAmountCent));
            ob.put("byType", dimRows(metricsMapper.ordersByType(spec.from, spec.to, bizType, serviceMode, channel), "TYPE"));
            ob.put("byStatus", dimRows(metricsMapper.ordersByStatus(spec.from, spec.to, bizType, serviceMode, channel), "STATUS"));
            ob.put("byServiceMode", dimRows(metricsMapper.ordersByServiceMode(spec.from, spec.to, bizType, serviceMode, channel), "MODE"));
            boards.put("orders", ob);
        } else {
            restricted.add("orders");
        }

        // ---- 倾听看板 + 平均首次响应（倾听派单接单耗时）----
        if (canOrder) {
            Map<String, Object> ls = metricsMapper.listeningDispatchStats(spec.from, spec.to, serviceMode);
            long ldTotal = lng(ls, "totalDispatches"), ldAccepted = lng(ls, "accepted"), ldTimeout = lng(ls, "failedTimeout");
            double acceptRate = ratio(ldAccepted, ldTotal);
            metrics.put("listeningDispatchCount", ldTotal);
            metrics.put("listeningAcceptRate", acceptRate);
            metrics.put("avgFirstResponseSeconds", round(dbl(ls, "avgAcceptSeconds"), 1));
            Map<String, Object> lb = new LinkedHashMap<>();
            lb.put("totalDispatches", ldTotal); lb.put("accepted", ldAccepted); lb.put("failedTimeout", ldTimeout);
            lb.put("canceled", lng(ls, "canceled")); lb.put("waiting", lng(ls, "waiting"));
            lb.put("successRate", acceptRate); lb.put("timeoutRate", ratio(ldTimeout, ldTotal));
            lb.put("avgAcceptSeconds", round(dbl(ls, "avgAcceptSeconds"), 1));
            boards.put("listening", lb);
        } else {
            restricted.add("listening");
        }

        // ---- 咨询师看板 ----
        if (canCounselor) {
            Map<String, Object> snap = metricsMapper.counselorSnapshot();
            Map<String, Object> cert = metricsMapper.counselorCertStats(spec.from, spec.to);
            long certApps = lng(cert, "certApps"), certApproved = lng(cert, "certApproved"),
                    certRejected = lng(cert, "certRejected"), certPending = lng(cert, "certPending");
            Double avgAccept = metricsMapper.avgDispatchAcceptSeconds(spec.from, spec.to);
            Map<String, Object> cEval = metricsMapper.evaluationStats(spec.from, spec.to, null, null, null);
            Map<String, Object> cb = new LinkedHashMap<>();
            cb.put("totalCounselors", lng(snap, "totalCounselors"));
            cb.put("certApps", certApps); cb.put("certApproved", certApproved);
            cb.put("certRejected", certRejected); cb.put("certPending", certPending);
            cb.put("certApprovalRate", ratio(certApproved, certApproved + certRejected));
            cb.put("avgRating", round(dbl(cEval, "avgRating"), 2));
            cb.put("avgResponseSeconds", round(avgAccept == null ? 0.0 : avgAccept, 1));
            if (canOrder) {
                cb.put("topCounselors", counselorRows(metricsMapper.topCounselors(spec.from, spec.to, bizType, serviceMode, channel)));
            } else {
                cb.put("restrictedParts", List.of("topCounselors"));
            }
            boards.put("counselors", cb);
        } else {
            restricted.add("counselors");
        }

        // ---- 评价与投诉看板（按权限裁剪子块）----
        if (canOrder || canTicket) {
            Map<String, Object> eb = new LinkedHashMap<>();
            List<String> boardRestricted = new ArrayList<>();
            if (canOrder) {
                Map<String, Object> ev = new LinkedHashMap<>();
                Map<String, Object> es = evalStats != null ? evalStats
                        : metricsMapper.evaluationStats(spec.from, spec.to, bizType, serviceMode, channel);
                long evalTotal = lng(es, "total"), evalGood = lng(es, "goodCount");
                ev.put("total", evalTotal);
                ev.put("avgRating", round(dbl(es, "avgRating"), 2));
                ev.put("goodCount", evalGood);
                ev.put("goodRate", ratio(evalGood, evalTotal));
                List<Map<String, Object>> dist = new ArrayList<>();
                Map<Integer, Long> distMap = new LinkedHashMap<>();
                for (int i = 1; i <= 5; i++) distMap.put(i, 0L);
                List<Map<String, Object>> rawDist = metricsMapper.evaluationDistribution(spec.from, spec.to, bizType, serviceMode, channel);
                if (rawDist != null) for (Map<String, Object> r : rawDist) {
                    long star = lng(r, r.containsKey("rating") ? "rating" : "RATING");
                    if (star >= 1 && star <= 5) distMap.put((int) star, lng(r, r.containsKey("cnt") ? "cnt" : "CNT"));
                }
                for (Map.Entry<Integer, Long> e : distMap.entrySet()) {
                    Map<String, Object> d = new LinkedHashMap<>();
                    d.put("rating", e.getKey()); d.put("count", e.getValue());
                    dist.add(d);
                }
                ev.put("distribution", dist);
                eb.put("evaluation", ev);
            } else {
                boardRestricted.add("evaluation");
            }
            if (canTicket) {
                Map<String, Object> cs = metricsMapper.complaintStats(spec.from, spec.to);
                long cTotal = lng(cs, "total"), cResolved = lng(cs, "resolvedCount");
                Map<String, Object> cp = new LinkedHashMap<>();
                cp.put("total", cTotal); cp.put("resolvedCount", cResolved);
                cp.put("openCount", lng(cs, "openCount"));
                cp.put("closedRate", ratio(cResolved, cTotal));
                List<Map<String, Object>> byType = new ArrayList<>();
                List<Map<String, Object>> rawTypes = metricsMapper.complaintsByType(spec.from, spec.to);
                if (rawTypes != null) for (Map<String, Object> r : rawTypes) {
                    String dim = str(r.get(r.containsKey("dim") ? "dim" : "DIM"));
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("type", dim);
                    item.put("label", dim == null ? "未分类" : TICKET_TYPE_LABELS.getOrDefault(dim, dim));
                    item.put("count", lng(r, r.containsKey("cnt") ? "cnt" : "CNT"));
                    byType.add(item);
                }
                cp.put("byType", byType);
                eb.put("complaint", cp);
                metrics.put("complaintCount", cTotal);
                if (canOrder) metrics.put("complaintRate", ratio(cTotal, totalOrders));
            } else {
                boardRestricted.add("complaint");
            }
            if (!boardRestricted.isEmpty()) eb.put("restrictedParts", boardRestricted);
            boards.put("evaluationsComplaints", eb);
        } else {
            restricted.add("evaluationsComplaints");
        }

        // ---- 财务看板（RECONCILIATION_READ）----
        if (can("RECONCILIATION_READ")) {
            Map<String, Object> fb = new LinkedHashMap<>();
            List<String> fRestricted = new ArrayList<>();
            if (canOrder) {
                long commission = metricsMapper.commissionCent(spec.from, spec.to, bizType, serviceMode, channel);
                fb.put("incomeCent", paidAmountCent); fb.put("incomeYuan", MoneyCalc.centToYuan(paidAmountCent));
                fb.put("commissionCent", commission); fb.put("commissionYuan", MoneyCalc.centToYuan(commission));
                fb.put("refundCent", refundAmountCent); fb.put("refundYuan", MoneyCalc.centToYuan(refundAmountCent));
            } else {
                fRestricted.add("income");
                fRestricted.add("commission");
                fRestricted.add("refund");
            }
            Map<String, Object> wd = metricsMapper.withdrawalStats(spec.from, spec.to);
            long wdPaid = lng(wd, "paidCent"), wdFailed = lng(wd, "failedCount");
            fb.put("withdrawalCent", wdPaid); fb.put("withdrawalYuan", MoneyCalc.centToYuan(wdPaid));
            Map<String, Object> rd = metricsMapper.reconDiffSummary(spec.fromDate, spec.toDate, channel);
            fb.put("reconDiffCount", lng(rd, "diffCount"));
            fb.put("reconDiffAmountCent", lng(rd, "diffAmountCent"));
            if (!fRestricted.isEmpty()) fb.put("restrictedParts", fRestricted);
            boards.put("finance", fb);
            if (canWithdrawal) {
                long finished = lng(wd, "paidCount") + wdFailed;
                metrics.put("withdrawalSuccessRate", ratio(lng(wd, "paidCount"), finished));
            }
        } else {
            restricted.add("finance");
        }
        if (canWithdrawal && !boards.containsKey("finance")) {
            // 无对账权限但有提现查看权限：仍给出提现成功率指标
            Map<String, Object> wd = metricsMapper.withdrawalStats(spec.from, spec.to);
            metrics.put("withdrawalSuccessRate", ratio(lng(wd, "paidCount"), lng(wd, "paidCount") + lng(wd, "failedCount")));
        }

        if (canUser) metrics.put("newUsers", mapper.countTodayNewUsers(spec.from, spec.to));
        if (canCounselor) {
            metrics.put("onlineCounselors", mapper.countOnlineCounselors());
            metrics.put("onlineListeners", mapper.countOnlineListeners());
        }

        out.put("range", rangeView);
        out.put("filters", filters);
        out.put("metrics", metrics);
        out.put("boards", boards);
        out.put("restrictedBoards", restricted);
        out.put("metricDefinitions", metricDefinitions());
    }

    private static Map<String, String> metricDefinitions() {
        Map<String, String> d = new LinkedHashMap<>();
        d.put("gmvCent", "统计区间内创建的服务订单（咨询/倾听）订单总额 total_amount_cent；可按业务类型/服务方式/支付渠道筛选");
        d.put("paidAmountCent", "统计区间内支付成功订单的实付金额合计（paid_at 落在区间，剔除待支付/已取消）");
        d.put("paidOrderCount", "统计区间内支付成功的服务订单数（paid_at 落在区间）");
        d.put("avgOrderValueCent", "客单价 = 支付成功金额 / 支付成功订单数（四舍五入到分）");
        d.put("cancelRate", "取消率 = 统计区间内创建且状态为 CANCELED 的订单数 / 创建订单总数");
        d.put("refundRate", "退款率 = 统计区间内 REFUNDED 退款金额 / 同期支付成功金额（金额口径）");
        d.put("consultOrderCount", "统计区间内创建的 CONSULT 类型订单数");
        d.put("listeningOrderCount", "统计区间内创建的 LISTENING 类型订单数");
        d.put("onlineCounselors", "当前在线且账号正常的咨询师数（快照）");
        d.put("onlineListeners", "当前在线且已通过实名+倾听师认证的倾听师数（快照）");
        d.put("listeningAcceptRate", "倾听接单成功率 = 统计区间内 ACCEPTED 派单数 / 倾听派单总数");
        d.put("avgFirstResponseSeconds", "平均首次响应时长 = 倾听派单从创建到接单的平均耗时（秒）");
        d.put("goodReviewRate", "好评率 = 评分 ≥4 星评价数 / 统计区间内评价总数");
        d.put("withdrawalSuccessRate", "提现成功率 = PAID 提现单数 / (PAID+REJECTED+FAILED) 已完结提现单数（按申请创建时间落在区间）");
        d.put("complaintRate", "投诉率 = 统计区间内投诉工单数 / 同期创建的服务订单总数");
        d.put("ratios", "所有比率取值 0..1（保留 4 位小数）；金额单位分，同时提供元字符串；统计区间为 Asia/Shanghai 左闭右开");
        d.put("channel", "渠道筛选为支付渠道 WECHAT/ALIPAY（service_order.pay_channel / reconciliation_batch.channel）；客户端渠道（App/小程序）当前未在数据模型采集，暂不可筛选");
        return d;
    }

    private static void putDim(List<Map<String, Object>> out, List<Map<String, Object>> raw, String kind) {
        if (raw == null) return;
        for (Map<String, Object> r : raw) out.add(dimRow(r, kind));
    }

    private static List<Map<String, Object>> dimRows(List<Map<String, Object>> raw, String kind) {
        List<Map<String, Object>> out = new ArrayList<>();
        putDim(out, raw, kind);
        return out;
    }

    private static Map<String, Object> dimRow(Map<String, Object> r, String kind) {
        String dim = str(r.containsKey("dim") ? r.get("dim") : r.get("DIM"));
        String label = switch (kind) {
            case "TYPE" -> dim == null ? "未知" : BIZ_LABELS.getOrDefault(dim, dim);
            case "STATUS" -> dim == null ? "未知" : ORDER_STATUS_LABELS.getOrDefault(dim, dim);
            default -> dim == null ? "未指定" : MODE_LABELS.getOrDefault(dim, dim);
        };
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("value", dim); m.put("label", label);
        m.put("count", lng(r, r.containsKey("cnt") ? "cnt" : "CNT"));
        m.put("amountCent", lng(r, r.containsKey("amountCent") ? "amountCent" : "AMOUNTCENT"));
        return m;
    }

    private static List<Map<String, Object>> counselorRows(List<Map<String, Object>> raw) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (raw == null) return out;
        for (Map<String, Object> r : raw) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("counselorId", lng(r, r.containsKey("counselorId") ? "counselorId" : "COUNSELORID"));
            m.put("counselorName", str(r.containsKey("counselorName") ? r.get("counselorName") : r.get("COUNSELORNAME")));
            m.put("orderCount", lng(r, r.containsKey("orderCount") ? "orderCount" : "ORDERCOUNT"));
            m.put("paidAmountCent", lng(r, r.containsKey("paidAmountCent") ? "paidAmountCent" : "PAIDAMOUNTCENT"));
            m.put("rating", str(r.containsKey("rating") ? r.get("rating") : r.get("RATING")));
            out.add(m);
        }
        return out;
    }

    private static String option(String raw, List<String> allowed, String error) {
        String v = up(raw);
        if (v == null || "ALL".equals(v)) return null;
        if (!allowed.contains(v)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, error);
        return v;
    }

    private static LocalDate parseDate(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try { return LocalDate.parse(raw.trim()); } catch (DateTimeParseException e) { return null; }
    }

    private static long lng(Map<String, Object> m, String key) {
        if (m == null) return 0L;
        Object v = m.get(key);
        if (v == null && !key.equals(key.toUpperCase(Locale.ROOT))) v = m.get(key.toUpperCase(Locale.ROOT));
        if (v == null) return 0L;
        if (v instanceof Number n) return n.longValue();
        try { return Long.parseLong(v.toString()); } catch (NumberFormatException e) { return 0L; }
    }

    private static double dbl(Map<String, Object> m, String key) {
        if (m == null) return 0.0;
        Object v = m.get(key);
        if (v == null && !key.equals(key.toUpperCase(Locale.ROOT))) v = m.get(key.toUpperCase(Locale.ROOT));
        if (v == null) return 0.0;
        if (v instanceof Number n) return n.doubleValue();
        try { return Double.parseDouble(v.toString()); } catch (NumberFormatException e) { return 0.0; }
    }

    private static String str(Object v) { return v == null ? null : String.valueOf(v); }

    private static double ratio(double num, double den) {
        if (den <= 0) return 0.0;
        return Math.round((num / den) * 10000d) / 10000d;
    }

    private static double round(double v, int digits) {
        double f = Math.pow(10, digits);
        return Math.round(v * f) / f;
    }

    private boolean can(String permission) { return admin.hasPermission(permission); }

    private void addRows(List<Map<String, Object>> out, String type, List<AdminTodoRow> rows, LocalDateTime now) {
        int slaHours = SLA_HOURS.get(type);
        for (AdminTodoRow r : rows) {
            LocalDateTime submitted = r.getSubmittedAt() == null ? now : r.getSubmittedAt();
            LocalDateTime deadline = r.getDeadlineAt() != null ? r.getDeadlineAt() : submitted.plusHours(slaHours);
            long totalSec = Math.max(1L, Duration.between(submitted, deadline).getSeconds());
            long remainingSec = Duration.between(now, deadline).getSeconds();
            String urgency = remainingSec <= 0 ? "OVERDUE"
                    : (remainingSec * 5 <= totalSec ? "URGENT" : "NORMAL");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("todoId", type + "-" + r.getId());
            m.put("type", type);
            m.put("typeLabel", TYPE_LABELS.get(type));
            m.put("targetType", TARGET_TYPES.get(type));
            m.put("targetId", r.getId());
            m.put("title", r.getTitle());
            m.put("submittedAt", iso(submitted));
            m.put("slaDeadline", iso(deadline));
            m.put("remainingSeconds", remainingSec);
            m.put("slaHours", slaHours);
            m.put("urgency", urgency);
            m.put("urgent", !"NORMAL".equals(urgency));
            m.put("overdue", "OVERDUE".equals(urgency));
            m.put("link", link(type, r.getId()));
            out.add(m);
        }
    }

    private String link(String type, Long id) {
        return switch (type) {
            case "CERT", "PROFILE", "PRODUCT" -> "/admin/reviews?type=" + type + "&id=" + id;
            case "CONTENT" -> "/admin/content?id=" + id;
            case "TICKET" -> "/admin/tickets/" + id;
            case "WITHDRAWAL" -> "/admin/withdrawals/" + id;
            case "REFUND" -> "/admin/refunds/" + id;
            case "DISPATCH" -> "/admin/dispatch-records?id=" + id;
            default -> "/admin";
        };
    }

    private static int urgencyRank(String u) {
        if ("OVERDUE".equals(u)) return 0;
        if ("URGENT".equals(u)) return 1;
        return 2;
    }

    private List<Map<String, Object>> entries(boolean canOrder, boolean canReview, boolean canTicket,
                                              boolean canWithdrawal, boolean canAccessApply, boolean canConfig) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (canOrder) list.add(entry("ORDER_QUERY", "订单查询", "/admin/orders"));
        if (canReview) list.add(entry("REVIEW_QUEUE", "审核队列", "/admin/reviews"));
        if (canTicket) list.add(entry("TICKET_CREATE", "工单处理", "/admin/tickets"));
        if (canWithdrawal) list.add(entry("WITHDRAWAL_REVIEW", "提现审核", "/admin/withdrawals"));
        if (canAccessApply) list.add(entry("ACCESS_APPLY", "会话调阅申请", "/admin/conversation-access/apply"));
        if (canConfig) list.add(entry("CONFIG_VIEW", "配置查看", "/admin/configs"));
        return list;
    }

    private static Map<String, Object> entry(String key, String label, String link) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("label", label);
        m.put("link", link);
        return m;
    }

    private String iso(LocalDateTime t) {
        return t == null ? null : t.atZone(SHANGHAI).toOffsetDateTime().format(ISO);
    }

    private static String up(String v) {
        if (v == null) return null;
        String s = v.trim();
        return s.isEmpty() ? null : s.toUpperCase(Locale.ROOT);
    }
}
