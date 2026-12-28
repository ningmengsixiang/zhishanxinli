package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.admin.mapper.AdminDashboardMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.money.MoneyCalc;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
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
    private final Clock clock;

    public AdminDashboardService(AdminService admin, AdminDashboardMapper mapper, Clock clock) {
        this.admin = admin;
        this.mapper = mapper;
        this.clock = clock;
    }

    public Map<String, Object> dashboard(String typeRaw, String urgencyRaw) {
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
        return out;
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
