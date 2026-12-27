package com.ruoyi.zhishan.auth;

import java.util.List;

/** 登录日志只追加存储端口。 */
public interface LoginLogStore {
    LoginLog append(LoginLog log);

    List<LoginLog> byUserId(long userId);
}