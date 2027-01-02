package com.ruoyi.zhishan.feedback;

import java.time.LocalDateTime;

/** M11-TK056 意见反馈 / 投诉建议工单行（复用 complaint_ticket + V19 联系人字段）。 */
public class FeedbackTicketRow {
    private Long id;
    private String ticketNo;
    private Long userId;
    private String sourceType;
    private String type;
    private String title;
    private String content;
    private String attachments;
    private String contactName;
    private String contactContact;
    private String status;
    private String conclusion;
    private String replyText;
    private LocalDateTime repliedAt;
    private LocalDateTime slaFirstResponseAt;
    private LocalDateTime slaResolveAt;
    private LocalDateTime firstRespondedAt;
    private LocalDateTime resolvedAt;
    private LocalDateTime closedAt;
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
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getAttachments() { return attachments; }
    public void setAttachments(String attachments) { this.attachments = attachments; }
    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }
    public String getContactContact() { return contactContact; }
    public void setContactContact(String contactContact) { this.contactContact = contactContact; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getConclusion() { return conclusion; }
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }
    public String getReplyText() { return replyText; }
    public void setReplyText(String replyText) { this.replyText = replyText; }
    public LocalDateTime getRepliedAt() { return repliedAt; }
    public void setRepliedAt(LocalDateTime repliedAt) { this.repliedAt = repliedAt; }
    public LocalDateTime getSlaFirstResponseAt() { return slaFirstResponseAt; }
    public void setSlaFirstResponseAt(LocalDateTime slaFirstResponseAt) { this.slaFirstResponseAt = slaFirstResponseAt; }
    public LocalDateTime getSlaResolveAt() { return slaResolveAt; }
    public void setSlaResolveAt(LocalDateTime slaResolveAt) { this.slaResolveAt = slaResolveAt; }
    public LocalDateTime getFirstRespondedAt() { return firstRespondedAt; }
    public void setFirstRespondedAt(LocalDateTime firstRespondedAt) { this.firstRespondedAt = firstRespondedAt; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}