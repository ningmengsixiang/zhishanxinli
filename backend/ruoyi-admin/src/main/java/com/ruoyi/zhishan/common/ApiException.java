package com.ruoyi.zhishan.common;

public final class ApiException extends RuntimeException {
    private final String errorCode; private final int httpStatus;
    public ApiException(String errorCode, int httpStatus, String message) { super(message); this.errorCode=errorCode; this.httpStatus=httpStatus; }
    public String errorCode() { return errorCode; }
    public int httpStatus() { return httpStatus; }
}
