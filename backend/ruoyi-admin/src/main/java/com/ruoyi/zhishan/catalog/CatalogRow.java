package com.ruoyi.zhishan.catalog;

import com.ruoyi.zhishan.common.JsonUtil;
import java.util.ArrayList;
import java.util.List;

/** 用户侧咨询师列表/详情公共行对象（counselor 表 + 认证可见性，TK-011 / TK-012）。 */
public class CatalogRow {
    private Long id;
    private Long userId;
    private String name;
    private String avatar;
    private String bio;
    private String city;
    private String district;
    private String yearsExp;
    private String auditBadgeYear;
    private String rating;
    private String serviceCount;
    private String workStatus;
    private String presaleEnabled;
    private String titleTags;
    private String specialties;
    private String tags;

    public List<String> titleTagList() { return strList(titleTags); }
    public List<String> specialtyList() { return strList(specialties); }
    public List<String> tagList() { return strList(tags); }

    public static List<String> strList(String json) {
        List<String> out = new ArrayList<>();
        for (Object o : JsonUtil.toList(json)) if (o != null) out.add(String.valueOf(o));
        return out;
    }

    public boolean presaleOn() {
        return "true".equalsIgnoreCase(presaleEnabled) || "1".equals(presaleEnabled) || "ON".equalsIgnoreCase(presaleEnabled);
    }

    public Double ratingValue() {
        if (rating == null || rating.isBlank()) return null;
        try {
            return Double.parseDouble(rating.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public Integer serviceCountValue() {
        if (serviceCount == null || serviceCount.isBlank()) return null;
        try {
            return Integer.parseInt(serviceCount.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getYearsExp() { return yearsExp; }
    public void setYearsExp(String yearsExp) { this.yearsExp = yearsExp; }
    public String getAuditBadgeYear() { return auditBadgeYear; }
    public void setAuditBadgeYear(String auditBadgeYear) { this.auditBadgeYear = auditBadgeYear; }
    public String getRating() { return rating; }
    public void setRating(String rating) { this.rating = rating; }
    public String getServiceCount() { return serviceCount; }
    public void setServiceCount(String serviceCount) { this.serviceCount = serviceCount; }
    public String getWorkStatus() { return workStatus; }
    public void setWorkStatus(String workStatus) { this.workStatus = workStatus; }
    public String getPresaleEnabled() { return presaleEnabled; }
    public void setPresaleEnabled(String presaleEnabled) { this.presaleEnabled = presaleEnabled; }
    public String getTitleTags() { return titleTags; }
    public void setTitleTags(String titleTags) { this.titleTags = titleTags; }
    public String getSpecialties() { return specialties; }
    public void setSpecialties(String specialties) { this.specialties = specialties; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
}