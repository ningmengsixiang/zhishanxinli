package com.ruoyi.zhishan.im;

import java.time.LocalDateTime;

/** conversation 表行对象（IM：含计时字段 base_duration_sec / extra_duration_sec；售前私聊 PRESALE / 订单会话 ORDER）。 */
public class ImConversationRow {
    public static final String TYPE_PRESALE = "PRESALE";
    public static final String TYPE_ORDER = "ORDER";
    public static final String STATUS_OPEN = "OPEN";
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_SERVING = "SERVING";
    public static final String STATUS_ENDED = "ENDED";

    private Long id;
    private String type;
    private Long orderId;
    private Long userId;
    private Long counselorId;
    private String status;
    private Boolean readOnly;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
    private String endReason;
    private String baseDurationSec;
    private String extraDurationSec;
    private Boolean remainingNotified;
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getCounselorId() { return counselorId; }
    public void setCounselorId(Long counselorId) { this.counselorId = counselorId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Boolean getReadOnly() { return readOnly; }
    public void setReadOnly(Boolean readOnly) { this.readOnly = readOnly; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public LocalDateTime getEndedAt() { return endedAt; }
    public void setEndedAt(LocalDateTime endedAt) { this.endedAt = endedAt; }
    public String getEndReason() { return endReason; }
    public void setEndReason(String endReason) { this.endReason = endReason; }
    public String getBaseDurationSec() { return baseDurationSec; }
    public void setBaseDurationSec(String baseDurationSec) { this.baseDurationSec = baseDurationSec; }
    public String getExtraDurationSec() { return extraDurationSec; }
    public void setExtraDurationSec(String extraDurationSec) { this.extraDurationSec = extraDurationSec; }
    public Boolean getRemainingNotified() { return remainingNotified; }
    public void setRemainingNotified(Boolean remainingNotified) { this.remainingNotified = remainingNotified; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}