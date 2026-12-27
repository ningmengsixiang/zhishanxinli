package com.ruoyi.zhishan.common.auth;

import com.ruoyi.zhishan.common.ApiException;
import java.util.Arrays;

/** 角色与资源归属校验（TK-002 公共底座）：越权统一抛 403 AUTH_FORBIDDEN。 */
public final class AccessGuard {
    private AccessGuard() {}

    public static AuthContext requireRole(String... allowedRoles) {
        return requireRole(AuthContextHolder.require(), allowedRoles);
    }

    public static AuthContext requireRole(AuthContext context, String... allowedRoles) {
        if (context != null && allowedRoles != null && Arrays.asList(allowedRoles).contains(context.role())) {
            return context;
        }
        throw forbidden();
    }

    public static void requireOwner(long ownerId) {
        requireOwner(AuthContextHolder.require(), ownerId);
    }

    public static void requireOwner(AuthContext context, long ownerId) {
        if (context == null || context.userId() != ownerId) throw forbidden();
    }

    /** 本人或具备豁免角色（如客服 / 管理员）时可访问。 */
    public static void requireOwnerOrRole(long ownerId, String... overrideRoles) {
        AuthContext context = AuthContextHolder.require();
        if (context.userId() == ownerId) return;
        if (overrideRoles != null && Arrays.asList(overrideRoles).contains(context.role())) return;
        throw forbidden();
    }

    private static ApiException forbidden() {
        return new ApiException("AUTH_FORBIDDEN", 403, "无权执行该操作");
    }
}