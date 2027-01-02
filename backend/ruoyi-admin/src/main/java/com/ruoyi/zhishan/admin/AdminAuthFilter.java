package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.common.TraceIdFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import org.springframework.web.filter.OncePerRequestFilter;

/** /admin/** 管理端鉴权过滤器：除 /admin/auth/login 外均需 Bearer 管理端令牌。 */
public final class AdminAuthFilter extends OncePerRequestFilter {
    public static final String PUBLIC_LOGIN = "/admin/auth/login";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String FORBIDDEN_BODY_PREFIX =
            "{\"code\":\"AUTH_FORBIDDEN\",\"msg\":\"无权执行该操作\",\"data\":null,\"traceId\":\"";

    private final AdminTokenService tokens;

    public AdminAuthFilter(AdminTokenService tokens) {
        this.tokens = Objects.requireNonNull(tokens);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            String path = request.getRequestURI();
            if (path == null || !path.startsWith("/admin/") || path.equals(PUBLIC_LOGIN)) {
                chain.doFilter(request, response);
                return;
            }
            String header = request.getHeader("Authorization");
            if (header != null && header.startsWith(BEARER_PREFIX)) {
                tokens.verify(header.substring(BEARER_PREFIX.length()).trim())
                        .ifPresent(c -> AdminContextHolder.set(new AdminContextHolder.AdminContext(
                                c.adminId(), c.roleCode(), c.token())));
            }
            if (AdminContextHolder.get() == null) {
                Object trace = request.getAttribute(TraceIdFilter.ATTRIBUTE);
                String traceId = trace == null ? "" : trace.toString();
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setCharacterEncoding("UTF-8");
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(FORBIDDEN_BODY_PREFIX + traceId + "\"}");
                return;
            }
            chain.doFilter(request, response);
        } finally {
            AdminContextHolder.clear();
        }
    }
}