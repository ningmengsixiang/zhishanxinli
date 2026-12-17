package com.ruoyi.zhishan.order;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ConsultOrderServiceTest {
    @Test
    void tc009_orderCreatedThenPaidConfirmedWithSnapshot() {
        var s = new ConsultOrderService();
        var c = s.createOrder(41001L, 50, 20000L, 2000);
        assertNull(c.message()); assertEquals("待付款", c.order().state());
        assertEquals(1, s.timeoutTaskCount()); assertFalse(s.isSlotVisibleToUser(41001L));
        assertEquals("SUCCESS", s.payCallback(c.order().id()));
        var o = s.order(c.order().id());
        assertEquals("待确认", o.state()); assertEquals(20000L, o.priceCent());
        assertEquals(2000, o.commissionRateBp()); assertEquals(50, o.durationMin());
        assertEquals(1, s.ledgerCount()); assertFalse(s.isSlotVisibleToUser(41001L));
    }
    @Test
    void tc010_duplicateSubmissionOnlyOneOrderAndOneSlotLock() {
        var s = new ConsultOrderService();
        var a = s.createOrder(41001L, 50, 20000L, 2000);
        var b = s.createOrder(41001L, 50, 20000L, 2000);
        assertNotNull(a.order()); assertNull(b.order()); assertEquals("请求重复，请勿重复提交", b.message());
        assertEquals(1, s.allOrders().size());
    }
    @Test
    void tc011_paymentTimeoutCancelsAndReleasesSlotWithoutLedger() {
        var s = new ConsultOrderService(); var c = s.createOrder(41001L, 50, 20000L, 2000);
        s.expirePayment(c.order().id());
        assertEquals("已取消", s.order(c.order().id()).state()); assertTrue(s.isSlotVisibleToUser(41001L));
        assertEquals(0, s.ledgerCount());
    }
    @Test
    void tc012_duplicatePayCallbackKeepsConfirmedAndDoesNotDuplicateLedger() {
        var s = new ConsultOrderService(); var c = s.createOrder(41001L, 50, 20000L, 2000);
        assertEquals("SUCCESS", s.payCallback(c.order().id()));
        assertEquals("待确认", s.order(c.order().id()).state()); assertEquals(1, s.ledgerCount());
        assertEquals("SUCCESS", s.payCallback(c.order().id()));
        assertEquals("待确认", s.order(c.order().id()).state()); assertEquals(1, s.ledgerCount());
    }

    @Test void nfr216_payCallbackSignatureAndIdempotency() { var s=new ConsultOrderService(); var c=s.createOrder(41001L,50,20000L,2000); assertEquals("INVALID_SIGNATURE",s.payCallback(c.order().id(),false)); assertEquals("待付款",s.order(c.order().id()).state()); assertEquals("SUCCESS",s.payCallback(c.order().id(),true)); assertEquals("SUCCESS",s.payCallback(c.order().id(),true)); assertEquals(1,s.ledgerCount()); }
}
