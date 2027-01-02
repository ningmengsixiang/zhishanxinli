package com.ruoyi.zhishan.listen;

import java.time.LocalDateTime;

/** dispatch_record 表行对象（TK-033 / TK-034；SDD §3.2 / §4.2）。status ∈ DispatchStatus。 */
public class DispatchRecordRow {
    public static final String STATUS_WAITING = "WAITING";
    public static final String STATUS_ACCEPTED = "ACCEPTED";
    public static final String STATUS_FAILED_TIMEOUT = "FAILED_TIMEOUT";
    public static final String STATUS_CANCELED = "CANCELED";

    private Long id;
    private Long orderId;
    private Long counselorId;
    private String status;
    private LocalDateTime timeoutAt;
    private LocalDateTime acceptedAt;
    private String failReason;
    private LocalDateTime createdAt;

    public static String statusLabel(String status) {
        if (status == null) return null;
        return switch (status) {
            case STATUS_WAITING -> "等待接单";
            case STATUS_ACCEPTED -> "接单成功";
            case STATUS_FAILED_TIMEOUT -> "接单失败：超时接单";
            case STATUS_CANCELED -> "已取消";
            default -> status;
        };
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getCounselorId() { return counselorId; }
    public void setCounselorId(Long counselorId) { this.counselorId = counselorId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getTimeoutAt() { return timeoutAt; }
    public void setTimeoutAt(LocalDateTime timeoutAt) { this.timeoutAt = timeoutAt; }
    public LocalDateTime getAcceptedAt() { return acceptedAt; }
    public void setAcceptedAt(LocalDateTime acceptedAt) { this.acceptedAt = acceptedAt; }
    public String getFailReason() { return failReason; }
    public void setFailReason(String failReason) { this.failReason = failReason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}