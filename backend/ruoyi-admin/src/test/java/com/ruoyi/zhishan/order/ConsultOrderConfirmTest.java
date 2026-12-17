package com.ruoyi.zhishan.order;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ConsultOrderConfirmTest {
    private ConsultOrderService paidService() {
        var s = new ConsultOrderService(); var c = s.createOrder(41001L, 50, 20000L, 2000); s.payCallback(c.order().id()); return s;
    }
    @Test void tc013_confirmCreatesConversationNotifiesAndCancelsTimeout() {
        var s = paidService(); var id = s.allOrders().get(0).id();
        assertTrue(s.confirm(id)); assertEquals("待咨询", s.order(id).state());
        assertTrue(s.isConversationCreated()); assertTrue(s.userNoticeCount() > 0); assertTrue(s.confirmTimeoutCancelledCount() > 0);
    }
    @Test void tc014_rejectGeneratesFullRefundReleasesSlotAndNotifiesBoth() {
        var s = paidService(); var id = s.allOrders().get(0).id();
        assertTrue(s.reject(id, "时间冲突")); assertEquals("已取消", s.order(id).state());
        assertTrue(s.hasRefund(id)); assertEquals(20000L, s.order(id).priceCent());
        assertTrue(s.isSlotVisibleToUser(41001L)); assertTrue(s.userNoticeCount() > 0); assertTrue(s.counselorNoticeCount() > 0);
    }
    @Test void tc015_confirmTimeoutCancelsRefundsAndNotifiesUser() {
        var s = paidService(); var id = s.allOrders().get(0).id();
        s.expireConfirm(id); assertEquals("已取消", s.order(id).state());
        assertTrue(s.hasRefund(id)); assertTrue(s.isSlotVisibleToUser(41001L)); assertTrue(s.userNoticeCount() > 0);
    }
}
