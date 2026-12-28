package com.ruoyi.zhishan.m4;

import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.m2.M2Fakes;
import com.ruoyi.zhishan.m3.ImFakes;
import com.ruoyi.zhishan.order.OrderAppointmentRow;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.serving.CallRecordRow;
import com.ruoyi.zhishan.serving.CounselingRecordRow;
import com.ruoyi.zhishan.serving.ExtraTimeRequestRow;
import com.ruoyi.zhishan.serving.mapper.ServiceSessionMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** M4 L1/L2 测试用内存 ServiceSessionMapper 假实现（共享 ImMapperFake 会话表与 OrderMapperFake 订单/预约/快照表）。 */
public final class ServingFakes {
    private ServingFakes() {}

    public static final class ServiceSessionMapperFake implements ServiceSessionMapper {
        public final ImFakes.ImMapperFake im;
        public final M2Fakes.OrderMapperFake orders;
        public final Map<Long, CallRecordRow> calls = new LinkedHashMap<>();
        public final Map<Long, ExtraTimeRequestRow> extras = new LinkedHashMap<>();
        public final Map<Long, CounselingRecordRow> records = new LinkedHashMap<>();
        private long callSeq = 0;
        private long extraSeq = 0;
        private long recordSeq = 0;

        public ServiceSessionMapperFake(ImFakes.ImMapperFake im, M2Fakes.OrderMapperFake orders) {
            this.im = im;
            this.orders = orders;
        }

        // ---------- conversation ----------
        @Override public Long lockConversation(long id) {
            return im.conversations.containsKey(id) ? id : null;
        }

        @Override public int markServing(long id, LocalDateTime startedAt, String baseSec, LocalDateTime now) {
            ImConversationRow c = im.conversations.get(id);
            if (c == null || c.getReadOnly() != null && c.getReadOnly()) return 0;
            if (!ImConversationRow.STATUS_PENDING.equals(c.getStatus()) && !ImConversationRow.STATUS_OPEN.equals(c.getStatus())) return 0;
            c.setStatus(ImConversationRow.STATUS_SERVING);
            c.setStartedAt(startedAt);
            c.setBaseDurationSec(baseSec);
            c.setExtraDurationSec("0");
            c.setUpdatedAt(now);
            c.setVersion((c.getVersion() == null ? 0 : c.getVersion()) + 1);
            return 1;
        }

        @Override public int updateExtraDuration(long id, String extraSec, LocalDateTime now) {
            ImConversationRow c = im.conversations.get(id);
            if (c == null || !ImConversationRow.STATUS_SERVING.equals(c.getStatus()) || Boolean.TRUE.equals(c.getReadOnly())) return 0;
            c.setExtraDurationSec(extraSec);
            c.setUpdatedAt(now);
            c.setVersion((c.getVersion() == null ? 0 : c.getVersion()) + 1);
            return 1;
        }

        @Override public int endConversation(long id, String reason, LocalDateTime now) {
            ImConversationRow c = im.conversations.get(id);
            if (c == null || ImConversationRow.STATUS_ENDED.equals(c.getStatus()) || Boolean.TRUE.equals(c.getReadOnly())) return 0;
            c.setStatus(ImConversationRow.STATUS_ENDED);
            c.setReadOnly(true);
            c.setEndedAt(now);
            c.setEndReason(reason);
            c.setUpdatedAt(now);
            c.setVersion((c.getVersion() == null ? 0 : c.getVersion()) + 1);
            return 1;
        }

        @Override public int markRemainingNotified(long id, LocalDateTime now) {
            ImConversationRow c = im.conversations.get(id);
            if (c == null || Boolean.TRUE.equals(c.getRemainingNotified())) return 0;
            c.setRemainingNotified(true);
            c.setUpdatedAt(now);
            return 1;
        }

        @Override public List<ImConversationRow> listServing(int limit) {
            List<ImConversationRow> out = new ArrayList<>();
            for (Long id : im.conversations.keySet()) {
                ImConversationRow c = im.findConversation(id);
                if (ImConversationRow.TYPE_ORDER.equals(c.getType()) && ImConversationRow.STATUS_SERVING.equals(c.getStatus())) {
                    out.add(c);
                }
                if (out.size() >= limit) break;
            }
            return out;
        }

        // ---------- appointment / order ----------
        @Override public List<Long> findStartableAppointmentIds(LocalDateTime now, int limit) {
            List<OrderAppointmentRow> all = new ArrayList<>();
            for (OrderAppointmentRow a : orders.appointments.values()) {
                if ("CONFIRMED".equals(a.getStatus()) && a.getStartAt() != null && !a.getStartAt().isAfter(now)) {
                    all.add(copyAppt(a));
                }
            }
            all.sort(Comparator.comparing(OrderAppointmentRow::getStartAt).thenComparing(OrderAppointmentRow::getId));
            List<Long> ids = new ArrayList<>();
            for (OrderAppointmentRow a : all) if (ids.size() < limit) ids.add(a.getId());
            return ids;
        }

        @Override public List<Long> listAppointmentIdsByOrder(long orderId) {
            List<Long> ids = new ArrayList<>();
            for (OrderAppointmentRow a : orders.appointments.values()) {
                if (a.getOrderId() != null && a.getOrderId() == orderId) ids.add(a.getId());
            }
            return ids;
        }

        @Override public int moveAppointment(long id, String from, String to, LocalDateTime now) {
            OrderAppointmentRow a = orders.appointments.get(id);
            if (a == null || !from.equals(a.getStatus())) return 0;
            a.setStatus(to);
            a.setUpdatedAt(now);
            return 1;
        }

        @Override public int markPendingEvaluate(long id, LocalDateTime now) {
            OrderRow o = orders.orders.get(id);
            if (o == null || !"PENDING_CONSULT".equals(o.getStatus())) return 0;
            o.setStatus("PENDING_EVALUATE");
            int used = o.getUsedCount() == null ? 0 : Integer.parseInt(o.getUsedCount());
            o.setUsedCount(String.valueOf(used + 1));
            o.setVersion((o.getVersion() == null ? 0 : o.getVersion()) + 1);
            o.setUpdatedAt(now);
            return 1;
        }

        @Override public int markListeningPendingEvaluate(long id, LocalDateTime now) {
            OrderRow o = orders.orders.get(id);
            if (o == null || !"SERVING".equals(o.getStatus())) return 0;
            o.setStatus("PENDING_EVALUATE");
            int used = o.getUsedCount() == null ? 0 : Integer.parseInt(o.getUsedCount());
            o.setUsedCount(String.valueOf(used + 1));
            o.setVersion((o.getVersion() == null ? 0 : o.getVersion()) + 1);
            o.setUpdatedAt(now);
            return 1;
        }

        // ---------- call_record ----------
        @Override public int insertCall(CallRecordRow row) {
            row.setId(++callSeq);
            calls.put(row.getId(), copyCall(row));
            return 1;
        }

        @Override public CallRecordRow findCall(long id) {
            return calls.containsKey(id) ? copyCall(calls.get(id)) : null;
        }

        @Override public CallRecordRow findActiveCallByOrder(long orderId) {
            CallRecordRow best = null;
            for (CallRecordRow c : calls.values()) {
                if (c.getOrderId() != null && c.getOrderId() == orderId
                        && ("RINGING".equals(c.getStatus()) || "ACCEPTED".equals(c.getStatus()))) {
                    if (best == null || c.getId() > best.getId()) best = c;
                }
            }
            return best == null ? null : copyCall(best);
        }

        @Override public List<CallRecordRow> listCalls(long sessionId, Long beforeId, int limit) {
            List<CallRecordRow> all = new ArrayList<>();
            for (CallRecordRow c : calls.values()) {
                if (c.getSessionId() == sessionId && (beforeId == null || c.getId() < beforeId)) all.add(copyCall(c));
            }
            all.sort(Comparator.comparing(CallRecordRow::getId).reversed());
            return new ArrayList<>(all.subList(0, Math.min(limit, all.size())));
        }

        @Override public int countCalls(long sessionId) {
            int n = 0;
            for (CallRecordRow c : calls.values()) if (c.getSessionId() == sessionId) n++;
            return n;
        }

        @Override public int moveCall(long id, String from, String to, LocalDateTime answeredAt, LocalDateTime endedAt,
                                      String durationSec, String billableSec) {
            CallRecordRow c = calls.get(id);
            if (c == null || !from.equals(c.getStatus())) return 0;
            c.setStatus(to);
            c.setAnsweredAt(answeredAt);
            c.setEndedAt(endedAt);
            c.setDurationSec(durationSec);
            c.setBillableSec(billableSec);
            return 1;
        }

        @Override public List<CallRecordRow> findRingTimeouts(LocalDateTime cutoff, int limit) {
            List<CallRecordRow> out = new ArrayList<>();
            for (CallRecordRow c : calls.values()) {
                if ("RINGING".equals(c.getStatus()) && c.getStartedAt() != null && !c.getStartedAt().isAfter(cutoff)) {
                    out.add(copyCall(c));
                }
            }
            out.sort(Comparator.comparing(CallRecordRow::getId));
            return new ArrayList<>(out.subList(0, Math.min(limit, out.size())));
        }

        // ---------- extra_time_request ----------
        @Override public int insertExtra(ExtraTimeRequestRow row) {
            row.setId(++extraSeq);
            extras.put(row.getId(), copyExtra(row));
            return 1;
        }

        @Override public ExtraTimeRequestRow findExtra(long id) {
            return extras.containsKey(id) ? copyExtra(extras.get(id)) : null;
        }

        @Override public ExtraTimeRequestRow findPendingExtra(long sessionId) {
            ExtraTimeRequestRow best = null;
            for (ExtraTimeRequestRow e : extras.values()) {
                if (e.getSessionId() == sessionId && "PENDING".equals(e.getStatus())) {
                    if (best == null || e.getId() > best.getId()) best = e;
                }
            }
            return best == null ? null : copyExtra(best);
        }

        @Override public int moveExtra(long id, String from, String to, LocalDateTime respondedAt) {
            ExtraTimeRequestRow e = extras.get(id);
            if (e == null || !from.equals(e.getStatus())) return 0;
            e.setStatus(to);
            e.setRespondedAt(respondedAt);
            return 1;
        }

        @Override public int cancelPendingExtras(long sessionId) {
            int n = 0;
            for (ExtraTimeRequestRow e : extras.values()) {
                if (e.getSessionId() == sessionId && "PENDING".equals(e.getStatus())) {
                    e.setStatus("CANCELED");
                    n++;
                }
            }
            return n;
        }

        @Override public List<ExtraTimeRequestRow> findExpiredExtras(LocalDateTime now, int limit) {
            List<ExtraTimeRequestRow> out = new ArrayList<>();
            for (ExtraTimeRequestRow e : extras.values()) {
                if ("PENDING".equals(e.getStatus()) && e.getExpiresAt() != null && !e.getExpiresAt().isAfter(now)) {
                    out.add(copyExtra(e));
                }
            }
            out.sort(Comparator.comparing(ExtraTimeRequestRow::getId));
            return new ArrayList<>(out.subList(0, Math.min(limit, out.size())));
        }

        // ---------- counseling_record ----------
        @Override public int insertRecord(CounselingRecordRow row) {
            row.setId(++recordSeq);
            records.put(row.getId(), copyRecord(row));
            return 1;
        }

        @Override public List<CounselingRecordRow> listRecordsByOrder(long orderId) {
            List<CounselingRecordRow> out = new ArrayList<>();
            for (CounselingRecordRow r : records.values()) if (r.getOrderId() == orderId) out.add(copyRecord(r));
            out.sort(Comparator.comparing(CounselingRecordRow::getId).reversed());
            return out;
        }

        @Override public CounselingRecordRow findRecordByAppointment(long orderId, long appointmentId) {
            for (CounselingRecordRow r : records.values()) {
                if (r.getOrderId() == orderId && r.getAppointmentId() != null && r.getAppointmentId() == appointmentId) {
                    return copyRecord(r);
                }
            }
            return null;
        }

        private static OrderAppointmentRow copyAppt(OrderAppointmentRow s) {
            OrderAppointmentRow r = new OrderAppointmentRow();
            r.setId(s.getId());
            r.setOrderId(s.getOrderId());
            r.setSeq(s.getSeq());
            r.setSlotId(s.getSlotId());
            r.setStartAt(s.getStartAt());
            r.setEndAt(s.getEndAt());
            r.setStatus(s.getStatus());
            r.setCreatedAt(s.getCreatedAt());
            r.setUpdatedAt(s.getUpdatedAt());
            return r;
        }

        private static CallRecordRow copyCall(CallRecordRow s) {
            CallRecordRow r = new CallRecordRow();
            r.setId(s.getId());
            r.setSessionId(s.getSessionId());
            r.setOrderId(s.getOrderId());
            r.setInitiatorId(s.getInitiatorId());
            r.setCallType(s.getCallType());
            r.setStatus(s.getStatus());
            r.setStartedAt(s.getStartedAt());
            r.setAnsweredAt(s.getAnsweredAt());
            r.setEndedAt(s.getEndedAt());
            r.setDurationSec(s.getDurationSec());
            r.setBillableSec(s.getBillableSec());
            return r;
        }

        private static ExtraTimeRequestRow copyExtra(ExtraTimeRequestRow s) {
            ExtraTimeRequestRow r = new ExtraTimeRequestRow();
            r.setId(s.getId());
            r.setSessionId(s.getSessionId());
            r.setOrderId(s.getOrderId());
            r.setInitiatorId(s.getInitiatorId());
            r.setMinutes(s.getMinutes());
            r.setAmountCent(s.getAmountCent());
            r.setStatus(s.getStatus());
            r.setExpiresAt(s.getExpiresAt());
            r.setRespondedAt(s.getRespondedAt());
            r.setCreatedAt(s.getCreatedAt());
            return r;
        }

        private static CounselingRecordRow copyRecord(CounselingRecordRow s) {
            CounselingRecordRow r = new CounselingRecordRow();
            r.setId(s.getId());
            r.setOrderId(s.getOrderId());
            r.setAppointmentId(s.getAppointmentId());
            r.setCounselorId(s.getCounselorId());
            r.setPayload(s.getPayload());
            r.setSubmittedAt(s.getSubmittedAt());
            return r;
        }
    }
}