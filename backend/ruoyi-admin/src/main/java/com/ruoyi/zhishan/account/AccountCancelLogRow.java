package com.ruoyi.zhishan.account;

import java.time.Instant;

/** account_cancel_log 表行对象（V2 迁移；TC-006 注销操作日志，只追加，不落明文手机号）。 */
public class AccountCancelLogRow {
    private Long id;
    private Long userId;
    private String phoneHash;
    private String reason;
    private Instant createdAt;

    public static AccountCancelLogRow of(long userId, String phoneHash, String reason, Instant createdAt) {
        AccountCancelLogRow row = new AccountCancelLogRow();
        row.userId = userId;
        row.phoneHash = phoneHash;
        row.reason = reason;
        row.createdAt = createdAt;
        return row;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getPhoneHash() { return phoneHash; }
    public void setPhoneHash(String phoneHash) { this.phoneHash = phoneHash; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}