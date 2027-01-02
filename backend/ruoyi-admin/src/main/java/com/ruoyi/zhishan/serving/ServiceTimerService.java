package com.ruoyi.zhishan.serving;

import com.ruoyi.zhishan.notify.NotifyEventPublisher;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.enums.CallStatus;
import com.ruoyi.zhishan.common.enums.ConsultOrderStatus;
import com.ruoyi.zhishan.common.enums.EndReason;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.ImMessageRow;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.im.mapper.ImMapper;
import com.ruoyi.zhishan.order.NotificationRow;
import com.ruoyi.zhishan.order.OrderAppointmentRow;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.order.OrderSnapshotRow;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.serving.mapper.ServiceSessionMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;

/**
 * 服务计时器（TK-028 / TK-030；SDD §4.3 / §5.4 / §7 / §9；PRD 7.5 / 7.6）：
 * - 计时起点：已确认预约到达 start_at（serviceStartJob 扫描 + 接口懒校验）→ 预约 CONFIRMED→SERVING、会话 PENDING→SERVING、
 *   started_at=预约开始时间、base_duration_sec=订单快照 duration_min×60（缺省回退预约时段长度，再缺省 50 分钟）。
 * - 到期 = started_at + base_duration_sec + extra_duration_sec + grace（默认 5 秒）：到期后自动结束服务
 *   （serviceExpireJob 扫描 + 接口懒校验）→ 会话 ENDED / read_only=1 / end_reason、订单 PENDING_CONSULT→PENDING_EVALUATE、
 *   预约 SERVING→DONE、待处理加时 CANCELED、进行中通话结束、会话内发系统提示、通知用户评价。
 * - 剩余 5 分钟提醒（remainingNotifyJob）：剩余秒数 ≤ 300 且 > 0 时发一次 SYSTEM_TIP，conversation.remaining_notified 会话级防重。
 */
public class ServiceTimerService {
    public static final int REMAINING_NOTIFY_WINDOW_SEC = 300;
    public static final String TIP_STARTED_PREFIX = "服务已开始，本次服务时长 ";
    public static final String TIP_REMAINING_5 = "剩余 5 分钟，如需继续请申请加时";
    public static final String TIP_TIME_EXHAUSTED = "服务时间已到，会话已转为只读";
    public static final String TIP_SERVICE_ENDED = "服务已结束，会话已转为只读";

    private final ServiceSessionMapper sessions;
    private final ImMapper im;
    private final OrderMapper orders;
    private final int graceSeconds;
    private final Clock clock;
    /** 倾听结束通知倾听师（M6 TK-035：用户结束倾听服务时通知倾听师端）；可空兼容旧装配。 */
    private final CounselorMapper counselors;
    /** M8 推送占位：服务结束 → SERVICE_ENDED；默认 noop 兼容旧装配。 */
    private final NotifyEventPublisher events;

    public ServiceTimerService(ServiceSessionMapper sessions, ImMapper im, OrderMapper orders, int graceSeconds, Clock clock) {
        this(sessions, im, orders, graceSeconds, clock, null);
    }

    public ServiceTimerService(ServiceSessionMapper sessions, ImMapper im, OrderMapper orders, int graceSeconds, Clock clock,
                               CounselorMapper counselors) {
        this(sessions, im, orders, graceSeconds, clock, counselors, NotifyEventPublisher.noop());
    }

    public ServiceTimerService(ServiceSessionMapper sessions, ImMapper im, OrderMapper orders, int graceSeconds, Clock clock,
                               CounselorMapper counselors, NotifyEventPublisher events) {
        this.sessions = sessions;
        this.im = im;
        this.orders = orders;
        this.graceSeconds = Math.max(0, graceSeconds);
        this.clock = clock;
        this.counselors = counselors;
        this.events = events == null ? NotifyEventPublisher.noop() : events;
    }

    public int graceSeconds() { return graceSeconds; }

    // ------------------------------------------------------------------ 计时计算

    /** 服务到期时间 = started_at + base_duration_sec + extra_duration_sec；未开始返回 null。 */
    public LocalDateTime endAt(ImConversationRow conv) {
        if (conv == null || conv.getStartedAt() == null) return null;
        int base = ServingSupport.parseInt(conv.getBaseDurationSec(), 0);
        int extra = ServingSupport.parseInt(conv.getExtraDurationSec(), 0);
        return conv.getStartedAt().plusSeconds((long) base + extra);
    }

    /** 剩余服务秒数（SERVING 非空；到期后为 0；非 SERVING 返回 null）。 */
    public Integer remainingSec(ImConversationRow conv, LocalDateTime now) {
        if (conv == null || !ImConversationRow.STATUS_SERVING.equals(conv.getStatus()) || conv.getStartedAt() == null) return null;
        long rem = Duration.between(now, endAt(conv)).getSeconds();
        return (int) Math.max(0L, rem);
    }

    // ------------------------------------------------------------------ 接口懒校验（SDD §7：接口访问懒校验 + 定时兜底）

    /** 读取 / 操作会话前懒校验：到达预约时间自动开始；到期（含宽限）自动结束并只读。返回同一个会话对象（已原地刷新）。 */
    @Transactional
    public ImConversationRow refresh(ImConversationRow conv) {
        if (conv == null || !ImConversationRow.TYPE_ORDER.equals(conv.getType())) return conv;
        LocalDateTime now = ServingSupport.nowLocal(clock);
        if (ImConversationRow.STATUS_PENDING.equals(conv.getStatus()) || ImConversationRow.STATUS_OPEN.equals(conv.getStatus())) {
            startIfDue(conv, now, null);
        }
        if (ImConversationRow.STATUS_SERVING.equals(conv.getStatus()) && !Boolean.TRUE.equals(conv.getReadOnly())) {
            LocalDateTime end = endAt(conv);
            if (end != null && !now.isBefore(end.plusSeconds(graceSeconds))) {
                finishService(conv, EndReason.TIME_EXHAUSTED.name(), 0L, "SYSTEM", now);
            }
        }
        return conv;
    }

    // ------------------------------------------------------------------ 开始服务（TC-SES-01）

    private boolean startIfDue(ImConversationRow conv, LocalDateTime now, Long appointmentId) {
        if (conv.getOrderId() == null) return false;
        if (!ImConversationRow.STATUS_PENDING.equals(conv.getStatus()) && !ImConversationRow.STATUS_OPEN.equals(conv.getStatus())) return false;
        OrderRow order = orders.findById(conv.getOrderId());
        if (order == null || !ConsultOrderStatus.PENDING_CONSULT.name().equals(order.getStatus())) return false;
        List<OrderAppointmentRow> appts = orders.listAppointments(order.getId());
        OrderAppointmentRow due = null;
        for (OrderAppointmentRow a : appts) {
            if (appointmentId != null && a.getId() != null && !appointmentId.equals(a.getId())) continue;
            if ("CONFIRMED".equals(a.getStatus()) && a.getStartAt() != null && !a.getStartAt().isAfter(now)) {
                due = a;
                break;
            }
        }
        if (due == null) return false;
        int baseSec = baseDurationSec(order, due);
        LocalDateTime startedAt = due.getStartAt();
        String fromStatus = conv.getStatus();
        if (sessions.markServing(conv.getId(), startedAt, String.valueOf(baseSec), now) == 0) return false;
        if (sessions.moveAppointment(due.getId(), "CONFIRMED", "SERVING", now) == 0) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前状态不可操作，请刷新后重试");
        }
        ServingSupport.log(orders, "APPOINTMENT", due.getId(), "CONFIRMED", "SERVING", 0L, "SYSTEM", "START_SERVICE", now);
        ServingSupport.log(orders, "CONVERSATION", conv.getId(), fromStatus, "SERVING", 0L, "SYSTEM", "START_SERVICE", now);
        ServingSupport.appendSystemMessage(im, conv.getId(), ImMessageRow.TYPE_SYSTEM_TIP,
                TIP_STARTED_PREFIX + (baseSec / 60) + " 分钟", now);
        conv.setStatus(ImConversationRow.STATUS_SERVING);
        conv.setStartedAt(startedAt);
        conv.setBaseDurationSec(String.valueOf(baseSec));
        conv.setExtraDurationSec("0");
        return true;
    }

    private int baseDurationSec(OrderRow order, OrderAppointmentRow due) {
        OrderSnapshotRow snap = orders.findSnapshot(order.getId());
        if (snap != null && snap.getDurationMin() != null && snap.getDurationMin() > 0) return snap.getDurationMin() * 60;
        if (due.getStartAt() != null && due.getEndAt() != null && due.getEndAt().isAfter(due.getStartAt())) {
            return (int) Duration.between(due.getStartAt(), due.getEndAt()).getSeconds();
        }
        return 50 * 60;
    }

    /** serviceStartJob：扫描已确认且到开始时间的预约并开始服务。 */
    @Transactional
    public int scanServiceStart() {
        LocalDateTime now = ServingSupport.nowLocal(clock);
        int n = 0;
        for (Long appointmentId : sessions.findStartableAppointmentIds(now, 200)) {
            OrderAppointmentRow a = orders.findAppointment(appointmentId);
            if (a == null || !"CONFIRMED".equals(a.getStatus()) || a.getStartAt() == null || a.getStartAt().isAfter(now)) continue;
            ImConversationRow conv = im.findOrderConversation(a.getOrderId());
            if (conv == null) continue;
            if (startIfDue(conv, now, appointmentId)) n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ 到期自动结束（TC-TIM-01）

    /** serviceExpireJob：扫描服务中的订单会话，到期（含宽限）自动结束。 */
    @Transactional
    public int scanServiceExpire() {
        LocalDateTime now = ServingSupport.nowLocal(clock);
        int n = 0;
        for (ImConversationRow conv : sessions.listServing(200)) {
            LocalDateTime end = endAt(conv);
            if (end != null && !now.isBefore(end.plusSeconds(graceSeconds))) {
                if (finishService(conv, EndReason.TIME_EXHAUSTED.name(), 0L, "SYSTEM", now)) n++;
            }
        }
        return n;
    }

    /** remainingNotifyJob：剩余时长 ≤ 5 分钟时发一次提醒（会话级标记防重）。 */
    @Transactional
    public int scanRemainingNotify() {
        LocalDateTime now = ServingSupport.nowLocal(clock);
        int n = 0;
        for (ImConversationRow conv : sessions.listServing(200)) {
            if (Boolean.TRUE.equals(conv.getRemainingNotified())) continue;
            Integer rem = remainingSec(conv, now);
            if (rem == null || rem <= 0 || rem > REMAINING_NOTIFY_WINDOW_SEC) continue;
            if (sessions.markRemainingNotified(conv.getId(), now) == 1) {
                ServingSupport.appendSystemMessage(im, conv.getId(), ImMessageRow.TYPE_SYSTEM_TIP, TIP_REMAINING_5, now);
                n++;
            }
        }
        return n;
    }

    /** 结束服务统一口径（手动结束 / 到期自动结束共用）：会话只读 + 订单转待评价 + 预约完成 + 系统提示 + 通知用户。 */
    @Transactional
    public boolean finishService(ImConversationRow conv, String endReason, Long actorId, String actorRole, LocalDateTime now) {
        if (conv == null || !ImConversationRow.TYPE_ORDER.equals(conv.getType())) return false;
        String fromStatus = conv.getStatus();
        if (sessions.endConversation(conv.getId(), endReason, now) == 0) return false;
        sessions.cancelPendingExtras(conv.getId());
        closeActiveCall(conv, now);
        OrderRow order = conv.getOrderId() == null ? null : orders.findById(conv.getOrderId());
        if (order != null) {
            boolean consultEnded = "CONSULT".equals(order.getType())
                    && ConsultOrderStatus.PENDING_CONSULT.name().equals(order.getStatus())
                    && sessions.markPendingEvaluate(order.getId(), now) == 1;
            boolean listeningEnded = "LISTENING".equals(order.getType())
                    && "SERVING".equals(order.getStatus())
                    && sessions.markListeningPendingEvaluate(order.getId(), now) == 1;
            if (consultEnded || listeningEnded) {
                String entity = consultEnded ? "CONSULT_ORDER" : "LISTENING_ORDER";
                String from = consultEnded ? ConsultOrderStatus.PENDING_CONSULT.name() : "SERVING";
                ServingSupport.log(orders, entity, order.getId(), from, "PENDING_EVALUATE", actorId, actorRole, "SERVICE_END", now);
                ServingSupport.notifyUser(orders, order.getUserId(), NotificationRow.USER_TYPE_USER, "SERVICE_ENDED",
                        "服务已结束", "订单 " + order.getOrderNo() + " 服务已结束，请对本次服务进行评价", order.getId(), now, events);
                if (listeningEnded && "USER".equals(actorRole) && counselors != null && order.getCounselorId() != null) {
                    CounselorRow c = counselors.findById(order.getCounselorId());
                    if (c != null && c.getUserId() != null) {
                        ServingSupport.notifyUser(orders, c.getUserId(), NotificationRow.USER_TYPE_COUNSELOR,
                                "SERVICE_ENDED_BY_USER", "用户已结束服务",
                                "订单 " + order.getOrderNo() + " 用户已结束倾听服务，请查看订单", order.getId(), now, events);
                    }
                }
            }
            for (Long apptId : sessions.listAppointmentIdsByOrder(order.getId())) {
                if (sessions.moveAppointment(apptId, "SERVING", "DONE", now) == 1) {
                    ServingSupport.log(orders, "APPOINTMENT", apptId, "SERVING", "DONE", actorId, actorRole, "FINISH", now);
                }
            }
        }
        ServingSupport.log(orders, "CONVERSATION", conv.getId(), fromStatus, ImConversationRow.STATUS_ENDED,
                actorId, actorRole, "END", now);
        String tip = EndReason.TIME_EXHAUSTED.name().equals(endReason) ? TIP_TIME_EXHAUSTED : TIP_SERVICE_ENDED;
        ServingSupport.appendSystemMessage(im, conv.getId(), ImMessageRow.TYPE_SYSTEM_TIP, tip, now);
        conv.setStatus(ImConversationRow.STATUS_ENDED);
        conv.setReadOnly(true);
        conv.setEndedAt(now);
        conv.setEndReason(endReason);
        return true;
    }

    private void closeActiveCall(ImConversationRow conv, LocalDateTime now) {
        if (conv.getOrderId() == null) return;
        CallRecordRow call = sessions.findActiveCallByOrder(conv.getOrderId());
        if (call == null) return;
        if (CallRecordRow.STATUS_ACCEPTED.equals(call.getStatus())) {
            LocalDateTime answered = call.getAnsweredAt() == null ? call.getStartedAt() : call.getAnsweredAt();
            int duration = (int) Math.max(0L, Duration.between(call.getStartedAt(), now).getSeconds());
            int billable = (int) Math.max(0L, Duration.between(answered, now).getSeconds());
            if (sessions.moveCall(call.getId(), "ACCEPTED", CallStatus.ENDED.name(), answered, now,
                    String.valueOf(duration), String.valueOf(billable)) == 1) {
                call.setStatus(CallStatus.ENDED.name());
                call.setEndedAt(now);
                call.setDurationSec(String.valueOf(duration));
                call.setBillableSec(String.valueOf(billable));
                ServingSupport.appendCallMessage(im, call);
            }
        } else if (sessions.moveCall(call.getId(), "RINGING", CallStatus.CANCELED.name(), null, now, "0", "0") == 1) {
            call.setStatus(CallStatus.CANCELED.name());
            call.setEndedAt(now);
            call.setDurationSec("0");
            call.setBillableSec("0");
            ServingSupport.appendCallMessage(im, call);
        }
    }
}