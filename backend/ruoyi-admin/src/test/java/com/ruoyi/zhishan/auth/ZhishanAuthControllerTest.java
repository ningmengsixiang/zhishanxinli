package com.ruoyi.zhishan.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AppTokenService;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** L2 HTTP：API-AUTH-01..05 真实实现（MockMvc standalone + 内存 store + Mock 短信/微信/小程序适配器）。 */
class ZhishanAuthControllerTest {
    static final class MutableClock extends Clock {
        Instant now;
        MutableClock(Instant now) { this.now = now; }
        void plusSeconds(long seconds) { now = now.plusSeconds(seconds); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private MockMvc mvc;
    private MockSmsSender sms;
    private UserStore users;
    private AppTokenService tokens;
    private MutableClock clock;

    @BeforeEach void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-27T08:00:00Z"));
        sms = new MockSmsSender();
        users = new InMemoryUserStore();
        tokens = new AppTokenService("test-secret-1234567890", Duration.ofDays(7), clock);
        AppAuthService service = new AppAuthService(
                new SmsCodeService(sms, clock), users, new InMemoryLoginLogStore(), new InMemoryConsentStore(),
                tokens, new MockWechatAuthPort(), new MockMiniappPhonePort(), new PhoneHasher("test-pepper"),
                PhoneCipher.fromKeyText("test-pii-key-material"), clock);
        mvc = MockMvcBuilders.standaloneSetup(new ZhishanAuthController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter())
                .build();
    }

    private void sendCode(String phone) throws Exception {
        mvc.perform(post("/api/v1/app/auth/sms/send").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + phone + "\",\"agreed\":true}"))
                .andExpect(status().isOk());
    }

    @Test void tc001_unagreedSmsSendReturnsAgreementError() throws Exception {
        mvc.perform(post("/api/v1/app/auth/sms/send").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"13800001234\",\"agreed\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_AGREEMENT_REQUIRED"))
                .andExpect(jsonPath("$.msg").value("请先阅读并同意《用户协议》《隐私政策》"))
                .andExpect(jsonPath("$.traceId").isString());
        assertEquals(0, sms.count("13800001234"), "未同意协议不得发送验证码");
    }

    @Test void tc002_newPhoneLoginReturnsTokenNewUserHomeAndLoginLog() throws Exception {
        mvc.perform(post("/api/v1/app/auth/sms/send").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"13800001234\",\"agreed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.sent").value(true))
                .andExpect(jsonPath("$.data.expiresIn").value(300))
                .andExpect(jsonPath("$.data.nextSendIn").value(60));
        String code = sms.lastCode("13800001234").orElseThrow();
        mvc.perform(post("/api/v1/app/auth/login/sms").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"13800001234\",\"code\":\"" + code + "\",\"agreed\":true,\"deviceId\":\"dev-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.expiresIn").value(604800))
                .andExpect(jsonPath("$.data.isNew").value(true))
                .andExpect(jsonPath("$.data.home").value(true))
                .andExpect(jsonPath("$.data.profileGuide").value(true))
                .andExpect(jsonPath("$.data.loginLogCount").value(1))
                .andExpect(jsonPath("$.data.user.nickname").value("用户1234"));
    }

    @Test void tc002_legacyLoginPathAliasWorks() throws Exception {
        sendCode("13800001234");
        String code = sms.lastCode("13800001234").orElseThrow();
        mvc.perform(post("/api/v1/app/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"13800001234\",\"code\":\"" + code + "\",\"agreed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.isNew").value(true));
    }

    @Test void tc003_wrongCodeReturnsBadCodeMessageAndNoToken() throws Exception {
        sendCode("13800001234");
        mvc.perform(post("/api/v1/app/auth/login/sms").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"13800001234\",\"code\":\"000000\",\"agreed\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_CODE_INVALID"))
                .andExpect(jsonPath("$.msg").value("验证码错误，请重新输入"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test void tc004_sixthLoginAfterFiveFailuresReturnsRateLimited() throws Exception {
        sendCode("13800001234");
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/app/auth/login/sms").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"phone\":\"13800001234\",\"code\":\"000000\",\"agreed\":true}"))
                    .andExpect(status().isBadRequest());
        }
        String code = sms.lastCode("13800001234").orElseThrow();
        mvc.perform(post("/api/v1/app/auth/login/sms").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"13800001234\",\"code\":\"" + code + "\",\"agreed\":true}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("COMMON_RATE_LIMITED"))
                .andExpect(jsonPath("$.msg").value("操作过于频繁，请稍后再试"));
    }

    @Test void nfr201_unagreedLoginRejectedWithNoToken() throws Exception {
        mvc.perform(post("/api/v1/app/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"13800001234\",\"code\":\"123456\",\"agreed\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_AGREEMENT_REQUIRED"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test void smsExpiredCodeRejectedAndResendCooldownEnforced() throws Exception {
        sendCode("13800001234");
        mvc.perform(post("/api/v1/app/auth/sms/send").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"13800001234\",\"agreed\":true}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("COMMON_RATE_LIMITED"));
        String code = sms.lastCode("13800001234").orElseThrow();
        clock.plusSeconds(301);
        mvc.perform(post("/api/v1/app/auth/login/sms").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"13800001234\",\"code\":\"" + code + "\",\"agreed\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_CODE_EXPIRED"));
    }

    @Test void wechatLoginAutoRegistersAndReusesAccount() throws Exception {
        String first = mvc.perform(post("/api/v1/app/auth/login/wechat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"wx-code-1\",\"agreed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.isNew").value(true))
                .andReturn().getResponse().getContentAsString();
        int firstId = JsonPath.read(first, "$.data.user.id");
        mvc.perform(post("/api/v1/app/auth/login/wechat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"wx-code-1\",\"agreed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isNew").value(false))
                .andExpect(jsonPath("$.data.user.id").value(firstId));
        mvc.perform(post("/api/v1/app/auth/login/wechat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"wx-code-1\",\"agreed\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_AGREEMENT_REQUIRED"));
    }

    @Test void miniappPhoneLoginResolvesPhoneAndAutoRegisters() throws Exception {
        mvc.perform(post("/api/v1/app/auth/login/miniapp-phone").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"mini-code\",\"phoneCode\":\"13800001234\",\"agreed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isNew").value(true))
                .andExpect(jsonPath("$.data.user.nickname").value("用户1234"))
                .andExpect(jsonPath("$.data.token").isNotEmpty());
        mvc.perform(post("/api/v1/app/auth/login/miniapp-phone").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"mini-code\",\"phoneCode\":\"not-a-phone\",\"agreed\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
    }

    @Test void logoutRevokesCurrentToken() throws Exception {
        String body = mvc.perform(post("/api/v1/app/auth/login/wechat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"wx-code-2\",\"agreed\":true}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.data.token");
        assertTrue(tokens.verify(token).isPresent());
        mvc.perform(post("/api/v1/app/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.loggedOut").value(true));
        assertTrue(tokens.verify(token).isEmpty(), "退出后 token 必须失效");
        mvc.perform(post("/api/v1/app/auth/logout"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
    }

    @Test void frozenAccountCannotLogin() throws Exception {
        String phone = "13800001234";
        users.save(new AppUser(0, new PhoneHasher("test-pepper").hash(phone), null, "用户1234", null, null, null, null, AppUser.STATUS_FROZEN,
                null, "2026-12", Instant.parse("2026-12-01T00:00:00Z"), null));
        sendCode(phone);
        String code = sms.lastCode(phone).orElseThrow();
        mvc.perform(post("/api/v1/app/auth/login/sms").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + phone + "\",\"code\":\"" + code + "\",\"agreed\":true}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_ACCOUNT_FROZEN"));
    }
}