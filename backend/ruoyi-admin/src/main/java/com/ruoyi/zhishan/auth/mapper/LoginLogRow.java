package com.ruoyi.zhishan.auth.mapper;

import com.ruoyi.zhishan.auth.LoginLog;
import java.time.Instant;

/** user_login_log 表行对象（MyBatis 映射用；ua = 客户端 User-Agent）。 */
public class LoginLogRow {
    private Long id;
    private Long userId;
    private String phoneHash;
    private String loginType;
    private String ip;
    private String ua;
    private String result;
    private String reason;
    private Instant createdAt;

    public LoginLog toLoginLog() {
        return new LoginLog(id == null ? 0 : id, userId == null ? 0 : userId, phoneHash, loginType, ip, ua,
                result, reason, createdAt);
    }

    public static LoginLogRow fromLoginLog(LoginLog log) {
        LoginLogRow row = new LoginLogRow();
        row.userId = log.userId();
        row.phoneHash = log.phoneHash();
        row.loginType = log.loginType();
        row.ip = log.ip();
        row.ua = log.userAgent();
        row.result = log.result();
        row.reason = log.reason();
        row.createdAt = log.createdAt();
        return row;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getPhoneHash() { return phoneHash; }
    public void setPhoneHash(String phoneHash) { this.phoneHash = phoneHash; }
    public String getLoginType() { return loginType; }
    public void setLoginType(String loginType) { this.loginType = loginType; }
    public String getIp() { return ip; }
    public void setIp(String ip) { this.ip = ip; }
    public String getUa() { return ua; }
    public void setUa(String ua) { this.ua = ua; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}