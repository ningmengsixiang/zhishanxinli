package com.ruoyi.zhishan.listen;

import com.ruoyi.zhishan.auth.AppUser;
import com.ruoyi.zhishan.auth.UserStore;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.enums.ListeningOrderStatus;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.statemachine.StateMachine;
import com.ruoyi.zhishan.common.statemachine.StateMachineRegistry;
import com.ruoyi.zhishan.common.statemachine.TransitionContext;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.mapper.ImMapper;
import com.ruoyi.zhishan.listen.mapper.ListenMapper;
import com.ruoyi.zhishan.order.NotificationRow;
import com.ruoyi.zhishan.order.OrderPaidHook;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.order.OrderService;
import com.ruoyi.zhishan.order.OrderSnapshotRow;
import com.ruoyi.zhishan.order.RefundOrderRow;
import com.ruoyi.zhishan.common.enums.RefundResponsibility;
import com.ruoyi.zhishan.order.RefundService;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.transaction.annotation.Transactional;

/**
 * 倾听订单与派单（TK-033 发起倾诉 / TK-034 接单与超时 / TK-035 结束与评价复用；API-LISTEN-03/04/05）。
 * 状态机：PENDING_PAY --PAY_SUCCESS--> PENDING_SERVE --ACCEPT_DISPATCH--> SERVING --SERVICE_END/TIME_EXHAUSTED--> PENDING_EVALUATE --EVALUATE--> COMPLETED；
 * 分支：PENDING_PAY --PAY_TIMEOUT/CANCEL--> CANCELED；PENDING_SERVE --DISPATCH_TIMEOUT--> CANCELED（0 元包）；
 *       PENDING_SERVE --REFUND_SUCCESS（派单超时自动全额退款）--> REFUNDED（付费包）；退款失败保持 CANCELED 并提示退款处理中。
 * 派单：仅 package.counselorId 对应的在线（ONLINE）倾听师；创建 / 支付成功即生成 WAITING 派单记录，timeout_at=now+dispatchTimeoutSeconds（默认 60s）；
 *      接单成功创建 ORDER 会话（SERVING、started_at=接单时间、base_duration_sec=duration_min×60），后续计时/加时/结束/评价复用 M4/M5。
 * 配置（DCF-010）：zhishan.listen.commission-rate-bp=2000、pay-timeout-minutes=15、dispatch-timeout-seconds=60。
 */
public class ListeningOrderService implements OrderPaidHook {
    public static final int PAGE_SIZE = 10;
    public static final String TYPE_LISTENING = OrderRow.TYPE_LISTENING;
    public static final String ORDER_NO_PREFIX = "LS";
    private static final Set<String> SERVICE_MODES = Set.of("TEXT", "VOICE", "VIDEO");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final ListenMapper listens;
    private final OrderMapper orders;
    private final ImMapper im;
    private final CounselorMapper counselors;
    private final RefundService refunds;
    private final UserStore users;
    private final Clock clock;
    private final int commissionRateBp;
    private final int payTimeoutMinutes;
    private final int dispatchTimeoutSeconds;

    public ListeningOrderService(ListenMapper listens, OrderMapper orders, ImMapper im, CounselorMapper counselors,
                                 RefundService refunds, UserStore users, Clock clock, int commissionRateBp,
                                 int payTimeoutMinutes, int dispatchTimeoutSeconds) {
        this.listens = listens;
        this.orders = orders;
        this.im = im;
        this.counselors = counselors;
        this.refunds = refunds;
        this.users = users;
        this.clock = clock;
        this.commissionRateBp = commissionRateBp;
        this.payTimeoutMinutes = payTimeoutMinutes;
        this.dispatchTimeoutSeconds = dispatchTimeoutSeconds;
    }

    // ------------------------------------------------------------------ API-LISTEN-03 发起倾诉

    @Transactional
    public Map<String, Object> createOrder(long userId, Map<String, Object> body, String idempotencyHeader) {
        if (body == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请求体不能为空");
        long packageId = parsePackageId(body.get("packageId"));
        String serviceMode = parseServiceMode(body.get("serviceMode"));

        ListeningPackageRow pkg = listens.findPackageById(packageId);
        if (pkg == null || !ListeningPackageRow.STATUS_ON_SALE.equals(pkg.getStatus())
                || pkg.durationMinValue() <= 0 || pkg.priceCentValue() < 0) {
            throw new ApiException(ErrorCode.ORDER_PRODUCT_UNAVAILABLE, "服务包已下架或不存在");
        }

        String idemKey = buildIdempotencyKey(userId, idempotencyHeader);
        if (idemKey != null) {
            OrderRow existed = orders.findByIdempotencyKey(idemKey);
            if (existed != null) return createView(existed);
        }

        CounselorRow listenCounselor = listens.findListeningCounselor(pkg.getCounselorId());
        if (listenCounselor == null) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "倾听师当前不在线，请稍后再试或选择其他倾听师");
        }
        if (!"ONLINE".equals(listenCounselor.getWorkStatus())) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "倾听师忙碌中，请稍后再试或选择其他倾听师");
        }

        LocalDateTime now = nowLocal();
        long price = pkg.priceCentValue();
        boolean free = price == 0;
        OrderRow order = new OrderRow();
        order.setType(TYPE_LISTENING);
        order.setUserId(userId);
        order.setCounselorId(pkg.getCounselorId());
        order.setPackageId(pkg.getId());
        order.setServiceMode(serviceMode);
        order.setQuantity("1");
        order.setUsedCount("0");
        order.setUnitPriceCent(price);
        order.setTotalAmountCent(price);
        order.setDiscountCent(0L);
        order.setPaidAmountCent(free ? 0L : price);
        order.setStatus(free ? "PENDING_SERVE" : "PENDING_PAY");
        order.setCommissionRateBp(commissionRateBp);
        order.setCounselorIncomeCent(0L);
        order.setPayExpireAt(free ? null : now.plusMinutes(payTimeoutMinutes));
        order.setRefundStatus("NONE");
        order.setIdempotencyKey(idemKey);
        order.setVersion(0);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        orders.insert(order);
        long orderId = order.getId();
        String orderNo = ORDER_NO_PREFIX + now.format(DAY) + String.format("%06d", orderId);
        order.setOrderNo(orderNo);
        orders.updateOrderNo(orderId, orderNo, now);

        OrderSnapshotRow snap = new OrderSnapshotRow();
        snap.setOrderId(orderId);
        snap.setProductId(null);
        snap.setProductName(pkg.getName());
        snap.setPriceCent(price);
        snap.setDurationMin(pkg.durationMinValue());
        snap.setServiceMode(serviceMode);
        snap.setCommissionRateBp(commissionRateBp);
        snap.setRefundRule(free ? "公益服务：接单超时自动取消" : "接单超时自动全额退款");
        snap.setSpecialRules(free ? "WELFARE" : "PAID");
        snap.setCreatedAt(now);
        orders.insertSnapshot(snap);

        orders.insertTransitionLog("LISTENING_ORDER", orderId, "NEW", order.getStatus(), userId, "USER",
                free ? "CREATE_FREE" : "CREATE_PAY", now);
        if (free) createDispatchAndNotify(order, now);
        return createView(order);
    }

    private Map<String, Object> createView(OrderRow order) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderId", order.getId());
        out.put("orderNo", order.getOrderNo());
        out.put("type", TYPE_LISTENING);
        out.put("status", order.getStatus());
        out.put("statusLabel", statusLabel(order.getStatus()));
        out.put("packageId", order.getPackageId());
        out.put("counselorId", order.getCounselorId());
        out.put("serviceMode", order.getServiceMode());
        out.put("serviceModeLabel", serviceModeLabel(order.getServiceMode()));
        out.put("priceCent", order.getUnitPriceCent());
        out.put("paidAmountCent", order.getPaidAmountCent());
        out.put("needPay", "PENDING_PAY".equals(order.getStatus()));
        out.put("payExpireAt", iso(order.getPayExpireAt()));
        out.put("conversationId", null);
        out.put("createdAt", iso(order.getCreatedAt()));
        DispatchRecordRow d = "PENDING_SERVE".equals(order.getStatus()) ? listens.findLatestDispatchByOrder(order.getId()) : null;
        out.put("dispatch", d == null ? null : dispatchBrief(d));
        return out;
    }

    // ------------------------------------------------------------------ 支付成功钩子（PaymentService 调用）

    @Override
    public void afterPaid(OrderRow paidOrder, LocalDateTime now) {
        OrderRow latest = orders.findById(paidOrder.getId());
        if (latest == null || !TYPE_LISTENING.equals(latest.getType()) || !"PENDING_SERVE".equals(latest.getStatus())) return;
        createDispatchAndNotify(latest, now);
    }

    private void createDispatchAndNotify(OrderRow order, LocalDateTime now) {
        DispatchRecordRow existing = listens.findLatestDispatchByOrder(order.getId());
        if (existing != null && (DispatchRecordRow.STATUS_WAITING.equals(existing.getStatus())
                || DispatchRecordRow.STATUS_ACCEPTED.equals(existing.getStatus()))) return;
        DispatchRecordRow d = new DispatchRecordRow();
        d.setOrderId(order.getId());
        d.setCounselorId(order.getCounselorId());
        d.setStatus(DispatchRecordRow.STATUS_WAITING);
        d.setTimeoutAt(now.plusSeconds(dispatchTimeoutSeconds));
        d.setCreatedAt(now);
        listens.insertDispatch(d);
        notifyCounselor(order.getCounselorId(), "LISTENING_DISPATCH", "收到新倾诉派单",
                "倾诉订单 " + order.getOrderNo() + " 等待接单，请在 " + dispatchTimeoutSeconds + " 秒内接单",
                order.getId(), now);
    }

    // ------------------------------------------------------------------ API-LISTEN-04 倾听师派单记录

    public Map<String, Object> dispatchRecords(long userId, String statusRaw, String cursorRaw) {
        CounselorRow counselor = counselors.findByUserId(userId);
        if (counselor == null) throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "当前账号不是倾听师");
        String status = normalizeDispatchStatus(statusRaw);
        int offset = parseCursor(cursorRaw, "d:");
        LocalDateTime now = nowLocal();
        long total = listens.countDispatchesByCounselor(counselor.getId(), status);
        List<DispatchRecordRow> rows = listens.listDispatchesByCounselor(counselor.getId(), status, offset, PAGE_SIZE);
        List<Map<String, Object>> items = new ArrayList<>();
        for (DispatchRecordRow d : rows) items.add(dispatchItemView(d, now));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("pageSize", PAGE_SIZE);
        out.put("nextCursor", offset + items.size() < total ? "d:" + (offset + items.size()) : null);
        out.put("status", status == null ? "ALL" : status);
        return out;
    }

    private Map<String, Object> dispatchBrief(DispatchRecordRow d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("dispatchId", d.getId());
        m.put("status", d.getStatus());
        m.put("statusLabel", DispatchRecordRow.statusLabel(d.getStatus()));
        m.put("timeoutAt", iso(d.getTimeoutAt()));
        m.put("createdAt", iso(d.getCreatedAt()));
        return m;
    }

    private Map<String, Object> dispatchItemView(DispatchRecordRow d, LocalDateTime now) {
        OrderRow o = orders.findById(d.getOrderId());
        OrderSnapshotRow snap = o == null ? null : orders.findSnapshot(o.getId());
        ListeningPackageRow pkg = o == null || o.getPackageId() == null ? null : listens.findPackageById(o.getPackageId());
        String pkgName = pkg != null ? pkg.getName() : snap == null ? null : snap.getProductName();
        AppUser u = o == null ? null : users.findById(o.getUserId()).orElse(null);
        boolean canAccept = DispatchRecordRow.STATUS_WAITING.equals(d.getStatus())
                && d.getTimeoutAt() != null && now.isBefore(d.getTimeoutAt())
                && o != null && "PENDING_SERVE".equals(o.getStatus());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("dispatchId", d.getId());
        m.put("orderId", d.getOrderId());
        m.put("orderNo", o == null ? null : o.getOrderNo());
        m.put("status", d.getStatus());
        m.put("statusLabel", DispatchRecordRow.statusLabel(d.getStatus()));
        m.put("timeoutAt", iso(d.getTimeoutAt()));
        m.put("acceptedAt", iso(d.getAcceptedAt()));
        m.put("failReason", d.getFailReason());
        m.put("createdAt", iso(d.getCreatedAt()));
        m.put("userId", o == null ? null : o.getUserId());
        m.put("userNickname", u == null ? "用户" : (u.nickname() == null || u.nickname().isBlank() ? "用户" : u.nickname()));
        m.put("userAvatar", u == null ? null : u.avatar());
        m.put("serviceMode", o == null ? null : o.getServiceMode());
        m.put("serviceModeLabel", o == null ? null : serviceModeLabel(o.getServiceMode()));
        m.put("packageId", o == null ? null : o.getPackageId());
        m.put("packageName", pkgName);
        m.put("priceCent", o == null ? null : o.getPaidAmountCent());
        m.put("durationMin", snap == null ? (pkg == null ? null : pkg.durationMinValue()) : snap.getDurationMin());
        m.put("orderStatus", o == null ? null : o.getStatus());
        m.put("orderStatusLabel", o == null ? null : statusLabel(o.getStatus()));
        m.put("canAccept", canAccept);
        return m;
    }

    // ------------------------------------------------------------------ API-LISTEN-05 接单

    @Transactional
    public Map<String, Object> accept(long userId, long dispatchId) {
        DispatchRecordRow d = listens.findDispatchById(dispatchId);
        if (d == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "派单记录不存在");
        CounselorRow counselor = counselors.findByUserId(userId);
        if (counselor == null || d.getCounselorId() == null || !d.getCounselorId().equals(counselor.getId())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权接单该派单");
        }
        LocalDateTime now = nowLocal();
        if (DispatchRecordRow.STATUS_WAITING.equals(d.getStatus()) && d.getTimeoutAt() != null
                && !now.isBefore(d.getTimeoutAt())) {
            failTimeout(d, now);
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "派单已超时失败");
        }
        if (DispatchRecordRow.STATUS_FAILED_TIMEOUT.equals(d.getStatus())) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "派单已超时失败");
        }
        if (DispatchRecordRow.STATUS_ACCEPTED.equals(d.getStatus())) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "该派单已接单");
        }
        if (DispatchRecordRow.STATUS_CANCELED.equals(d.getStatus())) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "该派单已取消");
        }
        if (!DispatchRecordRow.STATUS_WAITING.equals(d.getStatus())) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "派单当前不可接单");
        }
        OrderRow order = orders.findById(d.getOrderId());
        if (order == null || !TYPE_LISTENING.equals(order.getType())) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "订单当前不可接单");
        }
        if (!"PENDING_SERVE".equals(order.getStatus())) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "订单当前不可接单");
        }
        if (!StateMachineRegistry.listeningOrder().fire(ListeningOrderStatus.PENDING_SERVE,
                StateMachineRegistry.ListeningOrderEvent.ACCEPT_DISPATCH,
                TransitionContext.of("COUNSELOR:" + userId)).moved()) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "订单当前不可接单");
        }
        if (!StateMachineRegistry.dispatchRecord().fire(com.ruoyi.zhishan.common.enums.DispatchStatus.WAITING,
                StateMachineRegistry.DispatchEvent.ACCEPT, TransitionContext.of("COUNSELOR:" + userId)).moved()) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "派单当前不可接单");
        }
        if (listens.markDispatchAccepted(d.getId(), now) == 0) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "派单已被处理");
        }
        if (orders.markListeningServing(order.getId(), now) == 0) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "订单当前不可接单");
        }
        OrderSnapshotRow snap = orders.findSnapshot(order.getId());
        int durationMin = snap != null && snap.getDurationMin() != null ? snap.getDurationMin() : 25;
        int baseDurationSec = durationMin * 60;

        ImConversationRow conv = new ImConversationRow();
        conv.setType(ImConversationRow.TYPE_ORDER);
        conv.setOrderId(order.getId());
        conv.setUserId(order.getUserId());
        conv.setCounselorId(order.getCounselorId());
        conv.setStatus(ImConversationRow.STATUS_SERVING);
        conv.setReadOnly(false);
        conv.setStartedAt(now);
        conv.setBaseDurationSec(String.valueOf(baseDurationSec));
        conv.setExtraDurationSec("0");
        conv.setVersion(0);
        conv.setCreatedAt(now);
        conv.setUpdatedAt(now);
        im.insertServingOrderConversation(conv);

        orders.insertTransitionLog("LISTENING_ORDER", order.getId(), "PENDING_SERVE", "SERVING",
                userId, "COUNSELOR", "ACCEPT_DISPATCH", now);
        orders.insertTransitionLog("DISPATCH_RECORD", d.getId(), "WAITING", "ACCEPTED",
                userId, "COUNSELOR", "ACCEPT", now);
        notifyUser(order.getUserId(), "LISTENING_ACCEPTED", "倾听师已接单",
                "倾听师已接单，订单 " + order.getOrderNo() + " 开始服务，请进入会话", order.getId(), now);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dispatchId", d.getId());
        out.put("dispatchStatus", DispatchRecordRow.STATUS_ACCEPTED);
        out.put("dispatchStatusLabel", DispatchRecordRow.statusLabel(DispatchRecordRow.STATUS_ACCEPTED));
        out.put("orderId", order.getId());
        out.put("orderNo", order.getOrderNo());
        out.put("orderStatus", "SERVING");
        out.put("orderStatusLabel", statusLabel("SERVING"));
        out.put("conversationId", conv.getId());
        out.put("sessionId", conv.getId());
        out.put("startedAt", iso(now));
        out.put("baseDurationSec", baseDurationSec);
        out.put("durationMin", durationMin);
        out.put("serviceMode", order.getServiceMode());
        out.put("serviceModeLabel", serviceModeLabel(order.getServiceMode()));
        out.put("acceptedAt", iso(now));
        out.put("canEnterSession", true);
        return out;
    }

    // ------------------------------------------------------------------ 派单超时扫描（dispatchTimeoutJob）

    @Transactional
    public int scanDispatchTimeouts() {
        LocalDateTime now = nowLocal();
        List<Long> ids = listens.findWaitingTimeoutIds(now, 200);
        int count = 0;
        for (Long id : ids) {
            DispatchRecordRow d = listens.findDispatchById(id);
            if (d == null || !DispatchRecordRow.STATUS_WAITING.equals(d.getStatus())) continue;
            if (d.getTimeoutAt() != null && d.getTimeoutAt().isAfter(now)) continue;
            if (failTimeout(d, now)) count++;
        }
        return count;
    }

    /** 派单超时：派单 FAILED_TIMEOUT；0 元订单 CANCELED（引导重新发起）；付费订单自动全额退款成功 → REFUNDED，失败 → CANCELED 退款处理中。 */
    private boolean failTimeout(DispatchRecordRow d, LocalDateTime now) {
        if (listens.markDispatchTimeout(d.getId(), "TIMEOUT") == 0) return false;
        OrderRow order = orders.findById(d.getOrderId());
        if (order == null || !"PENDING_SERVE".equals(order.getStatus())) return true;
        long paid = order.getPaidAmountCent() == null ? 0L : order.getPaidAmountCent();
        if (paid > 0) {
            RefundOrderRow refund = refunds.fullRefund(order, RefundService.TYPE_FULL, RefundResponsibility.PLATFORM,
                    "DISPATCH_TIMEOUT", "超时未接单，自动全额退款", "refund:" + order.getId() + ":DISPATCH_TIMEOUT", now);
            boolean refunded = refund != null && RefundService.STATUS_REFUNDED.equals(refund.getStatus());
            if (refunded) {
                StateMachineRegistry.listeningOrder().fire(ListeningOrderStatus.PENDING_SERVE,
                        StateMachineRegistry.ListeningOrderEvent.REFUND_SUCCESS, TransitionContext.of("SYSTEM"));
                orders.markListeningRefunded(order.getId(), "DISPATCH_TIMEOUT", "超时未接单，已自动全额退款", now);
                orders.insertTransitionLog("LISTENING_ORDER", order.getId(), "PENDING_SERVE", "REFUNDED",
                        0L, "SYSTEM", "DISPATCH_TIMEOUT_REFUND", now);
                orders.insertTransitionLog("DISPATCH_RECORD", d.getId(), "WAITING", "FAILED_TIMEOUT",
                        0L, "SYSTEM", "DISPATCH_TIMEOUT", now);
                notifyUser(order.getUserId(), "LISTENING_DISPATCH_TIMEOUT", "接单超时，已自动退款",
                        "倾诉订单 " + order.getOrderNo() + " 超时未接单，已为您全额退款，请重新发起", order.getId(), now);
            } else {
                StateMachineRegistry.listeningOrder().fire(ListeningOrderStatus.PENDING_SERVE,
                        StateMachineRegistry.ListeningOrderEvent.DISPATCH_TIMEOUT, TransitionContext.of("SYSTEM"));
                orders.markCanceled(order.getId(), "PENDING_SERVE", "DISPATCH_TIMEOUT", "超时未接单，退款处理中", now);
                orders.insertTransitionLog("LISTENING_ORDER", order.getId(), "PENDING_SERVE", "CANCELED",
                        0L, "SYSTEM", "DISPATCH_TIMEOUT", now);
                orders.insertTransitionLog("DISPATCH_RECORD", d.getId(), "WAITING", "FAILED_TIMEOUT",
                        0L, "SYSTEM", "DISPATCH_TIMEOUT", now);
                notifyUser(order.getUserId(), "LISTENING_DISPATCH_TIMEOUT", "接单超时",
                        "倾诉订单 " + order.getOrderNo() + " 超时未接单，退款处理中，请稍后查看", order.getId(), now);
            }
        } else {
            StateMachineRegistry.listeningOrder().fire(ListeningOrderStatus.PENDING_SERVE,
                    StateMachineRegistry.ListeningOrderEvent.DISPATCH_TIMEOUT, TransitionContext.of("SYSTEM"));
            orders.markCanceled(order.getId(), "PENDING_SERVE", "DISPATCH_TIMEOUT", "超时未接单，自动取消", now);
            orders.insertTransitionLog("LISTENING_ORDER", order.getId(), "PENDING_SERVE", "CANCELED",
                    0L, "SYSTEM", "DISPATCH_TIMEOUT", now);
            orders.insertTransitionLog("DISPATCH_RECORD", d.getId(), "WAITING", "FAILED_TIMEOUT",
                    0L, "SYSTEM", "DISPATCH_TIMEOUT", now);
            notifyUser(order.getUserId(), "LISTENING_DISPATCH_TIMEOUT", "接单超时",
                    "倾诉订单 " + order.getOrderNo() + " 超时未接单，请重新发起", order.getId(), now);
        }
        return true;
    }

    // ------------------------------------------------------------------ 工具

    private void notifyCounselor(Long counselorId, String type, String title, String body, long orderId, LocalDateTime now) {
        if (counselorId == null) return;
        CounselorRow c = counselors.findById(counselorId);
        if (c == null || c.getUserId() == null) return;
        NotificationRow n = new NotificationRow();
        n.setUserId(c.getUserId());
        n.setUserType(NotificationRow.USER_TYPE_COUNSELOR);
        n.setType(type);
        n.setTitle(title);
        n.setBody(body);
        n.setRefType("LISTENING_ORDER");
        n.setRefId(orderId);
        n.setCreatedAt(now);
        orders.insertNotification(n);
    }

    private void notifyUser(Long userId, String type, String title, String body, long orderId, LocalDateTime now) {
        if (userId == null) return;
        NotificationRow n = new NotificationRow();
        n.setUserId(userId);
        n.setUserType(NotificationRow.USER_TYPE_USER);
        n.setType(type);
        n.setTitle(title);
        n.setBody(body);
        n.setRefType("LISTENING_ORDER");
        n.setRefId(orderId);
        n.setCreatedAt(now);
        orders.insertNotification(n);
    }

    private LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
    }

    private static String iso(LocalDateTime t) {
        return t == null ? null : t.atZone(SHANGHAI).format(ISO);
    }

    private static long parsePackageId(Object raw) {
        if (raw instanceof Number n && n.doubleValue() == Math.floor(n.doubleValue())) return n.longValue();
        if (raw instanceof String s && s.trim().matches("\\d+")) {
            try {
                return Long.parseLong(s.trim());
            } catch (NumberFormatException ignored) {
                // fallthrough
            }
        }
        throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请选择倾诉服务包");
    }

    private static String parseServiceMode(Object raw) {
        if (!(raw instanceof String s) || s.isBlank()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请选择倾诉方式");
        }
        String m = s.trim().toUpperCase(Locale.ROOT);
        if (!SERVICE_MODES.contains(m)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "倾诉方式仅支持 TEXT / VOICE / VIDEO");
        }
        return m;
    }

    private static String buildIdempotencyKey(long userId, String header) {
        if (header == null || header.isBlank()) return null;
        String key = "listen:" + userId + ":" + header.trim();
        if (key.length() > 128) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "Idempotency-Key 过长");
        return key;
    }

    private static String normalizeDispatchStatus(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim();
        String up = s.toUpperCase(Locale.ROOT);
        if ("ALL".equals(up) || "全部".equals(s)) return null;
        return switch (s) {
            case "等待接单" -> DispatchRecordRow.STATUS_WAITING;
            case "接单成功" -> DispatchRecordRow.STATUS_ACCEPTED;
            case "接单失败", "接单失败：超时接单", "超时接单" -> DispatchRecordRow.STATUS_FAILED_TIMEOUT;
            case "已取消" -> DispatchRecordRow.STATUS_CANCELED;
            default -> {
                if ("WAITING".equals(up) || "ACCEPTED".equals(up) || "FAILED_TIMEOUT".equals(up) || "CANCELED".equals(up)) {
                    yield up;
                }
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID,
                        "status 仅支持 WAITING / ACCEPTED / FAILED_TIMEOUT / CANCELED");
            }
        };
    }

    private static int parseCursor(String raw, String prefix) {
        if (raw == null || raw.isBlank()) return 0;
        String c = raw.trim();
        if (!c.startsWith(prefix)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        try {
            int v = Integer.parseInt(c.substring(prefix.length()));
            if (v < 0) throw new NumberFormatException();
            return v;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        }
    }

    public static String serviceModeLabel(String mode) {
        if (mode == null) return null;
        return switch (mode) {
            case "TEXT" -> "图文";
            case "VOICE" -> "语音";
            case "VIDEO" -> "视频";
            default -> mode;
        };
    }

    public static String statusLabel(String status) {
        if (status == null) return null;
        return switch (status) {
            case "PENDING_PAY" -> "待付款";
            case "PENDING_SERVE" -> "待服务";
            case "SERVING" -> "服务中";
            case "PENDING_EVALUATE" -> "待评价";
            case "COMPLETED" -> "已完成";
            case "CANCELED" -> "已取消";
            case "REFUNDED" -> "已退款";
            default -> status;
        };
    }
}