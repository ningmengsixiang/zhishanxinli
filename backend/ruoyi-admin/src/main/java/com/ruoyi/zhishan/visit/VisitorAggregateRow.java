package com.ruoyi.zhishan.visit;

import java.time.LocalDateTime;

/** 来访管理聚合行：按当前咨询师（counselor_id）与来访用户（user_id）聚合有服务关系的订单。 */
public class VisitorAggregateRow {
    private long visitorId;
    private String nickname;
    private String avatar;
    private String gender;
    private String city;
    private String ageRange;
    private long totalOrders;
    private long consultOrders;
    private long listeningOrders;
    private long completedOrders;
    private long servingOrders;
    private long pendingOrders;
    private long pendingEvaluateOrders;
    private long canceledOrders;
    private long refundedOrders;
    private long totalPaidCent;
    private LocalDateTime lastServiceAt;
    private LocalDateTime lastOrderAt;

    public long getVisitorId() { return visitorId; }
    public void setVisitorId(long visitorId) { this.visitorId = visitorId; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getAgeRange() { return ageRange; }
    public void setAgeRange(String ageRange) { this.ageRange = ageRange; }
    public long getTotalOrders() { return totalOrders; }
    public void setTotalOrders(long totalOrders) { this.totalOrders = totalOrders; }
    public long getConsultOrders() { return consultOrders; }
    public void setConsultOrders(long consultOrders) { this.consultOrders = consultOrders; }
    public long getListeningOrders() { return listeningOrders; }
    public void setListeningOrders(long listeningOrders) { this.listeningOrders = listeningOrders; }
    public long getCompletedOrders() { return completedOrders; }
    public void setCompletedOrders(long completedOrders) { this.completedOrders = completedOrders; }
    public long getServingOrders() { return servingOrders; }
    public void setServingOrders(long servingOrders) { this.servingOrders = servingOrders; }
    public long getPendingOrders() { return pendingOrders; }
    public void setPendingOrders(long pendingOrders) { this.pendingOrders = pendingOrders; }
    public long getPendingEvaluateOrders() { return pendingEvaluateOrders; }
    public void setPendingEvaluateOrders(long pendingEvaluateOrders) { this.pendingEvaluateOrders = pendingEvaluateOrders; }
    public long getCanceledOrders() { return canceledOrders; }
    public void setCanceledOrders(long canceledOrders) { this.canceledOrders = canceledOrders; }
    public long getRefundedOrders() { return refundedOrders; }
    public void setRefundedOrders(long refundedOrders) { this.refundedOrders = refundedOrders; }
    public long getTotalPaidCent() { return totalPaidCent; }
    public void setTotalPaidCent(long totalPaidCent) { this.totalPaidCent = totalPaidCent; }
    public LocalDateTime getLastServiceAt() { return lastServiceAt; }
    public void setLastServiceAt(LocalDateTime lastServiceAt) { this.lastServiceAt = lastServiceAt; }
    public LocalDateTime getLastOrderAt() { return lastOrderAt; }
    public void setLastOrderAt(LocalDateTime lastOrderAt) { this.lastOrderAt = lastOrderAt; }
}
