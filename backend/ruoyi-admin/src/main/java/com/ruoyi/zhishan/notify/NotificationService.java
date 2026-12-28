package com.ruoyi.zhishan.notify;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.notify.mapper.NotifyMapper;
import com.ruoyi.zhishan.order.NotificationRow;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * M8 通知中心（TK-038）：
 * - API-NOTIFY-01 通知列表与已读（cursor=n:&lt;offset&gt;，PAGE_SIZE=20；可选 markRead=true 将当前页未读置为已读）。
 * - 事件出口 outbox_event：ALL 站内通知已由各业务模块落 notification；推送占位事件覆盖
 *   PAYMENT_SUCCESS / CONSULT_CONFIRMED / NEW_MESSAGE / CALL_RINGING / SERVICE_ENDED。
 * - 确认短信：仅 CONSULT_CONFIRMED 且 zhishan.notify.sms.events 包含该事件时发送（CLAR-011）。
 */
public class NotificationService implements NotifyEventPublisher {
    public static final int PAGE_SIZE = 20;
    public static final String EVENT_PAYMENT_SUCCESS = "PAYMENT_SUCCESS";
    public static final String EVENT_CONSULT_CONFIRMED = "CONSULT_CONFIRMED";
    public static final String EVENT_NEW_MESSAGE = "NEW_MESSAGE";
    public static final String EVENT_CALL_RINGING = "CALL_RINGING";
    public static final String EVENT_SERVICE_ENDED = "SERVICE_ENDED";
    public static final Set<String> PUSH_EVENT_TYPES = Set.of(EVENT_PAYMENT_SUCCESS, EVENT_CONSULT_CONFIRMED,
            EVENT_NEW_MESSAGE, EVENT_CALL_RINGING, EVENT_SERVICE_ENDED);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private final NotifyMapper mapper;
    private final UserPhoneLookup phoneLookup;
    private final PushGateway pushGateway;
    private final NotifySmsGateway smsGateway;
    private final Clock clock;
    private final boolean pushEnabled;
    private final Set<String> smsEvents;

    public NotificationService(NotifyMapper mapper, UserPhoneLookup phoneLookup, PushGateway pushGateway,
                               NotifySmsGateway smsGateway, Clock clock, boolean pushEnabled, Set<String> smsEvents) {
        this.mapper = mapper;
        this.phoneLookup = phoneLookup;
        this.pushGateway = pushGateway;
        this.smsGateway = smsGateway;
        this.clock = clock;
        this.pushEnabled = pushEnabled;
        this.smsEvents = smsEvents == null ? Set.of() : Set.copyOf(smsEvents);
    }

    // ------------------------------------------------------------------ API-NOTIFY-01

    public Map<String, Object> list(long userId, String userType, String cursor, boolean markRead) {
        String type = normalizeUserType(userType);
        int offset = parseCursor(cursor);
        LocalDateTime now = nowLocal();
        int total = mapper.countByUser(userId, type);
        int unreadBefore = mapper.countUnread(userId, type);
        List<NotificationRow> rows = mapper.listByUser(userId, type, offset, PAGE_SIZE);
        int updatedCount = 0;
        if (markRead && !rows.isEmpty()) {
            List<Long> unreadIds = new ArrayList<>();
            for (NotificationRow r : rows) {
                if (r.getReadAt() == null) unreadIds.add(r.getId());
            }
            if (!unreadIds.isEmpty()) {
                updatedCount = mapper.markRead(userId, type, unreadIds, now);
                for (NotificationRow r : rows) {
                    if (r.getReadAt() == null && unreadIds.contains(r.getId())) r.setReadAt(now);
                }
            }
        }
        int unreadAfter = Math.max(0, unreadBefore - updatedCount);
        List<Map<String, Object>> items = new ArrayList<>();
        for (NotificationRow r : rows) items.add(toView(r));
        int nextOffset = offset + rows.size();
        boolean hasMore = nextOffset < total;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("userType", type);
        out.put("items", items);
        out.put("total", total);
        out.put("unreadTotal", unreadAfter);
        out.put("updatedCount", updatedCount);
        out.put("pageSize", PAGE_SIZE);
        out.put("hasMore", hasMore);
        out.put("nextCursor", hasMore ? "n:" + nextOffset : null);
        return out;
    }

    public String defaultUserType(String role) {
        return "COUNSELOR".equalsIgnoreCase(role) ? NotificationRow.USER_TYPE_COUNSELOR : NotificationRow.USER_TYPE_USER;
    }

    private String normalizeUserType(String userType) {
        String type = userType == null || userType.isBlank() ? NotificationRow.USER_TYPE_USER : userType.trim().toUpperCase();
        if (!NotificationRow.USER_TYPE_USER.equals(type) && !NotificationRow.USER_TYPE_COUNSELOR.equals(type)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "userType 不合法");
        }
        return type;
    }

    private int parseCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) return 0;
        String c = cursor.trim();
        if (!c.startsWith("n:") || c.length() < 3) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        try {
            int offset = Integer.parseInt(c.substring(2));
            if (offset < 0) throw new NumberFormatException();
            return offset;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        }
    }

    private Map<String, Object> toView(NotificationRow r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("notificationId", r.getId());
        m.put("type", r.getType());
        m.put("title", r.getTitle());
        m.put("body", r.getBody());
        m.put("refType", r.getRefType());
        m.put("refId", r.getRefId());
        m.put("read", r.getReadAt() != null);
        m.put("readAt", iso(r.getReadAt()));
        m.put("createdAt", iso(r.getCreatedAt()));
        return m;
    }

    // ------------------------------------------------------------------ 事件出口 / 分发（推送占位 + 确认短信）

    @Override
    public void publish(String eventType, String aggregateType, Long aggregateId, String payloadJson) {
        OutboxEventRow e = new OutboxEventRow();
        e.setEventId(UUID.randomUUID().toString());
        e.setEventType(eventType);
        e.setAggregateType(aggregateType);
        e.setAggregateId(aggregateId);
        e.setPayload(payloadJson);
        e.setStatus(OutboxEventRow.STATUS_PENDING);
        e.setRetryCount(0);
        e.setCreatedAt(nowLocal());
        mapper.insertOutbox(e);
    }

    /**
     * 分发可处理事件（PENDING，或 FAILED 且 next_retry_at &lt;= now）。
     * 先发确认短信（仅 CONSULT_CONFIRMED 且开启），再发推送占位（pushEnabled 时覆盖 5 类事件），成功后置 SENT；
     * 任一渠道异常置 FAILED 并递增 retry_count、next_retry_at 后移 60s * retry_count（供后续调度重试）。
     */
    public Map<String, Object> dispatchPending(int limit) {
        int n = Math.max(1, Math.min(limit, 200));
        LocalDateTime now = nowLocal();
        List<OutboxEventRow> events = mapper.findDispatchable(now, n);
        int sent = 0, failed = 0, smsSent = 0, pushSent = 0;
        for (OutboxEventRow e : events) {
            try {
                Map<String, Object> payload = JsonUtil.toMap(e.getPayload());
                Long userId = asLong(payload.get("userId"));
                String orderNo = payload.get("orderNo") == null ? null : String.valueOf(payload.get("orderNo"));
                if (EVENT_CONSULT_CONFIRMED.equals(e.getEventType()) && smsEvents.contains(EVENT_CONSULT_CONFIRMED)) {
                    if (userId != null && phoneLookup != null) {
                        String phone = phoneLookup.findPhone(userId);
                        if (phone != null && !phone.isBlank()) {
                            smsGateway.send(phone, EVENT_CONSULT_CONFIRMED, confirmSmsContent(orderNo));
                            smsSent++;
                        }
                    }
                }
                if (pushEnabled && PUSH_EVENT_TYPES.contains(e.getEventType())) {
                    pushGateway.send(e);
                    pushSent++;
                }
                mapper.markOutboxSent(e.getId(), e.getRetryCount());
                sent++;
            } catch (RuntimeException ex) {
                int nextRetry = e.getRetryCount() + 1;
                mapper.markOutboxFailed(e.getId(), nextRetry, now.plusSeconds(60L * nextRetry));
                failed++;
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("processed", events.size());
        out.put("sent", sent);
        out.put("failed", failed);
        out.put("smsSent", smsSent);
        out.put("pushSent", pushSent);
        return out;
    }

    private static String confirmSmsContent(String orderNo) {
        return orderNo == null || orderNo.isBlank()
                ? "您的咨询订单已由咨询师确认，请按预约时间进行咨询。"
                : "您的咨询订单 " + orderNo + " 已由咨询师确认，请按预约时间进行咨询。";
    }

    private static Long asLong(Object v) {
        if (v instanceof Number n) return n.longValue();
        if (v instanceof String s && !s.isBlank()) {
            try { return Long.parseLong(s.trim()); } catch (NumberFormatException ignored) { return null; }
        }
        return null;
    }

    private LocalDateTime nowLocal() { return LocalDateTime.ofInstant(clock.instant(), SHANGHAI); }

    private static String iso(LocalDateTime t) {
        return t == null ? null : t.atZone(SHANGHAI).toOffsetDateTime().format(ISO);
    }
}
