package com.ruoyi.zhishan.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public final class ApiExceptionHandler {
    private static String traceId(HttpServletRequest r) { Object v=r.getAttribute(TraceIdFilter.ATTRIBUTE); return v==null?"":v.toString(); }
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiResponse<Void>> handleApi(ApiException e, HttpServletRequest request) { return ResponseEntity.status(e.httpStatus()).body(ApiResponse.error(e.errorCode(), e.getMessage(), traceId(request))); }
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleBadRequest(IllegalArgumentException e, HttpServletRequest request) { return ResponseEntity.badRequest().body(ApiResponse.error("COMMON_PARAM_INVALID", e.getMessage(), traceId(request))); }
}
