package com.ruoyi.zhishan.common;

import com.ruoyi.zhishan.common.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public final class ApiExceptionHandler {
    private static String traceId(HttpServletRequest r) { Object v=r.getAttribute(TraceIdFilter.ATTRIBUTE); return v==null?"":v.toString(); }
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiResponse<Void>> handleApi(ApiException e, HttpServletRequest request) { return ResponseEntity.status(e.httpStatus()).body(ApiResponse.error(e.errorCode(), e.getMessage(), traceId(request))); }
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleBadRequest(IllegalArgumentException e, HttpServletRequest request) { return ResponseEntity.badRequest().body(ApiResponse.error("COMMON_PARAM_INVALID", e.getMessage(), traceId(request))); }
    /** TC-ADMIN-11：不支持的 HTTP 方法（如对只读审计日志 POST/PUT/DELETE）返回真实 405，不再被若依默认处理器包成 HTTP 200 + code 500。 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException e, HttpServletRequest request) {
        return ResponseEntity.status(405).body(ApiResponse.error(ErrorCode.COMMON_PARAM_INVALID.name(), "请求方式不支持", traceId(request)));
    }
}
