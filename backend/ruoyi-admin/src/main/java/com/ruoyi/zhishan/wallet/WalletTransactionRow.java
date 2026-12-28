package com.ruoyi.zhishan.wallet;

import java.time.LocalDateTime;

/** wallet_transaction 表行对象（M7 TK-036；只追加流水，amountCent 带符号：入账为正、提现冻结为负）。 */
public class WalletTransactionRow {
    public static final String BIZ_SETTLEMENT_INCOME = "SETTLEMENT_INCOME";
    public static final String BIZ_WITHDRAW = "WITHDRAW";
    public static final String BIZ_WITHDRAW_RETURN = "WITHDRAW_RETURN";

    public static final String BALANCE_PLATFORM = "PLATFORM";
    public static final String BALANCE_WECHAT = "WECHAT";

    private Long id;
    private Long accountId;
    private Long counselorId;
    private String bizType;
    private String balanceType;
    private Long amountCent;
    private Long balanceAfterCent;
    private Long orderId;
    private Long withdrawalId;
    private String remark;
    private String idempotencyKey;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAccountId() { return accountId; }
    public void setAccountId(Long accountId) { this.accountId = accountId; }
    public Long getCounselorId() { return counselorId; }
    public void setCounselorId(Long counselorId) { this.counselorId = counselorId; }
    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }
    public String getBalanceType() { return balanceType; }
    public void setBalanceType(String balanceType) { this.balanceType = balanceType; }
    public Long getAmountCent() { return amountCent; }
    public void setAmountCent(Long amountCent) { this.amountCent = amountCent; }
    public Long getBalanceAfterCent() { return balanceAfterCent; }
    public void setBalanceAfterCent(Long balanceAfterCent) { this.balanceAfterCent = balanceAfterCent; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getWithdrawalId() { return withdrawalId; }
    public void setWithdrawalId(Long withdrawalId) { this.withdrawalId = withdrawalId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
