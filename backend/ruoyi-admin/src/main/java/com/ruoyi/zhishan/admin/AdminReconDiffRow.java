package com.ruoyi.zhishan.admin;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** reconciliation_diff 表行对象（TK-048；含关联批次展示字段）。 */
public class AdminReconDiffRow {
    public static final String TYPE_MISSING = "MISSING_IN_CHANNEL";
    public static final String TYPE_EXTRA = "EXTRA_IN_CHANNEL";
    public static final String TYPE_MISMATCH = "AMOUNT_MISMATCH";
    public static final String STATUS_OPEN = "OPEN";

    private Long id;
    private Long batchId;
    private String batchNo;
    private String channel;
    private LocalDate bizDate;
    private String refType;
    private String refNo;
    private Long expectedAmountCent;
    private Long actualAmountCent;
    private String diffType;
    private String status;
    private LocalDateTime createdAt;

    public long diffAmountCent() {
        return (expectedAmountCent == null ? 0L : expectedAmountCent) - (actualAmountCent == null ? 0L : actualAmountCent);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBatchId() { return batchId; }
    public void setBatchId(Long batchId) { this.batchId = batchId; }
    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String batchNo) { this.batchNo = batchNo; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public LocalDate getBizDate() { return bizDate; }
    public void setBizDate(LocalDate bizDate) { this.bizDate = bizDate; }
    public String getRefType() { return refType; }
    public void setRefType(String refType) { this.refType = refType; }
    public String getRefNo() { return refNo; }
    public void setRefNo(String refNo) { this.refNo = refNo; }
    public Long getExpectedAmountCent() { return expectedAmountCent; }
    public void setExpectedAmountCent(Long expectedAmountCent) { this.expectedAmountCent = expectedAmountCent; }
    public Long getActualAmountCent() { return actualAmountCent; }
    public void setActualAmountCent(Long actualAmountCent) { this.actualAmountCent = actualAmountCent; }
    public String getDiffType() { return diffType; }
    public void setDiffType(String diffType) { this.diffType = diffType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}