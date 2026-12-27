package com.ruoyi.zhishan.common.auth;

/** 登录主体上下文：用户 id + 角色 + 当前 token。 */
public record AuthContext(long userId, String role, String token) {
    public static final String ROLE_USER = "USER";
    public static final String ROLE_COUNSELOR = "COUNSELOR";
}