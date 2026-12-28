package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;

/** 管理员请求级上下文（由 AdminAuthFilter 写入并在请求结束后清理）。 */
public final class AdminContextHolder {
    public record AdminContext(long adminId, String roleCode, String token) { }

    private static final ThreadLocal<AdminContext> HOLDER = new ThreadLocal<>();

    private AdminContextHolder() { }

    public static void set(AdminContext ctx) { HOLDER.set(ctx); }

    public static AdminContext get() { return HOLDER.get(); }

    public static AdminContext require() {
        AdminContext c = HOLDER.get();
        if (c == null) throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权执行该操作");
        return c;
    }

    public static void clear() { HOLDER.remove(); }
}