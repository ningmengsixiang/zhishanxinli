package com.ruoyi.zhishan.serving;

import com.ruoyi.zhishan.notify.NotifyEventPublisher;
import com.ruoyi.zhishan.im.ImMessageRow;
import com.ruoyi.zhishan.im.mapper.ImMapper;
import com.ruoyi.zhishan.order.NotificationRow;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.dao.DuplicateKeyException;

/** 在线服务运行时公共工具：上海时区 ISO 时间、系统消息（CALL_RECORD / SYSTEM_TIP）写入、通知与状态流水。 */
final class ServingSupport {
    static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private ServingSupport() {}

    static LocalDateTime nowLocal(Clock clock) {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
    }

    static String iso(LocalDateTime t) {
        return t == null ? null : ISO.format(t.atZone(SHANGHAI).toOffsetDateTime());
    }

    static String asString(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    static Integer asInt(Object v) {
        if (v == null) return null;
        if (v instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Boolean asBool(Object v) {
        if (v == null) return null;
        if (v instanceof Boolean b) return b;
        String s = String.valueOf(v).trim().toLowerCase(Locale.ROOT);
        if ("true".equals(s) || "1".equals(s)) return true;
        if ("false".equals(s) || "0".equals(s)) return false;
        return null;
    }

    static int parseInt(String raw, int fallback) {
        if (raw == null) return fallback;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** 通话状态对外文案（TC-039：主叫方看到「对方已拒绝」或「对方无应答」）。 */
    static String callStatusLabel(String status) {
        if (status == null) return "";
        return switch (status) {
            case "RINGING" -> "呼叫中";
            case "ACCEPTED" -> "通话中";
            case "ENDED" -> "已结束";
            case "REJECTED" -> "对方已拒绝";
            case "MISSED" -> "对方无应答";
            case "CANCELED" -> "已取消";
            default -> status;
        };
    }

    /** 写入系统消息（sender_role=SYSTEM，seq = MAX(seq)+1，唯一键冲突重试至多 3 次）。 */
    static int appendSystemMessage(ImMapper im, long sessionId, String type, String content, LocalDateTime now) {
        DuplicateKeyException last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            ImMessageRow row = new ImMessageRow();
            row.setSessionId(sessionId);
            row.setSeq(im.maxSeq(sessionId) + 1);
            row.setSenderId(null);
            row.setSenderRole(ImMessageRow.ROLE_SYSTEM);
            row.setType(type);
            row.setContent(content);
            row.setClientMsgId(null);
            row.setCreatedAt(now);
            try {
                im.insertMessage(row);
                im.touchConversation(sessionId, now);
                return row.getSeq();
            } catch (DuplicateKeyException e) {
                last = e;
            }
        }
        throw last;
    }

    /** 通话记录卡片消息（message.type=CALL_RECORD，content=JSON：callId/callType/status/durationSec/billableSec/endedAt）。 */
    static int appendCallMessage(ImMapper im, CallRecordRow call) {
        java.util.Map<String, Object> c = new java.util.LinkedHashMap<>();
        c.put("callId", call.getId() == null ? null : String.valueOf(call.getId()));
        c.put("callType", call.getCallType());
        c.put("status", call.getStatus());
        c.put("statusLabel", callStatusLabel(call.getStatus()));
        c.put("durationSec", parseInt(call.getDurationSec(), 0));
        c.put("billableSec", parseInt(call.getBillableSec(), 0));
        c.put("answeredAt", iso(call.getAnsweredAt()));
        c.put("endedAt", iso(call.getEndedAt()));
        return appendSystemMessage(im, call.getSessionId(), ImMessageRow.TYPE_CALL_RECORD,
                com.ruoyi.zhishan.common.JsonUtil.toJson(c), call.getEndedAt());
    }

    static void notifyUser(OrderMapper orders, long userId, String userType, String type, String title, String body,
                           long orderId, LocalDateTime now) {
        notifyUser(orders, userId, userType, type, title, body, orderId, now, null);
    }

    static void notifyUser(OrderMapper orders, long userId, String userType, String type, String title, String body,
                           long orderId, LocalDateTime now, NotifyEventPublisher events) {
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
        if (events != null && "SERVICE_ENDED".equals(type)) {
            events.publish("SERVICE_ENDED", "CONSULT_ORDER", orderId,
                    "{\"userId\":" + userId + ",\"userType\":\"" + userType + "\",\"orderId\":" + orderId
                            + ",\"notificationType\":\"SERVICE_ENDED\"}");
        }
    }

    static void log(OrderMapper orders, String entityType, long entityId, String from, String to, Long actorId,
                    String actorRole, String reason, LocalDateTime now) {
        orders.insertTransitionLog(entityType, entityId, from, to, actorId, actorRole, reason, now);
    }
}