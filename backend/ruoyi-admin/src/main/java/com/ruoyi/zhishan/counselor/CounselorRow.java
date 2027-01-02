package com.ruoyi.zhishan.counselor;

import com.ruoyi.zhishan.common.JsonUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** counselor 表行对象（MyBatis 映射用；只映射 S3 使用的列，JSON 列以字符串读写）。 */
public class CounselorRow {
    private Long id;
    private Long userId;
    private String name;
    private String avatar;
    private String gender;
    private String ageRange;
    private String education;
    private String bio;
    private String city;
    private String yearsExp;
    private String auditBadgeYear;
    private String rating;
    private String serviceCount;
    private String tags;
    private String workStatus;
    private String accountStatus;
    private String switchConsult;
    private String switchListen;
    private String switchDispatch;
    private String presaleEnabled;
    private String messageNotify;
    private String firstReply;
    private String offlineReply;
    private String notifyShowDetail;
    private String notifyVisitorRemind;
    private String notifySound;
    private String notifyVibrate;
    private String titleTags;
    private String specialties;

    public CounselorAccount toAccount() {
        return new CounselorAccount(
                id == null ? 0 : id, userId == null ? 0 : userId, name, avatar, gender, bio, city,
                workStatus == null ? "OFFLINE" : workStatus,
                accountStatus == null ? CounselorAccount.ACCOUNT_ACTIVE : accountStatus,
                flag(switchConsult), flag(switchListen), flag(switchDispatch),
                flag(presaleEnabled), messageNotify == null || flag(messageNotify),
                firstReply, offlineReply,
                notifyShowDetail == null || flag(notifyShowDetail),
                notifyVisitorRemind == null || flag(notifyVisitorRemind),
                notifySound == null || flag(notifySound),
                notifyVibrate == null || flag(notifyVibrate),
                strings(titleTags), strings(specialties));
    }

    private static boolean flag(String value) {
        return "true".equalsIgnoreCase(value) || "1".equals(value) || "ON".equalsIgnoreCase(value);
    }

    private static List<String> strings(String json) {
        List<String> out = new ArrayList<>();
        for (Object o : JsonUtil.toList(json)) if (o != null) out.add(String.valueOf(o));
        return out;
    }

    public static String bool(boolean value) { return value ? "true" : "false"; }

    public static String json(List<String> values) { return JsonUtil.toJson(values == null ? List.of() : values); }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getAgeRange() { return ageRange; }
    public void setAgeRange(String ageRange) { this.ageRange = ageRange; }
    public String getEducation() { return education; }
    public void setEducation(String education) { this.education = education; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getYearsExp() { return yearsExp; }
    public void setYearsExp(String yearsExp) { this.yearsExp = yearsExp; }
    public String getAuditBadgeYear() { return auditBadgeYear; }
    public void setAuditBadgeYear(String auditBadgeYear) { this.auditBadgeYear = auditBadgeYear; }
    public String getRating() { return rating; }
    public void setRating(String rating) { this.rating = rating; }
    public String getServiceCount() { return serviceCount; }
    public void setServiceCount(String serviceCount) { this.serviceCount = serviceCount; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
    public String getWorkStatus() { return workStatus; }
    public void setWorkStatus(String workStatus) { this.workStatus = workStatus; }
    public String getAccountStatus() { return accountStatus; }
    public void setAccountStatus(String accountStatus) { this.accountStatus = accountStatus; }
    public String getSwitchConsult() { return switchConsult; }
    public void setSwitchConsult(String switchConsult) { this.switchConsult = switchConsult; }
    public String getSwitchListen() { return switchListen; }
    public void setSwitchListen(String switchListen) { this.switchListen = switchListen; }
    public String getSwitchDispatch() { return switchDispatch; }
    public void setSwitchDispatch(String switchDispatch) { this.switchDispatch = switchDispatch; }
    public String getPresaleEnabled() { return presaleEnabled; }
    public void setPresaleEnabled(String presaleEnabled) { this.presaleEnabled = presaleEnabled; }
    public String getMessageNotify() { return messageNotify; }
    public void setMessageNotify(String messageNotify) { this.messageNotify = messageNotify; }
    public String getFirstReply() { return firstReply; }
    public void setFirstReply(String firstReply) { this.firstReply = firstReply; }
    public String getOfflineReply() { return offlineReply; }
    public void setOfflineReply(String offlineReply) { this.offlineReply = offlineReply; }
    public String getNotifyShowDetail() { return notifyShowDetail; }
    public void setNotifyShowDetail(String notifyShowDetail) { this.notifyShowDetail = notifyShowDetail; }
    public String getNotifyVisitorRemind() { return notifyVisitorRemind; }
    public void setNotifyVisitorRemind(String notifyVisitorRemind) { this.notifyVisitorRemind = notifyVisitorRemind; }
    public String getNotifySound() { return notifySound; }
    public void setNotifySound(String notifySound) { this.notifySound = notifySound; }
    public String getNotifyVibrate() { return notifyVibrate; }
    public void setNotifyVibrate(String notifyVibrate) { this.notifyVibrate = notifyVibrate; }
    public String getTitleTags() { return titleTags; }
    public void setTitleTags(String titleTags) { this.titleTags = titleTags; }
    public String getSpecialties() { return specialties; }
    public void setSpecialties(String specialties) { this.specialties = specialties; }

    public static CounselorRow newForUser(long userId) {
        CounselorRow row = new CounselorRow();
        row.userId = userId;
        row.workStatus = "OFFLINE";
        row.accountStatus = CounselorAccount.ACCOUNT_ACTIVE;
        row.switchConsult = "false";
        row.switchListen = "false";
        row.switchDispatch = "false";
        row.presaleEnabled = "false";
        row.messageNotify = "true";
        row.notifyShowDetail = "true";
        row.notifyVisitorRemind = "true";
        row.notifySound = "true";
        row.notifyVibrate = "true";
        return row;
    }

    public static boolean flagValue(Object raw) {
        return Boolean.TRUE.equals(raw) || "true".equalsIgnoreCase(String.valueOf(raw));
    }

    public static Map<String, Object> emptyMap() { return Map.of(); }
}