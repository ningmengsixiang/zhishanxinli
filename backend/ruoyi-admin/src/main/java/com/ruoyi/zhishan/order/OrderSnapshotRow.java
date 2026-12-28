package com.ruoyi.zhishan.order;

import java.time.LocalDateTime;

/** order_snapshot 表行对象（订单快照，不可变）。 */
public class OrderSnapshotRow {
    private Long id;
    private Long orderId;
    private Long productId;
    private String productName;
    private Long priceCent;
    private Integer durationMin;
    private String modes;
    private String serviceMode;
    private Integer commissionRateBp;
    private String refundRule;
    private String specialRules;
    private String appointmentJson;
    private String sha256;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public Long getPriceCent() { return priceCent; }
    public void setPriceCent(Long priceCent) { this.priceCent = priceCent; }
    public Integer getDurationMin() { return durationMin; }
    public void setDurationMin(Integer durationMin) { this.durationMin = durationMin; }
    public String getModes() { return modes; }
    public void setModes(String modes) { this.modes = modes; }
    public String getServiceMode() { return serviceMode; }
    public void setServiceMode(String serviceMode) { this.serviceMode = serviceMode; }
    public Integer getCommissionRateBp() { return commissionRateBp; }
    public void setCommissionRateBp(Integer commissionRateBp) { this.commissionRateBp = commissionRateBp; }
    public String getRefundRule() { return refundRule; }
    public void setRefundRule(String refundRule) { this.refundRule = refundRule; }
    public String getSpecialRules() { return specialRules; }
    public void setSpecialRules(String specialRules) { this.specialRules = specialRules; }
    public String getAppointmentJson() { return appointmentJson; }
    public void setAppointmentJson(String appointmentJson) { this.appointmentJson = appointmentJson; }
    public String getSha256() { return sha256; }
    public void setSha256(String sha256) { this.sha256 = sha256; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}