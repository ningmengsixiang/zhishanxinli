package com.ruoyi.zhishan.auth;

import com.ruoyi.zhishan.auth.mapper.LoginLogRow;
import com.ruoyi.zhishan.auth.mapper.UserLoginLogMapper;
import java.util.List;
import java.util.Objects;

/** user_login_log 表的 MyBatis 实现（只追加；不落明文手机号）。 */
public final class MybatisLoginLogStore implements LoginLogStore {
    private final UserLoginLogMapper mapper;

    public MybatisLoginLogStore(UserLoginLogMapper mapper) {
        this.mapper = Objects.requireNonNull(mapper);
    }

    @Override
    public LoginLog append(LoginLog log) {
        LoginLogRow row = LoginLogRow.fromLoginLog(log);
        mapper.insert(row);
        return row.toLoginLog();
    }

    @Override
    public List<LoginLog> byUserId(long userId) {
        return mapper.findByUserId(userId).stream().map(LoginLogRow::toLoginLog).toList();
    }

    public int countSuccessByUserId(long userId) {
        return mapper.countSuccessByUserId(userId);
    }
}