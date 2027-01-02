package com.ruoyi.zhishan.auth;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.auth.AppTokenService;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** TK-006 服务层测试：验证码策略、自动注册、登录日志（仅 phone_hash）、协议同意、冻结/注销拒绝、退出撤销。 */
class AppAuthServiceTest {
    static final class MutableClock extends Clock {
        Instant now;
        MutableClock(Instant now) { this.now = now; }
        void plusSeconds(long seconds) { now = now.plusSeconds(seconds); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private static final String PHONE = "13800001234";

    private MutableClock clock;
    private MockSmsSender sms;
    private InMemoryUserStore users;
    private InMemoryLoginLogStore loginLogs;
    private InMemoryConsentStore consents;
    private AppTokenService tokens;
    private PhoneHasher hasher;
    private PhoneCipher cipher;
    private AppAuthService service;

    @BeforeEach void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-27T08:00:00Z"));
        sms = new MockSmsSender();
        users = new InMemoryUserStore();
        loginLogs = new InMemoryLoginLogStore();
        consents = new InMemoryConsentStore();
        tokens = new AppTokenService("test-secret-1234567890", Duration.ofDays(7), clock);
        hasher = new PhoneHasher("test-pepper");
        cipher = PhoneCipher.fromKeyText("test-pii-key-material");
        service = new AppAuthService(new SmsCodeService(sms, clock), users, loginLogs, consents, tokens,
                new MockWechatAuthPort(), new MockMiniappPhonePort(), hasher, cipher, clock);
    }

    private String code() {
        return sms.lastCode(PHONE).orElseThrow();
    }

    @Test void sendCodeChecksAgreementPhoneAndGeneratesSixDigitCode() {
        ApiException noAgreement = assertThrows(ApiException.class, () -> service.sendLoginCode(PHONE, false));
        assertEquals("AUTH_AGREEMENT_REQUIRED", noAgreement.errorCode());
        assertEquals(400, noAgreement.httpStatus());
        assertEquals(0, sms.count(PHONE));

        ApiException badPhone = assertThrows(ApiException.class, () -> service.sendLoginCode("12345", true));
        assertEquals("COMMON_PARAM_INVALID", badPhone.errorCode());

        var result = service.sendLoginCode(PHONE, true);
        assertTrue(result.sent());
        assertEquals(300, result.expiresIn());
        assertEquals(60, result.nextSendIn());
        assertEquals(1, sms.count(PHONE));
        assertTrue(code().matches("\\d{6}"), "验证码必须是 6 位数字");
    }

    @Test void resendCooldownAndExpiryAreEnforced() {
        service.sendLoginCode(PHONE, true);
        ApiException limited = assertThrows(ApiException.class, () -> service.sendLoginCode(PHONE, true));
        assertEquals("COMMON_RATE_LIMITED", limited.errorCode());
        assertEquals(429, limited.httpStatus());

        clock.plusSeconds(60);
        service.sendLoginCode(PHONE, true);
        String code = code();
        clock.plusSeconds(301);
        ApiException expired = assertThrows(ApiException.class,
                () -> service.loginBySms(PHONE, code, true, null, "127.0.0.1", "junit"));
        assertEquals("AUTH_CODE_EXPIRED", expired.errorCode());
        assertEquals(400, expired.httpStatus());
    }

    @Test void fiveWrongCodesLockLoginForFifteenMinutesThenRecover() {
        service.sendLoginCode(PHONE, true);
        for (int i = 0; i < 5; i++) {
            ApiException wrong = assertThrows(ApiException.class,
                    () -> service.loginBySms(PHONE, "000000", true, null, "127.0.0.1", "junit"));
            assertEquals("AUTH_CODE_INVALID", wrong.errorCode());
            assertEquals("验证码错误，请重新输入", wrong.getMessage());
        }
        String code = code();
        ApiException locked = assertThrows(ApiException.class,
                () -> service.loginBySms(PHONE, code, true, null, "127.0.0.1", "junit"));
        assertEquals("COMMON_RATE_LIMITED", locked.errorCode());
        assertEquals(429, locked.httpStatus());
        assertTrue(users.findByPhoneHash(hasher.hash(PHONE)).isEmpty(), "锁定期内不应注册用户");

        clock.plusSeconds(SmsCodeService.LOCK_SECONDS + 1);
        service.sendLoginCode(PHONE, true);
        String freshCode = code();
        var ok = service.loginBySms(PHONE, freshCode, true, null, "127.0.0.1", "junit");
        assertTrue(ok.isNew());
        assertEquals(1, ok.loginLogCount());
    }

    @Test void newPhoneAutoRegistersConsentLogsLoginWithoutPlaintextPhone() {
        service.sendLoginCode(PHONE, true);
        var result = service.loginBySms(PHONE, code(), true, "2026-12", "10.0.0.1", "junit-agent");
        assertTrue(result.isNew());
        assertTrue(result.home());
        assertTrue(result.profileGuide());
        assertEquals(1001, result.user().id());
        assertEquals("用户1234", result.user().nickname());
        assertEquals(604800, result.expiresIn());
        assertTrue(tokens.verify(result.token()).isPresent());

        AppUser saved = users.findById(1001).orElseThrow();
        assertEquals(AppUser.STATUS_ACTIVE, saved.status());
        assertEquals(hasher.hash(PHONE), saved.phoneHash());
        assertNotNull(saved.phoneCipher(), "注册时必须写入 phone_cipher 密文");
        assertTrue(saved.phoneCipher().startsWith(PhoneCipher.PREFIX));
        assertFalse(saved.phoneCipher().contains(PHONE), "phone_cipher 不得含明文手机号");
        assertEquals(PHONE, cipher.decrypt(saved.phoneCipher()), "phone_cipher 必须可用同一密钥解回手机号");
        assertNotNull(saved.lastLoginAt());
        assertTrue(consents.has(1001, AppAuthService.DOC_USER_AGREEMENT, "2026-12"));
        assertTrue(consents.has(1001, AppAuthService.DOC_PRIVACY_POLICY, "2026-12"));

        var logs = loginLogs.all();
        assertEquals(1, logs.size());
        var log = logs.get(0);
        assertEquals(LoginLog.RESULT_SUCCESS, log.result());
        assertEquals(AppAuthService.LOGIN_TYPE_SMS, log.loginType());
        assertEquals(1001, log.userId());
        assertEquals(hasher.hash(PHONE), log.phoneHash());
        assertEquals("10.0.0.1", log.ip());
        for (LoginLog entry : logs) {
            assertFalse(String.valueOf(entry).contains(PHONE), "登录日志不得写明文手机号");
        }
    }

    @Test void existingUserLoginIsNotNewAndAccumulatesLoginLog() {
        service.sendLoginCode(PHONE, true);
        var first = service.loginBySms(PHONE, code(), true, null, "127.0.0.1", "junit");
        clock.plusSeconds(61);
        service.sendLoginCode(PHONE, true);
        var second = service.loginBySms(PHONE, code(), true, null, "127.0.0.1", "junit");
        assertTrue(first.isNew());
        assertFalse(second.isNew());
        assertEquals(first.user().id(), second.user().id());
        assertEquals(2, second.loginLogCount());
        assertTrue(users.findByPhoneHash(hasher.hash(PHONE)).isPresent());
    }

    @Test void frozenAndCanceledAccountsCannotLogin() {
        String hash = hasher.hash(PHONE);
        users.save(new AppUser(0, hash, null, "用户1234", null, null, null, null, AppUser.STATUS_FROZEN, null, "2026-12", clock.instant(), null));
        service.sendLoginCode(PHONE, true);
        ApiException frozen = assertThrows(ApiException.class,
                () -> service.loginBySms(PHONE, code(), true, null, "127.0.0.1", "junit"));
        assertEquals("AUTH_ACCOUNT_FROZEN", frozen.errorCode());
        assertEquals(403, frozen.httpStatus());
        assertEquals("账号已被限制，请联系客服", frozen.getMessage());

        users.save(new AppUser(1001, hash, null, "用户1234", null, null, null, null, AppUser.STATUS_CANCELED, null, "2026-12", clock.instant(), null));
        clock.plusSeconds(61);
        service.sendLoginCode(PHONE, true);
        ApiException canceled = assertThrows(ApiException.class,
                () -> service.loginBySms(PHONE, code(), true, null, "127.0.0.1", "junit"));
        assertEquals("AUTH_ACCOUNT_CANCELED", canceled.errorCode());
        assertEquals(403, canceled.httpStatus());
        assertEquals("账号已注销", canceled.getMessage());
    }

    @Test void wechatLoginRequiresAgreementAndReusesAccount() {
        ApiException noAgreement = assertThrows(ApiException.class,
                () -> service.loginByWechat("wx-1", false, null, "127.0.0.1", "junit"));
        assertEquals("AUTH_AGREEMENT_REQUIRED", noAgreement.errorCode());
        var first = service.loginByWechat("wx-1", true, null, "127.0.0.1", "junit");
        var second = service.loginByWechat("wx-1", true, null, "127.0.0.1", "junit");
        assertTrue(first.isNew());
        assertFalse(second.isNew());
        assertEquals(first.user().id(), second.user().id());
        assertEquals(2, second.loginLogCount());
        ApiException bad = assertThrows(ApiException.class,
                () -> service.loginByWechat(" ", true, null, "127.0.0.1", "junit"));
        assertEquals("AUTH_FORBIDDEN", bad.errorCode());
    }

    @Test void miniappPhoneLoginAutoRegistersAndValidatesPhoneCode() {
        var result = service.loginByMiniappPhone("mini-1", PHONE, true, null, "127.0.0.1", "junit");
        assertTrue(result.isNew());
        assertEquals("用户1234", result.user().nickname());
        ApiException invalid = assertThrows(ApiException.class,
                () -> service.loginByMiniappPhone("mini-1", "abc", true, null, "127.0.0.1", "junit"));
        assertEquals("COMMON_PARAM_INVALID", invalid.errorCode());
    }

    @Test void miniappPhoneLoginTruncatesLongUserAgentForLoginLog() {
        String longUa = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) MicroMessenger/8.0.50 "
                + "x".repeat(400);
        assertTrue(longUa.length() > 255);

        var result = service.loginByMiniappPhone("mini-ua", PHONE, true, null, "127.0.0.1", longUa);
        assertTrue(result.isNew());
        assertEquals(1, result.loginLogCount());

        LoginLog saved = loginLogs.byUserId(result.user().id()).get(0);
        assertEquals(LoginLog.RESULT_SUCCESS, saved.result());
        assertEquals(255, saved.userAgent().length(), "UA 应截断到 user_login_log.ua 的 255 字符上限");
        assertEquals(longUa.substring(0, 255), saved.userAgent());
    }

    @Test void logoutRevokesTokenAndRejectsBlankToken() {
        var login = service.loginByWechat("wx-logout", true, null, "127.0.0.1", "junit");
        assertTrue(service.isValidToken(login.token()));
        assertTrue(service.logout(login.token()));
        assertFalse(service.isValidToken(login.token()));
        ApiException blank = assertThrows(ApiException.class, () -> service.logout(" "));
        assertEquals("AUTH_FORBIDDEN", blank.errorCode());
        assertEquals(403, blank.httpStatus());
    }
}