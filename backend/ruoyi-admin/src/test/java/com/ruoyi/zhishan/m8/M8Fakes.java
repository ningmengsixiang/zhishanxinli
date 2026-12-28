package com.ruoyi.zhishan.m8;

import com.ruoyi.zhishan.notify.OutboxEventRow;
import com.ruoyi.zhishan.notify.mapper.NotifyMapper;
import com.ruoyi.zhishan.order.NotificationRow;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/** M8 通知测试假实现：内存 notification + outbox_event。 */
public final class M8Fakes {
    private M8Fakes() { }

    public static final class NotifyMapperFake implements NotifyMapper {
        private final AtomicLong notifSeq = new AtomicLong(0);
        private final AtomicLong outboxSeq = new AtomicLong(0);
        public final List<NotificationRow> notifications = new CopyOnWriteArrayList<>();
        public final List<OutboxEventRow> outbox = new CopyOnWriteArrayList<>();

        public NotificationRow seed(long userId, String userType, String type, String title, LocalDateTime createdAt,
                                    LocalDateTime readAt) {
            NotificationRow n = new NotificationRow();
            n.setId(notifSeq.incrementAndGet());
            n.setUserId(userId);
            n.setUserType(userType);
            n.setType(type);
            n.setTitle(title);
            n.setBody(title + " 正文");
            n.setRefType("CONSULT_ORDER");
            n.setRefId(1000L + n.getId());
            n.setCreatedAt(createdAt);
            n.setReadAt(readAt);
            notifications.add(n);
            return n;
        }

        private List<NotificationRow> filtered(long userId, String userType) {
            return notifications.stream()
                    .filter(n -> n.getUserId() != null && n.getUserId() == userId && userType.equals(n.getUserType()))
                    .sorted(Comparator.comparing(NotificationRow::getCreatedAt,
                            Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(NotificationRow::getId).reversed())
                    .collect(Collectors.toList());
        }

        @Override
        public List<NotificationRow> listByUser(long userId, String userType, int offset, int limit) {
            List<NotificationRow> all = filtered(userId, userType);
            if (offset >= all.size()) return List.of();
            return all.subList(offset, Math.min(all.size(), offset + limit));
        }

        @Override
        public int countByUser(long userId, String userType) {
            return filtered(userId, userType).size();
        }

        @Override
        public int countUnread(long userId, String userType) {
            return (int) filtered(userId, userType).stream().filter(n -> n.getReadAt() == null).count();
        }

        @Override
        public int markRead(long userId, String userType, List<Long> ids, LocalDateTime now) {
            int changed = 0;
            for (NotificationRow n : notifications) {
                if (n.getUserId() != null && n.getUserId() == userId && userType.equals(n.getUserType())
                        && n.getReadAt() == null && ids.contains(n.getId())) {
                    n.setReadAt(now);
                    changed++;
                }
            }
            return changed;
        }

        @Override
        public int insertOutbox(OutboxEventRow row) {
            row.setId(outboxSeq.incrementAndGet());
            if (row.getStatus() == null) row.setStatus(OutboxEventRow.STATUS_PENDING);
            outbox.add(row);
            return 1;
        }

        @Override
        public List<OutboxEventRow> findDispatchable(LocalDateTime now, int limit) {
            return outbox.stream()
                    .filter(e -> OutboxEventRow.STATUS_PENDING.equals(e.getStatus())
                            || (OutboxEventRow.STATUS_FAILED.equals(e.getStatus()) && e.getNextRetryAt() != null
                            && !e.getNextRetryAt().isAfter(now)))
                    .sorted(Comparator.comparing(OutboxEventRow::getId))
                    .limit(limit)
                    .collect(Collectors.toList());
        }

        @Override
        public int markOutboxSent(long id, int retryCount) {
            for (OutboxEventRow e : outbox) {
                if (e.getId() != null && e.getId() == id) {
                    e.setStatus(OutboxEventRow.STATUS_SENT);
                    e.setRetryCount(retryCount);
                    e.setNextRetryAt(null);
                    return 1;
                }
            }
            return 0;
        }

        @Override
        public int markOutboxFailed(long id, int retryCount, LocalDateTime nextRetryAt) {
            for (OutboxEventRow e : outbox) {
                if (e.getId() != null && e.getId() == id) {
                    e.setStatus(OutboxEventRow.STATUS_FAILED);
                    e.setRetryCount(retryCount);
                    e.setNextRetryAt(nextRetryAt);
                    return 1;
                }
            }
            return 0;
        }

        @Override
        public int countRead(long userId, String userType) {
            return (int) filtered(userId, userType).stream().filter(n -> n.getReadAt() != null).count();
        }
    }
}
