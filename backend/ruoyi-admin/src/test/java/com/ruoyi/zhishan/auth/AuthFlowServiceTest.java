package com.ruoyi.zhishan.auth;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class AuthFlowServiceTest {
    @Test
    void tc002_newPhoneLoginAutoRegistersAndLogsLogin() {
        var s = new AuthFlowService(); s.issueCode("13800001234", "123456");
        var r = s.login("13800001234", "123456");
        assertTrue(r.success()); assertTrue(r.isNew()); assertTrue(r.home()); assertTrue(r.profileGuide());
        assertTrue(s.isUser("13800001234")); assertEquals(1, s.loginLogCount("13800001234"));
        assertNotNull(r.token()); assertTrue(s.isValidToken(r.token()));
    }
    @Test
    void tc003_wrongCodeKeepsVisitorAndIncrementsFailure() {
        var s = new AuthFlowService(); s.issueCode("13800001234", "123456");
        var r = s.login("13800001234", "000000");
        assertFalse(r.success()); assertEquals(AuthFlowService.BAD_CODE, r.message());
        assertEquals(1, s.failureCount("13800001234")); assertFalse(s.isUser("13800001234"));
    }
    @Test
    void tc004_sixthAttemptAfterFiveFailuresIsRateLimited() {
        var s = new AuthFlowService(); s.issueCode("13800001234", "123456");
        for (int i=0;i<5;i++) s.login("13800001234", "000000");
        var r = s.login("13800001234", "123456");
        assertFalse(r.success()); assertEquals(AuthFlowService.RATE_LIMITED, r.message());
        assertEquals(5, s.failureCount("13800001234")); assertFalse(s.isUser("13800001234"));
    }
    @Test
    void tc005_pendingOrderBlocksCancellation() {
        var s = new AuthFlowService(); s.issueCode("13800001234", "123456"); s.login("13800001234", "123456"); s.addPendingOrder("13800001234");
        assertEquals(AuthFlowService.CANCEL_BLOCKED, s.requestCancel("13800001234"));
        assertFalse(s.isCancelled("13800001234")); assertFalse(s.isAnonymized("13800001234"));
    }
    @Test
    void tc006_successfulCancellationAnonymizesAndLogs() {
        var s = new AuthFlowService(); s.issueCode("13800001234", "123456"); var login = s.login("13800001234", "123456");
        assertEquals("", s.requestCancel("13800001234"));
        assertTrue(s.isCancelled("13800001234")); assertTrue(s.isAnonymized("13800001234"));
        assertEquals(1, s.cancellationLogCount("13800001234"));
        assertFalse(s.isValidToken(login.token()));
        assertFalse(s.login("13800001234", "123456").success());
    }

    @Test void nfr206_cancelInvalidatesOldTokenAnonymizesAndLogs() { var s = new AuthFlowService(); s.issueCode("13800001234", "123456"); var l = s.login("13800001234", "123456"); assertEquals("", s.requestCancel("13800001234")); assertFalse(s.isValidToken(l.token())); assertTrue(s.isAnonymized("13800001234")); assertEquals(1, s.cancellationLogCount("13800001234")); assertFalse(s.login("13800001234", "123456").success()); }
}
