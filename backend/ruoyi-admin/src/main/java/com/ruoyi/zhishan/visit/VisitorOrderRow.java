package com.ruoyi.zhishan.visit;

import java.time.LocalDateTime;

/** 来访主页订单历史行（仅当前咨询师与该来访者的有服务关系订单）。 */
public class VisitorOrderRow {
    private long orderId;
    private String orderNo;
    private String type;
    private String serviceMode;
    private String status;
    private String refundStatus;
    private long paidAmountCent;
    private LocalDateTime createdAt;
    private LocalDateTime paidAt;
    private LocalDateTime completedAt;
    private LocalDateTime updatedAt;
    private Integer evaluationRating;

    public long getOrderId() { return orderId; }
    public void setOrderId(long orderId) { this.orderId = orderId; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getServiceMode() { return serviceMode; }
    public void setServiceMode(String serviceMode) { this.serviceMode = serviceMode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRefundStatus() { return refundStatus; }
    public void setRefundStatus(String refundStatus) { this.refundStatus = refundStatus; }
    public long getPaidAmountCent() { return paidAmountCent; }
    public void setPaidAmountCent(long paidAmountCent) { this.paidAmountCent = paidAmountCent; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Integer getEvaluationRating() { return evaluationRating; }
    public void setEvaluationRating(Integer evaluationRating) { this.evaluationRating = evaluationRating; }
}
