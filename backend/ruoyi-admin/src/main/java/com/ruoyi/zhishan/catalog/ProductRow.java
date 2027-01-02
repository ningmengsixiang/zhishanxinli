package com.ruoyi.zhishan.catalog;

import com.ruoyi.zhishan.common.JsonUtil;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** counselor_product 表行对象（S4：咨询商品；modes / duration_options 为 JSON 字符串）。 */
public class ProductRow {
    public static final String DRAFT = "DRAFT";
    public static final String PENDING_REVIEW = "PENDING_REVIEW";
    public static final String ON_SALE = "ON_SALE";
    public static final String OFF_SHELF = "OFF_SHELF";
    public static final String REJECTED = "REJECTED";

    private Long id;
    private Long counselorId;
    private String category;
    private String title;
    private String topicTags;
    private String description;
    private Integer minDurationMin;
    private String modes;
    private String durationOptions;
    private String status;
    private String auditStatus;
    private String rejectReason;
    private String forceOffReason;
    private Integer sortOrder;
    private java.time.LocalDateTime updatedAt;
    private java.time.LocalDateTime createdAt;

    /** 解析 modes JSON：[{mode:"VIDEO", priceCent:30000}, ...]。 */
    public List<Map<String, Object>> modeList() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : JsonUtil.toList(modes)) {
            Map<String, Object> item = new LinkedHashMap<>();
            if (o instanceof Map<?, ?> m) {
                for (Map.Entry<?, ?> e : m.entrySet()) {
                    item.put(String.valueOf(e.getKey()), e.getValue());
                }
                item.putIfAbsent("mode", "TEXT");
                item.put("priceCent", toInt(m.get("priceCent")));
            }
            out.add(item);
        }
        return out;
    }

    public List<Integer> durationList() {
        List<Integer> out = new ArrayList<>();
        for (Object o : JsonUtil.toList(durationOptions)) {
            Integer v = toInt(o);
            if (v != null) out.add(v);
        }
        return out;
    }

    public Integer minPriceCent() {
        Integer min = null;
        for (Map<String, Object> m : modeList()) {
            Integer p = toInt(m.get("priceCent"));
            if (p != null && (min == null || p < min)) min = p;
        }
        return min;
    }

    public static Integer toInt(Object raw) {
        if (raw == null) return null;
        if (raw instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCounselorId() { return counselorId; }
    public void setCounselorId(Long counselorId) { this.counselorId = counselorId; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getTopicTags() { return topicTags; }
    public void setTopicTags(String topicTags) { this.topicTags = topicTags; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getMinDurationMin() { return minDurationMin; }
    public void setMinDurationMin(Integer minDurationMin) { this.minDurationMin = minDurationMin; }
    public String getModes() { return modes; }
    public void setModes(String modes) { this.modes = modes; }
    public String getDurationOptions() { return durationOptions; }
    public void setDurationOptions(String durationOptions) { this.durationOptions = durationOptions; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAuditStatus() { return auditStatus; }
    public void setAuditStatus(String auditStatus) { this.auditStatus = auditStatus; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
    public String getForceOffReason() { return forceOffReason; }
    public void setForceOffReason(String forceOffReason) { this.forceOffReason = forceOffReason; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public java.time.LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(java.time.LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public java.time.LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(java.time.LocalDateTime createdAt) { this.createdAt = createdAt; }
}