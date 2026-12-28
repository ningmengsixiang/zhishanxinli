package com.ruoyi.zhishan.m2;

import com.ruoyi.zhishan.order.NotificationRow;
import com.ruoyi.zhishan.order.OrderAppointmentRow;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.order.OrderSnapshotRow;
import com.ruoyi.zhishan.order.PaymentRecordRow;
import com.ruoyi.zhishan.order.RefundGateway;
import com.ruoyi.zhishan.order.RefundOrderRow;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.order.mapper.PaymentMapper;
import com.ruoyi.zhishan.order.mapper.RefundMapper;
import com.ruoyi.zhishan.presale.ConversationRow;
import com.ruoyi.zhishan.s4.S4Fakes;
import com.ruoyi.zhishan.schedule.ScheduleSlotRow;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** M2 L1/L2 测试用内存 Mapper 假实现（语义对齐 MyBatis 接口与 SQL 条件；时段/会话与 S4 假实现共享状态）。 */
public final class M2Fakes {
    private M2Fakes() {}

    // ======================= OrderMapper =======================
    public static final class OrderMapperFake implements OrderMapper {
        public final Map<Long, OrderRow> orders = new LinkedHashMap<>();
        public final Map<Long, OrderSnapshotRow> snapshots = new LinkedHashMap<>();
        public final Map<Long, OrderAppointmentRow> appointments = new LinkedHashMap<>();
        public final List<NotificationRow> notifications = new ArrayList<>();
        public final List<String[]> transitionLogs = new ArrayList<>();
        public final S4Fakes.ScheduleMapperFake scheduleMapper;
        public final S4Fakes.PresaleMapperFake presaleMapper;
        private long orderSeq = 0;
        private long apptSeq = 0;
        private long snapSeq = 0;
        private long notifSeq = 0;

        public OrderMapperFake(S4Fakes.ScheduleMapperFake scheduleMapper, S4Fakes.PresaleMapperFake presaleMapper) {
            this.scheduleMapper = scheduleMapper;
            this.presaleMapper = presaleMapper;
        }

        @Override public OrderRow findById(long id) { return orders.containsKey(id) ? copy(orders.get(id)) : null; }

        @Override public OrderRow findByOrderNo(String orderNo) {
            for (OrderRow o : orders.values()) if (Objects.equals(o.getOrderNo(), orderNo)) return copy(o);
            return null;
        }

        @Override public OrderRow findByIdempotencyKey(String key) {
            if (key == null) return null;
            for (OrderRow o : orders.values()) if (key.equals(o.getIdempotencyKey())) return copy(o);
            return null;
        }

        @Override public int insert(OrderRow row) {
            row.setId(++orderSeq);
            orders.put(row.getId(), copy(row));
            return 1;
        }

        @Override public int updateOrderNo(long id, String orderNo, LocalDateTime updatedAt) {
            OrderRow cur = orders.get(id);
            if (cur == null) return 0;
            cur.setOrderNo(orderNo);
            cur.setUpdatedAt(updatedAt);
            return 1;
        }

        @Override public int markPaid(long id, String channel, LocalDateTime paidAt) {
            OrderRow cur = orders.get(id);
            if (cur == null || !"PENDING_PAY".equals(cur.getStatus())) return 0;
            cur.setStatus("PENDING_CONFIRM");
            cur.setPayChannel(channel);
            cur.setPaidAt(paidAt);
            cur.setVersion((cur.getVersion() == null ? 0 : cur.getVersion()) + 1);
            cur.setUpdatedAt(paidAt);
            return 1;
        }

        @Override public int markListeningPaid(long id, String channel, LocalDateTime paidAt) {
            OrderRow cur = orders.get(id);
            if (cur == null || !"PENDING_PAY".equals(cur.getStatus())) return 0;
            cur.setStatus("PENDING_SERVE");
            cur.setPayChannel(channel);
            cur.setPaidAt(paidAt);
            cur.setVersion((cur.getVersion() == null ? 0 : cur.getVersion()) + 1);
            cur.setUpdatedAt(paidAt);
            return 1;
        }

        @Override public int markListeningServing(long id, LocalDateTime acceptedAt) {
            OrderRow cur = orders.get(id);
            if (cur == null || !"PENDING_SERVE".equals(cur.getStatus())) return 0;
            cur.setStatus("SERVING");
            cur.setConfirmedAt(acceptedAt);
            cur.setVersion((cur.getVersion() == null ? 0 : cur.getVersion()) + 1);
            cur.setUpdatedAt(acceptedAt);
            return 1;
        }

        @Override public int markListeningRefunded(long id, String reasonCode, String reason, LocalDateTime now) {
            OrderRow cur = orders.get(id);
            if (cur == null || !"PENDING_SERVE".equals(cur.getStatus())) return 0;
            cur.setStatus("REFUNDED");
            cur.setRefundStatus("REFUNDED");
            cur.setCancelReasonCode(reasonCode);
            cur.setCancelReason(reason);
            cur.setVersion((cur.getVersion() == null ? 0 : cur.getVersion()) + 1);
            cur.setUpdatedAt(now);
            return 1;
        }

        @Override public int markConfirmed(long id, LocalDateTime confirmedAt) {
            OrderRow cur = orders.get(id);
            if (cur == null || !"PENDING_CONFIRM".equals(cur.getStatus())) return 0;
            cur.setStatus("PENDING_CONSULT");
            cur.setSubStatus("PENDING_SERVE");
            cur.setConfirmedAt(confirmedAt);
            cur.setVersion((cur.getVersion() == null ? 0 : cur.getVersion()) + 1);
            cur.setUpdatedAt(confirmedAt);
            return 1;
        }

        @Override public int markCompleted(long id, LocalDateTime completedAt) {
            OrderRow cur = orders.get(id);
            if (cur == null || !"PENDING_EVALUATE".equals(cur.getStatus())) return 0;
            cur.setStatus("COMPLETED");
            cur.setCompletedAt(completedAt);
            cur.setVersion((cur.getVersion() == null ? 0 : cur.getVersion()) + 1);
            cur.setUpdatedAt(completedAt);
            return 1;
        }

        @Override public List<Long> findPendingEvaluateTimeoutIds(LocalDateTime cutoff, int limit) {
            List<Long> out = new ArrayList<>();
            for (OrderRow o : orders.values()) {
                if (("CONSULT".equals(o.getType()) || "LISTENING".equals(o.getType())) && "PENDING_EVALUATE".equals(o.getStatus())
                        && o.getUpdatedAt() != null && !o.getUpdatedAt().isAfter(cutoff)) out.add(o.getId());
            }
            out.sort(Long::compareTo);
            return out.size() <= limit ? out : new ArrayList<>(out.subList(0, limit));
        }

        @Override public int markCanceled(long id, String expectedStatus, String reasonCode, String reason, LocalDateTime now) {
            OrderRow cur = orders.get(id);
            if (cur == null || !Objects.equals(expectedStatus, cur.getStatus())) return 0;
            cur.setStatus("CANCELED");
            cur.setCancelReasonCode(reasonCode);
            cur.setCancelReason(reason);
            cur.setVersion((cur.getVersion() == null ? 0 : cur.getVersion()) + 1);
            cur.setUpdatedAt(now);
            return 1;
        }

        public final java.util.Set<Long> settledOrderIds = new java.util.HashSet<>();

        @Override public List<Long> findSettlementCandidateIds(int limit) {
            List<Long> out = new ArrayList<>();
            for (OrderRow o : orders.values()) {
                if ("COMPLETED".equals(o.getStatus()) && o.paidAmountCent() > 0 && !settledOrderIds.contains(o.getId())) out.add(o.getId());
            }
            out.sort(Long::compareTo);
            return out.size() <= limit ? out : new ArrayList<>(out.subList(0, limit));
        }

        @Override public int updateCounselorIncome(long id, long income) {
            OrderRow cur = orders.get(id);
            if (cur == null) return 0;
            cur.setCounselorIncomeCent(income);
            settledOrderIds.add(id);
            return 1;
        }

        @Override public int updateRefundStatus(long id, String refundStatus, LocalDateTime now) {
            OrderRow cur = orders.get(id);
            if (cur == null) return 0;
            cur.setRefundStatus(refundStatus);
            cur.setUpdatedAt(now);
            return 1;
        }

        @Override public int updateSubStatus(long id, String subStatus, LocalDateTime now) {
            OrderRow cur = orders.get(id);
            if (cur == null) return 0;
            cur.setSubStatus(subStatus);
            cur.setUpdatedAt(now);
            return 1;
        }

        @Override public List<Long> findPayTimeoutIds(LocalDateTime now, int limit) {
            List<Long> out = new ArrayList<>();
            for (OrderRow o : orders.values()) {
                if (("CONSULT".equals(o.getType()) || "LISTENING".equals(o.getType())) && "PENDING_PAY".equals(o.getStatus())
                        && o.getPayExpireAt() != null && !o.getPayExpireAt().isAfter(now)) out.add(o.getId());
            }
            out.sort(Long::compareTo);
            return out.size() <= limit ? out : new ArrayList<>(out.subList(0, limit));
        }

        @Override public List<Long> findConfirmTimeoutIds(LocalDateTime cutoff, int limit) {
            List<Long> out = new ArrayList<>();
            for (OrderRow o : orders.values()) {
                if ("CONSULT".equals(o.getType()) && "PENDING_CONFIRM".equals(o.getStatus())
                        && o.getPaidAt() != null && !o.getPaidAt().isAfter(cutoff)) out.add(o.getId());
            }
            out.sort(Long::compareTo);
            return out.size() <= limit ? out : new ArrayList<>(out.subList(0, limit));
        }

        @Override public List<OrderRow> listByUser(long userId, String status, int limit) {
            List<OrderRow> out = new ArrayList<>();
            for (OrderRow o : orders.values()) {
                if (!"CONSULT".equals(o.getType()) || o.getUserId() == null || o.getUserId() != userId) continue;
                if (status != null && !status.equals(o.getStatus())) continue;
                out.add(copy(o));
            }
            out.sort(Comparator.comparing(OrderRow::getId).reversed());
            return out.size() <= limit ? out : new ArrayList<>(out.subList(0, limit));
        }

        @Override public List<OrderRow> listByCounselor(long counselorId, String status, int limit) {
            List<OrderRow> out = new ArrayList<>();
            for (OrderRow o : orders.values()) {
                if (!"CONSULT".equals(o.getType()) || o.getCounselorId() == null || o.getCounselorId() != counselorId) continue;
                if (status != null && !status.equals(o.getStatus())) continue;
                out.add(copy(o));
            }
            out.sort(Comparator.comparing(OrderRow::getId).reversed());
            return out.size() <= limit ? out : new ArrayList<>(out.subList(0, limit));
        }

        @Override public List<OrderRow> listListeningByUser(long userId, int limit) {
            List<OrderRow> out = new ArrayList<>();
            for (OrderRow o : orders.values()) {
                if ("LISTENING".equals(o.getType()) && o.getUserId() != null && o.getUserId() == userId) out.add(copy(o));
            }
            out.sort(Comparator.comparing(OrderRow::getId).reversed());
            return out.size() <= limit ? out : new ArrayList<>(out.subList(0, limit));
        }

        @Override public List<OrderRow> listListeningByCounselor(long counselorId, int limit) {
            List<OrderRow> out = new ArrayList<>();
            for (OrderRow o : orders.values()) {
                if ("LISTENING".equals(o.getType()) && o.getCounselorId() != null && o.getCounselorId() == counselorId) out.add(copy(o));
            }
            out.sort(Comparator.comparing(OrderRow::getId).reversed());
            return out.size() <= limit ? out : new ArrayList<>(out.subList(0, limit));
        }

        @Override public int insertSnapshot(OrderSnapshotRow row) {
            row.setId(++snapSeq);
            snapshots.put(row.getOrderId(), copy(row));
            return 1;
        }

        @Override public OrderSnapshotRow findSnapshot(long orderId) {
            return snapshots.containsKey(orderId) ? copy(snapshots.get(orderId)) : null;
        }

        @Override public int insertAppointment(OrderAppointmentRow row) {
            row.setId(++apptSeq);
            appointments.put(row.getId(), copy(row));
            return 1;
        }

        @Override public OrderAppointmentRow findAppointment(long id) {
            return appointments.containsKey(id) ? copy(appointments.get(id)) : null;
        }

        @Override public List<OrderAppointmentRow> listAppointments(long orderId) {
            List<OrderAppointmentRow> out = new ArrayList<>();
            for (OrderAppointmentRow a : appointments.values()) if (a.getOrderId() != null && a.getOrderId() == orderId) out.add(copy(a));
            out.sort(Comparator.comparing((OrderAppointmentRow a) -> a.getSeq() == null ? 0 : a.getSeq()).thenComparing(OrderAppointmentRow::getId));
            return out;
        }

        @Override public int maxSeq(long orderId) {
            int max = 0;
            for (OrderAppointmentRow a : appointments.values()) {
                if (a.getOrderId() != null && a.getOrderId() == orderId && a.getSeq() != null) max = Math.max(max, a.getSeq());
            }
            return max;
        }

        @Override public int moveAppointments(long orderId, String from, String to, LocalDateTime now) {
            int n = 0;
            for (OrderAppointmentRow a : appointments.values()) {
                if (a.getOrderId() != null && a.getOrderId() == orderId && from.equals(a.getStatus())) {
                    a.setStatus(to);
                    a.setUpdatedAt(now);
                    n++;
                }
            }
            return n;
        }

        @Override public int updateAppointmentTime(long id, LocalDateTime startAt, LocalDateTime endAt, LocalDateTime now) {
            OrderAppointmentRow cur = appointments.get(id);
            if (cur == null) return 0;
            cur.setStartAt(startAt);
            cur.setEndAt(endAt);
            cur.setUpdatedAt(now);
            return 1;
        }

        @Override public int lockSlot(long slotId, long orderId, long appointmentId, LocalDateTime now) {
            ScheduleSlotRow s = scheduleMapper.slots.get(slotId);
            if (s == null || !ScheduleSlotRow.AVAILABLE.equals(s.getStatus())) return 0;
            s.setStatus(ScheduleSlotRow.LOCKED);
            s.setOrderId(orderId);
            s.setAppointmentId(appointmentId);
            s.setUpdatedAt(now);
            return 1;
        }

        @Override public int bookSlot(long slotId, long orderId, LocalDateTime now) {
            ScheduleSlotRow s = scheduleMapper.slots.get(slotId);
            if (s == null || !ScheduleSlotRow.LOCKED.equals(s.getStatus())
                    || s.getOrderId() == null || s.getOrderId() != orderId) return 0;
            s.setStatus(ScheduleSlotRow.BOOKED);
            s.setUpdatedAt(now);
            return 1;
        }

        @Override public int bookAvailableSlot(long slotId, long orderId, long appointmentId, LocalDateTime now) {
            ScheduleSlotRow s = scheduleMapper.slots.get(slotId);
            if (s == null || !ScheduleSlotRow.AVAILABLE.equals(s.getStatus())) return 0;
            s.setStatus(ScheduleSlotRow.BOOKED);
            s.setOrderId(orderId);
            s.setAppointmentId(appointmentId);
            s.setUpdatedAt(now);
            return 1;
        }

        @Override public int releaseSlotsByOrder(long orderId, LocalDateTime now) {
            int n = 0;
            for (ScheduleSlotRow s : scheduleMapper.slots.values()) {
                if (s.getOrderId() != null && s.getOrderId() == orderId
                        && (ScheduleSlotRow.LOCKED.equals(s.getStatus()) || ScheduleSlotRow.BOOKED.equals(s.getStatus()))) {
                    s.setStatus(ScheduleSlotRow.AVAILABLE);
                    s.setOrderId(null);
                    s.setAppointmentId(null);
                    s.setUpdatedAt(now);
                    n++;
                }
            }
            return n;
        }

        @Override public int insertOrderConversation(ConversationRow row) {
            long max = 0;
            for (Long id : presaleMapper.conversations.keySet()) max = Math.max(max, id);
            row.setId(max + 1);
            presaleMapper.conversations.put(row.getId(), convCopy(row));
            return 1;
        }

        @Override public ConversationRow findOrderConversation(long orderId) {
            for (ConversationRow c : presaleMapper.conversations.values()) {
                if ("ORDER".equals(c.getType()) && c.getOrderId() != null && c.getOrderId() == orderId) return convCopy(c);
            }
            return null;
        }

        @Override public int endOrderConversation(long orderId, String reason, LocalDateTime now) {
            int n = 0;
            for (ConversationRow c : presaleMapper.conversations.values()) {
                if ("ORDER".equals(c.getType()) && c.getOrderId() != null && c.getOrderId() == orderId
                        && !Boolean.TRUE.equals(c.getReadOnly())) {
                    c.setStatus("ENDED");
                    c.setReadOnly(true);
                    c.setEndedAt(now);
                    c.setEndReason(reason);
                    c.setVersion((c.getVersion() == null ? 0 : c.getVersion()) + 1);
                    c.setUpdatedAt(now);
                    n++;
                }
            }
            return n;
        }

        @Override public int insertNotification(NotificationRow row) {
            row.setId(++notifSeq);
            notifications.add(notifCopy(row));
            return 1;
        }

        @Override public int insertTransitionLog(String entityType, long entityId, String fromState, String toState,
                                                Long actorId, String actorRole, String reason, LocalDateTime createdAt) {
            transitionLogs.add(new String[]{entityType, String.valueOf(entityId), fromState, toState,
                    actorId == null ? null : String.valueOf(actorId), actorRole, reason});
            return 1;
        }

        public long activeSlotCount(long counselorId) {
            long n = 0;
            for (ScheduleSlotRow s : scheduleMapper.slots.values()) {
                if (s.getCounselorId() != null && s.getCounselorId() == counselorId
                        && !ScheduleSlotRow.AVAILABLE.equals(s.getStatus())) n++;
            }
            return n;
        }

        public List<String[]> logsOf(String entityType) {
            List<String[]> out = new ArrayList<>();
            for (String[] l : transitionLogs) if (entityType.equals(l[0])) out.add(l);
            return out;
        }

        private static OrderRow copy(OrderRow s) {
            OrderRow c = new OrderRow();
            c.setId(s.getId());
            c.setOrderNo(s.getOrderNo());
            c.setType(s.getType());
            c.setUserId(s.getUserId());
            c.setCounselorId(s.getCounselorId());
            c.setProductId(s.getProductId());
            c.setPackageId(s.getPackageId());
            c.setServiceMode(s.getServiceMode());
            c.setContactName(s.getContactName());
            c.setQuestionDesc(s.getQuestionDesc());
            c.setQuantity(s.getQuantity());
            c.setUsedCount(s.getUsedCount());
            c.setUnitPriceCent(s.getUnitPriceCent());
            c.setTotalAmountCent(s.getTotalAmountCent());
            c.setDiscountCent(s.getDiscountCent());
            c.setPaidAmountCent(s.getPaidAmountCent());
            c.setStatus(s.getStatus());
            c.setSubStatus(s.getSubStatus());
            c.setCommissionRateBp(s.getCommissionRateBp());
            c.setCounselorIncomeCent(s.getCounselorIncomeCent());
            c.setPayChannel(s.getPayChannel());
            c.setPayExpireAt(s.getPayExpireAt());
            c.setPaidAt(s.getPaidAt());
            c.setConfirmedAt(s.getConfirmedAt());
            c.setCompletedAt(s.getCompletedAt());
            c.setCancelReason(s.getCancelReason());
            c.setCancelReasonCode(s.getCancelReasonCode());
            c.setIdempotencyKey(s.getIdempotencyKey());
            c.setRefundStatus(s.getRefundStatus());
            c.setVersion(s.getVersion());
            c.setCreatedAt(s.getCreatedAt());
            c.setUpdatedAt(s.getUpdatedAt());
            return c;
        }

        private static OrderSnapshotRow copy(OrderSnapshotRow s) {
            OrderSnapshotRow c = new OrderSnapshotRow();
            c.setId(s.getId());
            c.setOrderId(s.getOrderId());
            c.setProductId(s.getProductId());
            c.setProductName(s.getProductName());
            c.setPriceCent(s.getPriceCent());
            c.setDurationMin(s.getDurationMin());
            c.setModes(s.getModes());
            c.setServiceMode(s.getServiceMode());
            c.setCommissionRateBp(s.getCommissionRateBp());
            c.setRefundRule(s.getRefundRule());
            c.setSpecialRules(s.getSpecialRules());
            c.setAppointmentJson(s.getAppointmentJson());
            c.setSha256(s.getSha256());
            c.setCreatedAt(s.getCreatedAt());
            return c;
        }

        private static OrderAppointmentRow copy(OrderAppointmentRow s) {
            OrderAppointmentRow c = new OrderAppointmentRow();
            c.setId(s.getId());
            c.setOrderId(s.getOrderId());
            c.setSeq(s.getSeq());
            c.setSlotId(s.getSlotId());
            c.setStartAt(s.getStartAt());
            c.setEndAt(s.getEndAt());
            c.setStatus(s.getStatus());
            c.setCreatedAt(s.getCreatedAt());
            c.setUpdatedAt(s.getUpdatedAt());
            return c;
        }

        private static ConversationRow convCopy(ConversationRow s) {
            ConversationRow c = new ConversationRow();
            c.setId(s.getId());
            c.setType(s.getType());
            c.setOrderId(s.getOrderId());
            c.setUserId(s.getUserId());
            c.setCounselorId(s.getCounselorId());
            c.setStatus(s.getStatus());
            c.setReadOnly(s.getReadOnly());
            c.setStartedAt(s.getStartedAt());
            c.setEndedAt(s.getEndedAt());
            c.setEndReason(s.getEndReason());
            c.setVersion(s.getVersion());
            c.setCreatedAt(s.getCreatedAt());
            c.setUpdatedAt(s.getUpdatedAt());
            return c;
        }

        private static NotificationRow notifCopy(NotificationRow s) {
            NotificationRow c = new NotificationRow();
            c.setId(s.getId());
            c.setUserId(s.getUserId());
            c.setUserType(s.getUserType());
            c.setType(s.getType());
            c.setTitle(s.getTitle());
            c.setBody(s.getBody());
            c.setRefType(s.getRefType());
            c.setRefId(s.getRefId());
            c.setReadAt(s.getReadAt());
            c.setCreatedAt(s.getCreatedAt());
            return c;
        }
    }

    // ======================= PaymentMapper =======================
    public static final class PaymentMapperFake implements PaymentMapper {
        public final Map<Long, PaymentRecordRow> payments = new LinkedHashMap<>();
        public final Set<String> callbackKeys = new HashSet<>();
        public final List<String[]> callbackLogs = new ArrayList<>();
        private long seq = 0;

        @Override public PaymentRecordRow findById(long id) { return payments.containsKey(id) ? copy(payments.get(id)) : null; }

        @Override public PaymentRecordRow findByPaymentNo(String paymentNo) {
            if (paymentNo == null) return null;
            for (PaymentRecordRow p : payments.values()) if (paymentNo.equals(p.getPaymentNo())) return copy(p);
            return null;
        }

        @Override public PaymentRecordRow findByIdempotencyKey(String key) {
            if (key == null) return null;
            for (PaymentRecordRow p : payments.values()) if (key.equals(p.getIdempotencyKey())) return copy(p);
            return null;
        }

        @Override public PaymentRecordRow findPendingByOrderAndChannel(long orderId, String channel) {
            for (PaymentRecordRow p : payments.values()) {
                if (p.getOrderId() != null && p.getOrderId() == orderId && Objects.equals(channel, p.getChannel())
                        && "PENDING".equals(p.getStatus())) return copy(p);
            }
            return null;
        }

        @Override public PaymentRecordRow findLatestByOrder(long orderId) {
            PaymentRecordRow latest = null;
            for (PaymentRecordRow p : payments.values()) {
                if (p.getOrderId() == null || p.getOrderId() != orderId) continue;
                if (latest == null || (p.getId() != null && p.getId() > latest.getId())) latest = p;
            }
            return latest == null ? null : copy(latest);
        }

        @Override public PaymentRecordRow findSuccessByOrder(long orderId) {
            PaymentRecordRow found = null;
            for (PaymentRecordRow p : payments.values()) {
                if (p.getOrderId() != null && p.getOrderId() == orderId && "SUCCESS".equals(p.getStatus())) {
                    if (found == null || p.getId() > found.getId()) found = p;
                }
            }
            return found == null ? null : copy(found);
        }

        @Override public int insert(PaymentRecordRow row) {
            row.setId(++seq);
            payments.put(row.getId(), copy(row));
            return 1;
        }

        @Override public int updatePaymentNo(long id, String paymentNo, LocalDateTime updatedAt) {
            PaymentRecordRow cur = payments.get(id);
            if (cur == null) return 0;
            cur.setPaymentNo(paymentNo);
            cur.setUpdatedAt(updatedAt);
            return 1;
        }

        @Override public int markSuccess(long id, String channelTradeNo, LocalDateTime paidAt) {
            PaymentRecordRow cur = payments.get(id);
            if (cur == null || "SUCCESS".equals(cur.getStatus())) return 0;
            cur.setStatus("SUCCESS");
            cur.setChannelTradeNo(channelTradeNo);
            cur.setPaidAt(paidAt);
            cur.setUpdatedAt(paidAt);
            return 1;
        }

        @Override public int insertCallbackLog(String channel, String callbackNo, String payload, String verifyResult,
                                               String processResult, LocalDateTime createdAt) {
            String key = channel + "|" + callbackNo;
            if (!callbackKeys.add(key)) throw new IllegalStateException("duplicate callback log: " + key);
            callbackLogs.add(new String[]{channel, callbackNo, verifyResult, processResult});
            return 1;
        }

        @Override public String findCallbackResult(String channel, String callbackNo) {
            for (String[] l : callbackLogs) {
                if (l[0].equals(channel) && l[1].equals(callbackNo)) return l[3];
            }
            return null;
        }

        private static PaymentRecordRow copy(PaymentRecordRow s) {
            PaymentRecordRow c = new PaymentRecordRow();
            c.setId(s.getId());
            c.setPaymentNo(s.getPaymentNo());
            c.setOrderId(s.getOrderId());
            c.setChannel(s.getChannel());
            c.setAmountCent(s.getAmountCent());
            c.setStatus(s.getStatus());
            c.setChannelTradeNo(s.getChannelTradeNo());
            c.setPaidAt(s.getPaidAt());
            c.setIdempotencyKey(s.getIdempotencyKey());
            c.setCreatedAt(s.getCreatedAt());
            c.setUpdatedAt(s.getUpdatedAt());
            return c;
        }
    }

    // ======================= RefundMapper =======================
    public static final class RefundMapperFake implements RefundMapper {
        public final Map<Long, RefundOrderRow> refunds = new LinkedHashMap<>();
        private long seq = 0;

        @Override public RefundOrderRow findById(long id) { return refunds.containsKey(id) ? copy(refunds.get(id)) : null; }

        @Override public RefundOrderRow findByIdempotencyKey(String key) {
            if (key == null) return null;
            for (RefundOrderRow r : refunds.values()) if (key.equals(r.getIdempotencyKey())) return copy(r);
            return null;
        }

        @Override public List<RefundOrderRow> listByOrder(long orderId) {
            List<RefundOrderRow> out = new ArrayList<>();
            for (RefundOrderRow r : refunds.values()) if (r.getOrderId() != null && r.getOrderId() == orderId) out.add(copy(r));
            out.sort(Comparator.comparing(RefundOrderRow::getId));
            return out;
        }

        @Override public int insert(RefundOrderRow row) {
            row.setId(++seq);
            refunds.put(row.getId(), copy(row));
            return 1;
        }

        @Override public int updateRefundNo(long id, String refundNo, LocalDateTime updatedAt) {
            RefundOrderRow cur = refunds.get(id);
            if (cur == null) return 0;
            cur.setRefundNo(refundNo);
            cur.setUpdatedAt(updatedAt);
            return 1;
        }

        @Override public int moveStatus(long id, String from, String to, String channelRefundNo, String reviewStage,
                                        LocalDateTime now) {
            RefundOrderRow cur = refunds.get(id);
            if (cur == null || !Objects.equals(from, cur.getStatus())) return 0;
            cur.setStatus(to);
            if (channelRefundNo != null) cur.setChannelRefundNo(channelRefundNo);
            if (reviewStage != null) cur.setReviewStage(reviewStage);
            cur.setUpdatedAt(now);
            return 1;
        }

        @Override public List<RefundOrderRow> listByOrderAndType(long orderId, String orderType) {
            List<RefundOrderRow> out = new ArrayList<>();
            for (RefundOrderRow r : refunds.values()) {
                if (r.getOrderId() != null && r.getOrderId() == orderId && Objects.equals(orderType, r.getOrderType())) out.add(copy(r));
            }
            out.sort(Comparator.comparing(RefundOrderRow::getId));
            return out;
        }

        @Override public long sumRefunded(long orderId, String orderType) {
            long sum = 0;
            for (RefundOrderRow r : refunds.values()) {
                if (r.getOrderId() != null && r.getOrderId() == orderId && Objects.equals(orderType, r.getOrderType())
                        && "REFUNDED".equals(r.getStatus())) sum += r.getAmountCent() == null ? 0 : r.getAmountCent();
            }
            return sum;
        }

        @Override public int countPending(long orderId, String orderType) {
            int n = 0;
            for (RefundOrderRow r : refunds.values()) {
                if (r.getOrderId() != null && r.getOrderId() == orderId && Objects.equals(orderType, r.getOrderType())
                        && "PENDING_REVIEW".equals(r.getStatus())) n++;
            }
            return n;
        }

        @Override public int assignReviewer(long id, boolean needSecondReview, long firstReviewerId, String reviewStage,
                                           LocalDateTime now) {
            RefundOrderRow cur = refunds.get(id);
            if (cur == null) return 0;
            cur.setNeedSecondReview(needSecondReview);
            cur.setFirstReviewerId(firstReviewerId);
            cur.setReviewStage(reviewStage);
            cur.setUpdatedAt(now);
            return 1;
        }

        @Override public int moveAdminStatus(long id, String from, String to, String reviewStage, Long secondReviewerId,
                                             String channelRefundNo, LocalDateTime now) {
            RefundOrderRow cur = refunds.get(id);
            if (cur == null || !Objects.equals(from, cur.getStatus())) return 0;
            cur.setStatus(to);
            if (reviewStage != null) cur.setReviewStage(reviewStage);
            if (secondReviewerId != null) cur.setSecondReviewerId(secondReviewerId);
            if (channelRefundNo != null) cur.setChannelRefundNo(channelRefundNo);
            cur.setUpdatedAt(now);
            return 1;
        }

        private static RefundOrderRow copy(RefundOrderRow s) {
            RefundOrderRow c = new RefundOrderRow();
            c.setId(s.getId());
            c.setRefundNo(s.getRefundNo());
            c.setOrderId(s.getOrderId());
            c.setOrderType(s.getOrderType());
            c.setPaymentId(s.getPaymentId());
            c.setAmountCent(s.getAmountCent());
            c.setRefundType(s.getRefundType());
            c.setResponsibility(s.getResponsibility());
            c.setReasonCode(s.getReasonCode());
            c.setReasonText(s.getReasonText());
            c.setStatus(s.getStatus());
            c.setReviewStage(s.getReviewStage());
            c.setNeedSecondReview(s.getNeedSecondReview());
            c.setFirstReviewerId(s.getFirstReviewerId());
            c.setSecondReviewerId(s.getSecondReviewerId());
            c.setChannelRefundNo(s.getChannelRefundNo());
            c.setSnapshot(s.getSnapshot());
            c.setIdempotencyKey(s.getIdempotencyKey());
            c.setCreatedAt(s.getCreatedAt());
            c.setUpdatedAt(s.getUpdatedAt());
            return c;
        }
    }

    // ======================= RefundGateway =======================
    public static final class RefundGatewayFake implements RefundGateway {
        public boolean success = true;
        public final List<String> calls = new ArrayList<>();

        @Override public RefundResult refund(String refundNo, String channel, long amountCent) {
            calls.add(refundNo + "|" + channel + "|" + amountCent);
            return success ? RefundResult.ok("CHNRF-" + refundNo) : RefundResult.fail("mock channel refused");
        }
    }
}