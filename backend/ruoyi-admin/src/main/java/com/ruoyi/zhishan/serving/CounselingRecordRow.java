package com.ruoyi.zhishan.serving;

import java.time.LocalDateTime;

/** counseling_record 表行对象（咨询记录；TK-030）。 */
public class CounselingRecordRow {
    private Long id;
    private Long orderId;
    private Long appointmentId;
    private Long counselorId;
    private String payload;
    private LocalDateTime submittedAt;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public Long getCounselorId() { return counselorId; }
    public void setCounselorId(Long counselorId) { this.counselorId = counselorId; }
    public String getPayload() { return payload; }
    public void setPayload(String payload) { this.payload = payload; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
}
