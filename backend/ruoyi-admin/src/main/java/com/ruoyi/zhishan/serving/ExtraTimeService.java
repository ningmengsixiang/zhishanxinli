package com.ruoyi.zhishan.serving;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.enums.ExtraTimeStatus;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.statemachine.StateMachine;
import com.ruoyi.zhishan.common.statemachine.StateMachineRegistry;
import com.ruoyi.zhishan.common.statemachine.TransitionContext;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.ImMessageRow;
import com.ruoyi.zhishan.im.SessionGuard;
import com.ruoyi.zhishan.im.mapper.ImMapper;
import com.ruoyi.zhishan.serving.mapper.ServiceSessionMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;

/**
 * 加时服务（TK-029；API-SESSION-10 / 11；SDD §4.3 / §9；PRD 7.5 / 8.2；TC-EXT-01 / 02）。
 * - 发起：订单会话 SERVING 且非只读；minutes ∈ {15, 30}（extra_time.supported_minutes）；同会话仅一笔 PENDING；
 *   费用 = price_per_15min_cent × (minutes / 15)；响应截止 = now + response_timeout_seconds（默认 120 秒）。
 * - 响应：仅对方（非发起人）可同意 / 拒绝；PENDING 且未过期；同意 → 会话 extra_duration_sec += minutes×60（服务时长顺延）
 *   且申请单 amount_cent 即加时费用记录；拒绝 → 按原时长；超时由 extraTimeTimeoutJob 置 EXPIRED。
 * - 结果在会话内写 SYSTEM_TIP 系统消息；状态迁移经 StateMachineRegistry.extraTimeRequest() 裁决。
 */
public class ExtraTimeService {
    public static final int[] SUPPORTED_MINUTES = {15, 30};
    public static final String TIP_REQUESTED_SUFFIX = " 分钟），等待对方确认";
    public static final String TIP_ACCEPTED_PREFIX = "加时成功，服务时长顺延 ";
    public static final String TIP_REJECTED = "对方拒绝加时，将按原服务时长结束";
    public static final String TIP_TIMEOUT = "加时申请超时未响应，按原服务时长结束";

    private final ServiceSessionMapper sessions;
    private final ImMapper im;
    private final SessionGuard guard;
    private final ServiceTimerService timer;
    private final int responseTimeoutSeconds;
    private final long pricePer15minCent;
    private final Clock clock;

    public ExtraTimeService(ServiceSessionMapper sessions, ImMapper im, SessionGuard guard, ServiceTimerService timer,
                            int responseTimeoutSeconds, long pricePer15minCent, Clock clock) {
        this.sessions = sessions;
        this.im = im;
        this.guard = guard;
        this.timer = timer;
        this.responseTimeoutSeconds = responseTimeoutSeconds <= 0 ? 120 : responseTimeoutSeconds;
        this.pricePer15minCent = Math.max(0L, pricePer15minCent);
        this.clock = clock;
    }

    public int responseTimeoutSeconds() { return responseTimeoutSeconds; }
    public long pricePer15minCent() { return pricePer15minCent; }

    // ------------------------------------------------------------------ 发起加时申请（API-SESSION-10）

    @Transactional
    public Map<String, Object> request(long userId, long sessionId, Map<String, Object> body) {
        Map<String, Object> in = body == null ? Map.of() : body;
        SessionGuard.Participant p = guard.requireParticipant(userId, sessionId);
        ImConversationRow conv = p.conv();
        if (!ImConversationRow.TYPE_ORDER.equals(conv.getType())) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "仅订单会话支持加时");
        }
        timer.refresh(conv);
        if (Boolean.TRUE.equals(conv.getReadOnly()) || ImConversationRow.STATUS_ENDED.equals(conv.getStatus())) {
            throw new ApiException(ErrorCode.SESSION_READ_ONLY, SessionGuard.READ_ONLY_MSG);
        }
        if (!ImConversationRow.STATUS_SERVING.equals(conv.getStatus())) {
            throw new ApiException(ErrorCode.CALL_OUTSIDE_SERVICE, SessionGuard.OUTSIDE_SERVICE_MSG);
        }
        Integer minutes = ServingSupport.asInt(in.get("minutes"));
        if (minutes == null || (minutes != 15 && minutes != 30)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "加时时长仅支持 15 或 30 分钟");
        }
        LocalDateTime now = ServingSupport.nowLocal(clock);
        sessions.lockConversation(sessionId);
        ExtraTimeRequestRow pending = sessions.findPendingExtra(sessionId);
        if (pending != null) {
            if (pending.getExpiresAt() != null && !pending.getExpiresAt().isAfter(now)) {
                sessions.moveExtra(pending.getId(), ExtraTimeRequestRow.STATUS_PENDING, ExtraTimeRequestRow.STATUS_EXPIRED, null);
            } else {
                throw new ApiException(ErrorCode.EXTRA_TIME_STATE_CONFLICT, "已有待处理的加时申请");
            }
        }
        ExtraTimeRequestRow row = new ExtraTimeRequestRow();
        row.setSessionId(sessionId);
        row.setOrderId(conv.getOrderId());
        row.setInitiatorId(userId);
        row.setMinutes(String.valueOf(minutes));
        row.setAmountCent(pricePer15minCent * (minutes / 15));
        row.setStatus(ExtraTimeRequestRow.STATUS_PENDING);
        row.setExpiresAt(now.plusSeconds(responseTimeoutSeconds));
        row.setCreatedAt(now);
        sessions.insertExtra(row);
        ServingSupport.appendSystemMessage(im, sessionId, ImMessageRow.TYPE_SYSTEM_TIP,
                "对方申请继续加时咨询（" + minutes + TIP_REQUESTED_SUFFIX, now);
        return view(row);
    }

    // ------------------------------------------------------------------ 同意 / 拒绝加时（API-SESSION-11）

    @Transactional
    public Map<String, Object> respond(long userId, long requestId, Map<String, Object> body) {
        Map<String, Object> in = body == null ? Map.of() : body;
        ExtraTimeRequestRow req = sessions.findExtra(requestId);
        if (req == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "加时申请不存在");
        SessionGuard.Participant p = guard.requireParticipant(userId, req.getSessionId());
        if (req.getInitiatorId() != null && req.getInitiatorId() == userId) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅对方可响应加时申请");
        }
        Boolean accept = ServingSupport.asBool(in.get("accept"));
        if (accept == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "accept 需为 true / false");
        LocalDateTime now = ServingSupport.nowLocal(clock);
        if (!ExtraTimeRequestRow.STATUS_PENDING.equals(req.getStatus())) {
            throw new ApiException(ErrorCode.EXTRA_TIME_STATE_CONFLICT, "加时申请已处理，请刷新");
        }
        if (req.getExpiresAt() != null && !req.getExpiresAt().isAfter(now)) {
            sessions.moveExtra(req.getId(), ExtraTimeRequestRow.STATUS_PENDING, ExtraTimeRequestRow.STATUS_EXPIRED, null);
            throw new ApiException(ErrorCode.EXTRA_TIME_STATE_CONFLICT, "加时申请已超时，请刷新");
        }
        ImConversationRow conv = im.findConversation(req.getSessionId());
        if (conv == null || !ImConversationRow.STATUS_SERVING.equals(conv.getStatus()) || Boolean.TRUE.equals(conv.getReadOnly())) {
            throw new ApiException(ErrorCode.EXTRA_TIME_STATE_CONFLICT, "会话不在服务中，无法处理加时申请");
        }
        String from = ExtraTimeRequestRow.STATUS_PENDING;
        if (accept) {
            if (!fire(req, StateMachineRegistry.ExtraTimeEvent.ACCEPT, userId)) {
                throw new ApiException(ErrorCode.EXTRA_TIME_STATE_CONFLICT, "加时申请已处理，请刷新");
            }
            if (sessions.moveExtra(req.getId(), from, ExtraTimeStatus.ACCEPTED.name(), now) == 0) {
                throw new ApiException(ErrorCode.EXTRA_TIME_STATE_CONFLICT, "加时申请已处理，请刷新");
            }
            int minutes = ServingSupport.parseInt(req.getMinutes(), 0);
            int extraSec = ServingSupport.parseInt(conv.getExtraDurationSec(), 0) + minutes * 60;
            if (sessions.updateExtraDuration(conv.getId(), String.valueOf(extraSec), now) == 0) {
                throw new ApiException(ErrorCode.EXTRA_TIME_STATE_CONFLICT, "会话不在服务中，无法处理加时申请");
            }
            req.setStatus(ExtraTimeStatus.ACCEPTED.name());
            req.setRespondedAt(now);
            ServingSupport.appendSystemMessage(im, conv.getId(), ImMessageRow.TYPE_SYSTEM_TIP,
                    TIP_ACCEPTED_PREFIX + minutes + " 分钟", now);
        } else {
            if (!fire(req, StateMachineRegistry.ExtraTimeEvent.REJECT, userId)) {
                throw new ApiException(ErrorCode.EXTRA_TIME_STATE_CONFLICT, "加时申请已处理，请刷新");
            }
            if (sessions.moveExtra(req.getId(), from, ExtraTimeStatus.REJECTED.name(), now) == 0) {
                throw new ApiException(ErrorCode.EXTRA_TIME_STATE_CONFLICT, "加时申请已处理，请刷新");
            }
            req.setStatus(ExtraTimeStatus.REJECTED.name());
            req.setRespondedAt(now);
            ServingSupport.appendSystemMessage(im, conv.getId(), ImMessageRow.TYPE_SYSTEM_TIP, TIP_REJECTED, now);
        }
        Map<String, Object> out = view(req);
        out.put("sessionId", req.getSessionId());
        out.put("remainingSec", timer.remainingSec(im.findConversation(req.getSessionId()), ServingSupport.nowLocal(clock)));
        return out;
    }

    // ------------------------------------------------------------------ 响应超时扫描（extraTimeTimeoutJob）

    @Transactional
    public int scanTimeouts() {
        LocalDateTime now = ServingSupport.nowLocal(clock);
        int n = 0;
        for (ExtraTimeRequestRow req : sessions.findExpiredExtras(now, 200)) {
            if (!fire(req, StateMachineRegistry.ExtraTimeEvent.EXPIRE, 0L)) continue;
            if (sessions.moveExtra(req.getId(), ExtraTimeRequestRow.STATUS_PENDING, ExtraTimeStatus.EXPIRED.name(), null) == 1) {
                ServingSupport.appendSystemMessage(im, req.getSessionId(), ImMessageRow.TYPE_SYSTEM_TIP, TIP_TIMEOUT, now);
                n++;
            }
        }
        return n;
    }

    private boolean fire(ExtraTimeRequestRow req, StateMachineRegistry.ExtraTimeEvent event, long actorId) {
        StateMachine.Result<ExtraTimeStatus> r = StateMachineRegistry.extraTimeRequest().fire(
                ExtraTimeStatus.valueOf(req.getStatus()), event,
                TransitionContext.of(actorId == 0L ? "SYSTEM" : "USER:" + actorId));
        return r.moved();
    }

    public static Map<String, Object> view(ExtraTimeRequestRow r) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("requestId", r.getId());
        out.put("sessionId", r.getSessionId());
        out.put("orderId", r.getOrderId());
        out.put("initiatorId", r.getInitiatorId());
        out.put("minutes", ServingSupport.parseInt(r.getMinutes(), 0));
        out.put("amountCent", r.getAmountCent());
        out.put("status", r.getStatus());
        out.put("expiresAt", ServingSupport.iso(r.getExpiresAt()));
        out.put("respondedAt", ServingSupport.iso(r.getRespondedAt()));
        out.put("createdAt", ServingSupport.iso(r.getCreatedAt()));
        return out;
    }
}