package com.ruoyi.zhishan.wallet;

import java.time.LocalDateTime;

/** withdrawal 表行对象（M7 TK-037；status ∈ PENDING / PAID / REJECTED / FAILED，review_stage ∈ FIRST / SECOND / DONE）。 */
public class WithdrawalRow {
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_PAID = "PAID";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_FAILED = "FAILED";

    public static final String STAGE_FIRST = "FIRST";
    public static final String STAGE_SECOND = "SECOND";
    public static final String STAGE_DONE = "DONE";

    private Long id;
    private String withdrawNo;
    private Long counselorId;
    private Long accountId;
    private String balanceType;
    private Long amountCent;
    private Long feeCent;
    private Long actualAmountCent;
    private String bankInfo;
    private String status;
    private String reviewStage;
    private Boolean needSecondReview;
    private Long firstReviewerId;
    private Long secondReviewerId;
    private String rejectReason;
    private String channelTxnNo;
    private String idempotencyKey;
    private LocalDateTime createdAt;
    private LocalDateTime reviewedAt;
    private LocalDateTime paidAt;

    public long amount() { return amountCent == null ? 0L : amountCent; }
    public boolean needSecond() { return Boolean.TRUE.equals(needSecondReview); }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getWithdrawNo() { return withdrawNo; }
    public void setWithdrawNo(String withdrawNo) { this.withdrawNo = withdrawNo; }
    public Long getCounselorId() { return counselorId; }
    public void setCounselorId(Long counselorId) { this.counselorId = counselorId; }
    public Long getAccountId() { return accountId; }
    public void setAccountId(Long accountId) { this.accountId = accountId; }
    public String getBalanceType() { return balanceType; }
    public void setBalanceType(String balanceType) { this.balanceType = balanceType; }
    public Long getAmountCent() { return amountCent; }
    public void setAmountCent(Long amountCent) { this.amountCent = amountCent; }
    public Long getFeeCent() { return feeCent; }
    public void setFeeCent(Long feeCent) { this.feeCent = feeCent; }
    public Long getActualAmountCent() { return actualAmountCent; }
    public void setActualAmountCent(Long actualAmountCent) { this.actualAmountCent = actualAmountCent; }
    public String getBankInfo() { return bankInfo; }
    public void setBankInfo(String bankInfo) { this.bankInfo = bankInfo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReviewStage() { return reviewStage; }
    public void setReviewStage(String reviewStage) { this.reviewStage = reviewStage; }
    public Boolean getNeedSecondReview() { return needSecondReview; }
    public void setNeedSecondReview(Boolean needSecondReview) { this.needSecondReview = needSecondReview; }
    public Long getFirstReviewerId() { return firstReviewerId; }
    public void setFirstReviewerId(Long firstReviewerId) { this.firstReviewerId = firstReviewerId; }
    public Long getSecondReviewerId() { return secondReviewerId; }
    public void setSecondReviewerId(Long secondReviewerId) { this.secondReviewerId = secondReviewerId; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
    public String getChannelTxnNo() { return channelTxnNo; }
    public void setChannelTxnNo(String channelTxnNo) { this.channelTxnNo = channelTxnNo; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
}
