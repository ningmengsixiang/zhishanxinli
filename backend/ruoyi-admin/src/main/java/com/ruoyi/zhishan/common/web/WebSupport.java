package com.ruoyi.zhishan.common.web;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.auth.AuthContextHolder;
import com.ruoyi.zhishan.common.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;

/** 控制器公共小工具：traceId 读取与当前登录主体。 */
public final class WebSupport {
    private WebSupport() {}

    public static String trace(HttpServletRequest http) {
        Object value = http == null ? null : http.getAttribute(TraceIdFilter.ATTRIBUTE);
        return value == null ? "" : value.toString();
    }

    public static AuthContext currentUser() {
        return AuthContextHolder.require();
    }

    /** 宽松布尔解析：Boolean 或 "true"/"false" 字符串；其它类型 400。 */
    public static Boolean boolOrNull(Object raw, String field) {
        if (raw == null) return null;
        if (raw instanceof Boolean b) return b;
        if (raw instanceof String s) {
            if ("true".equalsIgnoreCase(s.trim())) return Boolean.TRUE;
            if ("false".equalsIgnoreCase(s.trim())) return Boolean.FALSE;
        }
        throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 需为布尔值");
    }
}