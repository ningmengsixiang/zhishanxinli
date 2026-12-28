package com.ruoyi.zhishan.admin;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** reconciliation_batch 表行对象（TK-048）：按渠道 + 业务日 + 周期类型唯一；status ∈ MATCHED / DIFF。 */
public class AdminReconBatchRow {
    public static final String STATUS_MATCHED = "MATCHED";
    public static final String STATUS_DIFF = "DIFF";

    private Long id;
    private String batchNo;
    private String channel;
    private LocalDate bizDate;
    private String periodType;
    private Integer totalCount;
    private Long totalAmountCent;
    private Long localAmountCent;
    private Long channelAmountCent;
    private Integer diffCount;
    private String status;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String batchNo) { this.batchNo = batchNo; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public LocalDate getBizDate() { return bizDate; }
    public void setBizDate(LocalDate bizDate) { this.bizDate = bizDate; }
    public String getPeriodType() { return periodType; }
    public void setPeriodType(String periodType) { this.periodType = periodType; }
    public Integer getTotalCount() { return totalCount; }
    public void setTotalCount(Integer totalCount) { this.totalCount = totalCount; }
    public Long getTotalAmountCent() { return totalAmountCent; }
    public void setTotalAmountCent(Long totalAmountCent) { this.totalAmountCent = totalAmountCent; }
    public Long getLocalAmountCent() { return localAmountCent; }
    public void setLocalAmountCent(Long localAmountCent) { this.localAmountCent = localAmountCent; }
    public Long getChannelAmountCent() { return channelAmountCent; }
    public void setChannelAmountCent(Long channelAmountCent) { this.channelAmountCent = channelAmountCent; }
    public Integer getDiffCount() { return diffCount; }
    public void setDiffCount(Integer diffCount) { this.diffCount = diffCount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}