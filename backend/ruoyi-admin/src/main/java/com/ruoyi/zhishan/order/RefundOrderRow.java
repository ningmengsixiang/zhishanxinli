package com.ruoyi.zhishan.order;

import java.time.LocalDateTime;

/** refund_order 表行对象（TK-017 / TK-020 自动全额退款；status ∈ RefundStatus）。 */
public class RefundOrderRow {
    private Long id;
    private String refundNo;
    private Long orderId;
    private String orderType;
    private Long paymentId;
    private Long amountCent;
    private String refundType;
    private String responsibility;
    private String reasonCode;
    private String reasonText;
    private String status;
    private String reviewStage;
    private Boolean needSecondReview;
    private Long firstReviewerId;
    private Long secondReviewerId;
    private String channelRefundNo;
    private String snapshot;
    private String idempotencyKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRefundNo() { return refundNo; }
    public void setRefundNo(String refundNo) { this.refundNo = refundNo; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public String getOrderType() { return orderType; }
    public void setOrderType(String orderType) { this.orderType = orderType; }
    public Long getPaymentId() { return paymentId; }
    public void setPaymentId(Long paymentId) { this.paymentId = paymentId; }
    public Long getAmountCent() { return amountCent; }
    public void setAmountCent(Long amountCent) { this.amountCent = amountCent; }
    public String getRefundType() { return refundType; }
    public void setRefundType(String refundType) { this.refundType = refundType; }
    public String getResponsibility() { return responsibility; }
    public void setResponsibility(String responsibility) { this.responsibility = responsibility; }
    public String getReasonCode() { return reasonCode; }
    public void setReasonCode(String reasonCode) { this.reasonCode = reasonCode; }
    public String getReasonText() { return reasonText; }
    public void setReasonText(String reasonText) { this.reasonText = reasonText; }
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
    public String getChannelRefundNo() { return channelRefundNo; }
    public void setChannelRefundNo(String channelRefundNo) { this.channelRefundNo = channelRefundNo; }
    public String getSnapshot() { return snapshot; }
    public void setSnapshot(String snapshot) { this.snapshot = snapshot; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}