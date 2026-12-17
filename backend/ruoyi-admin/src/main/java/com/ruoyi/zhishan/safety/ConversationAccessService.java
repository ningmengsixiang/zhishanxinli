package com.ruoyi.zhishan.safety;
import java.util.*;
public final class ConversationAccessService {
    private String status = "NONE";
    private boolean expired, watermark;
    private final List<String> accessLog = new ArrayList<>();
    public void submitRequest() { status = "REQUESTED"; }
    public void approve() { if ("REQUESTED".equals(status)) status = "APPROVED"; watermark = true; }
    public void expire() { if ("APPROVED".equals(status)) { status = "EXPIRED"; expired = true; } }
    public Map<String,Object> view() {
        if (!"APPROVED".equals(status) || expired) return Map.of("allowed", false);
        accessLog.add("VIEW"); return Map.of("allowed", true, "readOnly", true, "watermark", watermark);
    }
    public int accessLogCount() { return accessLog.size(); }
    public String status() { return status; }
}
