package com.ruoyi.zhishan.admin;

import java.time.LocalDateTime;

/** M11-TK046 管理端订单列表/详情行（service_order 与 assessment_order 统一视图）。 */
public class AdminOrderRow {
    private Long orderId;
    private String orderNo;
    private String type;
    private String status;
    private Long userId;
    private String userNickname;
    private String userPhoneCipher;
    private Long counselorId;
    private String counselorName;
    private Long productId;
    private Long packageId;
    private Long assessmentId;
    private String assessmentTitle;
    private String serviceMode;
    private String contactName;
    private String questionDesc;
    private String quantity;
    private String usedCount;
    private Long unitPriceCent;
    private Long totalAmountCent;
    private Long discountCent;
    private Long paidAmountCent;
    private Integer commissionRateBp;
    private Long counselorIncomeCent;
    private String payChannel;
    private String paymentNo;
    private LocalDateTime payExpireAt;
    private LocalDateTime paidAt;
    private LocalDateTime confirmedAt;
    private LocalDateTime completedAt;
    private LocalDateTime submittedAt;
    private String cancelReason;
    private String cancelReasonCode;
    private String refundStatus;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUserNickname() { return userNickname; }
    public void setUserNickname(String userNickname) { this.userNickname = userNickname; }
    public String getUserPhoneCipher() { return userPhoneCipher; }
    public void setUserPhoneCipher(String userPhoneCipher) { this.userPhoneCipher = userPhoneCipher; }
    public Long getCounselorId() { return counselorId; }
    public void setCounselorId(Long counselorId) { this.counselorId = counselorId; }
    public String getCounselorName() { return counselorName; }
    public void setCounselorName(String counselorName) { this.counselorName = counselorName; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getPackageId() { return packageId; }
    public void setPackageId(Long packageId) { this.packageId = packageId; }
    public Long getAssessmentId() { return assessmentId; }
    public void setAssessmentId(Long assessmentId) { this.assessmentId = assessmentId; }
    public String getAssessmentTitle() { return assessmentTitle; }
    public void setAssessmentTitle(String assessmentTitle) { this.assessmentTitle = assessmentTitle; }
    public String getServiceMode() { return serviceMode; }
    public void setServiceMode(String serviceMode) { this.serviceMode = serviceMode; }
    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }
    public String getQuestionDesc() { return questionDesc; }
    public void setQuestionDesc(String questionDesc) { this.questionDesc = questionDesc; }
    public String getQuantity() { return quantity; }
    public void setQuantity(String quantity) { this.quantity = quantity; }
    public String getUsedCount() { return usedCount; }
    public void setUsedCount(String usedCount) { this.usedCount = usedCount; }
    public Long getUnitPriceCent() { return unitPriceCent; }
    public void setUnitPriceCent(Long unitPriceCent) { this.unitPriceCent = unitPriceCent; }
    public Long getTotalAmountCent() { return totalAmountCent; }
    public void setTotalAmountCent(Long totalAmountCent) { this.totalAmountCent = totalAmountCent; }
    public Long getDiscountCent() { return discountCent; }
    public void setDiscountCent(Long discountCent) { this.discountCent = discountCent; }
    public Long getPaidAmountCent() { return paidAmountCent; }
    public void setPaidAmountCent(Long paidAmountCent) { this.paidAmountCent = paidAmountCent; }
    public Integer getCommissionRateBp() { return commissionRateBp; }
    public void setCommissionRateBp(Integer commissionRateBp) { this.commissionRateBp = commissionRateBp; }
    public Long getCounselorIncomeCent() { return counselorIncomeCent; }
    public void setCounselorIncomeCent(Long counselorIncomeCent) { this.counselorIncomeCent = counselorIncomeCent; }
    public String getPayChannel() { return payChannel; }
    public void setPayChannel(String payChannel) { this.payChannel = payChannel; }
    public String getPaymentNo() { return paymentNo; }
    public void setPaymentNo(String paymentNo) { this.paymentNo = paymentNo; }
    public LocalDateTime getPayExpireAt() { return payExpireAt; }
    public void setPayExpireAt(LocalDateTime payExpireAt) { this.payExpireAt = payExpireAt; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public String getCancelReasonCode() { return cancelReasonCode; }
    public void setCancelReasonCode(String cancelReasonCode) { this.cancelReasonCode = cancelReasonCode; }
    public String getRefundStatus() { return refundStatus; }
    public void setRefundStatus(String refundStatus) { this.refundStatus = refundStatus; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
