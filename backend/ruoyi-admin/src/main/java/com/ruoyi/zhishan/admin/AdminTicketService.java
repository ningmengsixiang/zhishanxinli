package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.admin.mapper.AdminMapper;
import com.ruoyi.zhishan.admin.mapper.AdminTicketMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.im.ImMessageRow;
import com.ruoyi.zhishan.order.NotificationRow;
import com.ruoyi.zhishan.order.OrderService;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

/**
 * M11-TK047 投诉举报工单与会话调阅（API-ADMIN-20~23）：
 * - 工单列表与处理动作：OPEN→PROCESSING→RESOLVED/REJECTED→CLOSED，OPEN→CLOSED；处理记录只追加、回复用户写通知；
 * - 调阅申请：客服/风控（ACCESS_APPLY）基于工单+订单发起，落 conversation_access_request（REQUESTED）；
 * - 调阅审批：风控合规/超管（ACCESS_REVIEW），申请人不可自审；批准默认 24 小时有效；
 * - 获批只读查看：仅申请人、仅关联订单会话，按内容范围/时间范围过滤；媒体原地址不下发；每次查看写访问日志与 ACCESS_VIEW 审计。
 */
public class AdminTicketService {
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final int PAGE_SIZE = 20;
    public static final int MAX_MESSAGES = 500;

    public static final List<String> TICKET_STATUSES = List.of("OPEN", "PROCESSING", "RESOLVED", "REJECTED", "CLOSED");
    public static final List<String> TICKET_TYPES = List.of("SERVICE_ATTITUDE", "FAKE_QUALIFICATION",
            "CONTENT_VIOLATION", "REFUND_DISPUTE", "OTHER");
    public static final List<String> SOURCE_TYPES = List.of("USER_COMPLAINT", "USER_REPORT", "USER_FEEDBACK", "USER_SUGGESTION", "ORDER_DISPUTE", "CS_CREATED");
    public static final List<String> ACTIONS = List.of("ACCEPT", "RESOLVE", "REJECT", "CLOSE", "REPLY");
    public static final List<String> SCOPES = List.of("TEXT", "IMAGE", "VOICE", "CALL");
    public static final List<String> TIME_RANGES = List.of("ALL", "24H", "7D", "30D");

    private static final Map<String, String> TICKET_STATUS_LABELS = Map.of(
            "OPEN", "待处理", "PROCESSING", "处理中", "RESOLVED", "已解决", "REJECTED", "已驳回", "CLOSED", "已关闭");
    private static final Map<String, String> TICKET_TYPE_LABELS = Map.of(
            "SERVICE_ATTITUDE", "服务态度", "FAKE_QUALIFICATION", "资质造假", "CONTENT_VIOLATION", "内容违规",
            "REFUND_DISPUTE", "退款纠纷", "OTHER", "其他");
    private static final Map<String, String> SOURCE_LABELS = Map.of(
            "USER_COMPLAINT", "用户投诉", "USER_REPORT", "用户举报", "USER_FEEDBACK", "意见反馈", "USER_SUGGESTION", "投诉建议", "ORDER_DISPUTE", "订单纠纷", "CS_CREATED", "客服代建");

    private final AdminService admin;
    private final AdminTicketMapper mapper;
    private final AdminMapper adminMapper;
    private final OrderMapper orders;
    private final Clock clock;
    private final long firstResponseHours;
    private final long resolveHours;
    private final long accessExpireHours;

    public AdminTicketService(AdminService admin, AdminTicketMapper mapper, AdminMapper adminMapper, OrderMapper orders,
                              Clock clock, long firstResponseHours, long resolveHours, long accessExpireHours) {
        this.admin = admin;
        this.mapper = mapper;
        this.adminMapper = adminMapper;
        this.orders = orders;
        this.clock = clock;
        this.firstResponseHours = firstResponseHours;
        this.resolveHours = resolveHours;
        this.accessExpireHours = accessExpireHours;
    }

    // ============================================================ API-ADMIN-20 工单列表

    public Map<String, Object> listTickets(String statusRaw, String typeRaw, String sourceTypeRaw, String orderIdRaw,
                                           String pageRaw) {
        admin.requirePermission("TICKET_READ");
        int page = parsePage(pageRaw);
        String status = up(statusRaw);
        if (status != null && !TICKET_STATUSES.contains(status)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "status 不合法");
        }
        String type = up(typeRaw);
        if (type != null && !TICKET_TYPES.contains(type)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "type 不合法");
        }
        String sourceType = up(sourceTypeRaw);
        if (sourceType != null && !SOURCE_TYPES.contains(sourceType)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "sourceType 不合法");
        }
        Long orderId = parseOptionalPositive(orderIdRaw, "orderId 不合法");
        LocalDateTime now = now();
        int total = mapper.countTickets(status, type, sourceType, orderId);
        int offset = (page - 1) * PAGE_SIZE;
        List<Map<String, Object>> items = new ArrayList<>();
        for (AdminTicketRow r : mapper.listTickets(status, type, sourceType, orderId, offset, PAGE_SIZE)) {
            items.add(ticketView(r, now));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("page", page);
        out.put("pageSize", PAGE_SIZE);
        out.put("hasMore", offset + items.size() < total);
        return out;
    }

    // ============================================================ API-ADMIN-20 工单处理 / 结论 / 回复

    @Transactional
    public Map<String, Object> ticketAction(String idRaw, Map<String, Object> rawBody, String traceId) {
        AdminContextHolder.AdminContext ctx = admin.requirePermission("TICKET_WRITE");
        Map<String, Object> body = rawBody == null ? Map.of() : rawBody;
        AdminTicketRow ticket = resolveTicket(idRaw);
        if (ticket == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "工单不存在");
        String action = up(body.get("action"));
        if (action == null || !ACTIONS.contains(action)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "action 不合法");
        }
        String conclusion = trimToNull(str(body.get("conclusion")));
        String note = trimToNull(str(body.get("note")));
        String reply = trimToNull(str(body.get("reply")));
        if (conclusion != null && conclusion.length() > 500) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "conclusion 不能超过 500 字");
        }
        if (note != null && note.length() > 1000) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "note 不能超过 1000 字");
        }
        if (reply != null && reply.length() > 1000) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "reply 不能超过 1000 字");
        }

        LocalDateTime now = now();
        String fromStatus = ticket.getStatus();
        String toStatus = fromStatus;
        String eventContent;
        boolean notifyReply = reply != null;
        String notifyType = "TICKET_REPLY";
        String notifyTitle = "工单回复";
        String notifyBody = reply;

        switch (action) {
            case "ACCEPT" -> {
                if (!"OPEN".equals(fromStatus)) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "工单状态不允许该操作");
                if (mapper.acceptTicket(ticket.getId(), ctx.adminId(), now) == 0) {
                    throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "工单状态不允许该操作");
                }
                if (reply != null) {
                    if (mapper.replyTicket(ticket.getId(), ctx.adminId(), reply, now) == 0) {
                        throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "工单状态不允许该操作");
                    }
                }
                toStatus = "PROCESSING";
                eventContent = note != null ? note : (reply != null ? reply : "客服接单");
            }
            case "RESOLVE", "REJECT" -> {
                if (!"PROCESSING".equals(fromStatus)) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "工单状态不允许该操作");
                if (conclusion == null || note == null) {
                    if ("REJECT".equals(action)) {
                        throw new ApiException(ErrorCode.REVIEW_REASON_REQUIRED, "请填写驳回结论与说明");
                    }
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写处理结论与处理记录");
                }
                int moved = "RESOLVE".equals(action)
                        ? mapper.resolveTicket(ticket.getId(), ctx.adminId(), conclusion, reply, now)
                        : mapper.rejectTicket(ticket.getId(), ctx.adminId(), conclusion, reply, now);
                if (moved == 0) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "工单状态不允许该操作");
                toStatus = "RESOLVE".equals(action) ? "RESOLVED" : "REJECTED";
                eventContent = note;
                notifyReply = true;
                notifyType = "TICKET_RESULT";
                notifyTitle = "工单处理结果";
                notifyBody = reply != null ? reply : conclusion;
            }
            case "CLOSE" -> {
                if (!"OPEN".equals(fromStatus) && !"RESOLVED".equals(fromStatus) && !"REJECTED".equals(fromStatus)) {
                    throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "工单状态不允许该操作");
                }
                if (note == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写关闭原因");
                if (mapper.closeTicket(ticket.getId(), fromStatus, ctx.adminId(), reply, now) == 0) {
                    throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "工单状态不允许该操作");
                }
                toStatus = "CLOSED";
                eventContent = note;
            }
            default -> { // REPLY
                if ("CLOSED".equals(fromStatus)) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "工单状态不允许该操作");
                if (reply == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写回复内容");
                if (mapper.replyTicket(ticket.getId(), ctx.adminId(), reply, now) == 0) {
                    throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "工单状态不允许该操作");
                }
                eventContent = reply;
            }
        }

        TicketEventRow event = new TicketEventRow();
        event.setTicketId(ticket.getId());
        event.setAction(action);
        event.setOperatorType("ADMIN");
        event.setOperatorId(ctx.adminId());
        event.setContent(eventContent);
        event.setCreatedAt(now);
        mapper.insertTicketEvent(event);

        if (notifyReply && ticket.getUserId() != null) {
            notifyUser(ticket.getUserId(), notifyType, notifyTitle, notifyBody, now, ticket.getId());
        }

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("ticketId", ticket.getId());
        detail.put("ticketNo", ticket.getTicketNo());
        detail.put("action", action);
        detail.put("fromStatus", fromStatus);
        detail.put("toStatus", toStatus);
        detail.put("conclusion", conclusion);
        detail.put("note", note);
        detail.put("reply", reply);
        detail.put("handlerAdminId", ctx.adminId());
        admin.recordAudit("TICKET_ACTION", "TICKET", String.valueOf(ticket.getId()), JsonUtil.toJson(detail), traceId);

        AdminTicketRow saved = mapper.findTicketById(ticket.getId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ticket", ticketView(saved, now));
        return out;
    }

    // ============================================================ API-ADMIN-21 提交会话调阅申请

    @Transactional
    public Map<String, Object> createAccessRequest(Map<String, Object> rawBody, String traceId) {
        AdminContextHolder.AdminContext ctx = admin.requirePermission("ACCESS_APPLY");
        Map<String, Object> body = rawBody == null ? Map.of() : rawBody;
        AdminTicketRow ticket = resolveTicket(trimToNull(str(body.get("ticketId"))));
        if (ticket == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "工单不存在");
        Long orderId = parseOrderId(body.get("orderId"));
        if (orderId == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "orderId 不合法");
        if (mapper.countServiceOrder(orderId) == 0) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单不存在");
        if (ticket.getOrderId() != null && !ticket.getOrderId().equals(orderId)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单与工单不匹配");
        }
        String reason = trimToNull(str(body.get("reason")));
        if (reason == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写调阅原因");
        if (reason.length() > 500) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "reason 不能超过 500 字");
        List<String> scope = parseScope(body.get("scope"));
        if (scope.isEmpty()) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "scope 不合法");
        String timeRange = up(body.get("timeRange"));
        if (timeRange == null || !TIME_RANGES.contains(timeRange)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "timeRange 不合法");
        }
        Long sessionId = mapper.findOrderConversationId(orderId);
        if (sessionId == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单会话不存在");
        if (mapper.countPendingAccess(ticket.getId(), orderId) > 0) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "该工单存在待审批的调阅申请");
        }
        LocalDateTime now = now();
        AdminAccessRequestRow row = new AdminAccessRequestRow();
        row.setRequestNo("TMP" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        row.setTicketId(ticket.getId());
        row.setOrderId(orderId);
        row.setSessionId(sessionId);
        row.setApplicantId(ctx.adminId());
        row.setReason(reason);
        row.setScope(JsonUtil.toJson(scope));
        row.setTimeRange(timeRange);
        row.setStatus("REQUESTED");
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        mapper.insertAccessRequest(row);
        String requestNo = "AR" + now.format(DAY) + String.format("%06d", row.getId());
        mapper.updateAccessRequestNo(row.getId(), requestNo, now);
        row.setRequestNo(requestNo);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("requestId", row.getId());
        detail.put("requestNo", requestNo);
        detail.put("ticketId", ticket.getId());
        detail.put("ticketNo", ticket.getTicketNo());
        detail.put("orderId", orderId);
        detail.put("sessionId", sessionId);
        detail.put("scope", scope);
        detail.put("timeRange", timeRange);
        detail.put("reason", reason);
        detail.put("applicantId", ctx.adminId());
        admin.recordAudit("ACCESS_APPLY", "ACCESS_REQUEST", String.valueOf(row.getId()), JsonUtil.toJson(detail), traceId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("requestId", row.getId());
        out.put("requestNo", requestNo);
        out.put("ticketId", ticket.getId());
        out.put("ticketNo", ticket.getTicketNo());
        out.put("orderId", orderId);
        out.put("sessionId", sessionId);
        out.put("applicantId", ctx.adminId());
        out.put("status", "REQUESTED");
        out.put("reason", reason);
        out.put("scope", scope);
        out.put("timeRange", timeRange);
        out.put("createdAt", OrderService.iso(now));
        return out;
    }

    // ============================================================ API-ADMIN-22 审批会话调阅申请

    @Transactional
    public Map<String, Object> reviewAccessRequest(String idRaw, Map<String, Object> rawBody, String traceId) {
        AdminContextHolder.AdminContext ctx = admin.requirePermission("ACCESS_REVIEW");
        Map<String, Object> body = rawBody == null ? Map.of() : rawBody;
        AdminAccessRequestRow row = resolveAccess(idRaw);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "调阅申请不存在");
        String decision = up(body.get("decision"));
        if (!"APPROVE".equals(decision) && !"REJECT".equals(decision)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "decision 不合法");
        }
        String note = trimToNull(str(body.get("note")));
        if (note != null && note.length() > 500) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "note 不能超过 500 字");
        }
        if ("REJECT".equals(decision) && note == null) {
            throw new ApiException(ErrorCode.REVIEW_REASON_REQUIRED, "请填写驳回原因");
        }
        if (!"REQUESTED".equals(row.getStatus())) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "调阅申请状态不允许该操作");
        }
        if (row.getApplicantId() != null && row.getApplicantId().equals(ctx.adminId())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "申请人不可审批本人调阅申请");
        }
        LocalDateTime now = now();
        LocalDateTime expiresAt = null;
        int moved;
        if ("APPROVE".equals(decision)) {
            expiresAt = now.plusHours(accessExpireHours);
            moved = mapper.approveAccessRequest(row.getId(), ctx.adminId(), note, expiresAt, now);
        } else {
            moved = mapper.rejectAccessRequest(row.getId(), ctx.adminId(), note, now);
        }
        if (moved == 0) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "调阅申请状态不允许该操作");
        row.setStatus("APPROVE".equals(decision) ? "APPROVED" : "REJECTED");
        row.setApproverId(ctx.adminId());
        row.setReviewNote(note);
        row.setApprovedAt("APPROVE".equals(decision) ? now : null);
        row.setExpiresAt(expiresAt);
        row.setUpdatedAt(now);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("requestId", row.getId());
        detail.put("requestNo", row.getRequestNo());
        detail.put("ticketId", row.getTicketId());
        detail.put("orderId", row.getOrderId());
        detail.put("decision", decision);
        detail.put("status", row.getStatus());
        detail.put("note", note);
        detail.put("applicantId", row.getApplicantId());
        detail.put("approverId", ctx.adminId());
        detail.put("expiresAt", OrderService.iso(expiresAt));
        admin.recordAudit("ACCESS_REVIEW", "ACCESS_REQUEST", String.valueOf(row.getId()), JsonUtil.toJson(detail), traceId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("requestId", row.getId());
        out.put("requestNo", row.getRequestNo());
        out.put("status", row.getStatus());
        out.put("expiresAt", OrderService.iso(expiresAt));
        out.put("approverId", ctx.adminId());
        out.put("reviewedAt", OrderService.iso(now));
        out.put("note", note);
        return out;
    }

    // ============================================================ API-ADMIN-23 获批只读查看会话消息

    @Transactional(noRollbackFor = ApiException.class)
    public Map<String, Object> viewConversationMessages(String conversationIdRaw, String requestIdRaw,
                                                        String ip, String ua, String traceId) {
        AdminContextHolder.AdminContext ctx = admin.requirePermission("ACCESS_APPLY");
        Long conversationId = parseOptionalPositive(conversationIdRaw, "会话不存在");
        AdminAccessRequestRow req = resolveAccess(trimToNull(requestIdRaw));
        if (req == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "调阅申请不存在");
        if (conversationId == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "会话不存在");
        LocalDateTime now = now();
        switch (req.getStatus()) {
            case "REQUESTED", "REJECTED", "REVOKED" ->
                    throw new ApiException(ErrorCode.ACCESS_NOT_APPROVED, "调阅未审批，无权查看");
            case "EXPIRED" -> throw new ApiException(ErrorCode.ACCESS_EXPIRED, "调阅授权已过期，请重新申请");
            case "APPROVED" -> {
                if (req.getExpiresAt() == null || !req.getExpiresAt().isAfter(now)) {
                    mapper.markAccessExpired(req.getId(), now);
                    throw new ApiException(ErrorCode.ACCESS_EXPIRED, "调阅授权已过期，请重新申请");
                }
            }
            default -> throw new ApiException(ErrorCode.ACCESS_NOT_APPROVED, "调阅未审批，无权查看");
        }
        if (req.getApplicantId() == null || !req.getApplicantId().equals(ctx.adminId())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅申请人可查看调阅内容");
        }
        if (!conversationId.equals(req.getSessionId())) {
            throw new ApiException(ErrorCode.ACCESS_NOT_APPROVED, "调阅未审批，无权查看");
        }
        Long convOrderId = mapper.findConversationOrderId(conversationId);
        if (convOrderId == null || !convOrderId.equals(req.getOrderId())) {
            throw new ApiException(ErrorCode.ACCESS_NOT_APPROVED, "调阅未审批，无权查看");
        }

        List<String> scope = parseStoredScope(req.getScope());
        Set<String> allowedTypes = allowedMessageTypes(scope);
        LocalDateTime since = since(req.getTimeRange(), now);
        List<ImMessageRow> raw = mapper.listMessagesForAccess(conversationId, since);
        boolean truncated = raw.size() > MAX_MESSAGES;
        if (truncated) raw = raw.subList(0, MAX_MESSAGES);
        List<Map<String, Object>> messages = new ArrayList<>();
        Integer seqFrom = null;
        Integer seqTo = null;
        for (ImMessageRow m : raw) {
            if (!allowedTypes.contains(m.getType())) continue;
            messages.add(messageView(m));
            if (m.getSeq() != null) {
                seqFrom = seqFrom == null ? m.getSeq() : Math.min(seqFrom, m.getSeq());
                seqTo = seqTo == null ? m.getSeq() : Math.max(seqTo, m.getSeq());
            }
        }

        AdminUserRow actor = adminMapper.findAdminById(ctx.adminId());
        String displayName = actor == null || actor.getDisplayName() == null ? "管理员" : actor.getDisplayName();
        String loginName = actor == null || actor.getLoginName() == null ? "admin" : actor.getLoginName();
        String watermarkText = displayName + "(" + loginName + ") " + now.format(STAMP) + " " + req.getRequestNo();
        String watermarkToken = "WM." + req.getId() + "." + ctx.adminId() + "." + clock.millis() + "."
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        mapper.insertAccessLog(req.getId(), ctx.adminId(), conversationId, "VIEW", seqFrom, seqTo,
                cut(ip, 64), cut(ua, 255), now);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("requestId", req.getId());
        detail.put("requestNo", req.getRequestNo());
        detail.put("ticketId", req.getTicketId());
        detail.put("orderId", req.getOrderId());
        detail.put("conversationId", conversationId);
        detail.put("messageCount", messages.size());
        detail.put("seqFrom", seqFrom);
        detail.put("seqTo", seqTo);
        detail.put("watermarkToken", watermarkToken);
        admin.recordAudit("ACCESS_VIEW", "ACCESS_REQUEST", String.valueOf(req.getId()), JsonUtil.toJson(detail), traceId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("requestId", req.getId());
        out.put("requestNo", req.getRequestNo());
        out.put("conversationId", conversationId);
        out.put("readOnly", true);
        out.put("watermarkToken", watermarkToken);
        out.put("watermarkText", watermarkText);
        out.put("messages", messages);
        out.put("scope", scope);
        out.put("timeRange", req.getTimeRange());
        out.put("expiresAt", OrderService.iso(req.getExpiresAt()));
        out.put("generatedAt", OrderService.iso(now));
        out.put("truncated", truncated);
        return out;
    }

    // ============================================================ views / helpers

    private Map<String, Object> ticketView(AdminTicketRow r, LocalDateTime now) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ticketId", r.getId());
        m.put("ticketNo", r.getTicketNo());
        m.put("userId", r.getUserId());
        m.put("userNickname", r.getUserNickname());
        m.put("sourceType", r.getSourceType());
        m.put("sourceLabel", SOURCE_LABELS.getOrDefault(r.getSourceType(), r.getSourceType()));
        m.put("orderId", r.getOrderId());
        m.put("sessionId", r.getSessionId());
        m.put("type", r.getType());
        m.put("typeLabel", TICKET_TYPE_LABELS.getOrDefault(r.getType(), r.getType()));
        m.put("title", r.getTitle());
        m.put("content", r.getContent());
        m.put("attachments", JsonUtil.toList(r.getAttachments()));
        m.put("status", r.getStatus());
        m.put("statusLabel", TICKET_STATUS_LABELS.getOrDefault(r.getStatus(), r.getStatus()));
        m.put("handlerAdminId", r.getHandlerAdminId());
        m.put("handlerName", r.getHandlerName());
        m.put("conclusion", r.getConclusion());
        m.put("reply", r.getReplyText());
        m.put("repliedAt", OrderService.iso(r.getRepliedAt()));
        LocalDateTime firstDue = r.getSlaFirstResponseAt() != null ? r.getSlaFirstResponseAt()
                : (r.getCreatedAt() == null ? null : r.getCreatedAt().plusHours(firstResponseHours));
        LocalDateTime resolveDue = r.getSlaResolveAt() != null ? r.getSlaResolveAt()
                : (r.getCreatedAt() == null ? null : r.getCreatedAt().plusHours(resolveHours));
        boolean active = "OPEN".equals(r.getStatus()) || "PROCESSING".equals(r.getStatus());
        m.put("slaFirstResponseAt", OrderService.iso(firstDue));
        m.put("slaResolveAt", OrderService.iso(resolveDue));
        m.put("firstResponseOverdue", active && r.getFirstRespondedAt() == null && firstDue != null && now.isAfter(firstDue));
        m.put("resolveOverdue", active && r.getResolvedAt() == null && resolveDue != null && now.isAfter(resolveDue));
        m.put("firstRespondedAt", OrderService.iso(r.getFirstRespondedAt()));
        m.put("resolvedAt", OrderService.iso(r.getResolvedAt()));
        m.put("closedAt", OrderService.iso(r.getClosedAt()));
        m.put("createdAt", OrderService.iso(r.getCreatedAt()));
        m.put("updatedAt", OrderService.iso(r.getUpdatedAt()));
        List<Map<String, Object>> events = new ArrayList<>();
        for (TicketEventRow e : mapper.listTicketEvents(r.getId())) {
            Map<String, Object> ev = new LinkedHashMap<>();
            ev.put("eventId", e.getId());
            ev.put("action", e.getAction());
            ev.put("operatorType", e.getOperatorType());
            ev.put("operatorId", e.getOperatorId());
            ev.put("operatorName", e.getOperatorName());
            ev.put("content", e.getContent());
            ev.put("attachments", JsonUtil.toList(e.getAttachments()));
            ev.put("createdAt", OrderService.iso(e.getCreatedAt()));
            events.add(ev);
        }
        m.put("events", events);
        return m;
    }

    private Map<String, Object> messageView(ImMessageRow m) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("messageId", m.getId());
        v.put("seq", m.getSeq());
        v.put("senderId", m.getSenderId());
        v.put("senderRole", m.getSenderRole());
        v.put("type", m.getType());
        v.put("createdAt", OrderService.iso(m.getCreatedAt()));
        v.put("recalled", m.getRecalledAt() != null);
        switch (m.getType()) {
            case ImMessageRow.TYPE_IMAGE -> {
                v.put("content", mediaPlaceholder("IMAGE", m.getContent()));
                v.put("mediaRestricted", true);
            }
            case ImMessageRow.TYPE_VOICE -> {
                v.put("content", mediaPlaceholder("VOICE", m.getContent()));
                v.put("mediaRestricted", true);
            }
            default -> {
                v.put("content", m.getContent());
                v.put("mediaRestricted", false);
            }
        }
        return v;
    }

    /** 调阅响应不下发原始媒体下载地址，仅返回受限元信息（短时签名/水印媒体由后续网关单独签发，见 DCF-021）。 */
    private String mediaPlaceholder(String type, String stored) {
        Map<String, Object> meta = JsonUtil.toMap(stored);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("type", type);
        out.put("mediaAccess", "WATERMARK_ONLY");
        if ("IMAGE".equals(type)) {
            Object urls = meta.get("urls");
            out.put("imageCount", urls instanceof List<?> l ? l.size() : 0);
        } else {
            out.put("durationSec", meta.get("durationSec"));
        }
        return JsonUtil.toJson(out);
    }

    private void notifyUser(long userId, String type, String title, String body, LocalDateTime now, long ticketId) {
        NotificationRow n = new NotificationRow();
        n.setUserId(userId);
        n.setUserType(NotificationRow.USER_TYPE_USER);
        n.setType(type);
        n.setTitle(title);
        n.setBody(body);
        n.setRefType("TICKET");
        n.setRefId(ticketId);
        n.setCreatedAt(now);
        orders.insertNotification(n);
    }

    private AdminTicketRow resolveTicket(String raw) {
        String s = trimToNull(raw);
        if (s == null) return null;
        try {
            long id = Long.parseLong(s);
            if (id <= 0) return null;
            return mapper.findTicketById(id);
        } catch (NumberFormatException e) {
            if (s.length() > 32) return null;
            return mapper.findTicketByNo(s);
        }
    }

    private AdminAccessRequestRow resolveAccess(String raw) {
        String s = trimToNull(raw);
        if (s == null) return null;
        try {
            long id = Long.parseLong(s);
            if (id <= 0) return null;
            return mapper.findAccessById(id);
        } catch (NumberFormatException e) {
            if (s.length() > 32) return null;
            return mapper.findAccessByNo(s);
        }
    }

    private List<String> parseScope(Object raw) {
        List<String> tokens = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object o : list) if (o != null) tokens.add(String.valueOf(o));
        } else if (raw != null) {
            String s = String.valueOf(raw).trim();
            if (s.startsWith("[")) {
                for (Object o : JsonUtil.toList(s)) if (o instanceof String str) tokens.add(str);
            } else {
                for (String part : s.split("[,;\\s]+")) tokens.add(part);
            }
        }
        Set<String> out = new LinkedHashSet<>();
        for (String t : tokens) {
            String v = up(t);
            if (v == null) continue;
            if ("ALL".equals(v)) {
                out.addAll(SCOPES);
            } else if (SCOPES.contains(v)) {
                out.add(v);
            } else {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "scope 不合法");
            }
        }
        return new ArrayList<>(out);
    }

    private List<String> parseStoredScope(String json) {
        List<String> out = new ArrayList<>();
        for (Object o : JsonUtil.toList(json)) if (o != null) out.add(String.valueOf(o));
        return out;
    }

    private Set<String> allowedMessageTypes(List<String> scope) {
        Set<String> out = new LinkedHashSet<>();
        for (String s : scope) {
            switch (s) {
                case "TEXT" -> {
                    out.add(ImMessageRow.TYPE_TEXT);
                    out.add(ImMessageRow.TYPE_SYSTEM_TIP);
                    out.add(ImMessageRow.TYPE_ORDER_CARD);
                }
                case "IMAGE" -> out.add(ImMessageRow.TYPE_IMAGE);
                case "VOICE" -> out.add(ImMessageRow.TYPE_VOICE);
                case "CALL" -> out.add(ImMessageRow.TYPE_CALL_RECORD);
                default -> { }
            }
        }
        return out;
    }

    private LocalDateTime since(String timeRange, LocalDateTime now) {
        if (timeRange == null) return null;
        return switch (timeRange) {
            case "24H" -> now.minusHours(24);
            case "7D" -> now.minusDays(7);
            case "30D" -> now.minusDays(30);
            default -> null;
        };
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
    }

    private static int parsePage(String raw) {
        String s = trimToNull(raw);
        if (s == null) return 1;
        try {
            int p = Integer.parseInt(s);
            if (p < 1) throw new NumberFormatException();
            return p;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "page 不合法");
        }
    }

    private static Long parseOptionalPositive(String raw, String msg) {
        String s = trimToNull(raw);
        if (s == null) return null;
        try {
            long v = Long.parseLong(s);
            if (v <= 0) throw new NumberFormatException();
            return v;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, msg);
        }
    }

    private static Long parseOrderId(Object raw) {
        String s = trimToNull(str(raw));
        if (s == null) return null;
        String t = s.toUpperCase(Locale.ROOT);
        if (t.length() > 1 && (t.charAt(0) == 'C' || t.charAt(0) == 'L') && t.substring(1).chars().allMatch(Character::isDigit)) {
            t = t.substring(1);
        }
        try {
            long v = Long.parseLong(t);
            return v > 0 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String str(Object v) { return v == null ? null : String.valueOf(v); }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String up(Object v) {
        String s = trimToNull(str(v));
        return s == null ? null : s.toUpperCase(Locale.ROOT);
    }

    private static String cut(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
