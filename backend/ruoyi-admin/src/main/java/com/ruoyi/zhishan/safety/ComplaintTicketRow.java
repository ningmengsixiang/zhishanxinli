package com.ruoyi.zhishan.safety;

import java.time.LocalDateTime;

/** 用户端投诉 / 举报落库参数（复用 V15 complaint_ticket）。 */
public class ComplaintTicketRow {
    private Long id;
    private String ticketNo;
    private Long userId;
    private String sourceType;
    private Long orderId;
    private Long sessionId;
    private String type;
    private String title;
    private String content;
    private String attachments;
    private String status;
    private LocalDateTime slaFirstResponseAt;
    private LocalDateTime slaResolveAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTicketNo() { return ticketNo; }
    public void setTicketNo(String ticketNo) { this.ticketNo = ticketNo; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getAttachments() { return attachments; }
    public void setAttachments(String attachments) { this.attachments = attachments; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getSlaFirstResponseAt() { return slaFirstResponseAt; }
    public void setSlaFirstResponseAt(LocalDateTime slaFirstResponseAt) { this.slaFirstResponseAt = slaFirstResponseAt; }
    public LocalDateTime getSlaResolveAt() { return slaResolveAt; }
    public void setSlaResolveAt(LocalDateTime slaResolveAt) { this.slaResolveAt = slaResolveAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}