package com.ruoyi.zhishan.serving;

import com.ruoyi.zhishan.notify.NotifyEventPublisher;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.enums.CallStatus;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.statemachine.StateMachine;
import com.ruoyi.zhishan.common.statemachine.StateMachineRegistry;
import com.ruoyi.zhishan.common.statemachine.TransitionContext;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.SessionGuard;
import com.ruoyi.zhishan.im.mapper.ImMapper;
import com.ruoyi.zhishan.serving.mapper.ServiceSessionMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;

/**
 * RTC 通话服务（TK-026 / TK-027；API-SESSION-07 / 08 / 09；SDD §4.3 / §5.4 / §9；PRD 7.4；TC-038 / 039 / 040）。
 * - 发起：仅订单会话 SERVING 且非只读可发起（否则 SESSION_READ_ONLY / CALL_OUTSIDE_SERVICE）；callType ∈ {VOICE, VIDEO}；
 *   同订单同刻仅一通活跃通话（RINGING / ACCEPTED），冲突 429 COMMON_RATE_LIMITED「当前已有进行中的通话」。
 *   凭证：RTC 适配层签发 mock token（rtcToken = "mock-rtc-{callId}-{userId}"，不接真实 RTC SDK，DCF-008）。
 * - 状态机（StateMachineRegistry.callRecord）：RINGING → ACCEPTED / REJECTED（仅被叫）、CANCELED（仅主叫）、
 *   MISSED（60 秒无人接听，call.ring_timeout_seconds 可配）；ACCEPTED → ENDED（双方挂断）。
 * - 计费：仅 ACCEPTED→ENDED 区间写 billable_sec（接听至挂断秒数）；REJECTED / MISSED / CANCELED 不计费（billable_sec=0）。
 * - 每次终态在会话内写一条 CALL_RECORD 消息（content=JSON：callId/callType/status/statusLabel/durationSec/billableSec）。
 */
public class CallService {
    public static final int PAGE_SIZE = 20;
    public static final String ACTION_ACCEPT = "ACCEPT";
    public static final String ACTION_REJECT = "REJECT";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_HANGUP = "HANGUP";
    public static final String BUSY_MSG = "当前已有进行中的通话，请稍后再试";
    public static final String STATE_CONFLICT_MSG = "当前状态不可操作，请刷新后重试";
    public static final String NO_ANSWER_LABEL = "对方无应答";
    public static final String REJECTED_LABEL = "对方已拒绝";

    private final ServiceSessionMapper sessions;
    private final ImMapper im;
    private final SessionGuard guard;
    private final ServiceTimerService timer;
    private final int ringTimeoutSeconds;
    private final Clock clock;
    /** M8 推送占位：来电响铃 → CALL_RINGING；默认 noop 兼容旧装配。 */
    private final NotifyEventPublisher events;

    public CallService(ServiceSessionMapper sessions, ImMapper im, SessionGuard guard, ServiceTimerService timer,
                       int ringTimeoutSeconds, Clock clock) {
        this(sessions, im, guard, timer, ringTimeoutSeconds, clock, NotifyEventPublisher.noop());
    }

    public CallService(ServiceSessionMapper sessions, ImMapper im, SessionGuard guard, ServiceTimerService timer,
                       int ringTimeoutSeconds, Clock clock, NotifyEventPublisher events) {
        this.sessions = sessions;
        this.im = im;
        this.guard = guard;
        this.timer = timer;
        this.ringTimeoutSeconds = ringTimeoutSeconds <= 0 ? 60 : ringTimeoutSeconds;
        this.clock = clock;
        this.events = events == null ? NotifyEventPublisher.noop() : events;
    }

    public int ringTimeoutSeconds() { return ringTimeoutSeconds; }

    // ------------------------------------------------------------------ 发起通话（API-SESSION-07）

    @Transactional
    public Map<String, Object> startCall(long userId, long sessionId, Map<String, Object> body) {
        Map<String, Object> in = body == null ? Map.of() : body;
        SessionGuard.Participant p = guard.requireParticipant(userId, sessionId);
        ImConversationRow conv = p.conv();
        if (!ImConversationRow.TYPE_ORDER.equals(conv.getType())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅订单会话支持语音 / 视频通话");
        }
        timer.refresh(conv);
        guard.requireSendable(conv);
        String callType = normalizeCallType(ServingSupport.asString(in.get("callType")));
        if (callType == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "callType 仅支持 VOICE / VIDEO");
        LocalDateTime now = ServingSupport.nowLocal(clock);
        sessions.lockConversation(sessionId);
        CallRecordRow active = sessions.findActiveCallByOrder(conv.getOrderId());
        if (active != null) {
            if (CallRecordRow.STATUS_RINGING.equals(active.getStatus()) && ringExpired(active, now)) {
                timeoutCall(active, now);
            } else {
                throw new ApiException(ErrorCode.COMMON_RATE_LIMITED, BUSY_MSG);
            }
        }
        CallRecordRow row = new CallRecordRow();
        row.setSessionId(sessionId);
        row.setOrderId(conv.getOrderId());
        row.setInitiatorId(userId);
        row.setCallType(callType);
        row.setStatus(CallRecordRow.STATUS_RINGING);
        row.setStartedAt(now);
        sessions.insertCall(row);
        events.publish("CALL_RINGING", "CALL_RECORD", row.getId(),
                "{\"callId\":" + row.getId() + ",\"sessionId\":" + sessionId + ",\"initiatorId\":" + userId
                        + ",\"callType\":\"" + callType + "\"}");
        Map<String, Object> out = view(row);
        out.put("rtcToken", "mock-rtc-" + row.getId() + "-" + userId);
        out.put("ringTimeoutSeconds", ringTimeoutSeconds);
        out.put("expiresAt", ServingSupport.iso(now.plusSeconds(ringTimeoutSeconds)));
        return out;
    }

    // ------------------------------------------------------------------ 接听 / 拒绝 / 取消 / 挂断（API-SESSION-08）

    @Transactional
    public Map<String, Object> hangup(long userId, Map<String, Object> body) {
        Map<String, Object> in = body == null ? Map.of() : body;
        Long callId = asLong(in.get("callId"));
        if (callId == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "缺少 callId");
        String action = normalizeAction(ServingSupport.asString(in.get("action")));
        if (action == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "action 仅支持 ACCEPT / REJECT / CANCEL / HANGUP");
        CallRecordRow call = sessions.findCall(callId);
        if (call == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "通话不存在");
        SessionGuard.Participant p = guard.requireParticipant(userId, call.getSessionId());
        boolean isCaller = call.getInitiatorId() != null && call.getInitiatorId() == userId;
        LocalDateTime now = ServingSupport.nowLocal(clock);

        if (CallRecordRow.STATUS_RINGING.equals(call.getStatus()) && ringExpired(call, now)) {
            timeoutCall(call, now);
            Map<String, Object> timedOut = view(call);
            timedOut.put("message", NO_ANSWER_LABEL);
            return timedOut;
        }

        switch (action) {
            case ACTION_ACCEPT -> {
                requireCallee(isCaller, "仅被叫方可接听");
                if (!fire(call, StateMachineRegistry.CallEvent.ACCEPT, userId)) throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, STATE_CONFLICT_MSG);
                if (sessions.moveCall(call.getId(), CallRecordRow.STATUS_RINGING, CallStatus.ACCEPTED.name(), now, null, null, null) == 0) {
                    throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, STATE_CONFLICT_MSG);
                }
                call.setStatus(CallStatus.ACCEPTED.name());
                call.setAnsweredAt(now);
            }
            case ACTION_REJECT -> {
                requireCallee(isCaller, "仅被叫方可拒绝");
                if (!fire(call, StateMachineRegistry.CallEvent.REJECT, userId)) throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, STATE_CONFLICT_MSG);
                endUnanswered(call, CallStatus.REJECTED.name(), now);
            }
            case ACTION_CANCEL -> {
                if (!isCaller) throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅主叫方可取消通话");
                if (!fire(call, StateMachineRegistry.CallEvent.CANCEL, userId)) throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, STATE_CONFLICT_MSG);
                endUnanswered(call, CallStatus.CANCELED.name(), now);
            }
            default -> {
                if (!fire(call, StateMachineRegistry.CallEvent.END, userId)) throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, STATE_CONFLICT_MSG);
                LocalDateTime answeredAt = call.getAnsweredAt() == null ? call.getStartedAt() : call.getAnsweredAt();
                int duration = (int) Math.max(0L, Duration.between(call.getStartedAt(), now).getSeconds());
                int billable = (int) Math.max(0L, Duration.between(answeredAt, now).getSeconds());
                if (sessions.moveCall(call.getId(), CallRecordRow.STATUS_ACCEPTED, CallStatus.ENDED.name(), call.getAnsweredAt(),
                        now, String.valueOf(duration), String.valueOf(billable)) == 0) {
                    throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, STATE_CONFLICT_MSG);
                }
                call.setStatus(CallStatus.ENDED.name());
                call.setEndedAt(now);
                call.setDurationSec(String.valueOf(duration));
                call.setBillableSec(String.valueOf(billable));
                ServingSupport.appendCallMessage(im, call);
            }
        }
        Map<String, Object> out = view(call);
        if (CallStatus.REJECTED.name().equals(call.getStatus())) out.put("message", REJECTED_LABEL);
        if (CallStatus.MISSED.name().equals(call.getStatus())) out.put("message", NO_ANSWER_LABEL);
        out.put("viewerRole", p.role());
        return out;
    }

    private void endUnanswered(CallRecordRow call, String to, LocalDateTime now) {
        if (sessions.moveCall(call.getId(), CallRecordRow.STATUS_RINGING, to, null, now, "0", "0") == 0) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, STATE_CONFLICT_MSG);
        }
        call.setStatus(to);
        call.setEndedAt(now);
        call.setDurationSec("0");
        call.setBillableSec("0");
        ServingSupport.appendCallMessage(im, call);
    }

    // ------------------------------------------------------------------ 通话记录（API-SESSION-09）

    @Transactional(readOnly = true)
    public Map<String, Object> listCalls(long userId, long sessionId, String cursorRaw) {
        guard.requireParticipant(userId, sessionId);
        Long beforeId = parseLong(cursorRaw);
        if (cursorRaw != null && !cursorRaw.isBlank() && beforeId == null) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        }
        List<CallRecordRow> rows = sessions.listCalls(sessionId, beforeId, PAGE_SIZE);
        List<Map<String, Object>> items = new ArrayList<>();
        for (CallRecordRow r : rows) items.add(view(r));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", sessions.countCalls(sessionId));
        out.put("nextCursor", rows.size() == PAGE_SIZE ? String.valueOf(rows.get(rows.size() - 1).getId()) : null);
        out.put("callRingTimeoutSeconds", ringTimeoutSeconds);
        return out;
    }

    // ------------------------------------------------------------------ 无人接听超时扫描（call.ring_timeout_seconds）

    @Transactional
    public int scanRingTimeouts() {
        LocalDateTime now = ServingSupport.nowLocal(clock);
        int n = 0;
        for (CallRecordRow call : sessions.findRingTimeouts(now.minusSeconds(ringTimeoutSeconds), 200)) {
            if (ringExpired(call, now) && timeoutCall(call, now)) n++;
        }
        return n;
    }

    private boolean ringExpired(CallRecordRow call, LocalDateTime now) {
        return call.getStartedAt() != null && !now.isBefore(call.getStartedAt().plusSeconds(ringTimeoutSeconds));
    }

    private boolean timeoutCall(CallRecordRow call, LocalDateTime now) {
        if (!fire(call, StateMachineRegistry.CallEvent.MISS_TIMEOUT, 0L)) return false;
        if (sessions.moveCall(call.getId(), CallRecordRow.STATUS_RINGING, CallStatus.MISSED.name(), null, now, "0", "0") == 0) return false;
        call.setStatus(CallStatus.MISSED.name());
        call.setEndedAt(now);
        call.setDurationSec("0");
        call.setBillableSec("0");
        ServingSupport.appendCallMessage(im, call);
        return true;
    }

    private boolean fire(CallRecordRow call, StateMachineRegistry.CallEvent event, long actorId) {
        StateMachine.Result<CallStatus> r = StateMachineRegistry.callRecord().fire(
                CallStatus.valueOf(call.getStatus()), event, TransitionContext.of(actorId == 0L ? "SYSTEM" : "USER:" + actorId));
        return r.moved();
    }

    private void requireCallee(boolean isCaller, String msg) {
        if (isCaller) throw new ApiException(ErrorCode.AUTH_FORBIDDEN, msg);
    }

    public static Map<String, Object> view(CallRecordRow r) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("callId", r.getId() == null ? null : String.valueOf(r.getId()));
        out.put("sessionId", r.getSessionId());
        out.put("orderId", r.getOrderId());
        out.put("callType", r.getCallType());
        out.put("status", r.getStatus());
        out.put("statusLabel", ServingSupport.callStatusLabel(r.getStatus()));
        out.put("initiatorId", r.getInitiatorId());
        out.put("durationSec", ServingSupport.parseInt(r.getDurationSec(), 0));
        out.put("billableSec", ServingSupport.parseInt(r.getBillableSec(), 0));
        out.put("startedAt", ServingSupport.iso(r.getStartedAt()));
        out.put("answeredAt", ServingSupport.iso(r.getAnsweredAt()));
        out.put("endedAt", ServingSupport.iso(r.getEndedAt()));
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

    private static Long parseLong(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String normalizeCallType(String raw) {
        if (raw == null) return null;
        String v = raw.trim().toUpperCase(Locale.ROOT);
        if (CallRecordRow.TYPE_VOICE.equals(v) || CallRecordRow.TYPE_VIDEO.equals(v)) return v;
        return null;
    }

    private static String normalizeAction(String raw) {
        if (raw == null) return null;
        String v = raw.trim().toUpperCase(Locale.ROOT);
        return switch (v) {
            case "ACCEPT" -> ACTION_ACCEPT;
            case "REJECT" -> ACTION_REJECT;
            case "CANCEL" -> ACTION_CANCEL;
            case "HANGUP", "END" -> ACTION_HANGUP;
            default -> null;
        };
    }
}