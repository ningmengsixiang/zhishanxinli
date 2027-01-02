package com.ruoyi.zhishan.common.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ruoyi.framework.security.filter.JwtAuthenticationTokenFilter;
import com.ruoyi.framework.web.service.TokenService;
import jakarta.servlet.ServletException;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * S1 收尾：RuoYi 管理端 JWT 过滤器与智善 App API 隔离。
 * /api/v1/** 使用 App token（两段式 HMAC，不是紧凑 JWT），RuoYi 过滤器必须静默跳过，不再打 "Invalid compact JWT string" ERROR。
 */
class RuoyiJwtFilterIsolationTest {

    private JwtAuthenticationTokenFilter filterWith(TokenService tokenService) {
        JwtAuthenticationTokenFilter filter = new JwtAuthenticationTokenFilter();
        ReflectionTestUtils.setField(filter, "tokenService", tokenService);
        return filter;
    }

    @Test void appApiRequestsSkipRuoYiJwtParsing() throws ServletException, IOException {
        TokenService tokenService = mock(TokenService.class);
        JwtAuthenticationTokenFilter filter = filterWith(tokenService);

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/app/auth/login/sms");
        req.addHeader("Authorization", "Bearer M3xVU0VSfDE3OTg5NjIxMzZ8MmQ4ODIxNTVjMzIzNDQwYjhlYmIyNjRjZjE0YTA3ZDQ.kSxQT9fQM09FQdK3mlC7RzTOnMfkVpJEvfdaM9eAAoA");
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(req, new MockHttpServletResponse(), chain);

        verifyNoInteractions(tokenService);
        assertNotNull(chain.getRequest(), "过滤器跳过 JWT 解析后必须继续调用后续链路");
    }

    @Test void adminRequestsStillGoThroughRuoYiJwtParsing() throws ServletException, IOException {
        TokenService tokenService = mock(TokenService.class);
        JwtAuthenticationTokenFilter filter = filterWith(tokenService);

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/system/user/list");
        req.addHeader("Authorization", "Bearer admin.jwt.token");
        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        verify(tokenService).getLoginUser(req);
    }

    @Test void tokenServiceIgnoresNonJwtTokenWithoutTouchingRedis() {
        TokenService tokenService = new TokenService();
        ReflectionTestUtils.setField(tokenService, "header", "Authorization");
        ReflectionTestUtils.setField(tokenService, "secret", "unit-test-secret-0123456789");
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/system/user/list");
        req.addHeader("Authorization", "Bearer M3xVU0VSfDE3OTg5NjIxMzZ8MmQ4ODIxNTVjMzIzNDQwYjhlYmIyNjRjZjE0YTA3ZDQ.kSxQT9fQM09FQdK3mlC7RzTOnMfkVpJEvfdaM9eAAoA");

        assertNull(tokenService.getLoginUser(req), "非 JWT 令牌必须静默忽略（未注入 redisCache 也不应抛异常）");
    }

    @Test void compactJwtShapeCheck() {
        assertTrue(TokenService.isCompactJwt("header.payload.signature"));
        assertFalse(TokenService.isCompactJwt("M3xVU0VSfDE3OTg5NjIxMzZ8MmQ4ODIxNTVjMzIzNDQwYjhlYmIyNjRjZjE0YTA3ZDQ.kSxQT9fQM09FQdK3mlC7RzTOnMfkVpJEvfdaM9eAAoA"),
                "App token 只有两段，不是紧凑 JWT");
        assertFalse(TokenService.isCompactJwt("abc"));
        assertFalse(TokenService.isCompactJwt("a.b.c.d"));
        assertFalse(TokenService.isCompactJwt(".b.c"));
        assertFalse(TokenService.isCompactJwt("a..c"));
        assertFalse(TokenService.isCompactJwt("a.b."));
        assertFalse(TokenService.isCompactJwt(null));
    }
}