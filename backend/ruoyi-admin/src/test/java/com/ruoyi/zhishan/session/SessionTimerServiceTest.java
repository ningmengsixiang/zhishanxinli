package com.ruoyi.zhishan.session;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SessionTimerServiceTest {
    @Test void tc016_scheduledTimeStartServiceWith50Minutes() {
        var s = new SessionTimerService(); s.startService();
        assertEquals("服务中", s.state()); assertEquals(3000, s.remainingSec()); assertTrue(s.isMessageAllowed());
    }
    @Test void tc017_fiveMinuteReminderThenAutoEndReadOnly() {
        var s = new SessionTimerService(); s.startService(); s.tick(2700);
        assertEquals(300, s.remainingSec()); assertTrue(s.isReminded()); assertTrue(s.systemMessages().contains("剩余 5 分钟"));
        s.tick(304); assertEquals("服务中", s.state()); s.tick(1); assertEquals("待评价", s.state()); assertTrue(s.isReadOnly()); assertFalse(s.isMessageAllowed());
    }
    @Test void tc018_extraTimeAcceptedExtendsRemainingAndRecordsFee() {
        var s = new SessionTimerService(); s.startService(); s.tick(2400); s.requestExtra(15); s.acceptExtra(500);
        assertEquals(1500, s.remainingSec()); assertEquals("ACCEPTED", s.extra().status()); assertEquals(7500L, s.extraFee()); assertTrue(s.systemMessages().contains("加时成功"));
    }
    @Test void tc019_extraTimeRejectedOrExpiredDoesNotExtendAndHasNoFee() {
        var s = new SessionTimerService(); s.startService(); s.tick(2400); s.requestExtra(15); s.rejectExtra();
        assertEquals("REJECTED", s.extra().status()); assertEquals(600, s.remainingSec()); assertNull(s.extraFee());
        s.requestExtra(15); s.expireExtra(); assertEquals("EXPIRED", s.extra().status()); assertEquals(600, s.remainingSec()); assertNull(s.extraFee());
    }
    @Test void tc020_counselorEndServiceTransfersToEvaluationAndReadOnly() {
        var s = new SessionTimerService(); s.startService(); s.endService();
        assertEquals("待评价", s.state()); assertTrue(s.isReadOnly()); assertTrue(s.isEvaluationAvailable()); assertFalse(s.isMessageAllowed());
    }
    @Test void nfr234_graceIsFiveSecondsWithInjectedClock() { var s = new SessionTimerService(); s.startService(); s.tick(3000); assertEquals("服务中", s.state()); s.tick(4); assertEquals("服务中", s.state()); s.tick(1); assertEquals("待评价", s.state()); assertTrue(s.isReadOnly()); }
}
