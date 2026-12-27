package com.ruoyi.zhishan.common.auth;

import com.ruoyi.zhishan.common.ApiException;

/** 请求级登录上下文（ThreadLocal，由 AuthContextFilter 写入并在请求结束时清理）。 */
public final class AuthContextHolder {
    private static final ThreadLocal<AuthContext> CURRENT = new ThreadLocal<>();

    private AuthContextHolder() {}

    public static void set(AuthContext context) { CURRENT.set(context); }

    public static AuthContext get() { return CURRENT.get(); }

    public static AuthContext require() {
        AuthContext context = CURRENT.get();
        if (context == null) throw new ApiException("AUTH_FORBIDDEN", 403, "无权执行该操作");
        return context;
    }

    public static void clear() { CURRENT.remove(); }
}