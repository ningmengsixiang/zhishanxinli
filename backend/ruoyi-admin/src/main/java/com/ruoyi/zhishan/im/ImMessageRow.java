package com.ruoyi.zhishan.im;

import java.time.LocalDateTime;

/** message 表行对象（IM 消息：client_msg_id 为字符串重发幂等键；TEXT 存原文，IMAGE / VOICE / CALL_RECORD 存 JSON）。 */
public class ImMessageRow {
    public static final String ROLE_USER = "USER";
    public static final String ROLE_COUNSELOR = "COUNSELOR";
    public static final String ROLE_SYSTEM = "SYSTEM";

    public static final String TYPE_TEXT = "TEXT";
    public static final String TYPE_IMAGE = "IMAGE";
    public static final String TYPE_VOICE = "VOICE";
    public static final String TYPE_CALL_RECORD = "CALL_RECORD";
    public static final String TYPE_ORDER_CARD = "ORDER_CARD";
    public static final String TYPE_SYSTEM_TIP = "SYSTEM_TIP";

    private Long id;
    private Long sessionId;
    private Integer seq;
    private Long senderId;
    private String senderRole;
    private String type;
    private String content;
    private String clientMsgId;
    private LocalDateTime createdAt;
    private LocalDateTime recalledAt;
    private String riskFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }
    public Integer getSeq() { return seq; }
    public void setSeq(Integer seq) { this.seq = seq; }
    public Long getSenderId() { return senderId; }
    public void setSenderId(Long senderId) { this.senderId = senderId; }
    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String senderRole) { this.senderRole = senderRole; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getClientMsgId() { return clientMsgId; }
    public void setClientMsgId(String clientMsgId) { this.clientMsgId = clientMsgId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getRecalledAt() { return recalledAt; }
    public void setRecalledAt(LocalDateTime recalledAt) { this.recalledAt = recalledAt; }
    public String getRiskFlag() { return riskFlag; }
    public void setRiskFlag(String riskFlag) { this.riskFlag = riskFlag; }
}