package com.ruoyi.zhishan.common;

import com.ruoyi.zhishan.common.error.ErrorCode;

public final class ApiException extends RuntimeException {
    private final String errorCode; private final int httpStatus;
    public ApiException(String errorCode, int httpStatus, String message) { super(message); this.errorCode=errorCode; this.httpStatus=httpStatus; }
    public ApiException(ErrorCode code) { this(code.name(), code.httpStatus(), code.defaultMessage()); }
    public ApiException(ErrorCode code, String message) { this(code.name(), code.httpStatus(), message); }
    public String errorCode() { return errorCode; }
    public int httpStatus() { return httpStatus; }
}
