package com.ruoyi.zhishan.auth;

import java.time.Instant;

/** 登录日志（对应 DATA-001 user_login_log；只写 phone_hash，不落明文手机号；只追加）。 */
public record LoginLog(
        long id,
        long userId,
        String phoneHash,
        String loginType,
        String ip,
        String userAgent,
        String result,
        String reason,
        Instant createdAt) {

    public static final String RESULT_SUCCESS = "SUCCESS";
    public static final String RESULT_FAIL = "FAIL";
}