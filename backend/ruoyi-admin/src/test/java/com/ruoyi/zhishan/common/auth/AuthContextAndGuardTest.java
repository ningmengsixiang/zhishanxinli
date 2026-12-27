package com.ruoyi.zhishan.common.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** TK-002 第二批：鉴权令牌、角色上下文、资源归属校验与 /api/v1/** 过滤器。 */
class AuthContextAndGuardTest {
    static final class MutableClock extends Clock {
        Instant now;
        MutableClock(Instant now) { this.now = now; }
        void plusSeconds(long seconds) { now = now.plusSeconds(seconds); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private static AppTokenService service(MutableClock clock) {
        return new AppTokenService("test-secret-1234567890", Duration.ofDays(7), clock);
    }

    @Test void tokenRoundTripTamperExpiryAndRevoke() {
        var clock = new MutableClock(Instant.parse("2026-12-27T00:00:00Z"));
        var svc = service(clock);
        String token = svc.issue(1001, AuthContext.ROLE_USER);
        var ctx = svc.verify(token).orElseThrow();
        assertEquals(1001, ctx.userId());
        assertEquals(AuthContext.ROLE_USER, ctx.role());
        assertEquals(token, ctx.token());
        assertTrue(svc.verify(token + "x").isEmpty(), "tampered token rejected");
        assertTrue(svc.verify("not-a-token").isEmpty());
        assertTrue(svc.verify("").isEmpty());
        clock.plusSeconds(7 * 24 * 3600);
        assertTrue(svc.verify(token).isEmpty(), "expired token rejected");
        String token2 = svc.issue(1001, AuthContext.ROLE_USER);
        svc.revoke(token2);
        assertTrue(svc.verify(token2).isEmpty(), "revoked token rejected");
    }

    @Test void tokenServiceRejectsShortSecret() {
        assertThrows(IllegalArgumentException.class,
                () -> new AppTokenService("short", Duration.ofDays(1), Clock.systemUTC()));
    }

    @Test void accessGuardChecksRoleAndResourceOwnership() {
        AuthContextHolder.set(new AuthContext(1001, AuthContext.ROLE_USER, "t"));
        try {
            assertDoesNotThrow(() -> AccessGuard.requireOwner(1001));
            ApiException owner = assertThrows(ApiException.class, () -> AccessGuard.requireOwner(1002));
            assertEquals("AUTH_FORBIDDEN", owner.errorCode());
            assertEquals(403, owner.httpStatus());
            assertEquals("无权执行该操作", owner.getMessage());
            assertDoesNotThrow(() -> AccessGuard.requireRole(AuthContext.ROLE_USER));
            ApiException role = assertThrows(ApiException.class, () -> AccessGuard.requireRole("ADMIN_CS"));
            assertEquals("AUTH_FORBIDDEN", role.errorCode());
            assertDoesNotThrow(() -> AccessGuard.requireOwnerOrRole(1001, "ADMIN_CS"));
            assertThrows(ApiException.class, () -> AccessGuard.requireOwnerOrRole(9999, "ADMIN_CS"));
            AuthContextHolder.set(new AuthContext(2002, "ADMIN_CS", "t"));
            assertDoesNotThrow(() -> AccessGuard.requireOwnerOrRole(9999, "ADMIN_CS"));
        } finally {
            AuthContextHolder.clear();
        }
        assertEquals("AUTH_FORBIDDEN", assertThrows(ApiException.class, AuthContextHolder::require).errorCode());
    }

    @RestController
    static class ProbeController {
        @GetMapping("/api/v1/protected/me")
        public Map<String, Object> me() {
            AuthContext ctx = AuthContextHolder.require();
            return Map.of("userId", ctx.userId(), "role", ctx.role());
        }
        @GetMapping("/api/v1/app/auth/ping")
        public Map<String, Object> ping() { return Map.of("pong", true); }
    }

    private static MockMvc mvc(AppTokenService svc) {
        return MockMvcBuilders.standaloneSetup(new ProbeController())
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AuthContextFilter(svc))
                .build();
    }

    @Test void filterBlocksProtectedPathWithoutTokenAllowsPublicPathAndResolvesBearer() throws Exception {
        var clock = new MutableClock(Instant.parse("2026-12-27T00:00:00Z"));
        var svc = service(clock);
        var mvc = mvc(svc);

        mvc.perform(get("/api/v1/protected/me"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"))
                .andExpect(jsonPath("$.traceId").isString());
        mvc.perform(get("/api/v1/app/auth/ping"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pong").value(true));

        String token = svc.issue(1001, AuthContext.ROLE_USER);
        mvc.perform(get("/api/v1/protected/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(1001))
                .andExpect(jsonPath("$.role").value("USER"));
        mvc.perform(get("/api/v1/protected/me").header("Authorization", "Bearer " + token + "x"))
                .andExpect(status().isForbidden());
        assertNull(AuthContextHolder.get(), "filter must clear thread-local context after request");
    }
}