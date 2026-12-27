package com.ruoyi.zhishan.presale;

import java.time.LocalDateTime;

/** message 表行对象（TK-015：售前私聊消息；发送 HTTP 接口属 IM 模块 TK-022+）。 */
public class MessageRow {
    public static final String ROLE_USER = "USER";
    public static final String ROLE_COUNSELOR = "COUNSELOR";
    public static final String TYPE_TEXT = "TEXT";

    private Long id;
    private Long sessionId;
    private Integer seq;
    private Long senderId;
    private String senderRole;
    private String type;
    private String content;
    private Long clientMsgId;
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
    public Long getClientMsgId() { return clientMsgId; }
    public void setClientMsgId(Long clientMsgId) { this.clientMsgId = clientMsgId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getRecalledAt() { return recalledAt; }
    public void setRecalledAt(LocalDateTime recalledAt) { this.recalledAt = recalledAt; }
    public String getRiskFlag() { return riskFlag; }
    public void setRiskFlag(String riskFlag) { this.riskFlag = riskFlag; }
}