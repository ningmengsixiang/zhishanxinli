package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.common.auth.AppTokenService;
import com.ruoyi.zhishan.common.auth.AuthContext;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

/** 管理端独立令牌（独立 secret 派生，8 小时有效，避免与用户 token 混用）。 */
public final class AdminTokenService {
    private final AppTokenService delegate;

    public AdminTokenService(String tokenSecret, Clock clock) {
        this.delegate = new AppTokenService(tokenSecret + ":admin", Duration.ofHours(8), clock);
    }

    public String issue(long adminId, String roleCode) { return delegate.issue(adminId, roleCode); }

    public Optional<AdminContextHolder.AdminContext> verify(String token) {
        Optional<AuthContext> ctx = delegate.verify(token);
        return ctx.map(c -> new AdminContextHolder.AdminContext(c.userId(), c.role(), c.token()));
    }

    public void revoke(String token) { delegate.revoke(token); }
}