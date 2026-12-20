package com.ruoyi.zhishan.common;

/** Unified response shape per OpenAPI ErrorResponse: code=0 for success. */
public record ApiResponse<T>(Object code, String msg, T data, String traceId) {
    public static <T> ApiResponse<T> ok(T data, String traceId) { return new ApiResponse<>(0, "ok", data, traceId); }
    public static ApiResponse<Void> error(String code, String msg, String traceId) { return new ApiResponse<>(code, msg, null, traceId); }
}
