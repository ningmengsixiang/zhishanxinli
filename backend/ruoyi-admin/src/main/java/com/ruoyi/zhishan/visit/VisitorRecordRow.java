package com.ruoyi.zhishan.visit;

import java.time.LocalDateTime;

/** 来访主页咨询记录摘要行。 */
public class VisitorRecordRow {
    private long recordId;
    private long orderId;
    private LocalDateTime submittedAt;

    public long getRecordId() { return recordId; }
    public void setRecordId(long recordId) { this.recordId = recordId; }
    public long getOrderId() { return orderId; }
    public void setOrderId(long orderId) { this.orderId = orderId; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
}
