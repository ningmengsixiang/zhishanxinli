package com.ruoyi.zhishan.common;

import com.ruoyi.zhishan.common.error.ErrorCode;

public final class ApiException extends RuntimeException {
    private final String errorCode; private final int httpStatus;
    public ApiException(String errorCode, int httpStatus, String message) { super(message); this.errorCode=errorCode; this.httpStatus=httpStatus; }
    public ApiException(ErrorCode code) { this(code.name(), code.httpStatus(), code.defaultMessage()); }
    public ApiException(ErrorCode code, String message) { this(code.name(), code.httpStatus(), message); }
    /** TC-PERM-01 / PRD 8.3：越权访问他人对象统一 404，且不暴露对象是否存在（沿用固定错误码，不新增错误码）。 */
    public static ApiException hiddenNotFound() { return new ApiException(ErrorCode.AUTH_FORBIDDEN.name(), 404, "资源不存在"); }
    public String errorCode() { return errorCode; }
    public int httpStatus() { return httpStatus; }
}
