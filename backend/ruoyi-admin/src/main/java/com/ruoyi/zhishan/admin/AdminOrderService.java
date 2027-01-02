package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.admin.mapper.AdminOrderMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.enums.RefundResponsibility;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.evaluation.EvaluationRow;
import com.ruoyi.zhishan.evaluation.mapper.EvaluationMapper;
import com.ruoyi.zhishan.listen.DispatchRecordRow;
import com.ruoyi.zhishan.order.NotificationRow;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.order.OrderService;
import com.ruoyi.zhishan.order.PaymentRecordRow;
import com.ruoyi.zhishan.order.RefundGateway;
import com.ruoyi.zhishan.order.RefundOrderRow;
import com.ruoyi.zhishan.order.RefundService;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.order.mapper.PaymentMapper;
import com.ruoyi.zhishan.order.mapper.RefundMapper;
import com.ruoyi.zhishan.presale.ConversationRow;
import com.ruoyi.zhishan.serving.CounselingRecordRow;
import com.ruoyi.zhishan.serving.mapper.ServiceSessionMapper;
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
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

/**
 * M11-TK046 订单、退款仲裁与派单监管（API-ADMIN-16~19）：
 * - 订单列表/详情统一咨询、倾听（service_order）与测评（assessment_order，orderId 以 A 前缀区分）；
 * - 退款申请：校验责任方/类型/金额（≤实付-已退），单笔 ≥ 阈值或 ≥ 实付 50% 进入双人复核，否则直接渠道退款；
 * - 退款复核：仅 REFUND_REVIEW（风控/财务/超管），发起人不可自审 409 REFUND_SAME_REVIEWER；驳回不发起退款；
 *   通过后调渠道退款并更新订单/预约/会话只读/通知双方/流水与审计；
 * - 派单监管：按状态/咨询师/时间范围分页查询派单记录与异常标记。
 */
public class AdminOrderService {
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    public static final int PAGE_SIZE = 20;
    public static final String ORDER_TYPE_SERVICE = "SERVICE";
    public static final String ORDER_TYPE_ASSESSMENT = "ASSESSMENT";
    public static final List<String> TYPES = List.of("CONSULT", "LISTENING", "ASSESSMENT");
    public static final List<String> SERVICE_STATUSES = List.of("PENDING_PAY", "PENDING_CONFIRM", "PENDING_CONSULT",
            "PENDING_SERVE", "SERVING", "PENDING_EVALUATE", "COMPLETED", "CANCELED", "REFUNDED");
    public static final List<String> ASSESSMENT_STATUSES = List.of("PENDING_PAY", "IN_PROGRESS", "COMPLETED", "CANCELED", "REFUNDED");
    public static final List<String> DISPATCH_STATUSES = List.of("WAITING", "ACCEPTED", "FAILED_TIMEOUT", "CANCELED");
    public static final List<String> TIME_RANGES = List.of("TODAY", "7D", "30D", "ALL");

    private final AdminService admin;
    private final AdminOrderMapper mapper;
    private final OrderMapper orders;
    private final PaymentMapper payments;
    private final RefundMapper refunds;
    private final EvaluationMapper evaluations;
    private final ServiceSessionMapper sessions;
    private final CounselorMapper counselors;
    private final RefundGateway gateway;
    private final PhoneCipher phoneCipher;
    private final Clock clock;
    private final long dualReviewCent;
    private final double dualReviewRatio;

    public AdminOrderService(AdminService admin, AdminOrderMapper mapper, OrderMapper orders, PaymentMapper payments,
                             RefundMapper refunds, EvaluationMapper evaluations, ServiceSessionMapper sessions,
                             CounselorMapper counselors, RefundGateway gateway, PhoneCipher phoneCipher, Clock clock,
                             long dualReviewCent, double dualReviewRatio) {
        this.admin = admin;
        this.mapper = mapper;
        this.orders = orders;
        this.payments = payments;
        this.refunds = refunds;
        this.evaluations = evaluations;
        this.sessions = sessions;
        this.counselors = counselors;
        this.gateway = gateway;
        this.phoneCipher = phoneCipher;
        this.clock = clock;
        this.dualReviewCent = dualReviewCent;
        this.dualReviewRatio = dualReviewRatio;
    }

    // ============================================================ API-ADMIN-16 订单查询与详情

    public Map<String, Object> listOrders(String orderNoRaw, String typeRaw, String statusRaw, String phoneSuffixRaw,
                                          String pageRaw) {
        admin.requirePermission("ORDER_READ");
        int page = parsePage(pageRaw);
        String orderNo = trimToNull(orderNoRaw);
        if (orderNo != null && orderNo.length() > 64) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "orderNo 不能超过 64 字");
        }
        String type = up(typeRaw);
        if (type != null && !TYPES.contains(type)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "type 不合法");
        }
        String status = up(statusRaw);
        if (status != null && !SERVICE_STATUSES.contains(status) && !ASSESSMENT_STATUSES.contains(status)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "status 不合法");
        }
        String phoneSuffix = trimToNull(phoneSuffixRaw);
        if (phoneSuffix != null && !phoneSuffix.matches("\\d{4,11}")) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "phoneSuffix 不合法");
        }

        List<Map<String, Object>> all = new ArrayList<>();
        List<AdminOrderRow> rows = new ArrayList<>();
        if ((type == null || "CONSULT".equals(type) || "LISTENING".equals(type))
                && (status == null || SERVICE_STATUSES.contains(status))) {
            rows.addAll(mapper.listServiceOrders(orderNo, type, status));
        }
        if ((type == null || "ASSESSMENT".equals(type))
                && (status == null || ASSESSMENT_STATUSES.contains(status))) {
            rows.addAll(mapper.listAssessmentOrders(orderNo, status));
        }
        rows.sort(Comparator.comparing(AdminOrderRow::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(AdminOrderRow::getOrderId, Comparator.nullsLast(Comparator.reverseOrder())));
        for (AdminOrderRow r : rows) {
            String plain = plainPhone(r.getUserPhoneCipher());
            if (phoneSuffix != null && (plain == null || !plain.endsWith(phoneSuffix))) continue;
            all.add(listItemView(r, plain));
        }
        int total = all.size();
        int from = Math.min((page - 1) * PAGE_SIZE, total);
        int to = Math.min(from + PAGE_SIZE, total);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", new ArrayList<>(all.subList(from, to)));
        out.put("total", total);
        out.put("page", page);
        out.put("pageSize", PAGE_SIZE);
        out.put("hasMore", to < total);
        return out;
    }

    public Map<String, Object> orderDetail(String idRaw) {
        admin.requirePermission("ORDER_READ");
        OrderRef ref = parseOrderRef(idRaw, true);
        AdminOrderRow row;
        if (ref.assessment()) {
            row = mapper.findAssessmentOrder(ref.id());
        } else {
            row = mapper.findServiceOrder(ref.id());
            if (row == null) row = mapper.findAssessmentOrder(ref.id());
        }
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单不存在");
        boolean assessment = "ASSESSMENT".equals(row.getType());
        String plain = plainPhone(row.getUserPhoneCipher());
        Map<String, Object> out = new LinkedHashMap<>();
        Map<String, Object> order = orderView(row, plain);
        order.put("refunds", refundViewsFor(row));
        out.put("order", order);
        out.put("payment", paymentView(row, assessment));
        if (assessment) {
            out.put("records", List.of());
            out.put("evaluation", null);
            out.put("timeline", timelineView(mapper.listTimeline("ASSESSMENT_ORDER", row.getOrderId())));
            out.put("conversation", null);
        } else {
            List<Map<String, Object>> records = new ArrayList<>();
            for (CounselingRecordRow cr : sessions.listRecordsByOrder(row.getOrderId())) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("recordId", cr.getId());
                m.put("appointmentId", cr.getAppointmentId());
                m.put("counselorId", cr.getCounselorId());
                m.put("payload", parseJsonSafe(cr.getPayload()));
                m.put("submittedAt", OrderService.iso(cr.getSubmittedAt()));
                records.add(m);
            }
            out.put("records", records);
            EvaluationRow ev = evaluations.findByOrderId(row.getOrderId());
            Map<String, Object> evView = null;
            if (ev != null) {
                evView = new LinkedHashMap<>();
                evView.put("evaluationId", ev.getId());
                evView.put("orderId", ev.getOrderId());
                evView.put("userId", ev.getUserId());
                evView.put("counselorId", ev.getCounselorId());
                evView.put("rating", ev.getRating());
                evView.put("tags", parseJsonSafe(ev.getTags()));
                evView.put("content", ev.getContent());
                evView.put("anonymous", Boolean.TRUE.equals(ev.getAnonymous()));
                evView.put("replyContent", ev.getReplyContent());
                evView.put("repliedAt", OrderService.iso(ev.getRepliedAt()));
                evView.put("createdAt", OrderService.iso(ev.getCreatedAt()));
            }
            out.put("evaluation", evView);
            String entity = "LISTENING".equals(row.getType()) ? "LISTENING_ORDER" : "CONSULT_ORDER";
            out.put("timeline", timelineView(mapper.listTimeline(entity, row.getOrderId())));
            ConversationRow conv = orders.findOrderConversation(row.getOrderId());
            if (conv == null) {
                out.put("conversation", null);
            } else {
                Map<String, Object> cv = new LinkedHashMap<>();
                cv.put("conversationId", conv.getId());
                cv.put("type", conv.getType());
                cv.put("status", conv.getStatus());
                cv.put("readOnly", Boolean.TRUE.equals(conv.getReadOnly()));
                cv.put("messageCount", mapper.countMessages(conv.getId()));
                cv.put("callCount", mapper.countCalls(row.getOrderId()));
                cv.put("startedAt", OrderService.iso(conv.getStartedAt()));
                cv.put("endedAt", OrderService.iso(conv.getEndedAt()));
                out.put("conversation", cv);
            }
        }
        return out;
    }

    // ============================================================ API-ADMIN-17 发起退款 / 仲裁申请

    @Transactional
    public Map<String, Object> createRefund(Map<String, Object> rawBody, String traceId) {
        AdminContextHolder.AdminContext ctx = admin.requirePermission("ORDER_READ");
        Map<String, Object> body = rawBody == null ? Map.of() : rawBody;
        OrderRef ref = parseOrderRef(str(body.get("orderId")), false);
        if (ref == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "orderId 不合法");
        String responsibility = up(body.get("responsibility"));
        if (responsibility == null || !isResponsibility(responsibility)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "responsibility 不合法");
        }
        String refundType = up(body.get("refundType"));
        if (!RefundService.TYPE_FULL.equals(refundType) && !"PARTIAL".equals(refundType)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "refundType 不合法");
        }
        Long amountCent = asLong(body.get("amountCent"));
        if (amountCent == null || amountCent <= 0) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "amountCent 不合法");
        }
        String reason = trimToNull(str(body.get("reason")));
        if (reason == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写退款原因");
        if (reason.length() > 500) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "reason 不能超过 500 字");
        List<String> attachments = parseAttachments(body.get("attachments"));

        String orderType;
        AdminOrderRow order;
        if (ref.assessment()) {
            order = mapper.findAssessmentOrder(ref.id());
            orderType = ORDER_TYPE_ASSESSMENT;
        } else {
            order = mapper.findServiceOrder(ref.id());
            orderType = ORDER_TYPE_SERVICE;
        }
        if (order == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单不存在");
        long paidAmount = order.getPaidAmountCent() == null ? 0L : order.getPaidAmountCent();
        if (order.getPaidAt() == null || paidAmount <= 0) {
            throw new ApiException(ErrorCode.REFUND_STATE_CONFLICT, "订单未支付，无法发起退款");
        }
        if ("REFUNDED".equals(order.getStatus()) || OrderRow.REFUND_REFUNDED.equals(order.getRefundStatus())) {
            throw new ApiException(ErrorCode.REFUND_STATE_CONFLICT, "订单已退款");
        }
        if ("PENDING_PAY".equals(order.getStatus()) || "CANCELED".equals(order.getStatus())) {
            throw new ApiException(ErrorCode.REFUND_STATE_CONFLICT, "订单状态不允许发起退款");
        }
        if (refunds.countPending(ref.id(), orderType) > 0) {
            throw new ApiException(ErrorCode.REFUND_STATE_CONFLICT, "该订单存在待审核的退款申请");
        }
        long already = refunds.sumRefunded(ref.id(), orderType);
        long remaining = paidAmount - already;
        if (remaining <= 0) throw new ApiException(ErrorCode.REFUND_STATE_CONFLICT, "订单已无可退金额");
        if (amountCent > remaining) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "退款金额不能超过可退金额");
        if (RefundService.TYPE_FULL.equals(refundType) && amountCent != remaining) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "全额退款金额须等于可退金额");
        }
        boolean needSecond = amountCent >= dualReviewCent || amountCent >= paidAmount * dualReviewRatio;

        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
        PaymentRecordRow successPay = null;
        if (!ref.assessment()) {
            successPay = payments.findSuccessByOrder(ref.id());
            if (successPay == null) successPay = payments.findLatestByOrder(ref.id());
        }
        String channel = successPay != null && successPay.getChannel() != null ? successPay.getChannel()
                : (order.getPayChannel() == null ? "WECHAT" : order.getPayChannel());
        String idem = "ADMIN:" + orderType + ":" + ref.id() + ":" + UUID.randomUUID();

        RefundOrderRow row = new RefundOrderRow();
        row.setOrderId(ref.id());
        row.setOrderType(orderType);
        row.setPaymentId(successPay == null ? null : successPay.getId());
        row.setAmountCent(amountCent);
        row.setRefundType(refundType);
        row.setResponsibility(responsibility);
        row.setReasonCode("ADMIN_REFUND");
        row.setReasonText(reason);
        row.setStatus(RefundService.STATUS_PENDING_REVIEW);
        row.setReviewStage(needSecond ? "PENDING_SECOND" : "AUTO");
        row.setNeedSecondReview(needSecond);
        row.setIdempotencyKey(idem);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("orderType", orderType);
        snap.put("orderId", ref.id());
        snap.put("orderNo", order.getOrderNo());
        snap.put("paidAmountCent", paidAmount);
        snap.put("amountCent", amountCent);
        snap.put("refundType", refundType);
        snap.put("responsibility", responsibility);
        snap.put("reason", reason);
        snap.put("attachments", attachments);
        snap.put("channel", channel);
        snap.put("submittedBy", ctx.adminId());
        snap.put("submittedAt", now.toString());
        row.setSnapshot(JsonUtil.toJson(snap));
        mapper.insertRefund(row);
        String refundNo = "RF" + now.format(DAY) + String.format("%06d", row.getId());
        refunds.updateRefundNo(row.getId(), refundNo, now);
        row.setRefundNo(refundNo);
        refunds.assignReviewer(row.getId(), needSecond, ctx.adminId(), needSecond ? "PENDING_SECOND" : "AUTO", now);
        row.setFirstReviewerId(ctx.adminId());
        logRefund(row.getId(), "NEW", RefundService.STATUS_PENDING_REVIEW, ctx.adminId(), "ADMIN",
                "ADMIN_REFUND:" + responsibility + ":" + reason, now);

        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("refundId", row.getId());
        audit.put("refundNo", refundNo);
        audit.put("orderId", ref.id());
        audit.put("orderType", orderType);
        audit.put("refundType", refundType);
        audit.put("responsibility", responsibility);
        audit.put("amountCent", amountCent);
        audit.put("needSecondReview", needSecond);
        audit.put("status", RefundService.STATUS_PENDING_REVIEW);
        audit.put("reason", reason);
        admin.recordAudit("REFUND_APPLY", "REFUND", String.valueOf(row.getId()), JsonUtil.toJson(audit), traceId);

        if (needSecond) {
            return refundResultView(row, ctx.adminId());
        }
        // 小额/低比例：初审后直接进入渠道退款
        LocalDateTime approveAt = LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
        int moved = refunds.moveAdminStatus(row.getId(), RefundService.STATUS_PENDING_REVIEW, RefundService.STATUS_APPROVED,
                "DONE", null, null, approveAt);
        if (moved == 1) {
            logRefund(row.getId(), RefundService.STATUS_PENDING_REVIEW, RefundService.STATUS_APPROVED,
                    ctx.adminId(), "ADMIN", "AUTO_APPROVE_SMALL", approveAt);
            row.setStatus(RefundService.STATUS_APPROVED);
            executeRefund(row, order, orderType, reason, ctx.adminId(), approveAt);
        } else {
            loadRefund(row);
        }
        return refundResultView(row, ctx.adminId());
    }

    // ============================================================ API-ADMIN-18 退款复核

    @Transactional
    public Map<String, Object> reviewRefund(long id, Map<String, Object> rawBody, String traceId) {
        AdminContextHolder.AdminContext ctx = admin.requirePermission("REFUND_REVIEW");
        Map<String, Object> body = rawBody == null ? Map.of() : rawBody;
        String decision = up(body.get("decision"));
        if (!"APPROVE".equals(decision) && !"REJECT".equals(decision)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "decision 不合法");
        }
        String reasonCode = trimToNull(str(body.get("reasonCode")));
        String note = trimToNull(str(body.get("note")));
        if (reasonCode != null && reasonCode.length() > 64) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "reasonCode 不能超过 64 字");
        }
        if (note != null && note.length() > 500) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "note 不能超过 500 字");
        }
        if ("REJECT".equals(decision) && (reasonCode == null || note == null)) {
            throw new ApiException(ErrorCode.REVIEW_REASON_REQUIRED, "请填写驳回原因码与说明");
        }
        RefundOrderRow row = refunds.findById(id);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "退款单不存在");
        if (!RefundService.STATUS_PENDING_REVIEW.equals(row.getStatus())) {
            throw new ApiException(ErrorCode.REFUND_STATE_CONFLICT, "退款单状态不允许该操作");
        }
        if (row.getFirstReviewerId() != null && row.getFirstReviewerId().equals(ctx.adminId())) {
            throw new ApiException(ErrorCode.REFUND_SAME_REVIEWER, "发起人不可自行复核该退款");
        }
        Map<String, Object> snap = row.getSnapshot() == null ? Map.of() : JsonUtil.toMap(row.getSnapshot());
        String orderType = row.getOrderType() == null ? ORDER_TYPE_SERVICE : row.getOrderType();
        long orderId = row.getOrderId();
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), SHANGHAI);

        if ("REJECT".equals(decision)) {
            int moved = refunds.moveAdminStatus(id, RefundService.STATUS_PENDING_REVIEW, "REJECTED", "DONE",
                    ctx.adminId(), null, now);
            if (moved == 0) throw new ApiException(ErrorCode.REFUND_STATE_CONFLICT, "退款单状态不允许该操作");
            logRefund(id, RefundService.STATUS_PENDING_REVIEW, "REJECTED", ctx.adminId(), "ADMIN",
                    "REJECT:" + reasonCode + ":" + note, now);
            row.setStatus("REJECTED");
            row.setReviewStage("DONE");
            row.setSecondReviewerId(ctx.adminId());
            row.setUpdatedAt(now);
            Map<String, Object> audit = reviewAudit(row, orderId, orderType, "REJECT", reasonCode, note, ctx.adminId());
            admin.recordAudit("REFUND_REVIEW", "REFUND", String.valueOf(id), JsonUtil.toJson(audit), traceId);
            return refundResultView(row, ctx.adminId());
        }

        int moved = refunds.moveAdminStatus(id, RefundService.STATUS_PENDING_REVIEW, RefundService.STATUS_APPROVED,
                "DONE", ctx.adminId(), null, now);
        if (moved == 0) throw new ApiException(ErrorCode.REFUND_STATE_CONFLICT, "退款单状态不允许该操作");
        logRefund(id, RefundService.STATUS_PENDING_REVIEW, RefundService.STATUS_APPROVED, ctx.adminId(), "ADMIN",
                "APPROVE:" + (reasonCode == null ? "" : reasonCode), now);
        row.setStatus(RefundService.STATUS_APPROVED);
        row.setReviewStage("DONE");
        row.setSecondReviewerId(ctx.adminId());
        AdminOrderRow order = ORDER_TYPE_ASSESSMENT.equals(orderType)
                ? mapper.findAssessmentOrder(orderId) : mapper.findServiceOrder(orderId);
        String reasonText = row.getReasonText() == null ? String.valueOf(snap.getOrDefault("reason", "")) : row.getReasonText();
        executeRefund(row, order, orderType, reasonText, ctx.adminId(), now);
        Map<String, Object> audit = reviewAudit(row, orderId, orderType, "APPROVE", reasonCode, note, ctx.adminId());
        admin.recordAudit("REFUND_REVIEW", "REFUND", String.valueOf(id), JsonUtil.toJson(audit), traceId);
        return refundResultView(row, ctx.adminId());
    }

    // ============================================================ API-ADMIN-19 派单记录

    public Map<String, Object> listDispatchRecords(String statusRaw, String counselorIdRaw, String timeRangeRaw,
                                                   String pageRaw) {
        admin.requirePermission("ORDER_READ");
        int page = parsePage(pageRaw);
        String status = up(statusRaw);
        if (status != null && !DISPATCH_STATUSES.contains(status)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "status 不合法");
        }
        Long counselorId = null;
        String cid = trimToNull(counselorIdRaw);
        if (cid != null) {
            try {
                counselorId = Long.parseLong(cid);
                if (counselorId <= 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "counselorId 不合法");
            }
        }
        String timeRange = up(timeRangeRaw);
        if (timeRange == null) timeRange = "ALL";
        if (!TIME_RANGES.contains(timeRange)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "timeRange 不合法");
        }
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
        LocalDateTime since = switch (timeRange) {
            case "TODAY" -> LocalDate.from(now).atStartOfDay();
            case "7D" -> now.minusDays(7);
            case "30D" -> now.minusDays(30);
            default -> null;
        };
        int total = mapper.countDispatchRecords(status, counselorId, since);
        int offset = (page - 1) * PAGE_SIZE;
        List<AdminDispatchRow> rows = mapper.listDispatchRecords(status, counselorId, since, offset, PAGE_SIZE);
        List<Map<String, Object>> items = new ArrayList<>();
        for (AdminDispatchRow r : rows) items.add(dispatchView(r, now));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("page", page);
        out.put("pageSize", PAGE_SIZE);
        out.put("hasMore", offset + rows.size() < total);
        return out;
    }

    // ============================================================ 退款执行

    private void executeRefund(RefundOrderRow row, AdminOrderRow order, String orderType, String reasonText,
                               Long actorAdminId, LocalDateTime now) {
        String channel = "WECHAT";
        Map<String, Object> snap = row.getSnapshot() == null ? Map.of() : JsonUtil.toMap(row.getSnapshot());
        if (snap.get("channel") != null) channel = String.valueOf(snap.get("channel"));
        RefundGateway.RefundResult result;
        try {
            result = gateway.refund(row.getRefundNo(), channel, row.getAmountCent() == null ? 0L : row.getAmountCent());
        } catch (RuntimeException e) {
            result = RefundGateway.RefundResult.fail(e.getMessage());
        }
        LocalDateTime doneAt = LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
        if (result != null && result.success()) {
            refunds.moveAdminStatus(row.getId(), RefundService.STATUS_APPROVED, RefundService.STATUS_REFUNDED,
                    "DONE", null, result.channelRefundNo(), doneAt);
            row.setStatus(RefundService.STATUS_REFUNDED);
            row.setChannelRefundNo(result.channelRefundNo());
            row.setUpdatedAt(doneAt);
            logRefund(row.getId(), RefundService.STATUS_APPROVED, RefundService.STATUS_REFUNDED, actorAdminId,
                    "ADMIN", "REFUND_SUCCESS", doneAt);
            if (order == null) return;
            String reason = reasonText == null || reasonText.isBlank() ? "后台退款" : reasonText;
            if (ORDER_TYPE_ASSESSMENT.equals(orderType)) {
                mapper.markAssessmentOrderRefunded(order.getOrderId(), doneAt);
                logOrder("ASSESSMENT_ORDER", order.getOrderId(), order.getStatus(), "REFUNDED", actorAdminId, "ADMIN_REFUND", doneAt);
                notifyUser(order.getUserId(), NotificationRow.USER_TYPE_USER, "ORDER_REFUNDED", "订单已退款",
                        "订单 " + order.getOrderNo() + " 已完成退款，退款金额 ¥" + yuan(row.getAmountCent()), doneAt, "ASSESSMENT_ORDER", order.getOrderId());
            } else {
                mapper.markServiceOrderRefunded(order.getOrderId(), "ADMIN_REFUND", reason, doneAt);
                orders.moveAppointments(order.getOrderId(), "PENDING_CONFIRM", "CANCELED", doneAt);
                orders.moveAppointments(order.getOrderId(), "CONFIRMED", "CANCELED", doneAt);
                orders.releaseSlotsByOrder(order.getOrderId(), doneAt);
                orders.endOrderConversation(order.getOrderId(), "ORDER_REFUNDED", doneAt);
                String entity = "LISTENING".equals(order.getType()) ? "LISTENING_ORDER" : "CONSULT_ORDER";
                logOrder(entity, order.getOrderId(), order.getStatus(), "REFUNDED", actorAdminId, "ADMIN_REFUND", doneAt);
                notifyUser(order.getUserId(), NotificationRow.USER_TYPE_USER, "ORDER_REFUNDED", "订单已退款",
                        "订单 " + order.getOrderNo() + " 已完成退款，退款金额 ¥" + yuan(row.getAmountCent()), doneAt, "SERVICE_ORDER", order.getOrderId());
                notifyCounselor(order.getCounselorId(), "ORDER_REFUNDED", "订单已退款",
                        "订单 " + order.getOrderNo() + " 已由平台完成退款，未服务时段已释放", doneAt, "SERVICE_ORDER", order.getOrderId());
            }
        } else {
            refunds.moveAdminStatus(row.getId(), RefundService.STATUS_APPROVED, RefundService.STATUS_FAILED,
                    "DONE", null, null, doneAt);
            row.setStatus(RefundService.STATUS_FAILED);
            row.setUpdatedAt(doneAt);
            String msg = result == null ? "null" : result.message();
            logRefund(row.getId(), RefundService.STATUS_APPROVED, RefundService.STATUS_FAILED, actorAdminId,
                    "ADMIN", "REFUND_FAIL:" + msg, doneAt);
            if (order != null && ORDER_TYPE_SERVICE.equals(orderType)) {
                orders.updateRefundStatus(order.getOrderId(), OrderRow.REFUND_FAILED, doneAt);
                notifyUser(order.getUserId(), NotificationRow.USER_TYPE_USER, "ORDER_REFUND_FAILED", "退款失败",
                        "订单 " + order.getOrderNo() + " 退款受理失败，平台将尽快处理", doneAt, "SERVICE_ORDER", order.getOrderId());
            }
        }
    }

    private void loadRefund(RefundOrderRow row) {
        RefundOrderRow fresh = refunds.findById(row.getId());
        if (fresh != null) {
            row.setStatus(fresh.getStatus());
            row.setChannelRefundNo(fresh.getChannelRefundNo());
            row.setUpdatedAt(fresh.getUpdatedAt());
        }
    }

    // ============================================================ 视图/工具

    private Map<String, Object> listItemView(AdminOrderRow r, String plainPhone) {
        boolean assessment = "ASSESSMENT".equals(r.getType());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orderId", assessment ? "A" + r.getOrderId() : String.valueOf(r.getOrderId()));
        m.put("orderNo", r.getOrderNo());
        m.put("type", r.getType());
        m.put("typeLabel", typeLabel(r.getType()));
        m.put("status", r.getStatus());
        m.put("statusLabel", statusLabel(r.getStatus()));
        m.put("userId", r.getUserId());
        m.put("userNickname", r.getUserNickname());
        m.put("phoneMasked", mask(plainPhone));
        m.put("counselorId", r.getCounselorId());
        m.put("counselorName", r.getCounselorName());
        m.put("assessmentId", r.getAssessmentId());
        m.put("assessmentTitle", r.getAssessmentTitle());
        m.put("paidAmountCent", r.getPaidAmountCent() == null ? 0L : r.getPaidAmountCent());
        m.put("paidAmountYuan", yuan(r.getPaidAmountCent()));
        m.put("refundStatus", r.getRefundStatus());
        m.put("paidAt", OrderService.iso(r.getPaidAt()));
        m.put("createdAt", OrderService.iso(r.getCreatedAt()));
        return m;
    }

    private Map<String, Object> orderView(AdminOrderRow r, String plainPhone) {
        boolean assessment = "ASSESSMENT".equals(r.getType());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orderId", assessment ? "A" + r.getOrderId() : String.valueOf(r.getOrderId()));
        m.put("orderNo", r.getOrderNo());
        m.put("type", r.getType());
        m.put("typeLabel", typeLabel(r.getType()));
        m.put("status", r.getStatus());
        m.put("statusLabel", statusLabel(r.getStatus()));
        m.put("userId", r.getUserId());
        m.put("userNickname", r.getUserNickname());
        m.put("phoneMasked", mask(plainPhone));
        m.put("counselorId", r.getCounselorId());
        m.put("counselorName", r.getCounselorName());
        m.put("productId", r.getProductId());
        m.put("packageId", r.getPackageId());
        m.put("assessmentId", r.getAssessmentId());
        m.put("assessmentTitle", r.getAssessmentTitle());
        m.put("serviceMode", r.getServiceMode());
        m.put("serviceModeLabel", OrderService.serviceModeLabel(r.getServiceMode()));
        m.put("contactName", r.getContactName());
        m.put("questionDesc", r.getQuestionDesc());
        m.put("quantity", parseInt(r.getQuantity()));
        m.put("usedCount", parseInt(r.getUsedCount()));
        m.put("unitPriceCent", r.getUnitPriceCent() == null ? 0L : r.getUnitPriceCent());
        m.put("totalAmountCent", r.getTotalAmountCent() == null ? 0L : r.getTotalAmountCent());
        m.put("discountCent", r.getDiscountCent() == null ? 0L : r.getDiscountCent());
        m.put("paidAmountCent", r.getPaidAmountCent() == null ? 0L : r.getPaidAmountCent());
        m.put("commissionRateBp", r.getCommissionRateBp() == null ? 0 : r.getCommissionRateBp());
        m.put("counselorIncomeCent", r.getCounselorIncomeCent() == null ? 0L : r.getCounselorIncomeCent());
        m.put("payChannel", r.getPayChannel());
        m.put("payExpireAt", OrderService.iso(r.getPayExpireAt()));
        m.put("paidAt", OrderService.iso(r.getPaidAt()));
        m.put("confirmedAt", OrderService.iso(r.getConfirmedAt()));
        m.put("completedAt", OrderService.iso(r.getCompletedAt()));
        m.put("submittedAt", OrderService.iso(r.getSubmittedAt()));
        m.put("cancelReason", r.getCancelReason());
        m.put("cancelReasonCode", r.getCancelReasonCode());
        m.put("refundStatus", r.getRefundStatus());
        m.put("createdAt", OrderService.iso(r.getCreatedAt()));
        m.put("updatedAt", OrderService.iso(r.getUpdatedAt()));
        return m;
    }

    private Map<String, Object> paymentView(AdminOrderRow r, boolean assessment) {
        if (assessment) {
            if (r.getPaymentNo() == null && r.getPaidAt() == null) return null;
            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("paymentNo", r.getPaymentNo());
            pm.put("channel", r.getPayChannel());
            pm.put("amountCent", r.getPaidAmountCent() == null ? 0L : r.getPaidAmountCent());
            pm.put("status", r.getPaidAt() == null ? "PENDING" : "SUCCESS");
            pm.put("paidAt", OrderService.iso(r.getPaidAt()));
            return pm;
        }
        PaymentRecordRow p = payments.findSuccessByOrder(r.getOrderId());
        if (p == null) p = payments.findLatestByOrder(r.getOrderId());
        if (p == null) return null;
        Map<String, Object> pm = new LinkedHashMap<>();
        pm.put("paymentId", p.getId());
        pm.put("paymentNo", p.getPaymentNo());
        pm.put("orderId", p.getOrderId());
        pm.put("channel", p.getChannel());
        pm.put("amountCent", p.getAmountCent());
        pm.put("status", p.getStatus());
        pm.put("channelTradeNo", p.getChannelTradeNo());
        pm.put("paidAt", OrderService.iso(p.getPaidAt()));
        pm.put("createdAt", OrderService.iso(p.getCreatedAt()));
        return pm;
    }

    private List<Map<String, Object>> refundViewsFor(AdminOrderRow r) {
        String orderType = "ASSESSMENT".equals(r.getType()) ? ORDER_TYPE_ASSESSMENT : ORDER_TYPE_SERVICE;
        List<Map<String, Object>> out = new ArrayList<>();
        for (RefundOrderRow fr : refunds.listByOrderAndType(r.getOrderId(), orderType)) {
            Map<String, Object> vm = RefundService.view(fr);
            vm.put("orderType", fr.getOrderType());
            vm.put("reviewStage", fr.getReviewStage());
            vm.put("firstReviewerId", fr.getFirstReviewerId());
            vm.put("secondReviewerId", fr.getSecondReviewerId());
            out.add(vm);
        }
        return out;
    }

    private List<Map<String, Object>> timelineView(List<Map<String, Object>> rows) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("fromStatus", r.get("fromState"));
            m.put("toStatus", r.get("toState"));
            m.put("actorId", r.get("actorId"));
            m.put("actorRole", r.get("actorRole"));
            m.put("reason", r.get("reason"));
            Object at = r.get("createdAt");
            m.put("createdAt", at instanceof LocalDateTime ldt ? OrderService.iso(ldt) : at);
            out.add(m);
        }
        return out;
    }

    private Map<String, Object> refundResultView(RefundOrderRow row, Long applicantAdminId) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("refundId", row.getId());
        out.put("refundNo", row.getRefundNo());
        out.put("orderId", row.getOrderId());
        out.put("orderType", row.getOrderType());
        out.put("amountCent", row.getAmountCent());
        out.put("refundType", row.getRefundType());
        out.put("responsibility", row.getResponsibility());
        out.put("status", row.getStatus());
        out.put("statusLabel", RefundService.refundStatusLabel(row.getStatus()));
        out.put("needSecondReview", Boolean.TRUE.equals(row.getNeedSecondReview()));
        out.put("reviewStage", row.getReviewStage());
        out.put("firstReviewerId", row.getFirstReviewerId());
        out.put("secondReviewerId", row.getSecondReviewerId());
        out.put("channelRefundNo", row.getChannelRefundNo());
        out.put("createdAt", OrderService.iso(row.getCreatedAt()));
        out.put("updatedAt", OrderService.iso(row.getUpdatedAt()));
        return out;
    }

    private Map<String, Object> reviewAudit(RefundOrderRow row, long orderId, String orderType, String decision,
                                            String reasonCode, String note, Long reviewerAdminId) {
        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("refundId", row.getId());
        audit.put("refundNo", row.getRefundNo());
        audit.put("orderId", orderId);
        audit.put("orderType", orderType);
        audit.put("decision", decision);
        audit.put("status", row.getStatus());
        audit.put("reasonCode", reasonCode);
        audit.put("note", note);
        audit.put("firstReviewerId", row.getFirstReviewerId());
        audit.put("secondReviewerId", reviewerAdminId);
        audit.put("amountCent", row.getAmountCent());
        audit.put("channelRefundNo", row.getChannelRefundNo());
        return audit;
    }

    private Map<String, Object> dispatchView(AdminDispatchRow r, LocalDateTime now) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("dispatchId", r.getDispatchId());
        m.put("orderId", r.getOrderId());
        m.put("orderNo", r.getOrderNo());
        m.put("counselorId", r.getCounselorId());
        m.put("counselorName", r.getCounselorName());
        m.put("status", r.getStatus());
        m.put("statusLabel", DispatchRecordRow.statusLabel(r.getStatus()));
        LocalDateTime createdAt = r.getCreatedAt();
        LocalDateTime end = r.getAcceptedAt() != null ? r.getAcceptedAt()
                : (r.getTimeoutAt() != null && !DispatchRecordRow.STATUS_WAITING.equals(r.getStatus()) ? r.getTimeoutAt() : now);
        long waitSeconds = createdAt == null ? 0L : Math.max(0L, Duration.between(createdAt, end).getSeconds());
        boolean abnormal = DispatchRecordRow.STATUS_FAILED_TIMEOUT.equals(r.getStatus())
                || (DispatchRecordRow.STATUS_WAITING.equals(r.getStatus()) && r.getTimeoutAt() != null
                && !r.getTimeoutAt().isAfter(now));
        m.put("waitSeconds", waitSeconds);
        m.put("timeoutAt", OrderService.iso(r.getTimeoutAt()));
        m.put("acceptedAt", OrderService.iso(r.getAcceptedAt()));
        m.put("failReason", r.getFailReason());
        m.put("abnormal", abnormal);
        m.put("createdAt", OrderService.iso(createdAt));
        return m;
    }

    private void notifyUser(Long userId, String userType, String type, String title, String body,
                            LocalDateTime now, String refType, Long refId) {
        if (userId == null) return;
        NotificationRow n = new NotificationRow();
        n.setUserId(userId);
        n.setUserType(userType);
        n.setType(type);
        n.setTitle(title);
        n.setBody(body);
        n.setRefType(refType);
        n.setRefId(refId);
        n.setCreatedAt(now);
        orders.insertNotification(n);
    }

    private void notifyCounselor(Long counselorId, String type, String title, String body, LocalDateTime now,
                                 String refType, Long refId) {
        if (counselorId == null) return;
        CounselorRow c = counselors.findById(counselorId);
        if (c == null || c.getUserId() == null) return;
        notifyUser(c.getUserId(), NotificationRow.USER_TYPE_COUNSELOR, type, title, body, now, refType, refId);
    }

    private void logRefund(long refundId, String from, String to, Long actorId, String actorRole, String reason,
                           LocalDateTime now) {
        orders.insertTransitionLog("REFUND_ORDER", refundId, from, to, actorId, actorRole, reason, now);
    }

    private void logOrder(String entityType, long orderId, String from, String to, Long actorId, String reason,
                          LocalDateTime now) {
        orders.insertTransitionLog(entityType, orderId, from, to, actorId, "ADMIN", reason, now);
    }

    private static boolean isResponsibility(String value) {
        for (RefundResponsibility r : RefundResponsibility.values()) if (r.name().equals(value)) return true;
        return false;
    }

    private static String typeLabel(String type) {
        if (type == null) return null;
        return switch (type) {
            case "CONSULT" -> "心理咨询";
            case "LISTENING" -> "在线倾听";
            case "ASSESSMENT" -> "在线测评";
            default -> type;
        };
    }

    private static String statusLabel(String status) {
        if ("IN_PROGRESS".equals(status)) return "未完成";
        return OrderService.statusLabel(status);
    }

    private record OrderRef(boolean assessment, long id) { }

    /**
     * 订单引用解析：数字或 C/L 前缀 → service_order；A{id} / ASSESSMENT-{id} / ASSESSMENT:{id} → assessment_order。
     * allowFallback=true 仅用于详情路径的纯数字定位（先查 service_order 再查 assessment_order）。
     */
    private OrderRef parseOrderRef(String raw, boolean allowFallback) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty()) return null;
        String upper = s.toUpperCase(Locale.ROOT);
        if (upper.startsWith("ASSESSMENT-") || upper.startsWith("ASSESSMENT:")) {
            Long id = parsePositive(upper.substring(upper.indexOf(upper.contains("-") ? "-" : ":") + 1));
            return id == null ? null : new OrderRef(true, id);
        }
        if (upper.startsWith("A") && upper.length() > 1 && Character.isDigit(upper.charAt(1))) {
            Long id = parsePositive(upper.substring(1));
            return id == null ? null : new OrderRef(true, id);
        }
        if (upper.startsWith("C") || upper.startsWith("L")) {
            Long id = parsePositive(upper.substring(1));
            return id == null ? null : new OrderRef(false, id);
        }
        Long id = parsePositive(s);
        return id == null ? null : new OrderRef(false, id);
    }

    private static Long parsePositive(String s) {
        try {
            long v = Long.parseLong(s);
            return v > 0 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private List<String> parseAttachments(Object raw) {
        List<String> out = new ArrayList<>();
        if (raw == null) return out;
        if (raw instanceof List<?> list) {
            for (Object o : list) {
                if (o == null) continue;
                String v = String.valueOf(o).trim();
                if (!v.isEmpty()) out.add(v);
            }
        } else {
            String v = String.valueOf(raw).trim();
            if (!v.isEmpty()) out.add(v);
        }
        if (out.size() > 9) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "attachments 最多 9 个");
        for (String a : out) {
            if (a.length() > 500) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "attachments 单条不能超过 500 字");
        }
        return out;
    }

    private String plainPhone(String cipher) {
        if (cipher == null || cipher.isBlank()) return null;
        try {
            return phoneCipher.decrypt(cipher);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String mask(String plain) {
        if (plain == null || plain.length() < 7) return null;
        return plain.substring(0, 3) + "****" + plain.substring(plain.length() - 4);
    }

    private static String yuan(Long cent) {
        long v = cent == null ? 0L : cent;
        return String.format(Locale.ROOT, "%d.%02d", v / 100, Math.abs(v % 100));
    }

    private static Object parseJsonSafe(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            if (json.trim().startsWith("[")) return JsonUtil.toList(json);
            return JsonUtil.toMap(json);
        } catch (RuntimeException e) {
            return json;
        }
    }

    private static int parseInt(String s) {
        if (s == null || s.isBlank()) return 0;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int parsePage(String raw) {
        if (raw == null || raw.isBlank()) return 1;
        try {
            int p = Integer.parseInt(raw.trim());
            if (p < 1) throw new NumberFormatException();
            return p;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "page 不合法");
        }
    }

    private static Long asLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(o).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String up(Object o) {
        String s = trimToNull(str(o));
        return s == null ? null : s.toUpperCase(Locale.ROOT);
    }
}
