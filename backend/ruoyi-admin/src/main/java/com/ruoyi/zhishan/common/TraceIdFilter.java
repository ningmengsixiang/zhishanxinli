package com.ruoyi.zhishan.common;

import jakarta.servlet.FilterChain; import jakarta.servlet.ServletException; import jakarta.servlet.http.HttpServletRequest; import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException; import java.util.UUID; import java.util.regex.Pattern;
import org.slf4j.MDC; import org.springframework.web.filter.OncePerRequestFilter;

/** Adds an X-Trace-Id to every request/response and MDC; accepts only safe caller-provided ids. */
public final class TraceIdFilter extends OncePerRequestFilter {
    public static final String HEADER = "X-Trace-Id"; public static final String ATTRIBUTE = "zhishan.traceId";
    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_-]{8,64}");
    public static String resolve(String header) { return header != null && VALID.matcher(header).matches() ? header : UUID.randomUUID().toString(); }
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        String id = resolve(request.getHeader(HEADER)); request.setAttribute(ATTRIBUTE, id); response.setHeader(HEADER, id); MDC.put("traceId", id);
        try { chain.doFilter(request, response); } finally { MDC.remove("traceId"); }
    }
}
