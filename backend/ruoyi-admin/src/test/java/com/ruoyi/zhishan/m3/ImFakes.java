package com.ruoyi.zhishan.m3;

import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.ImMessageRow;
import com.ruoyi.zhishan.im.mapper.ImMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;

/** M3-IM L1/L2 测试用内存 Mapper 假实现（语义对齐 ImMapper SQL：唯一键 (session_id,client_msg_id) 与 (session_id,seq) 抛 DuplicateKeyException）。 */
public final class ImFakes {
    private ImFakes() {}

    public static final class ImMapperFake implements ImMapper {
        public final Map<Long, ImConversationRow> conversations = new LinkedHashMap<>();
        public final Map<Long, ImMessageRow> messages = new LinkedHashMap<>();
        /** key = sessionId:userId → lastReadSeq。 */
        public final Map<String, Integer> reads = new HashMap<>();
        public final List<String> recallLogs = new ArrayList<>();
        public final List<Long> touched = new ArrayList<>();
        private long convSeq = 1000;
        private long msgSeq = 0;

        public long seedConversation(ImConversationRow row) {
            ImConversationRow c = copyConv(row);
            if (c.getId() == null) c.setId(++convSeq);
            c.setVersion(c.getVersion() == null ? 0 : c.getVersion());
            c.setReadOnly(c.getReadOnly() != null && c.getReadOnly());
            conversations.put(c.getId(), c);
            return c.getId();
        }

        public ImMessageRow seedMessage(long sessionId, long senderId, String senderRole, String type, String content,
                                        LocalDateTime createdAt) {
            ImMessageRow m = new ImMessageRow();
            m.setSessionId(sessionId);
            m.setSeq(maxSeq(sessionId) + 1);
            m.setSenderId(senderId);
            m.setSenderRole(senderRole);
            m.setType(type);
            m.setContent(content);
            m.setCreatedAt(createdAt);
            insertMessage(m);
            return m;
        }

        public ImConversationRow conversation(long id) { return conversations.get(id); }

        public List<ImMessageRow> messagesOf(long sessionId) {
            List<ImMessageRow> out = new ArrayList<>();
            for (ImMessageRow m : messages.values()) if (m.getSessionId() == sessionId) out.add(copyMsg(m));
            out.sort(Comparator.comparing(ImMessageRow::getSeq));
            return out;
        }

        @Override public int insertServingOrderConversation(ImConversationRow row) {
            ImConversationRow c = copyConv(row);
            c.setId(++convSeq);
            c.setStatus(ImConversationRow.STATUS_SERVING);
            c.setReadOnly(false);
            c.setVersion(0);
            c.setExtraDurationSec(c.getExtraDurationSec() == null ? "0" : c.getExtraDurationSec());
            conversations.put(c.getId(), c);
            row.setId(c.getId());
            return 1;
        }

        @Override public ImConversationRow findConversation(long id) {
            return conversations.containsKey(id) ? copyConv(conversations.get(id)) : null;
        }

        @Override public ImConversationRow lockConversation(long id) {
            return findConversation(id);
        }

        @Override public ImConversationRow findOrderConversation(long orderId) {
            for (ImConversationRow c : conversations.values()) {
                if (ImConversationRow.TYPE_ORDER.equals(c.getType()) && c.getOrderId() != null && c.getOrderId() == orderId) {
                    return copyConv(c);
                }
            }
            return null;
        }

        @Override public List<ImConversationRow> listForParticipant(long userId, Long counselorId, String type, int offset, int limit) {
            List<ImConversationRow> all = new ArrayList<>();
            for (ImConversationRow c : conversations.values()) {
                boolean participant = (c.getUserId() != null && c.getUserId() == userId)
                        || (counselorId != null && c.getCounselorId() != null && c.getCounselorId().equals(counselorId));
                if (!participant) continue;
                if (type != null && !type.equals(c.getType())) continue;
                all.add(copyConv(c));
            }
            all.sort(Comparator.comparing((ImConversationRow c) -> c.getUpdatedAt() == null ? LocalDateTime.MIN : c.getUpdatedAt())
                    .thenComparing(ImConversationRow::getId).reversed());
            List<ImConversationRow> out = new ArrayList<>();
            for (int i = Math.max(0, offset); i < all.size() && out.size() < limit; i++) out.add(all.get(i));
            return out;
        }

        @Override public int countForParticipant(long userId, Long counselorId, String type) {
            int n = 0;
            for (ImConversationRow c : conversations.values()) {
                boolean participant = (c.getUserId() != null && c.getUserId() == userId)
                        || (counselorId != null && c.getCounselorId() != null && c.getCounselorId().equals(counselorId));
                if (participant && (type == null || type.equals(c.getType()))) n++;
            }
            return n;
        }

        @Override public int touchConversation(long id, LocalDateTime now) {
            ImConversationRow c = conversations.get(id);
            if (c == null) return 0;
            c.setUpdatedAt(now);
            touched.add(id);
            return 1;
        }

        @Override public ImMessageRow findMessage(long id) {
            return messages.containsKey(id) ? copyMsg(messages.get(id)) : null;
        }

        @Override public ImMessageRow findByClientMsgId(long sessionId, String clientMsgId) {
            if (clientMsgId == null) return null;
            for (ImMessageRow m : messages.values()) {
                if (m.getSessionId() == sessionId && clientMsgId.equals(m.getClientMsgId())) return copyMsg(m);
            }
            return null;
        }

        @Override public int maxSeq(long sessionId) {
            int max = 0;
            for (ImMessageRow m : messages.values()) {
                if (m.getSessionId() == sessionId && m.getSeq() != null && m.getSeq() > max) max = m.getSeq();
            }
            return max;
        }

        @Override public int countMessages(long sessionId) {
            int n = 0;
            for (ImMessageRow m : messages.values()) if (m.getSessionId() == sessionId) n++;
            return n;
        }

        @Override public int countBySenderRole(long sessionId, String role) {
            int n = 0;
            for (ImMessageRow m : messages.values()) {
                if (m.getSessionId() == sessionId && role != null && role.equals(m.getSenderRole())) n++;
            }
            return n;
        }

        @Override public int insertMessage(ImMessageRow row) {
            for (ImMessageRow m : messages.values()) {
                if (m.getSessionId().equals(row.getSessionId()) && m.getSeq().equals(row.getSeq())) {
                    throw new DuplicateKeyException("uq_message(session_id, seq)");
                }
                if (m.getSessionId().equals(row.getSessionId()) && row.getClientMsgId() != null
                        && row.getClientMsgId().equals(m.getClientMsgId())) {
                    throw new DuplicateKeyException("uq_message_client(session_id, client_msg_id)");
                }
            }
            row.setId(++msgSeq);
            messages.put(row.getId(), copyMsg(row));
            return 1;
        }

        @Override public List<ImMessageRow> listLatest(long sessionId, int limit) {
            List<ImMessageRow> all = messagesOf(sessionId);
            all.sort(Comparator.comparing(ImMessageRow::getSeq).reversed());
            return new ArrayList<>(all.subList(0, Math.min(limit, all.size())));
        }

        @Override public List<ImMessageRow> listBefore(long sessionId, int beforeSeq, int limit) {
            List<ImMessageRow> out = new ArrayList<>();
            for (ImMessageRow m : messagesOf(sessionId)) {
                if (m.getSeq() < beforeSeq) out.add(m);
            }
            out.sort(Comparator.comparing(ImMessageRow::getSeq).reversed());
            return new ArrayList<>(out.subList(0, Math.min(limit, out.size())));
        }

        @Override public List<ImMessageRow> listAfter(long sessionId, int afterSeq, int limit) {
            List<ImMessageRow> out = new ArrayList<>();
            for (ImMessageRow m : messagesOf(sessionId)) {
                if (m.getSeq() > afterSeq) out.add(m);
            }
            return new ArrayList<>(out.subList(0, Math.min(limit, out.size())));
        }

        @Override public int countBefore(long sessionId, int beforeSeq) {
            int n = 0;
            for (ImMessageRow m : messages.values()) {
                if (m.getSessionId() == sessionId && m.getSeq() < beforeSeq) n++;
            }
            return n;
        }

        @Override public ImMessageRow lastMessage(long sessionId) {
            ImMessageRow best = null;
            for (ImMessageRow m : messages.values()) {
                if (m.getSessionId() == sessionId && (best == null || m.getSeq() > best.getSeq())) best = m;
            }
            return best == null ? null : copyMsg(best);
        }

        @Override public int countUserTextSince(long sessionId, long senderId, LocalDateTime from) {
            int n = 0;
            for (ImMessageRow m : messages.values()) {
                if (m.getSessionId() == sessionId && Long.valueOf(senderId).equals(m.getSenderId())
                        && "USER".equals(m.getSenderRole()) && "TEXT".equals(m.getType())
                        && m.getCreatedAt() != null && !m.getCreatedAt().isBefore(from)) {
                    n++;
                }
            }
            return n;
        }

        @Override public int markRecalled(long id, LocalDateTime now) {
            ImMessageRow m = messages.get(id);
            if (m == null || m.getRecalledAt() != null) return 0;
            m.setRecalledAt(now);
            return 1;
        }

        @Override public int logRecall(long messageId, long actorId, String actorRole, LocalDateTime now) {
            recallLogs.add("MESSAGE:" + messageId + ":SENT->RECALLED:" + actorId + ":" + actorRole + ":" + now);
            return 1;
        }

        @Override public Integer findLastReadSeq(long sessionId, long userId) {
            return reads.get(sessionId + ":" + userId);
        }

        @Override public int upsertRead(long sessionId, long userId, int lastReadSeq, LocalDateTime now) {
            reads.merge(sessionId + ":" + userId, lastReadSeq, Math::max);
            return 1;
        }

        @Override public int countUnread(long sessionId, int lastReadSeq, long userId) {
            int n = 0;
            for (ImMessageRow m : messages.values()) {
                if (m.getSessionId() == sessionId && m.getSeq() > lastReadSeq
                        && (m.getSenderId() == null || !Objects.equals(m.getSenderId(), userId))) {
                    n++;
                }
            }
            return n;
        }

        private static ImConversationRow copyConv(ImConversationRow s) {
            ImConversationRow r = new ImConversationRow();
            r.setId(s.getId());
            r.setType(s.getType());
            r.setOrderId(s.getOrderId());
            r.setUserId(s.getUserId());
            r.setCounselorId(s.getCounselorId());
            r.setStatus(s.getStatus());
            r.setReadOnly(s.getReadOnly());
            r.setStartedAt(s.getStartedAt());
            r.setEndedAt(s.getEndedAt());
            r.setEndReason(s.getEndReason());
            r.setBaseDurationSec(s.getBaseDurationSec());
            r.setExtraDurationSec(s.getExtraDurationSec());
            r.setVersion(s.getVersion());
            r.setCreatedAt(s.getCreatedAt());
            r.setUpdatedAt(s.getUpdatedAt());
            return r;
        }

        private static ImMessageRow copyMsg(ImMessageRow s) {
            ImMessageRow r = new ImMessageRow();
            r.setId(s.getId());
            r.setSessionId(s.getSessionId());
            r.setSeq(s.getSeq());
            r.setSenderId(s.getSenderId());
            r.setSenderRole(s.getSenderRole());
            r.setType(s.getType());
            r.setContent(s.getContent());
            r.setClientMsgId(s.getClientMsgId());
            r.setCreatedAt(s.getCreatedAt());
            r.setRecalledAt(s.getRecalledAt());
            r.setRiskFlag(s.getRiskFlag());
            return r;
        }
    }
}