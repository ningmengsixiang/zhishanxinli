package com.ruoyi.zhishan.visit;

import java.time.LocalDateTime;

/** 来访主页评价摘要行（当前咨询师收到的该来访者评价）。 */
public class VisitorEvaluationRow {
    private long evaluationId;
    private long orderId;
    private int rating;
    private String tags;
    private String content;
    private int anonymousFlag;
    private LocalDateTime createdAt;

    public long getEvaluationId() { return evaluationId; }
    public void setEvaluationId(long evaluationId) { this.evaluationId = evaluationId; }
    public long getOrderId() { return orderId; }
    public void setOrderId(long orderId) { this.orderId = orderId; }
    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public int getAnonymousFlag() { return anonymousFlag; }
    public void setAnonymousFlag(int anonymousFlag) { this.anonymousFlag = anonymousFlag; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
