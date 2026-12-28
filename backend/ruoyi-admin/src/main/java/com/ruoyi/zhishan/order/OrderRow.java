package com.ruoyi.zhishan.order;

import java.time.LocalDateTime;

/** service_order 表行对象（TK-016..021；咨询订单）。status ∈ ConsultOrderStatus；refund_status ∈ NONE / REFUNDED / FAILED。 */
public class OrderRow {
    public static final String TYPE_CONSULT = "CONSULT";
    public static final String TYPE_LISTENING = "LISTENING";
    public static final String REFUND_NONE = "NONE";
    public static final String REFUND_REFUNDED = "REFUNDED";
    public static final String REFUND_FAILED = "FAILED";

    private Long id;
    private String orderNo;
    private String type;
    private Long userId;
    private Long counselorId;
    private Long productId;
    private Long packageId;
    private String serviceMode;
    private String contactName;
    private String questionDesc;
    private String quantity;
    private String usedCount;
    private Long unitPriceCent;
    private Long totalAmountCent;
    private Long discountCent;
    private Long paidAmountCent;
    private String status;
    private String subStatus;
    private Integer commissionRateBp;
    private Long counselorIncomeCent;
    private String payChannel;
    private LocalDateTime payExpireAt;
    private LocalDateTime paidAt;
    private LocalDateTime confirmedAt;
    private LocalDateTime completedAt;
    private String cancelReason;
    private String cancelReasonCode;
    private String idempotencyKey;
    private String refundStatus;
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public int quantityInt() { return parseInt(quantity); }
    public int usedCountInt() { return parseInt(usedCount); }
    public long unitPriceCent() { return unitPriceCent == null ? 0L : unitPriceCent; }
    public long totalAmountCent() { return totalAmountCent == null ? 0L : totalAmountCent; }
    public long paidAmountCent() { return paidAmountCent == null ? 0L : paidAmountCent; }
    public long discountCent() { return discountCent == null ? 0L : discountCent; }
    public int commissionRateBp() { return commissionRateBp == null ? 0 : commissionRateBp; }

    private static int parseInt(String raw) {
        if (raw == null || raw.isBlank()) return 0;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getCounselorId() { return counselorId; }
    public void setCounselorId(Long counselorId) { this.counselorId = counselorId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getPackageId() { return packageId; }
    public void setPackageId(Long packageId) { this.packageId = packageId; }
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
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSubStatus() { return subStatus; }
    public void setSubStatus(String subStatus) { this.subStatus = subStatus; }
    public Integer getCommissionRateBp() { return commissionRateBp; }
    public void setCommissionRateBp(Integer commissionRateBp) { this.commissionRateBp = commissionRateBp; }
    public Long getCounselorIncomeCent() { return counselorIncomeCent; }
    public void setCounselorIncomeCent(Long counselorIncomeCent) { this.counselorIncomeCent = counselorIncomeCent; }
    public String getPayChannel() { return payChannel; }
    public void setPayChannel(String payChannel) { this.payChannel = payChannel; }
    public LocalDateTime getPayExpireAt() { return payExpireAt; }
    public void setPayExpireAt(LocalDateTime payExpireAt) { this.payExpireAt = payExpireAt; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public String getCancelReasonCode() { return cancelReasonCode; }
    public void setCancelReasonCode(String cancelReasonCode) { this.cancelReasonCode = cancelReasonCode; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public String getRefundStatus() { return refundStatus; }
    public void setRefundStatus(String refundStatus) { this.refundStatus = refundStatus; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}