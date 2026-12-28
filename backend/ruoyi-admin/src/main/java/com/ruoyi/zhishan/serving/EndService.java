package com.ruoyi.zhishan.serving;

import com.ruoyi.zhishan.notify.NotifyEventPublisher;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.enums.ConsultOrderStatus;
import com.ruoyi.zhishan.common.enums.EndReason;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.SessionGuard;
import com.ruoyi.zhishan.im.mapper.ImMapper;
import com.ruoyi.zhishan.order.NotificationRow;
import com.ruoyi.zhishan.order.OrderAppointmentRow;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.serving.mapper.ServiceSessionMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;

/**
 * 结束服务与咨询记录（TK-030；API-SESSION-12 / API-ORDER-09 / API-ORDER-10；PRD 5.4.3 / 7.5 / 7.6；TC-END-01）。
 * - 结束服务：咨询订单仅咨询师可结束；倾听订单双方均可；仅 SERVING 服务中会话可结束（结束只读 / 未开始 / 已结束分别 409）。
 *   结束后会话 ENDED + read_only=1、end_reason、订单转 PENDING_EVALUATE、预约 DONE、系统提示 + 用户评价通知。
 * - 咨询记录：仅该订单咨询师可提交（AUTH_FORBIDDEN）；payload 必填字段对齐 PRD 5.4.3 带 * 项：
 *   clientName / gender / age / occupation / maritalStatus / familyBackground / problemDesc / summary（topic 可选）；
 *   同一预约仅可提交一次；提交后若订单仍 PENDING_CONSULT 立即结束服务并转待评价，已到期自动结束的订单保持 PENDING_EVALUATE。
 * - 查看咨询记录：仅订单双方（用户本人 / 该订单咨询师），按提交时间倒序。
 */
public class EndService {
    public static final List<String> REQUIRED_RECORD_FIELDS = List.of(
            "clientName", "gender", "age", "occupation", "maritalStatus", "familyBackground", "problemDesc", "summary");

    private final ServiceSessionMapper sessions;
    private final ImMapper im;
    private final OrderMapper orders;
    private final SessionGuard guard;
    private final ServiceTimerService timer;
    private final CounselorMapper counselors;
    private final Clock clock;
    /** M8 推送占位：服务结束 → SERVICE_ENDED；默认 noop 兼容旧装配。 */
    private final NotifyEventPublisher events;

    public EndService(ServiceSessionMapper sessions, ImMapper im, OrderMapper orders, SessionGuard guard,
                      ServiceTimerService timer, CounselorMapper counselors, Clock clock) {
        this(sessions, im, orders, guard, timer, counselors, clock, NotifyEventPublisher.noop());
    }

    public EndService(ServiceSessionMapper sessions, ImMapper im, OrderMapper orders, SessionGuard guard,
                      ServiceTimerService timer, CounselorMapper counselors, Clock clock, NotifyEventPublisher events) {
        this.sessions = sessions;
        this.im = im;
        this.orders = orders;
        this.guard = guard;
        this.timer = timer;
        this.counselors = counselors;
        this.clock = clock;
        this.events = events == null ? NotifyEventPublisher.noop() : events;
    }

    // ------------------------------------------------------------------ 结束服务（API-SESSION-12）

    @Transactional
    public Map<String, Object> end(long userId, long sessionId) {
        SessionGuard.Participant p = guard.requireParticipant(userId, sessionId);
        ImConversationRow conv = p.conv();
        if (!ImConversationRow.TYPE_ORDER.equals(conv.getType())) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "仅订单会话支持结束服务");
        }
        timer.refresh(conv);
        LocalDateTime now = ServingSupport.nowLocal(clock);
        OrderRow order = conv.getOrderId() == null ? null : orders.findById(conv.getOrderId());
        if (order == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单不存在");
        boolean counselor = SessionGuard.ROLE_COUNSELOR.equals(p.role());
        if ("CONSULT".equals(order.getType()) && !counselor) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "咨询订单仅咨询师可结束服务");
        }
        if (Boolean.TRUE.equals(conv.getReadOnly()) || ImConversationRow.STATUS_ENDED.equals(conv.getStatus())) {
            throw new ApiException(ErrorCode.SESSION_READ_ONLY, SessionGuard.READ_ONLY_MSG);
        }
        if (!ImConversationRow.STATUS_SERVING.equals(conv.getStatus())) {
            throw new ApiException(ErrorCode.CALL_OUTSIDE_SERVICE, SessionGuard.OUTSIDE_SERVICE_MSG);
        }
        String reason = counselor ? EndReason.COUNSELOR_ENDED.name() : EndReason.USER_ENDED.name();
        if (!timer.finishService(conv, reason, userId, p.role(), now)) {
            throw new ApiException(ErrorCode.SESSION_READ_ONLY, SessionGuard.READ_ONLY_MSG);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sessionId", sessionId);
        out.put("orderId", order.getId());
        out.put("orderNo", order.getOrderNo());
        out.put("status", ImConversationRow.STATUS_ENDED);
        out.put("readOnly", true);
        out.put("endReason", reason);
        out.put("endedAt", ServingSupport.iso(now));
        out.put("orderStatus", "PENDING_EVALUATE");
        out.put("evaluationAvailable", true);
        return out;
    }

    // ------------------------------------------------------------------ 提交咨询记录（API-ORDER-09）

    @Transactional
    public Map<String, Object> submitRecord(long userId, long orderId, Map<String, Object> body) {
        Map<String, Object> in = body == null ? Map.of() : body;
        OrderRow order = orders.findById(orderId);
        if (order == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单不存在");
        CounselorRow c = counselors.findByUserId(userId);
        if (c == null || order.getCounselorId() == null || !order.getCounselorId().equals(c.getId())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权操作该订单");
        }
        if (!"CONSULT".equals(order.getType())) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "仅咨询订单支持提交咨询记录");
        }
        LocalDateTime now = ServingSupport.nowLocal(clock);
        if (!ConsultOrderStatus.PENDING_CONSULT.name().equals(order.getStatus())
                && !ConsultOrderStatus.PENDING_EVALUATE.name().equals(order.getStatus())) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
        }
        Long appointmentId = asLong(in.get("appointmentId"));
        List<OrderAppointmentRow> appts = orders.listAppointments(orderId);
        OrderAppointmentRow target = null;
        if (appointmentId != null) {
            for (OrderAppointmentRow a : appts) if (a.getId() != null && a.getId().equals(appointmentId)) target = a;
            if (target == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "预约不存在");
        } else {
            for (OrderAppointmentRow a : appts) if ("SERVING".equals(a.getStatus())) target = a;
            if (target == null) {
                for (OrderAppointmentRow a : appts) if (!"CANCELED".equals(a.getStatus())) target = a;
            }
        }
        Long apptId = target == null ? null : target.getId();
        if (apptId != null && sessions.findRecordByAppointment(orderId, apptId) != null) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "该预约已提交咨询记录，请勿重复提交");
        }
        Object payloadRaw = in.get("payload");
        if (!(payloadRaw instanceof Map<?, ?> payloadMap) || payloadMap.isEmpty()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "缺少咨询记录 payload");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : payloadMap.entrySet()) payload.put(String.valueOf(e.getKey()), e.getValue());
        for (String key : REQUIRED_RECORD_FIELDS) {
            Object v = payload.get(key);
            if (v == null || String.valueOf(v).trim().isEmpty()) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询记录缺少必填项：" + key);
            }
        }
        CounselingRecordRow row = new CounselingRecordRow();
        row.setOrderId(orderId);
        row.setAppointmentId(apptId);
        row.setCounselorId(c.getId());
        row.setPayload(JsonUtil.toJson(payload));
        row.setSubmittedAt(now);
        sessions.insertRecord(row);

        if (ConsultOrderStatus.PENDING_CONSULT.name().equals(order.getStatus())) {
            ImConversationRow conv = im.findOrderConversation(orderId);
            if (conv != null) {
                timer.refresh(conv);
                if (!ImConversationRow.STATUS_ENDED.equals(conv.getStatus())) {
                    timer.finishService(conv, EndReason.COUNSELOR_ENDED.name(), userId, SessionGuard.ROLE_COUNSELOR, now);
                }
            }
            if (sessions.markPendingEvaluate(orderId, now) == 1) {
                ServingSupport.log(orders, "CONSULT_ORDER", orderId, ConsultOrderStatus.PENDING_CONSULT.name(),
                        ConsultOrderStatus.PENDING_EVALUATE.name(), userId, SessionGuard.ROLE_COUNSELOR, "SERVICE_END", now);
                ServingSupport.notifyUser(orders, order.getUserId(), NotificationRow.USER_TYPE_USER, "SERVICE_ENDED",
                        "服务已结束", "订单 " + order.getOrderNo() + " 已提交咨询记录，请对本次服务进行评价", orderId, now, events);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("recordId", row.getId());
        out.put("orderId", orderId);
        out.put("appointmentId", apptId);
        out.put("counselorId", c.getId());
        out.put("submittedAt", ServingSupport.iso(now));
        out.put("orderStatus", "PENDING_EVALUATE");
        out.put("evaluationAvailable", true);
        return out;
    }

    // ------------------------------------------------------------------ 查看咨询记录（API-ORDER-10）

    @Transactional(readOnly = true)
    public Map<String, Object> listRecords(long userId, long orderId) {
        OrderRow order = orders.findById(orderId);
        if (order == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单不存在");
        boolean owner = order.getUserId() != null && order.getUserId() == userId;
        boolean counselor = false;
        if (!owner) {
            CounselorRow c = counselors.findByUserId(userId);
            counselor = c != null && order.getCounselorId() != null && order.getCounselorId().equals(c.getId());
        }
        if (!owner && !counselor) throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权查看该订单咨询记录");
        List<Map<String, Object>> items = new ArrayList<>();
        for (CounselingRecordRow r : sessions.listRecordsByOrder(orderId)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("recordId", r.getId());
            item.put("orderId", r.getOrderId());
            item.put("appointmentId", r.getAppointmentId());
            item.put("counselorId", r.getCounselorId());
            item.put("payload", r.getPayload() == null ? Map.of() : JsonUtil.toMap(r.getPayload()));
            item.put("submittedAt", ServingSupport.iso(r.getSubmittedAt()));
            items.add(item);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", items.size());
        return out;
    }

    private static Long asLong(Object v) {
        if (v == null) return null;
        if (v instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}