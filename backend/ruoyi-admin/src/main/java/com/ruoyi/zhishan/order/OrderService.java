package com.ruoyi.zhishan.order;

import com.ruoyi.zhishan.notify.NotifyEventPublisher;
import com.ruoyi.zhishan.catalog.CatalogRow;
import com.ruoyi.zhishan.catalog.ProductRow;
import com.ruoyi.zhishan.catalog.mapper.CatalogMapper;
import com.ruoyi.zhishan.catalog.mapper.ProductMapper;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.enums.ConsultOrderStatus;
import com.ruoyi.zhishan.common.enums.ConsultSubStatus;
import com.ruoyi.zhishan.common.enums.RefundResponsibility;
import com.ruoyi.zhishan.common.enums.ServiceMode;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.statemachine.StateMachine;
import com.ruoyi.zhishan.common.statemachine.StateMachineRegistry;
import com.ruoyi.zhishan.common.statemachine.TransitionContext;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.presale.ConversationRow;
import com.ruoyi.zhishan.schedule.ScheduleService;
import com.ruoyi.zhishan.schedule.ScheduleSlotRow;
import com.ruoyi.zhishan.schedule.SpecialRuleRow;
import com.ruoyi.zhishan.schedule.mapper.ScheduleMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.transaction.annotation.Transactional;

/**
 * 咨询订单服务（TK-016 / TK-018 / TK-019 / TK-020 / TK-021；API-ORDER-01 / 05 / 06 / 07 / 08）。
 * 状态迁移一律经 {@link StateMachineRegistry#consultOrder()} 裁决并以 status CAS 落库（SDD §4.1）；
 * 时段占用：待付款锁时段（LOCKED）→ 支付成功保持 LOCKED → 接单确认 BOOKED → 取消/超时/拒单释放为 AVAILABLE。
 */
@Transactional
public class OrderService {
    public static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    public static final int MAX_QUANTITY = 20;
    public static final String REASON_PAY_TIMEOUT = "PAY_TIMEOUT";
    public static final String REASON_CONFIRM_TIMEOUT = "CONFIRM_TIMEOUT";
    public static final String REASON_USER_CANCEL = "USER_CANCEL";
    public static final String CANCELED_FREE_RULE_TEXT = "距预约开始 24 小时以上可自助取消并全额退款；不足 24 小时需与咨询师协商";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final OrderMapper orders;
    private final ProductMapper products;
    private final CatalogMapper catalog;
    private final ScheduleMapper scheduleMapper;
    private final ScheduleService scheduleService;
    private final CounselorMapper counselors;
    private final RefundService refunds;
    private final int payTimeoutMinutes;
    private final int confirmTimeoutHours;
    private final int cancelFreeHours;
    private final int commissionRateBp;
    private final Clock clock;
    /** M8 通知事件发布（确认接单 → CONSULT_CONFIRMED 确认短信 + 推送占位）；默认 noop 兼容旧装配。 */
    private final NotifyEventPublisher events;

    public OrderService(OrderMapper orders, ProductMapper products, CatalogMapper catalog, ScheduleMapper scheduleMapper,
                        ScheduleService scheduleService, CounselorMapper counselors, RefundService refunds,
                        int payTimeoutMinutes, int confirmTimeoutHours, int cancelFreeHours, int commissionRateBp,
                        Clock clock) {
        this(orders, products, catalog, scheduleMapper, scheduleService, counselors, refunds, payTimeoutMinutes,
                confirmTimeoutHours, cancelFreeHours, commissionRateBp, clock, NotifyEventPublisher.noop());
    }

    public OrderService(OrderMapper orders, ProductMapper products, CatalogMapper catalog, ScheduleMapper scheduleMapper,
                        ScheduleService scheduleService, CounselorMapper counselors, RefundService refunds,
                        int payTimeoutMinutes, int confirmTimeoutHours, int cancelFreeHours, int commissionRateBp,
                        Clock clock, NotifyEventPublisher events) {
        this.orders = orders;
        this.products = products;
        this.catalog = catalog;
        this.scheduleMapper = scheduleMapper;
        this.scheduleService = scheduleService;
        this.counselors = counselors;
        this.refunds = refunds;
        this.payTimeoutMinutes = payTimeoutMinutes;
        this.confirmTimeoutHours = confirmTimeoutHours;
        this.cancelFreeHours = cancelFreeHours;
        this.commissionRateBp = commissionRateBp;
        this.clock = clock;
        this.events = events == null ? NotifyEventPublisher.noop() : events;
    }

    // ------------------------------------------------------------------ 建单（API-ORDER-01）

    /** 选时段提交订单：生成待付款订单（PENDING_PAY）→ 快照价格/佣金/规则/预约 → 锁时段（AVAILABLE→LOCKED）。 */
    public Map<String, Object> createOrder(long userId, Map<String, Object> body, String idempotencyKey) {
        LocalDateTime now = nowLocal();
        Map<String, Object> in = body == null ? Map.of() : body;
        Long productId = asLong(in.get("productId"));
        String serviceMode = up(asString(in.get("serviceMode")));
        Integer quantity = asInt(in.get("quantity"));
        Long slotId = asLong(in.get("appointmentSlotId"));
        String contactName = trimToNull(asString(in.get("consultationPerson")));
        String questionDesc = asString(in.get("questionDesc"));

        if (productId == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请选择咨询商品");
        if (serviceMode == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请选择咨询方式");
        try {
            ServiceMode.valueOf(serviceMode);
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询方式不合法");
        }
        if (quantity == null || quantity < 1) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "购买次数至少为 1 次");
        if (quantity > MAX_QUANTITY) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "单笔订单购买次数不可超过 " + MAX_QUANTITY);
        if (slotId == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请先选择预约时段");
        if (contactName == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写咨询人");
        if (contactName.length() > 64) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询人姓名过长");
        if (questionDesc != null && questionDesc.length() > 1000) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "问题描述不可超过 1000 字");

        String idem = trimToNull(idempotencyKey);
        if (idem != null && idem.length() > 128) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "Idempotency-Key 过长");
        if (idem != null && orders.findByIdempotencyKey(idem) != null) {
            throw new ApiException(ErrorCode.ORDER_IDEMPOTENT_REPLAY, "请求重复，请勿重复提交");
        }

        ProductRow product = products.findById(productId);
        if (product == null || !ProductRow.ON_SALE.equals(product.getStatus())) {
            throw new ApiException(ErrorCode.ORDER_PRODUCT_UNAVAILABLE, "该服务暂不可预约");
        }
        if (product.getCounselorId() == null) throw new ApiException(ErrorCode.ORDER_PRODUCT_UNAVAILABLE, "该服务暂不可预约");
        CatalogRow counselor = catalog.findVisibleCounselor(product.getCounselorId());
        if (counselor == null) throw new ApiException(ErrorCode.ORDER_PRODUCT_UNAVAILABLE, "该服务暂不可预约");

        long unitPrice = priceOf(product, serviceMode);
        if (unitPrice < 0) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "该商品不支持所选咨询方式");
        ScheduleService.MinSessionsCheck check = scheduleService.checkMinSessions(product.getCounselorId(), quantity);
        if (check != null && !check.satisfied()) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, check.message());

        ScheduleSlotRow slot = scheduleMapper.findById(slotId);
        if (slot == null || !Objects.equals(slot.getCounselorId(), product.getCounselorId())) {
            throw new ApiException(ErrorCode.ORDER_SLOT_UNAVAILABLE, "该时间已被预约，请选择其他时间");
        }
        if (!ScheduleSlotRow.AVAILABLE.equals(slot.getStatus())) {
            if (slot.getOrderId() != null) {
                OrderRow holder = orders.findById(slot.getOrderId());
                if (holder != null && Objects.equals(holder.getUserId(), userId) && isActiveStatus(holder.getStatus())) {
                    throw new ApiException(ErrorCode.ORDER_IDEMPOTENT_REPLAY, "请求重复，请勿重复提交");
                }
            }
            throw new ApiException(ErrorCode.ORDER_SLOT_UNAVAILABLE, "该时间已被预约，请选择其他时间");
        }
        if (slot.getStartAt() == null || !slot.getStartAt().isAfter(now)) {
            throw new ApiException(ErrorCode.ORDER_SLOT_UNAVAILABLE, "该时间已被预约，请选择其他时间");
        }

        long total = Math.multiplyExact(unitPrice, (long) quantity);
        LocalDateTime payExpireAt = now.plusMinutes(payTimeoutMinutes);

        OrderRow order = new OrderRow();
        order.setType(OrderRow.TYPE_CONSULT);
        order.setUserId(userId);
        order.setCounselorId(product.getCounselorId());
        order.setProductId(product.getId());
        order.setServiceMode(serviceMode);
        order.setContactName(contactName);
        order.setQuestionDesc(questionDesc == null ? "" : questionDesc);
        order.setQuantity(String.valueOf(quantity));
        order.setUsedCount("0");
        order.setUnitPriceCent(unitPrice);
        order.setTotalAmountCent(total);
        order.setDiscountCent(0L);
        order.setPaidAmountCent(total);
        order.setStatus(ConsultOrderStatus.PENDING_PAY.name());
        order.setCommissionRateBp(commissionRateBp);
        order.setCounselorIncomeCent(0L);
        order.setPayExpireAt(payExpireAt);
        order.setIdempotencyKey(idem);
        order.setRefundStatus(OrderRow.REFUND_NONE);
        order.setVersion(0);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        orders.insert(order);
        String orderNo = "CS" + now.format(DAY) + String.format("%06d", order.getId());
        order.setOrderNo(orderNo);
        orders.updateOrderNo(order.getId(), orderNo, now);

        OrderAppointmentRow appt = new OrderAppointmentRow();
        appt.setOrderId(order.getId());
        appt.setSeq(1);
        appt.setSlotId(slotId);
        appt.setStartAt(slot.getStartAt());
        appt.setEndAt(slot.getEndAt());
        appt.setStatus("PENDING_CONFIRM");
        appt.setCreatedAt(now);
        appt.setUpdatedAt(now);
        orders.insertAppointment(appt);

        if (orders.lockSlot(slotId, order.getId(), appt.getId(), now) == 0) {
            ScheduleSlotRow latest = scheduleMapper.findById(slotId);
            if (latest != null && latest.getOrderId() != null) {
                OrderRow holder = orders.findById(latest.getOrderId());
                if (holder != null && Objects.equals(holder.getUserId(), userId) && isActiveStatus(holder.getStatus())) {
                    throw new ApiException(ErrorCode.ORDER_IDEMPOTENT_REPLAY, "请求重复，请勿重复提交");
                }
            }
            throw new ApiException(ErrorCode.ORDER_SLOT_UNAVAILABLE, "该时间已被预约，请选择其他时间");
        }

        OrderSnapshotRow snap = buildSnapshot(order, product, serviceMode, unitPrice, slot, now);
        orders.insertSnapshot(snap);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderId", order.getId());
        out.put("orderNo", orderNo);
        out.put("status", order.getStatus());
        out.put("statusLabel", statusLabel(order.getStatus()));
        out.put("serviceMode", serviceMode);
        out.put("serviceModeLabel", serviceModeLabel(serviceMode));
        out.put("quantity", quantity);
        out.put("unitPriceCent", unitPrice);
        out.put("totalAmountCent", total);
        out.put("discountCent", 0L);
        out.put("paidAmountCent", total);
        out.put("commissionRateBp", commissionRateBp);
        out.put("payExpireAt", iso(payExpireAt));
        out.put("appointment", appointmentView(appt));
        out.put("snapshotSha256", snap.getSha256());
        return out;
    }

    private OrderSnapshotRow buildSnapshot(OrderRow order, ProductRow product, String serviceMode, long unitPrice,
                                           ScheduleSlotRow slot, LocalDateTime now) {
        Map<String, Object> apptJson = new LinkedHashMap<>();
        apptJson.put("slotId", slot.getId());
        apptJson.put("startAt", slot.getStartAt() == null ? null : slot.getStartAt().toString());
        apptJson.put("endAt", slot.getEndAt() == null ? null : slot.getEndAt().toString());
        String apptText = JsonUtil.toJson(apptJson);

        StringBuilder rules = new StringBuilder();
        try {
            for (SpecialRuleRow r : scheduleMapper.listRules(product.getCounselorId())) {
                if (!Boolean.TRUE.equals(r.getEnabled())) continue;
                String t = r.getTitle() == null ? "" : r.getTitle();
                String c = r.getContent() == null ? "" : r.getContent();
                String line = t + (c.isEmpty() ? "" : "：" + c);
                if (rules.length() > 0) rules.append("；");
                if (rules.length() + line.length() > 1000) break;
                rules.append(line);
            }
        } catch (RuntimeException ignored) {
            // 规则读取失败不阻断建单：快照保留空规则
        }

        String canonical = product.getId() + "|" + unitPrice + "|" + order.getQuantity() + "|" + serviceMode + "|"
                + commissionRateBp + "|" + apptText;
        OrderSnapshotRow snap = new OrderSnapshotRow();
        snap.setOrderId(order.getId());
        snap.setProductId(product.getId());
        snap.setProductName(product.getTitle());
        snap.setPriceCent(unitPrice);
        snap.setDurationMin(product.getMinDurationMin() == null ? 0 : product.getMinDurationMin());
        snap.setModes(product.getModes());
        snap.setServiceMode(serviceMode);
        snap.setCommissionRateBp(commissionRateBp);
        snap.setRefundRule(CANCELED_FREE_RULE_TEXT);
        snap.setSpecialRules(rules.toString());
        snap.setAppointmentJson(apptText);
        snap.setSha256(sha256Hex(canonical));
        snap.setCreatedAt(now);
        return snap;
    }

    // ------------------------------------------------------------------ 咨询师确认（API-ORDER-06）

    @Transactional
    public Map<String, Object> confirm(long counselorUserId, long orderId) {
        LocalDateTime now = nowLocal();
        OrderRow order = orders.findById(orderId);
        if (order == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单不存在");
        requireCounselorOwner(order, counselorUserId);
        if (!ConsultOrderStatus.PENDING_CONFIRM.name().equals(order.getStatus())) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
        }
        if (order.getPaidAt() != null && now.isAfter(order.getPaidAt().plusHours(confirmTimeoutHours))) {
            expireConfirmOrder(order, now);
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "订单确认已超时，已自动取消并全额退款");
        }
        StateMachine.Result<ConsultOrderStatus> r = StateMachineRegistry.consultOrder().fire(
                ConsultOrderStatus.PENDING_CONFIRM, StateMachineRegistry.ConsultOrderEvent.COUNSELOR_CONFIRM,
                TransitionContext.of("COUNSELOR:" + counselorUserId));
        if (!r.moved()) throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
        if (orders.markConfirmed(orderId, now) == 0) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
        }
        orders.moveAppointments(orderId, "PENDING_CONFIRM", "CONFIRMED", now);
        List<OrderAppointmentRow> appts = orders.listAppointments(orderId);
        for (OrderAppointmentRow a : appts) {
            if (a.getSlotId() != null && "CONFIRMED".equals(a.getStatus())) {
                orders.bookSlot(a.getSlotId(), orderId, now);
            }
        }
        ConversationRow conv = orders.findOrderConversation(orderId);
        if (conv == null) {
            ConversationRow nr = new ConversationRow();
            nr.setType("ORDER");
            nr.setOrderId(orderId);
            nr.setUserId(order.getUserId());
            nr.setCounselorId(order.getCounselorId());
            nr.setStatus("PENDING");
            nr.setReadOnly(false);
            nr.setVersion(0);
            nr.setCreatedAt(now);
            nr.setUpdatedAt(now);
            orders.insertOrderConversation(nr);
            conv = nr;
        }
        notifyUser(order.getUserId(), NotificationRow.USER_TYPE_USER, "ORDER_CONFIRMED", "咨询师已确认接单",
                "订单 " + order.getOrderNo() + " 已确认，请按预约时间进行咨询", orderId, now);
        events.publish("CONSULT_CONFIRMED", "CONSULT_ORDER", orderId,
                "{\"userId\":" + order.getUserId() + ",\"orderId\":" + orderId + ",\"orderNo\":\"" + order.getOrderNo() + "\",\"notificationType\":\"ORDER_CONFIRMED\"}");
        logOrder(orderId, ConsultOrderStatus.PENDING_CONFIRM.name(), ConsultOrderStatus.PENDING_CONSULT.name(),
                counselorUserId, "COUNSELOR", "COUNSELOR_CONFIRM", now);
        order.setStatus(ConsultOrderStatus.PENDING_CONSULT.name());
        order.setSubStatus(ConsultSubStatus.PENDING_SERVE.name());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderId", orderId);
        out.put("orderNo", order.getOrderNo());
        out.put("status", ConsultOrderStatus.PENDING_CONSULT.name());
        out.put("statusLabel", statusLabel(ConsultOrderStatus.PENDING_CONSULT.name()));
        out.put("subStatus", ConsultSubStatus.PENDING_SERVE.name());
        out.put("subStatusLabel", subStatusLabel(ConsultSubStatus.PENDING_SERVE.name()));
        out.put("conversationId", conv.getId());
        out.put("confirmedAt", iso(now));
        return out;
    }

    // ------------------------------------------------------------------ 咨询师拒单（API-ORDER-07）

    @Transactional
    public Map<String, Object> reject(long counselorUserId, long orderId, String reasonCode, String reason) {
        LocalDateTime now = nowLocal();
        OrderRow order = orders.findById(orderId);
        if (order == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单不存在");
        requireCounselorOwner(order, counselorUserId);
        String rc = trimToNull(reasonCode);
        String rs = trimToNull(reason);
        if (rc == null || rs == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写拒单原因");
        if (rc.length() > 64 || rs.length() > 500) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "拒单原因过长");
        if (!ConsultOrderStatus.PENDING_CONFIRM.name().equals(order.getStatus())) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
        }
        StateMachine.Result<ConsultOrderStatus> r = StateMachineRegistry.consultOrder().fire(
                ConsultOrderStatus.PENDING_CONFIRM, StateMachineRegistry.ConsultOrderEvent.COUNSELOR_REJECT,
                TransitionContext.of("COUNSELOR:" + counselorUserId).withReason(rs));
        if (!r.moved()) throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
        if (orders.markCanceled(orderId, ConsultOrderStatus.PENDING_CONFIRM.name(), rc, rs, now) == 0) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
        }
        order.setStatus(ConsultOrderStatus.CANCELED.name());
        order.setCancelReasonCode(rc);
        order.setCancelReason(rs);
        orders.moveAppointments(orderId, "PENDING_CONFIRM", "CANCELED", now);
        orders.releaseSlotsByOrder(orderId, now);
        RefundOrderRow refund = refunds.fullRefund(order, RefundService.TYPE_FULL, RefundResponsibility.COUNSELOR,
                rc, rs, "refund:" + orderId + ":REJECT", now);
        notifyUser(order.getUserId(), NotificationRow.USER_TYPE_USER, "ORDER_REJECTED", "订单已被咨询师拒单",
                "很抱歉，订单 " + order.getOrderNo() + " 咨询师未能接单（" + rc + "：" + rs + "），系统已为您全额退款", orderId, now);
        notifyCounselor(order.getCounselorId(), "ORDER_REJECTED", "您已拒单",
                "订单 " + order.getOrderNo() + " 已拒单，用户将收到全额退款", orderId, now);
        logOrder(orderId, ConsultOrderStatus.PENDING_CONFIRM.name(), ConsultOrderStatus.CANCELED.name(),
                counselorUserId, "COUNSELOR", "COUNSELOR_REJECT:" + rc, now);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderId", orderId);
        out.put("orderNo", order.getOrderNo());
        out.put("status", ConsultOrderStatus.CANCELED.name());
        out.put("statusLabel", statusLabel(ConsultOrderStatus.CANCELED.name()));
        out.put("refundStatus", order.getRefundStatus());
        out.put("refund", RefundService.view(refund));
        return out;
    }

    // ------------------------------------------------------------------ 用户取消（API-ORDER-05）

    @Transactional
    public Map<String, Object> cancel(long userId, long orderId, String reason) {
        LocalDateTime now = nowLocal();
        OrderRow order = orders.findById(orderId);
        if (order == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单不存在");
        if (!Objects.equals(order.getUserId(), userId)) throw ApiException.hiddenNotFound();
        String rs = trimToNull(reason);
        if (rs == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写取消原因");
        if (rs.length() > 500) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "取消原因过长");

        String status = order.getStatus();
        if (OrderRow.TYPE_LISTENING.equals(order.getType())) {
            if (!"PENDING_PAY".equals(status)) {
                throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可取消");
            }
            StateMachine.Result<com.ruoyi.zhishan.common.enums.ListeningOrderStatus> lr = StateMachineRegistry.listeningOrder().fire(
                    com.ruoyi.zhishan.common.enums.ListeningOrderStatus.PENDING_PAY,
                    StateMachineRegistry.ListeningOrderEvent.CANCEL,
                    TransitionContext.of("USER:" + userId).withReason(rs));
            if (!lr.moved()) throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
            if (orders.markCanceled(orderId, status, REASON_USER_CANCEL, rs, now) == 0) {
                throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
            }
            orders.insertTransitionLog("LISTENING_ORDER", orderId, status, "CANCELED", userId, "USER", "USER_CANCEL", now);
            Map<String, Object> lout = new LinkedHashMap<>();
            lout.put("orderId", orderId);
            lout.put("orderNo", order.getOrderNo());
            lout.put("status", "CANCELED");
            lout.put("statusLabel", statusLabel("CANCELED"));
            lout.put("refundStatus", order.getRefundStatus());
            lout.put("refund", null);
            lout.put("conversationReadOnly", false);
            return lout;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderId", orderId);
        out.put("orderNo", order.getOrderNo());

        if (ConsultOrderStatus.PENDING_PAY.name().equals(status)) {
            StateMachine.Result<ConsultOrderStatus> r = StateMachineRegistry.consultOrder().fire(
                    ConsultOrderStatus.PENDING_PAY, StateMachineRegistry.ConsultOrderEvent.USER_CANCEL,
                    TransitionContext.of("USER:" + userId).withReason(rs));
            if (!r.moved()) throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
            if (orders.markCanceled(orderId, status, REASON_USER_CANCEL, rs, now) == 0) {
                throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
            }
            orders.moveAppointments(orderId, "PENDING_CONFIRM", "CANCELED", now);
            orders.releaseSlotsByOrder(orderId, now);
            logOrder(orderId, status, ConsultOrderStatus.CANCELED.name(), userId, "USER", "USER_CANCEL", now);
            order.setStatus(ConsultOrderStatus.CANCELED.name());
            order.setCancelReasonCode(REASON_USER_CANCEL);
            order.setCancelReason(rs);
            out.put("status", ConsultOrderStatus.CANCELED.name());
            out.put("statusLabel", statusLabel(ConsultOrderStatus.CANCELED.name()));
            out.put("refundStatus", order.getRefundStatus());
            out.put("refund", null);
            out.put("conversationReadOnly", false);
            return out;
        }
        if (ConsultOrderStatus.PENDING_CONFIRM.name().equals(status)) {
            // SDD §4.1：待确认阶段仅咨询师可确认/拒单或超时；用户不可自助取消（需联系客服）
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "订单待咨询师确认，暂不支持自助取消；如需取消请联系客服");
        }
        if (!ConsultOrderStatus.PENDING_CONSULT.name().equals(status)) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
        }
        List<OrderAppointmentRow> appts = orders.listAppointments(orderId);
        CancelPolicy policy = cancelPolicy(order, appts, now);
        if (!policy.selfCancelAllowed()) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, policy.message());
        }
        StateMachine.Result<ConsultOrderStatus> r = StateMachineRegistry.consultOrder().fire(
                ConsultOrderStatus.PENDING_CONSULT, StateMachineRegistry.ConsultOrderEvent.CANCEL_NEGOTIATE,
                TransitionContext.of("USER:" + userId).withReason(rs));
        if (!r.moved()) throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
        if (orders.markCanceled(orderId, status, REASON_USER_CANCEL, rs, now) == 0) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
        }
        order.setStatus(ConsultOrderStatus.CANCELED.name());
        order.setCancelReasonCode(REASON_USER_CANCEL);
        order.setCancelReason(rs);
        orders.moveAppointments(orderId, "PENDING_CONFIRM", "CANCELED", now);
        orders.moveAppointments(orderId, "CONFIRMED", "CANCELED", now);
        orders.releaseSlotsByOrder(orderId, now);
        orders.endOrderConversation(orderId, "ORDER_CANCELED", now);
        RefundOrderRow refund = refunds.fullRefund(order, RefundService.TYPE_FULL, RefundResponsibility.PLATFORM,
                REASON_USER_CANCEL, rs, "refund:" + orderId + ":CANCEL", now);
        notifyCounselor(order.getCounselorId(), "ORDER_CANCELED", "用户已取消订单",
                "订单 " + order.getOrderNo() + " 已被用户取消，时段已释放", orderId, now);
        logOrder(orderId, status, ConsultOrderStatus.CANCELED.name(), userId, "USER", "USER_CANCEL", now);

        out.put("status", ConsultOrderStatus.CANCELED.name());
        out.put("statusLabel", statusLabel(ConsultOrderStatus.CANCELED.name()));
        out.put("refundStatus", order.getRefundStatus());
        out.put("refund", RefundService.view(refund));
        out.put("conversationReadOnly", true);
        return out;
    }

    // ------------------------------------------------------------------ 追加预约（API-ORDER-08）

    @Transactional
    public Map<String, Object> addAppointment(long userId, long orderId, Long slotId) {
        LocalDateTime now = nowLocal();
        OrderRow order = orders.findById(orderId);
        if (order == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单不存在");
        if (!Objects.equals(order.getUserId(), userId)) throw ApiException.hiddenNotFound();
        if (slotId == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请选择预约时段");
        if (!ConsultOrderStatus.PENDING_CONSULT.name().equals(order.getStatus())) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前订单状态不可预约");
        }
        List<OrderAppointmentRow> appts = orders.listAppointments(orderId);
        long active = appts.stream().filter(a -> !"CANCELED".equals(a.getStatus())).count();
        if (active >= order.quantityInt()) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "该订单预约次数已用完");
        }
        ScheduleSlotRow slot = scheduleMapper.findById(slotId);
        if (slot == null || !Objects.equals(slot.getCounselorId(), order.getCounselorId())
                || !ScheduleSlotRow.AVAILABLE.equals(slot.getStatus())) {
            throw new ApiException(ErrorCode.ORDER_SLOT_UNAVAILABLE, "该时间已被预约，请选择其他时间");
        }
        if (slot.getStartAt() == null || !slot.getStartAt().isAfter(now)) {
            throw new ApiException(ErrorCode.ORDER_SLOT_UNAVAILABLE, "该时间已被预约，请选择其他时间");
        }
        for (OrderAppointmentRow a : appts) {
            if ("CANCELED".equals(a.getStatus()) || a.getStartAt() == null || a.getEndAt() == null) continue;
            if (slot.getStartAt().isBefore(a.getEndAt()) && slot.getEndAt().isAfter(a.getStartAt())) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "该时间与已预约场次冲突");
            }
        }
        OrderAppointmentRow ap = new OrderAppointmentRow();
        ap.setOrderId(orderId);
        ap.setSeq(orders.maxSeq(orderId) + 1);
        ap.setSlotId(slotId);
        ap.setStartAt(slot.getStartAt());
        ap.setEndAt(slot.getEndAt());
        ap.setStatus("CONFIRMED");
        ap.setCreatedAt(now);
        ap.setUpdatedAt(now);
        orders.insertAppointment(ap);
        if (orders.bookAvailableSlot(slotId, orderId, ap.getId(), now) == 0) {
            throw new ApiException(ErrorCode.ORDER_SLOT_UNAVAILABLE, "该时间已被预约，请选择其他时间");
        }
        notifyCounselor(order.getCounselorId(), "ORDER_APPOINTMENT_ADDED", "用户新增预约场次",
                "订单 " + order.getOrderNo() + " 新增一次预约，请按时履约", orderId, now);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderId", orderId);
        out.put("appointmentId", ap.getId());
        out.put("seq", ap.getSeq());
        out.put("appointment", appointmentView(ap));
        return out;
    }

    // ------------------------------------------------------------------ 定时扫描（SDD §7）

    /** 支付超时扫描：PENDING_PAY 且 pay_expire_at <= now → 已取消 + 释放时段 + 无资金流水。 */
    @Transactional
    public int scanPayTimeouts() {
        LocalDateTime now = nowLocal();
        int n = 0;
        for (Long id : orders.findPayTimeoutIds(now, 200)) {
            if (expirePayOrderIfNeeded(orders.findById(id), now)) n++;
        }
        return n;
    }

    /** 单笔待付款订单过期判定与关闭（支付服务在发起支付前复用）。返回 true 表示本次已关闭。 */
    @Transactional
    public boolean expirePayOrderIfNeeded(OrderRow order, LocalDateTime now) {
        if (order == null || !ConsultOrderStatus.PENDING_PAY.name().equals(order.getStatus())) return false;
        if (order.getPayExpireAt() == null || order.getPayExpireAt().isAfter(now)) return false;
        if (OrderRow.TYPE_LISTENING.equals(order.getType())) {
            if (!StateMachineRegistry.listeningOrder().fire(com.ruoyi.zhishan.common.enums.ListeningOrderStatus.PENDING_PAY,
                    StateMachineRegistry.ListeningOrderEvent.PAY_TIMEOUT, TransitionContext.of("SYSTEM")).moved()) return false;
            if (orders.markCanceled(order.getId(), "PENDING_PAY", REASON_PAY_TIMEOUT, "支付超时自动关闭", now) == 0) return false;
            orders.insertTransitionLog("LISTENING_ORDER", order.getId(), "PENDING_PAY", "CANCELED", 0L, "SYSTEM",
                    "PAY_TIMEOUT", now);
            order.setStatus("CANCELED");
            order.setCancelReasonCode(REASON_PAY_TIMEOUT);
            order.setCancelReason("支付超时自动关闭");
            return true;
        }
        if (!StateMachineRegistry.consultOrder().fire(ConsultOrderStatus.PENDING_PAY,
                StateMachineRegistry.ConsultOrderEvent.PAY_TIMEOUT, TransitionContext.of("SYSTEM")).moved()) return false;
        if (orders.markCanceled(order.getId(), ConsultOrderStatus.PENDING_PAY.name(), REASON_PAY_TIMEOUT,
                "支付超时自动关闭", now) == 0) return false;
        orders.moveAppointments(order.getId(), "PENDING_CONFIRM", "CANCELED", now);
        orders.releaseSlotsByOrder(order.getId(), now);
        logOrder(order.getId(), ConsultOrderStatus.PENDING_PAY.name(), ConsultOrderStatus.CANCELED.name(),
                0L, "SYSTEM", "PAY_TIMEOUT", now);
        order.setStatus(ConsultOrderStatus.CANCELED.name());
        order.setCancelReasonCode(REASON_PAY_TIMEOUT);
        order.setCancelReason("支付超时自动关闭");
        return true;
    }

    /** 确认超时扫描：PENDING_CONFIRM 且 paid_at + 24h <= now → 已取消 + 自动全额退款 + 释放时段 + 通知用户。 */
    @Transactional
    public int scanConfirmTimeouts() {
        LocalDateTime now = nowLocal();
        LocalDateTime cutoff = now.minusHours(confirmTimeoutHours);
        int n = 0;
        for (Long id : orders.findConfirmTimeoutIds(cutoff, 200)) {
            if (expireConfirmOrder(orders.findById(id), now)) n++;
        }
        return n;
    }

    @Transactional
    public boolean expireConfirmOrder(OrderRow order, LocalDateTime now) {
        if (order == null || !ConsultOrderStatus.PENDING_CONFIRM.name().equals(order.getStatus())) return false;
        if (order.getPaidAt() == null || order.getPaidAt().isAfter(now.minusHours(confirmTimeoutHours))) return false;
        if (!StateMachineRegistry.consultOrder().fire(ConsultOrderStatus.PENDING_CONFIRM,
                StateMachineRegistry.ConsultOrderEvent.CONFIRM_TIMEOUT, TransitionContext.of("SYSTEM")).moved()) return false;
        if (orders.markCanceled(order.getId(), ConsultOrderStatus.PENDING_CONFIRM.name(), REASON_CONFIRM_TIMEOUT,
                "咨询师超时未确认，系统自动取消", now) == 0) return false;
        order.setStatus(ConsultOrderStatus.CANCELED.name());
        order.setCancelReasonCode(REASON_CONFIRM_TIMEOUT);
        order.setCancelReason("咨询师超时未确认，系统自动取消");
        orders.moveAppointments(order.getId(), "PENDING_CONFIRM", "CANCELED", now);
        orders.releaseSlotsByOrder(order.getId(), now);
        refunds.fullRefund(order, RefundService.TYPE_FULL, RefundResponsibility.COUNSELOR, REASON_CONFIRM_TIMEOUT,
                "咨询师超时未确认，自动全额退款", "refund:" + order.getId() + ":CONFIRM_TIMEOUT", now);
        notifyUser(order.getUserId(), NotificationRow.USER_TYPE_USER, "ORDER_CONFIRM_TIMEOUT", "咨询师超时未确认，订单已取消",
                "订单 " + order.getOrderNo() + " 咨询师超时未确认，系统已取消并全额退款", order.getId(), now);
        logOrder(order.getId(), ConsultOrderStatus.PENDING_CONFIRM.name(), ConsultOrderStatus.CANCELED.name(),
                0L, "SYSTEM", "CONFIRM_TIMEOUT", now);
        return true;
    }

    // ------------------------------------------------------------------ 取消策略（详情 / 列表 / 取消共用）

    public CancelPolicy cancelPolicy(OrderRow order, List<OrderAppointmentRow> appts, LocalDateTime now) {
        String status = order.getStatus();
        if (ConsultOrderStatus.PENDING_PAY.name().equals(status)) {
            return new CancelPolicy(cancelFreeHours, true, "待付款订单可直接取消");
        }
        if (ConsultOrderStatus.PENDING_CONFIRM.name().equals(status)) {
            return new CancelPolicy(cancelFreeHours, false, "订单待咨询师确认，暂不支持自助取消；如需取消请联系客服");
        }
        if (ConsultOrderStatus.PENDING_CONSULT.name().equals(status)) {
            LocalDateTime earliest = appts == null ? null : appts.stream()
                    .filter(a -> "PENDING_CONFIRM".equals(a.getStatus()) || "CONFIRMED".equals(a.getStatus()))
                    .map(OrderAppointmentRow::getStartAt).filter(Objects::nonNull)
                    .min(LocalDateTime::compareTo).orElse(null);
            if (earliest == null) return new CancelPolicy(cancelFreeHours, true, "当前无可取消的预约，可直接取消并全额退款");
            if (!now.isAfter(earliest.minusHours(cancelFreeHours))) {
                return new CancelPolicy(cancelFreeHours, true, "距预约开始超过 " + cancelFreeHours + " 小时，可自助取消并全额退款");
            }
            return new CancelPolicy(cancelFreeHours, false, "距预约开始不足 " + cancelFreeHours + " 小时，请先与咨询师协商，或联系客服处理");
        }
        return new CancelPolicy(cancelFreeHours, false, "当前订单状态不可取消");
    }

    public record CancelPolicy(int freeHours, boolean selfCancelAllowed, String message) {
        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("freeHours", freeHours);
            m.put("selfCancelAllowed", selfCancelAllowed);
            m.put("message", message);
            return m;
        }
    }

    // ------------------------------------------------------------------ 内部工具

    private void requireCounselorOwner(OrderRow order, long userId) {
        CounselorRow c = order.getCounselorId() == null ? null : counselors.findById(order.getCounselorId());
        // 订单本人/非咨询师角色在自有可见订单上执行咨询师动作 → 403 角色权限；非订单咨询师访问他人订单 → 404 不泄露对象存在。
        if (c == null || Objects.equals(order.getUserId(), userId)) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅咨询师可操作该订单");
        }
        if (c.getUserId() == null || c.getUserId().longValue() != userId) {
            throw ApiException.hiddenNotFound();
        }
    }

    private void notifyUser(long userId, String userType, String type, String title, String body, long orderId, LocalDateTime now) {
        NotificationRow n = new NotificationRow();
        n.setUserId(userId);
        n.setUserType(userType);
        n.setType(type);
        n.setTitle(title);
        n.setBody(body);
        n.setRefType("CONSULT_ORDER");
        n.setRefId(orderId);
        n.setCreatedAt(now);
        orders.insertNotification(n);
    }

    private void notifyCounselor(Long counselorId, String type, String title, String body, long orderId, LocalDateTime now) {
        if (counselorId == null) return;
        CounselorRow c = counselors.findById(counselorId);
        if (c == null || c.getUserId() == null) return;
        notifyUser(c.getUserId(), NotificationRow.USER_TYPE_COUNSELOR, type, title, body, orderId, now);
    }

    private void logOrder(long orderId, String from, String to, Long actorId, String actorRole, String reason, LocalDateTime now) {
        orders.insertTransitionLog("CONSULT_ORDER", orderId, from, to, actorId, actorRole, reason, now);
    }

    private LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
    }

    public static boolean isActiveStatus(String status) {
        return status != null && !ConsultOrderStatus.CANCELED.name().equals(status)
                && !ConsultOrderStatus.COMPLETED.name().equals(status) && !ConsultOrderStatus.REFUNDED.name().equals(status);
    }

    /** 待咨询二级子状态推导（待预约 / 待确认 / 待服务）：存在待确认预约→待确认；存在已确认/服务中→待服务；否则按剩余次数→待预约。 */
    public static String deriveSubStatus(OrderRow order, List<OrderAppointmentRow> appts) {
        if (!ConsultOrderStatus.PENDING_CONSULT.name().equals(order.getStatus())) return null;
        if (ConsultSubStatus.PENDING_SERVE.name().equals(order.getSubStatus())) return ConsultSubStatus.PENDING_SERVE.name();
        List<OrderAppointmentRow> active = appts == null ? List.of() : appts.stream()
                .filter(a -> !"CANCELED".equals(a.getStatus()) && !"DONE".equals(a.getStatus())).toList();
        if (active.stream().anyMatch(a -> "PENDING_CONFIRM".equals(a.getStatus()))) return ConsultSubStatus.PENDING_CONFIRM.name();
        if (active.stream().anyMatch(a -> "CONFIRMED".equals(a.getStatus()) || "SERVING".equals(a.getStatus()))) return ConsultSubStatus.PENDING_SERVE.name();
        if (order.getUsedCount() != null && order.getQuantity() != null && order.usedCountInt() < order.quantityInt()) {
            return ConsultSubStatus.PENDING_APPOINTMENT.name();
        }
        return ConsultSubStatus.PENDING_SERVE.name();
    }

    public static Map<String, Object> appointmentView(OrderAppointmentRow a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("appointmentId", a.getId());
        m.put("orderId", a.getOrderId());
        m.put("seq", a.getSeq());
        m.put("slotId", a.getSlotId());
        m.put("startAt", iso(a.getStartAt()));
        m.put("endAt", iso(a.getEndAt()));
        m.put("status", a.getStatus());
        m.put("statusLabel", appointmentStatusLabel(a.getStatus()));
        return m;
    }

    public static String statusLabel(String s) {
        if (s == null) return null;
        return switch (s) {
            case "PENDING_PAY" -> "待付款";
            case "PENDING_CONFIRM" -> "待确认";
            case "PENDING_CONSULT" -> "待咨询";
            case "PENDING_SERVE" -> "待服务";
            case "SERVING" -> "服务中";
            case "PENDING_EVALUATE" -> "待评价";
            case "COMPLETED" -> "已完成";
            case "CANCELED" -> "已取消";
            case "REFUNDED" -> "已退款";
            default -> s;
        };
    }

    public static String subStatusLabel(String s) {
        if (s == null) return null;
        return switch (s) {
            case "PENDING_APPOINTMENT" -> "待预约";
            case "PENDING_CONFIRM" -> "待确认";
            case "PENDING_SERVE" -> "待服务";
            default -> s;
        };
    }

    public static String serviceModeLabel(String s) {
        if (s == null) return null;
        return switch (s) {
            case "TEXT" -> "图文";
            case "VOICE" -> "语音";
            case "VIDEO" -> "视频";
            case "ONSITE" -> "当面";
            default -> s;
        };
    }

    public static String appointmentStatusLabel(String s) {
        if (s == null) return null;
        return switch (s) {
            case "PENDING_CONFIRM" -> "待确认";
            case "CONFIRMED" -> "已确认";
            case "SERVING" -> "服务中";
            case "DONE" -> "已完成";
            case "CANCELED" -> "已取消";
            default -> s;
        };
    }

    public static String iso(LocalDateTime t) {
        return t == null ? null : t.atZone(SHANGHAI).toOffsetDateTime().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private static long priceOf(ProductRow product, String serviceMode) {
        for (Map<String, Object> m : product.modeList()) {
            if (serviceMode.equalsIgnoreCase(String.valueOf(m.get("mode")))) {
                Object p = m.get("priceCent");
                if (p instanceof Number n) return n.longValue();
                return -1L;
            }
        }
        return -1L;
    }

    private static String asString(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static Long asLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.longValue();
        try {
            String s = String.valueOf(o).trim();
            return s.isEmpty() ? null : Long.parseLong(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer asInt(Object o) {
        Long l = asLong(o);
        if (l == null) return null;
        if (l > Integer.MAX_VALUE || l < Integer.MIN_VALUE) return null;
        return l.intValue();
    }

    private static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String up(String s) {
        return s == null ? null : s.trim().toUpperCase(Locale.ROOT);
    }

    private static String sha256Hex(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}