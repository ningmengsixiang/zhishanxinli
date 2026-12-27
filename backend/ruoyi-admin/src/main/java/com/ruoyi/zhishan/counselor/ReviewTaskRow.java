package com.ruoyi.zhishan.counselor;

import java.time.Instant;

/** review_task 表行对象（V1 表；S3 认证提交生成审核任务，审核动作关闭任务）。 */
public class ReviewTaskRow {
    private Long id;
    private String taskNo;
    private String bizType;
    private Long bizId;
    private Long submitterId;
    private String status;
    private Long assigneeAdminId;
    private String reasonCode;
    private String reasonText;
    private String snapshot;
    private Instant reviewedAt;
    private Integer version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTaskNo() { return taskNo; }
    public void setTaskNo(String taskNo) { this.taskNo = taskNo; }
    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }
    public Long getBizId() { return bizId; }
    public void setBizId(Long bizId) { this.bizId = bizId; }
    public Long getSubmitterId() { return submitterId; }
    public void setSubmitterId(Long submitterId) { this.submitterId = submitterId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getAssigneeAdminId() { return assigneeAdminId; }
    public void setAssigneeAdminId(Long assigneeAdminId) { this.assigneeAdminId = assigneeAdminId; }
    public String getReasonCode() { return reasonCode; }
    public void setReasonCode(String reasonCode) { this.reasonCode = reasonCode; }
    public String getReasonText() { return reasonText; }
    public void setReasonText(String reasonText) { this.reasonText = reasonText; }
    public String getSnapshot() { return snapshot; }
    public void setSnapshot(String snapshot) { this.snapshot = snapshot; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}