package com.ruoyi.zhishan.serving;

import java.time.LocalDateTime;

/** call_record 表行对象（RTC 通话记录；TK-026 / TK-027）。 */
public class CallRecordRow {
    public static final String TYPE_VOICE = "VOICE";
    public static final String TYPE_VIDEO = "VIDEO";
    public static final String STATUS_RINGING = "RINGING";
    public static final String STATUS_ACCEPTED = "ACCEPTED";

    private Long id;
    private Long sessionId;
    private Long orderId;
    private Long initiatorId;
    private String callType;
    private String status;
    private LocalDateTime startedAt;
    private LocalDateTime answeredAt;
    private LocalDateTime endedAt;
    private String durationSec;
    private String billableSec;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getInitiatorId() { return initiatorId; }
    public void setInitiatorId(Long initiatorId) { this.initiatorId = initiatorId; }
    public String getCallType() { return callType; }
    public void setCallType(String callType) { this.callType = callType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public LocalDateTime getAnsweredAt() { return answeredAt; }
    public void setAnsweredAt(LocalDateTime answeredAt) { this.answeredAt = answeredAt; }
    public LocalDateTime getEndedAt() { return endedAt; }
    public void setEndedAt(LocalDateTime endedAt) { this.endedAt = endedAt; }
    public String getDurationSec() { return durationSec; }
    public void setDurationSec(String durationSec) { this.durationSec = durationSec; }
    public String getBillableSec() { return billableSec; }
    public void setBillableSec(String billableSec) { this.billableSec = billableSec; }
}
