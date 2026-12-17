package com.ruoyi.zhishan.auth;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** TC-001: 未同意协议时不能登录（获取验证码被拦下，且不发送短信）。 */
class SmsCodeGuardTest {
    @Test
    void tc001_unagreedVisitorCannotRequestSmsCode() {
        AtomicInteger calls = new AtomicInteger();
        var guard = new SmsCodeGuard(p -> calls.incrementAndGet());
        var result = guard.requestCode("13800001234", false);
        assertFalse(result.sent());
        assertEquals("请先阅读并同意《用户协议》《隐私政策》", result.message());
        assertEquals(0, guard.sentCount());
        assertEquals(0, calls.get(), "sms sender must not be called");
    }

    @Test
    void tc001_agreedVisitorCanRequestSmsCode() {
        AtomicInteger calls = new AtomicInteger();
        var guard = new SmsCodeGuard(p -> calls.incrementAndGet());
        var result = guard.requestCode("13800001234", true);
        assertTrue(result.sent());
        assertEquals(1, guard.sentCount());
        assertEquals(1, calls.get());
    }
}
