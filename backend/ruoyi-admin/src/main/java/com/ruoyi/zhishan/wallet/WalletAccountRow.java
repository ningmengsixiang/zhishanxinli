package com.ruoyi.zhishan.wallet;

import java.time.LocalDateTime;

/** wallet_account 表行对象（M7 TK-036；平台余额 + 微信收付通余额 + 冻结金额，version 乐观锁）。 */
public class WalletAccountRow {
    private Long id;
    private Long counselorId;
    private Long platformBalanceCent;
    private Long wechatBalanceCent;
    private Long frozenCent;
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public long platform() { return platformBalanceCent == null ? 0L : platformBalanceCent; }
    public long wechat() { return wechatBalanceCent == null ? 0L : wechatBalanceCent; }
    public long frozen() { return frozenCent == null ? 0L : frozenCent; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCounselorId() { return counselorId; }
    public void setCounselorId(Long counselorId) { this.counselorId = counselorId; }
    public Long getPlatformBalanceCent() { return platformBalanceCent; }
    public void setPlatformBalanceCent(Long platformBalanceCent) { this.platformBalanceCent = platformBalanceCent; }
    public Long getWechatBalanceCent() { return wechatBalanceCent; }
    public void setWechatBalanceCent(Long wechatBalanceCent) { this.wechatBalanceCent = wechatBalanceCent; }
    public Long getFrozenCent() { return frozenCent; }
    public void setFrozenCent(Long frozenCent) { this.frozenCent = frozenCent; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
