package com.ruoyi.zhishan.m8;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.notify.NotificationService;
import com.ruoyi.zhishan.notify.OutboxEventRow;
import com.ruoyi.zhishan.notify.PushGateway;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** M8 L1/L2：通知列表分页/已读/隔离 + outbox 推送占位（5 类事件）+ 确认短信（仅 CONSULT_CONFIRMED）+ 失败重试退避。 */
class NotificationServiceTest {

    private static long num(Map<String, Object> m, String k) { return ((Number) m.get(k)).longValue(); }

    @Test void listPaginatesByCreatedAtDescAndReturnsCursor() {
        M8TestStack s = new M8TestStack();
        LocalDateTime t = s.nowLocal().minusMinutes(60);
        for (int i = 1; i <= 25; i++) {
            s.notifyMapper.seed(1001L, "USER", "TEST_NOTICE", "通知" + i, t.plusMinutes(i), null);
        }
        Map<String, Object> p1 = s.notifications.list(1001L, "USER", null, false);
        assertEquals("USER", p1.get("userType"));
        assertEquals(25, num(p1, "total"));
        assertEquals(25, num(p1, "unreadTotal"));
        assertEquals(0, num(p1, "updatedCount"));
        assertEquals(20, num(p1, "pageSize"));
        assertEquals(true, p1.get("hasMore"));
        assertEquals("n:20", p1.get("nextCursor"));
        List<Map<String, Object>> items = (List<Map<String, Object>>) p1.get("items");
        assertEquals(20, items.size());
        assertEquals("通知25", items.get(0).get("title"));
        assertEquals(false, items.get(0).get("read"));
        assertNotNull(items.get(0).get("createdAt"));
        assertEquals("CONSULT_ORDER", items.get(0).get("refType"));

        Map<String, Object> p2 = s.notifications.list(1001L, "USER", "n:20", false);
        assertEquals(5, ((List<?>) p2.get("items")).size());
        assertEquals(false, p2.get("hasMore"));
        assertNull(p2.get("nextCursor"));
        assertEquals("通知1", ((List<Map<String, Object>>) p2.get("items")).get(4).get("title"));
    }

    @Test void listIsolatesByUserAndUserType() {
        M8TestStack s = new M8TestStack();
        LocalDateTime t = s.nowLocal();
        s.notifyMapper.seed(1001L, "USER", "A", "u1", t, null);
        s.notifyMapper.seed(1001L, "USER", "A", "u2", t.plusSeconds(1), null);
        s.notifyMapper.seed(1001L, "COUNSELOR", "B", "c1", t, null);
        s.notifyMapper.seed(2002L, "USER", "A", "other", t, null);

        Map<String, Object> user = s.notifications.list(1001L, "USER", null, false);
        assertEquals(2, num(user, "total"));
        Map<String, Object> counselor = s.notifications.list(1001L, "COUNSELOR", null, false);
        assertEquals(1, num(counselor, "total"));
        assertEquals("c1", ((List<Map<String, Object>>) counselor.get("items")).get(0).get("title"));
        assertEquals(1, num(s.notifications.list(2002L, "USER", null, false), "total"));
        assertEquals("USER", s.notifications.defaultUserType("USER"));
        assertEquals("COUNSELOR", s.notifications.defaultUserType("COUNSELOR"));
    }

    @Test void invalidUserTypeAndCursorAreRejected() {
        M8TestStack s = new M8TestStack();
        ApiException badType = assertThrows(ApiException.class,
                () -> s.notifications.list(1L, "ADMIN", null, false));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), badType.errorCode());
        assertEquals(400, badType.httpStatus());
        for (String cursor : List.of("x:1", "n:abc", "n:-1", "n:")) {
            ApiException e = assertThrows(ApiException.class,
                    () -> s.notifications.list(1L, "USER", cursor, false), cursor);
            assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), e.errorCode());
        }
    }

    @Test void markReadMarksOnlyCurrentPageAndIsIdempotent() {
        M8TestStack s = new M8TestStack();
        LocalDateTime t = s.nowLocal().minusMinutes(30);
        for (int i = 1; i <= 23; i++) {
            s.notifyMapper.seed(3003L, "USER", "TEST_NOTICE", "通知" + i, t.plusMinutes(i), null);
        }
        Map<String, Object> p1 = s.notifications.list(3003L, "USER", null, true);
        assertEquals(20, num(p1, "updatedCount"));
        assertEquals(3, num(p1, "unreadTotal"));
        List<Map<String, Object>> items = (List<Map<String, Object>>) p1.get("items");
        assertTrue(items.stream().allMatch(i -> Boolean.TRUE.equals(i.get("read"))));
        assertEquals(20, s.notifyMapper.countRead(3003L, "USER"));

        Map<String, Object> p2 = s.notifications.list(3003L, "USER", "n:20", true);
        assertEquals(3, num(p2, "updatedCount"));
        assertEquals(0, num(p2, "unreadTotal"));
        assertTrue(((List<Map<String, Object>>) p2.get("items")).stream().allMatch(i -> Boolean.TRUE.equals(i.get("read"))));

        Map<String, Object> again = s.notifications.list(3003L, "USER", null, true);
        assertEquals(0, num(again, "updatedCount"));
        assertEquals(0, num(again, "unreadTotal"));
        assertEquals(23, s.notifyMapper.countRead(3003L, "USER"));
    }

    @Test void publishWritesPendingOutboxEventsWithUniqueEventIds() {
        M8TestStack s = new M8TestStack();
        s.notifications.publish("PAYMENT_SUCCESS", "CONSULT_ORDER", 11L, "{\"orderId\":11}");
        s.notifications.publish("PAYMENT_SUCCESS", "CONSULT_ORDER", 12L, "{\"orderId\":12}");
        assertEquals(2, s.notifyMapper.outbox.size());
        assertEquals(2, s.notifyMapper.outbox.stream().map(OutboxEventRow::getEventId).distinct().count());
        assertTrue(s.notifyMapper.outbox.stream().allMatch(e -> OutboxEventRow.STATUS_PENDING.equals(e.getStatus())
                && e.getRetryCount() == 0 && e.getCreatedAt() != null));
    }

    @Test void dispatchSendsPushPlaceholderForFiveEventTypesAndConfirmSmsOnly() {
        M8TestStack s = new M8TestStack();
        long userId = s.newUser("13800008111");
        s.notifyMapper.seed(userId, "USER", "ORDER_CONFIRMED", "已确认", s.nowLocal(), null);
        s.notifications.publish(NotificationService.EVENT_PAYMENT_SUCCESS, "CONSULT_ORDER", 1L, "{\"orderId\":1}");
        s.notifications.publish(NotificationService.EVENT_CONSULT_CONFIRMED, "CONSULT_ORDER", 2L,
                "{\"userId\":" + userId + ",\"orderId\":2,\"orderNo\":\"CO20261228001\"}");
        s.notifications.publish(NotificationService.EVENT_NEW_MESSAGE, "MESSAGE", 3L, "{\"messageId\":3}");
        s.notifications.publish(NotificationService.EVENT_CALL_RINGING, "CALL_RECORD", 4L, "{\"callId\":4}");
        s.notifications.publish(NotificationService.EVENT_SERVICE_ENDED, "CONSULT_ORDER", 5L, "{\"orderId\":5}");

        Map<String, Object> out = s.notifications.dispatchPending(50);
        assertEquals(5, num(out, "processed"));
        assertEquals(5, num(out, "sent"));
        assertEquals(0, num(out, "failed"));
        assertEquals(5, num(out, "pushSent"));
        assertEquals(1, num(out, "smsSent"));
        Set<String> pushed = s.pushGateway.sent().stream().map(OutboxEventRow::getEventType)
                .collect(Collectors.toSet());
        assertEquals(Set.of("PAYMENT_SUCCESS", "CONSULT_CONFIRMED", "NEW_MESSAGE", "CALL_RINGING", "SERVICE_ENDED"), pushed);
        assertTrue(s.notifyMapper.outbox.stream().allMatch(e -> OutboxEventRow.STATUS_SENT.equals(e.getStatus())));
        assertEquals(1, s.smsGateway.sent().size());
        assertEquals("13800008111", s.smsGateway.sent().get(0).phone());
        assertEquals("CONSULT_CONFIRMED", s.smsGateway.sent().get(0).scene());
        assertTrue(s.smsGateway.sent().get(0).content().contains("CO20261228001"));
        // 再次分发幂等无待处理事件
        assertEquals(0, num(s.notifications.dispatchPending(50), "processed"));
    }

    @Test void smsOnlyWhenConfiguredAndPushCanBeDisabled() {
        M8TestStack s = new M8TestStack();
        long userId = s.newUser("13800008222");
        NotificationService smsOff = s.buildService(true, Set.of(), s.pushGateway);
        smsOff.publish(NotificationService.EVENT_CONSULT_CONFIRMED, "CONSULT_ORDER", 1L,
                "{\"userId\":" + userId + ",\"orderNo\":\"X1\"}");
        Map<String, Object> o1 = smsOff.dispatchPending(10);
        assertEquals(0, num(o1, "smsSent"));
        assertEquals(1, num(o1, "pushSent"));
        assertTrue(s.smsGateway.sent().isEmpty());

        NotificationService pushOff = s.buildService(false, Set.of(NotificationService.EVENT_CONSULT_CONFIRMED), s.pushGateway);
        pushOff.publish(NotificationService.EVENT_CONSULT_CONFIRMED, "CONSULT_ORDER", 2L,
                "{\"userId\":" + userId + ",\"orderNo\":\"X2\"}");
        Map<String, Object> o2 = pushOff.dispatchPending(10);
        assertEquals(1, num(o2, "smsSent"));
        assertEquals(0, num(o2, "pushSent"));
        assertEquals(1, s.smsGateway.sent().size());
        assertTrue(s.smsGateway.sent().get(0).content().contains("X2"));
    }

    @Test void confirmSmsSkipsWhenPhoneMissing() {
        M8TestStack s = new M8TestStack();
        s.notifications.publish(NotificationService.EVENT_CONSULT_CONFIRMED, "CONSULT_ORDER", 1L,
                "{\"userId\":999,\"orderNo\":\"X3\"}");
        Map<String, Object> out = s.notifications.dispatchPending(10);
        assertEquals(1, num(out, "sent"));
        assertEquals(0, num(out, "smsSent"));
        assertEquals(1, num(out, "pushSent"));
        assertTrue(s.smsGateway.sent().isEmpty());
    }

    @Test void unsupportedEventTypeIsConsumedWithoutPush() {
        M8TestStack s = new M8TestStack();
        s.notifications.publish("UNKNOWN_EVENT", "OTHER", 1L, "{}");
        Map<String, Object> out = s.notifications.dispatchPending(10);
        assertEquals(1, num(out, "processed"));
        assertEquals(1, num(out, "sent"));
        assertEquals(0, num(out, "pushSent"));
        assertEquals(OutboxEventRow.STATUS_SENT, s.notifyMapper.outbox.get(0).getStatus());
    }

    @Test void gatewayFailureMarksFailedAndRetriesAfterBackoff() {
        M8TestStack s = new M8TestStack();
        boolean[] fail = {true};
        PushGateway flaky = event -> { if (fail[0]) throw new IllegalStateException("push down"); };
        NotificationService svc = s.buildService(true, Set.of(), flaky);
        svc.publish(NotificationService.EVENT_PAYMENT_SUCCESS, "CONSULT_ORDER", 1L, "{\"orderId\":1}");
        Map<String, Object> first = svc.dispatchPending(10);
        assertEquals(1, num(first, "failed"));
        OutboxEventRow e = s.notifyMapper.outbox.get(0);
        assertEquals(OutboxEventRow.STATUS_FAILED, e.getStatus());
        assertEquals(1, e.getRetryCount());
        assertNotNull(e.getNextRetryAt());
        // 未到重试时间不重复消费
        assertEquals(0, num(svc.dispatchPending(10), "processed"));
        // 退避到期后重试成功
        s.m7.m6.m4.im3.m2.s4.clock.advanceSeconds(61);
        fail[0] = false;
        Map<String, Object> second = svc.dispatchPending(10);
        assertEquals(1, num(second, "processed"));
        assertEquals(1, num(second, "sent"));
        assertEquals(OutboxEventRow.STATUS_SENT, s.notifyMapper.outbox.get(0).getStatus());
    }
}
