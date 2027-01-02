package com.ruoyi.zhishan.common.auth;

import com.ruoyi.zhishan.common.TraceIdFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * /api/v1/** 鉴权过滤器：解析 {@code Authorization: Bearer <token>} 写入 AuthContext；
 * 公开路径（/api/v1/app/auth/**、/api/v1/payments/callback/** 支付回调以验签代替登录）放行；
 * 其余 /api/v1/** 未登录直接返回 403 AUTH_FORBIDDEN。
 */
public final class AuthContextFilter extends OncePerRequestFilter {
    public static final String AUTHORIZATION_HEADER = "Authorization";
    public static final String BEARER_PREFIX = "Bearer ";
    public static final String PUBLIC_PREFIX = "/api/v1/app/auth/";
    /** 支付 / 退款回调公开前缀（TK-017；以回调验签替代登录态）。 */
    public static final String PUBLIC_CALLBACK_PREFIX = "/api/v1/payments/callback/";
    private static final String API_PREFIX = "/api/v1/";
    private static final String FORBIDDEN_BODY_PREFIX =
            "{\"code\":\"AUTH_FORBIDDEN\",\"msg\":\"无权执行该操作\",\"data\":null,\"traceId\":\"";

    private final AppTokenService tokens;

    public AuthContextFilter(AppTokenService tokens) {
        this.tokens = Objects.requireNonNull(tokens);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            String header = request.getHeader(AUTHORIZATION_HEADER);
            if (header != null && header.startsWith(BEARER_PREFIX)) {
                tokens.verify(header.substring(BEARER_PREFIX.length()).trim())
                        .ifPresent(AuthContextHolder::set);
            }
            String path = request.getRequestURI();
            if (path != null && path.startsWith(API_PREFIX) && !path.startsWith(PUBLIC_PREFIX)
                    && !path.startsWith(PUBLIC_CALLBACK_PREFIX) && AuthContextHolder.get() == null) {
                writeForbidden(request, response);
                return;
            }
            chain.doFilter(request, response);
        } finally {
            AuthContextHolder.clear();
        }
    }

    private static void writeForbidden(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Object trace = request.getAttribute(TraceIdFilter.ATTRIBUTE);
        String traceId = trace == null ? "" : trace.toString();
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(FORBIDDEN_BODY_PREFIX + traceId + "\"}");
    }
}