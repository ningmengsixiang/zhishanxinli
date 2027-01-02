package com.ruoyi.zhishan.order;

import com.ruoyi.zhishan.auth.AppUser;
import com.ruoyi.zhishan.auth.UserStore;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.enums.ConsultOrderStatus;
import com.ruoyi.zhishan.common.enums.ConsultSubStatus;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.order.mapper.RefundMapper;
import com.ruoyi.zhishan.presale.ConversationRow;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 订单查询服务（TK-021；API-ORDER-03 列表 / API-ORDER-04 详情；TC-093 / TC-094）。
 * 用户视角：role 缺省或 USER；咨询师视角：role=COUNSELOR（按当前账号解析 counselorId）。
 * 列表 tab：ALL / PENDING_PAY / PENDING_CONFIRM / PENDING_CONSULT（支持 subTab=待预约/待确认/待服务）/ PENDING_EVALUATE / COMPLETED / CANCELED / REFUNDED；
 * 游标分页 PAGE_SIZE=10，cursor 形如 o:<offset>。详情含五步进度、预约、会话入口、取消策略、退款与可执行动作。
 */
public class OrderQueryService {
    public static final int PAGE_SIZE = 10;
    private static final int MAX_SCAN = 500;
    private static final String[] TAB_KEYS = {"ALL", "PENDING_PAY", "PENDING_CONFIRM", "PENDING_CONSULT",
            "PENDING_EVALUATE", "COMPLETED", "CANCELED", "REFUNDED"};
    private static final String[] SUB_KEYS = {"PENDING_APPOINTMENT", "PENDING_CONFIRM", "PENDING_SERVE"};
    private static final List<String[]> PROGRESS_STEPS = List.of(
            new String[]{"PENDING_PAY", "待付款"},
            new String[]{"PENDING_CONFIRM", "待确认"},
            new String[]{"PENDING_CONSULT", "待咨询"},
            new String[]{"PENDING_EVALUATE", "待评价"},
            new String[]{"COMPLETED", "已完成"});
    private static final String[] LISTENING_TAB_KEYS = {"ALL", "PENDING_PAY", "PENDING_SERVE", "SERVING",
            "PENDING_EVALUATE", "COMPLETED", "REFUNDED"};
    private static final List<String[]> LISTENING_PROGRESS_STEPS = List.of(
            new String[]{"PENDING_PAY", "待付款"},
            new String[]{"PENDING_SERVE", "待服务"},
            new String[]{"SERVING", "服务中"},
            new String[]{"PENDING_EVALUATE", "待评价"},
            new String[]{"COMPLETED", "已完成"});

    private final OrderMapper orders;
    private final RefundMapper refunds;
    private final CounselorMapper counselors;
    private final UserStore users;
    private final OrderService orderService;
    private final Clock clock;

    public OrderQueryService(OrderMapper orders, RefundMapper refunds, CounselorMapper counselors, UserStore users,
                             OrderService orderService, Clock clock) {
        this.orders = orders;
        this.refunds = refunds;
        this.counselors = counselors;
        this.users = users;
        this.orderService = orderService;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ 列表（API-ORDER-03 / TC-093）

    public Map<String, Object> list(long userId, String role, String type, String tab, String subTab, String cursor) {
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), OrderService.SHANGHAI);
        boolean asCounselor = "COUNSELOR".equalsIgnoreCase(role == null ? "" : role.trim());
        String typeFilter = type == null || type.isBlank() ? OrderRow.TYPE_CONSULT : type.trim().toUpperCase(Locale.ROOT);

        Map<String, Object> out = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String k : TAB_KEYS) counts.put(k, 0);
        Map<String, Integer> subCounts = new LinkedHashMap<>();
        for (String k : SUB_KEYS) subCounts.put(k, 0);

        if (OrderRow.TYPE_LISTENING.equals(typeFilter)) {
            return listListening(userId, role, tab, cursor);
        }
        if (!OrderRow.TYPE_CONSULT.equals(typeFilter)) {
            // 测评订单（后续里程碑）当前无数据：返回空列表而非报错
            out.put("items", List.of());
            out.put("total", 0);
            out.put("nextCursor", null);
            out.put("tab", resolveTab(tab) == null ? "ALL" : resolveTab(tab));
            out.put("subTab", null);
            out.put("role", asCounselor ? "COUNSELOR" : "USER");
            out.put("counts", counts);
            out.put("subCounts", subCounts);
            return out;
        }

        List<OrderRow> all;
        if (asCounselor) {
            CounselorRow c = counselors.findByUserId(userId);
            if (c == null) throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "当前账号不是咨询师");
            all = orders.listByCounselor(c.getId(), null, MAX_SCAN);
        } else {
            all = orders.listByUser(userId, null, MAX_SCAN);
        }

        String status = resolveTab(tab);
        String subFilter = resolveSubTab(subTab);
        int offset = parseCursor(cursor);

        List<Row> rows = new ArrayList<>();
        for (OrderRow o : all) {
            List<OrderAppointmentRow> appts = orders.listAppointments(o.getId());
            String sub = OrderService.deriveSubStatus(o, appts);
            // 二级 tab「待确认」：咨询师视角还包含已支付待咨询师确认（PENDING_CONFIRM）的订单（TC-093）
            String subKey = sub != null ? sub
                    : (ConsultOrderStatus.PENDING_CONFIRM.name().equals(o.getStatus()) ? ConsultSubStatus.PENDING_CONFIRM.name() : null);
            counts.merge("ALL", 1, Integer::sum);
            if (counts.containsKey(o.getStatus())) counts.merge(o.getStatus(), 1, Integer::sum);
            if (subKey != null && subCounts.containsKey(subKey)) {
                subCounts.merge(subKey, 1, Integer::sum);
            }
            if (status != null && !status.equals(o.getStatus())) continue;
            if (subFilter != null && !subFilter.equals(subKey)) continue;
            rows.add(new Row(o, appts, subKey, itemView(o, appts, sub, asCounselor, now)));
        }

        int from = Math.min(offset, rows.size());
        int to = Math.min(offset + PAGE_SIZE, rows.size());
        List<Map<String, Object>> items = new ArrayList<>();
        for (Row r : rows.subList(from, to)) items.add(r.view());
        String nextCursor = to < rows.size() ? "o:" + to : null;

        out.put("items", items);
        out.put("total", rows.size());
        out.put("nextCursor", nextCursor);
        out.put("tab", status == null ? "ALL" : status);
        out.put("subTab", subFilter);
        out.put("role", asCounselor ? "COUNSELOR" : "USER");
        out.put("counts", counts);
        out.put("subCounts", subCounts);
        return out;
    }

    private record Row(OrderRow order, List<OrderAppointmentRow> appts, String sub, Map<String, Object> view) {}

    private Map<String, Object> itemView(OrderRow o, List<OrderAppointmentRow> appts, String sub, boolean asCounselor,
                                         LocalDateTime now) {
        OrderSnapshotRow snap = orders.findSnapshot(o.getId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orderId", o.getId());
        m.put("orderNo", o.getOrderNo());
        m.put("type", o.getType());
        m.put("status", o.getStatus());
        m.put("statusLabel", OrderService.statusLabel(o.getStatus()));
        m.put("subStatus", sub);
        m.put("subStatusLabel", OrderService.subStatusLabel(sub));
        m.put("serviceMode", o.getServiceMode());
        m.put("serviceModeLabel", OrderService.serviceModeLabel(o.getServiceMode()));
        m.put("productId", o.getProductId());
        m.put("packageId", o.getPackageId());
        m.put("productTitle", snap == null ? null : snap.getProductName());
        m.put("durationMin", snap == null ? null : snap.getDurationMin());
        m.put("counselorId", o.getCounselorId());
        m.put("counselorName", counselorName(o.getCounselorId()));
        m.put("userId", o.getUserId());
        m.put("userNickname", userNickname(o.getUserId()));
        m.put("quantity", o.quantityInt());
        m.put("usedCount", o.usedCountInt());
        m.put("unitPriceCent", o.unitPriceCent());
        m.put("totalAmountCent", o.totalAmountCent());
        m.put("discountCent", o.discountCent());
        m.put("paidAmountCent", o.paidAmountCent());
        OrderAppointmentRow next = nextAppointment(appts);
        m.put("appointment", next == null ? null : OrderService.appointmentView(next));
        m.put("appointmentAt", next == null ? null : OrderService.iso(next.getStartAt()));
        m.put("payExpireAt", OrderService.iso(o.getPayExpireAt()));
        m.put("refundStatus", o.getRefundStatus());
        m.put("cancelReasonCode", o.getCancelReasonCode());
        m.put("createdAt", OrderService.iso(o.getCreatedAt()));
        m.put("updatedAt", OrderService.iso(o.getUpdatedAt()));
        // 列表级动作（详情返回完整 permissions + cancelPolicy）
        m.put("canPay", !asCounselor && ConsultOrderStatus.PENDING_PAY.name().equals(o.getStatus())
                && (o.getPayExpireAt() == null || o.getPayExpireAt().isAfter(now)));
        m.put("canConfirm", asCounselor && ConsultOrderStatus.PENDING_CONFIRM.name().equals(o.getStatus()));
        m.put("canReject", asCounselor && ConsultOrderStatus.PENDING_CONFIRM.name().equals(o.getStatus()));
        return m;
    }

    /** 倾听订单列表（PRD 4.4：全部 / 待付款 / 待服务 / 服务中 / 待评价 / 已完成 / 已退款）。 */
    private Map<String, Object> listListening(long userId, String role, String tab, String cursor) {
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), OrderService.SHANGHAI);
        boolean asCounselor = "COUNSELOR".equalsIgnoreCase(role == null ? "" : role.trim());
        String status = resolveListeningTab(tab);
        int offset = parseCursor(cursor);

        List<OrderRow> all;
        if (asCounselor) {
            CounselorRow c = counselors.findByUserId(userId);
            if (c == null) throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "当前账号不是咨询师");
            all = orders.listListeningByCounselor(c.getId(), MAX_SCAN);
        } else {
            all = orders.listListeningByUser(userId, MAX_SCAN);
        }

        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String k : LISTENING_TAB_KEYS) counts.put(k, 0);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (OrderRow o : all) {
            if (counts.containsKey(o.getStatus())) counts.merge(o.getStatus(), 1, Integer::sum);
            counts.merge("ALL", 1, Integer::sum);
            if (status != null && !status.equals(o.getStatus())) continue;
            rows.add(itemView(o, List.of(), null, asCounselor, now));
        }
        int from = Math.min(offset, rows.size());
        int to = Math.min(offset + PAGE_SIZE, rows.size());
        List<Map<String, Object>> items = new ArrayList<>(rows.subList(from, to));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", rows.size());
        out.put("nextCursor", to < rows.size() ? "o:" + to : null);
        out.put("tab", status == null ? "ALL" : status);
        out.put("subTab", null);
        out.put("role", asCounselor ? "COUNSELOR" : "USER");
        out.put("counts", counts);
        out.put("subCounts", new LinkedHashMap<String, Integer>());
        return out;
    }

    // ------------------------------------------------------------------ 详情（API-ORDER-04 / TC-094）

    public Map<String, Object> detail(long userId, long orderId) {
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), OrderService.SHANGHAI);
        OrderRow order = orders.findById(orderId);
        if (order == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单不存在");
        boolean asUser = Objects.equals(order.getUserId(), userId);
        boolean asCounselor = false;
        if (!asUser) {
            CounselorRow c = order.getCounselorId() == null ? null : counselors.findById(order.getCounselorId());
            if (c != null && Objects.equals(c.getUserId(), userId)) {
                asCounselor = true;
            } else {
                throw ApiException.hiddenNotFound();
            }
        }

        OrderSnapshotRow snap = orders.findSnapshot(orderId);
        List<OrderAppointmentRow> appts = orders.listAppointments(orderId);
        String sub = OrderService.deriveSubStatus(order, appts);
        ConversationRow conv = orders.findOrderConversation(orderId);
        OrderService.CancelPolicy policy = OrderRow.TYPE_LISTENING.equals(order.getType())
                ? listeningCancelPolicy(order) : orderService.cancelPolicy(order, appts, now);
        long activeAppts = appts.stream().filter(a -> !"CANCELED".equals(a.getStatus()) && !"DONE".equals(a.getStatus())).count();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orderId", order.getId());
        m.put("orderNo", order.getOrderNo());
        m.put("type", order.getType());
        m.put("viewerRole", asCounselor ? "COUNSELOR" : "USER");
        m.put("status", order.getStatus());
        m.put("statusLabel", OrderService.statusLabel(order.getStatus()));
        m.put("subStatus", sub);
        m.put("subStatusLabel", OrderService.subStatusLabel(sub));
        m.put("userId", order.getUserId());
        m.put("userNickname", userNickname(order.getUserId()));
        m.put("userProfile", userProfile(order.getUserId()));
        m.put("counselorId", order.getCounselorId());
        m.put("counselorName", counselorName(order.getCounselorId()));
        m.put("productId", order.getProductId());
        m.put("productTitle", snap == null ? null : snap.getProductName());
        m.put("serviceMode", order.getServiceMode());
        m.put("serviceModeLabel", OrderService.serviceModeLabel(order.getServiceMode()));
        m.put("quantity", order.quantityInt());
        m.put("usedCount", order.usedCountInt());
        m.put("unitPriceCent", order.unitPriceCent());
        m.put("totalAmountCent", order.totalAmountCent());
        m.put("discountCent", order.discountCent());
        m.put("paidAmountCent", order.paidAmountCent());
        m.put("commissionRateBp", order.commissionRateBp());
        m.put("counselorIncomeCent", order.getCounselorIncomeCent() == null ? 0L : order.getCounselorIncomeCent());
        m.put("payChannel", order.getPayChannel());
        m.put("payExpireAt", OrderService.iso(order.getPayExpireAt()));
        m.put("paidAt", OrderService.iso(order.getPaidAt()));
        m.put("confirmedAt", OrderService.iso(order.getConfirmedAt()));
        m.put("completedAt", OrderService.iso(order.getCompletedAt()));
        m.put("contactName", order.getContactName());
        m.put("questionDesc", order.getQuestionDesc());
        m.put("cancelReason", order.getCancelReason());
        m.put("cancelReasonCode", order.getCancelReasonCode());
        m.put("refundStatus", order.getRefundStatus());
        m.put("createdAt", OrderService.iso(order.getCreatedAt()));
        m.put("updatedAt", OrderService.iso(order.getUpdatedAt()));

        Map<String, Object> snapView = null;
        if (snap != null) {
            snapView = new LinkedHashMap<>();
            snapView.put("productId", snap.getProductId());
            snapView.put("productName", snap.getProductName());
            snapView.put("priceCent", snap.getPriceCent());
            snapView.put("durationMin", snap.getDurationMin());
            snapView.put("modes", snap.getModes());
            snapView.put("serviceMode", snap.getServiceMode());
            snapView.put("commissionRateBp", snap.getCommissionRateBp());
            snapView.put("refundRule", snap.getRefundRule());
            snapView.put("specialRules", snap.getSpecialRules());
            snapView.put("appointmentJson", snap.getAppointmentJson());
            snapView.put("sha256", snap.getSha256());
        }
        m.put("snapshot", snapView);

        List<Map<String, Object>> apptViews = new ArrayList<>();
        for (OrderAppointmentRow a : appts) apptViews.add(OrderService.appointmentView(a));
        m.put("appointments", apptViews);
        OrderAppointmentRow next = nextAppointment(appts);
        m.put("appointment", next == null ? null : OrderService.appointmentView(next));

        if (conv == null) {
            m.put("conversation", null);
        } else {
            Map<String, Object> cv = new LinkedHashMap<>();
            cv.put("conversationId", conv.getId());
            cv.put("type", conv.getType());
            cv.put("status", conv.getStatus());
            cv.put("readOnly", Boolean.TRUE.equals(conv.getReadOnly()));
            cv.put("startedAt", OrderService.iso(conv.getStartedAt()));
            cv.put("endedAt", OrderService.iso(conv.getEndedAt()));
            m.put("conversation", cv);
        }

        // 五步进度条：待付款 → 待确认 → 待咨询 → 待评价 → 已完成（当前步高亮）
        String currentStep = ConsultOrderStatus.CANCELED.name().equals(order.getStatus())
                || ConsultOrderStatus.REFUNDED.name().equals(order.getStatus()) ? order.getStatus() : order.getStatus();
        List<Map<String, Object>> steps = new ArrayList<>();
        List<String[]> stepDefs = OrderRow.TYPE_LISTENING.equals(order.getType()) ? LISTENING_PROGRESS_STEPS : PROGRESS_STEPS;
        for (String[] s : stepDefs) {
            Map<String, Object> step = new LinkedHashMap<>();
            step.put("key", s[0]);
            step.put("label", s[1]);
            step.put("current", s[0].equals(currentStep));
            steps.add(step);
        }
        Map<String, Object> progress = new LinkedHashMap<>();
        progress.put("steps", steps);
        progress.put("currentStep", currentStep);
        progress.put("currentStepLabel", OrderService.statusLabel(currentStep));
        m.put("progress", progress);

        m.put("cancelPolicy", policy.toMap());

        List<Map<String, Object>> refundViews = new ArrayList<>();
        for (RefundOrderRow r : refunds.listByOrder(orderId)) refundViews.add(RefundService.view(r));
        m.put("refunds", refundViews);

        boolean convOpen = conv != null && !Boolean.TRUE.equals(conv.getReadOnly())
                && ("PENDING".equals(conv.getStatus()) || "SERVING".equals(conv.getStatus()));
        boolean canPay = !asCounselor && asUser && ConsultOrderStatus.PENDING_PAY.name().equals(order.getStatus())
                && (order.getPayExpireAt() == null || order.getPayExpireAt().isAfter(now));
        boolean canConfirm = asCounselor && ConsultOrderStatus.PENDING_CONFIRM.name().equals(order.getStatus());
        boolean canReject = canConfirm;
        boolean canCancel = asUser && (ConsultOrderStatus.PENDING_PAY.name().equals(order.getStatus())
                || (ConsultOrderStatus.PENDING_CONSULT.name().equals(order.getStatus()) && policy.selfCancelAllowed()));
        boolean canAddAppointment = asUser && ConsultOrderStatus.PENDING_CONSULT.name().equals(order.getStatus())
                && activeAppts < order.quantityInt();
        Map<String, Object> permissions = new LinkedHashMap<>();
        permissions.put("canPay", canPay);
        permissions.put("canConfirm", canConfirm);
        permissions.put("canReject", canReject);
        permissions.put("canCancel", canCancel);
        permissions.put("canAddAppointment", canAddAppointment);
        permissions.put("canEnterSession", convOpen);
        m.put("permissions", permissions);
        return m;
    }

    // ------------------------------------------------------------------ 工具

    private static OrderService.CancelPolicy listeningCancelPolicy(OrderRow order) {
        String status = order.getStatus();
        if ("PENDING_PAY".equals(status)) {
            return new OrderService.CancelPolicy(24, true, "待付款订单可直接取消");
        }
        if ("PENDING_SERVE".equals(status)) {
            return new OrderService.CancelPolicy(24, false, "等待倾听师接单中，暂不支持自助取消");
        }
        return new OrderService.CancelPolicy(24, false, "当前订单状态不可取消");
    }

    static String resolveListeningTab(String tab) {
        if (tab == null || tab.isBlank()) return null;
        String raw = tab.trim();
        String t = raw.toUpperCase(Locale.ROOT);
        if ("ALL".equals(t) || "全部".equals(raw)) return null;
        return switch (raw) {
            case "待付款", "待支付" -> "PENDING_PAY";
            case "待服务" -> "PENDING_SERVE";
            case "服务中" -> "SERVING";
            case "待评价" -> "PENDING_EVALUATE";
            case "已完成" -> "COMPLETED";
            case "已退款" -> "REFUNDED";
            case "已取消" -> "CANCELED";
            default -> switch (t) {
                case "PENDING_PAY", "PENDING_SERVE", "SERVING", "PENDING_EVALUATE", "COMPLETED", "REFUNDED", "CANCELED" -> t;
                default -> throw new ApiException(ErrorCode.COMMON_PARAM_INVALID,
                        "tab 仅支持 ALL / PENDING_PAY / PENDING_SERVE / SERVING / PENDING_EVALUATE / COMPLETED / REFUNDED");
            };
        };
    }

    private Map<String, Object> userProfile(Long userId) {
        Map<String, Object> p = new LinkedHashMap<>();
        AppUser u = userId == null ? null : users.findById(userId).orElse(null);
        p.put("avatar", u == null ? null : u.avatar());
        p.put("gender", u == null ? null : u.gender());
        p.put("ageRange", u == null ? null : u.ageRange());
        p.put("city", u == null ? null : u.city());
        return p;
    }

    private String userNickname(Long userId) {
        if (userId == null) return null;
        Optional<AppUser> u = users.findById(userId);
        return u.map(AppUser::nickname).orElse(null);
    }

    private String counselorName(Long counselorId) {
        if (counselorId == null) return null;
        CounselorRow c = counselors.findById(counselorId);
        return c == null ? null : c.getName();
    }

    private static OrderAppointmentRow nextAppointment(List<OrderAppointmentRow> appts) {
        if (appts == null) return null;
        OrderAppointmentRow found = null;
        for (OrderAppointmentRow a : appts) {
            if ("CANCELED".equals(a.getStatus()) || "DONE".equals(a.getStatus())) continue;
            if (found == null || (a.getStartAt() != null && (found.getStartAt() == null || a.getStartAt().isBefore(found.getStartAt())))) {
                found = a;
            }
        }
        return found;
    }

    static String resolveTab(String tab) {
        if (tab == null || tab.isBlank()) return null;
        String raw = tab.trim();
        String t = raw.toUpperCase(Locale.ROOT);
        if ("ALL".equals(t) || "全部".equals(raw)) return null;
        return switch (raw) {
            case "待付款", "待支付" -> ConsultOrderStatus.PENDING_PAY.name();
            case "待确认" -> ConsultOrderStatus.PENDING_CONFIRM.name();
            case "待咨询" -> ConsultOrderStatus.PENDING_CONSULT.name();
            case "待评价" -> ConsultOrderStatus.PENDING_EVALUATE.name();
            case "已完成" -> ConsultOrderStatus.COMPLETED.name();
            case "已取消" -> ConsultOrderStatus.CANCELED.name();
            case "已退款" -> ConsultOrderStatus.REFUNDED.name();
            default -> switch (t) {
                case "PENDING_PAY", "PENDING_CONFIRM", "PENDING_CONSULT", "PENDING_EVALUATE",
                        "COMPLETED", "CANCELED", "REFUNDED" -> t;
                default -> throw new ApiException(ErrorCode.COMMON_PARAM_INVALID,
                        "tab 仅支持 ALL / PENDING_PAY / PENDING_CONFIRM / PENDING_CONSULT / PENDING_EVALUATE / COMPLETED / CANCELED / REFUNDED");
            };
        };
    }

    static String resolveSubTab(String subTab) {
        if (subTab == null || subTab.isBlank()) return null;
        String raw = subTab.trim();
        String t = raw.toUpperCase(Locale.ROOT);
        return switch (raw) {
            case "待预约" -> ConsultSubStatus.PENDING_APPOINTMENT.name();
            case "待确认" -> ConsultSubStatus.PENDING_CONFIRM.name();
            case "待服务" -> ConsultSubStatus.PENDING_SERVE.name();
            default -> switch (t) {
                case "PENDING_APPOINTMENT", "PENDING_CONFIRM", "PENDING_SERVE" -> t;
                default -> throw new ApiException(ErrorCode.COMMON_PARAM_INVALID,
                        "subTab 仅支持 PENDING_APPOINTMENT / PENDING_CONFIRM / PENDING_SERVE");
            };
        };
    }

    static int parseCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) return 0;
        String c = cursor.trim();
        if (!c.startsWith("o:")) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        try {
            int v = Integer.parseInt(c.substring(2));
            if (v < 0) throw new NumberFormatException("negative");
            return v;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        }
    }
}