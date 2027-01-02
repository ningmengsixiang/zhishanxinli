package com.ruoyi.zhishan.counselor;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.enums.WorkStatus;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import java.util.List;
import java.util.Objects;

/**
 * 咨询师账户服务（TK-008 / TK-010）：
 * - 咨询师与用户共用账号（API-AUTH-02 登录，token role=USER）；首次调用 /counselor/** 时按 userId 建立 counselor 档案（懒建档）。
 * - 工作状态（ONLINE / BUSY / OFFLINE）与咨询 / 倾听 / 派单三开关（API-COUNSELOR-07）。
 * - 聊天设置：是否接收售前私聊 presaleEnabled、新消息提醒 messageNotify（API-COUNSELOR-08）。
 */
public final class CounselorAccountService {
    private final CounselorMapper counselors;

    public CounselorAccountService(CounselorMapper counselors) {
        this.counselors = Objects.requireNonNull(counselors);
    }

    /** 当前登录用户的咨询师档案；不存在则建立默认档案（OFFLINE、三开关关闭、messageNotify 开启）。 */
    public CounselorAccount ensureForUser(long userId) {
        CounselorRow existing = counselors.findByUserId(userId);
        if (existing != null) return requireUsable(existing.toAccount());
        CounselorRow row = CounselorRow.newForUser(userId);
        counselors.insert(row);
        return requireUsable(counselors.findByUserId(userId).toAccount());
    }

    public CounselorAccount byId(long counselorId) {
        CounselorRow row = counselors.findById(counselorId);
        if (row == null) throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权执行该操作");
        return requireUsable(row.toAccount());
    }

    private CounselorAccount requireUsable(CounselorAccount account) {
        if (CounselorAccount.ACCOUNT_FROZEN.equals(account.accountStatus())) {
            throw new ApiException(ErrorCode.AUTH_ACCOUNT_FROZEN, "账号已被限制，请联系客服");
        }
        return account;
    }

    /**
     * API-COUNSELOR-07：更新工作状态与三开关（至少一项）。
     * workStatus ∈ WorkStatus；switchConsult / switchListen / switchDispatch 为布尔开关。
     */
    public CounselorAccount updateWorkStatus(long counselorId, String workStatus,
                                             Boolean switchConsult, Boolean switchListen, Boolean switchDispatch) {
        if (workStatus == null && switchConsult == null && switchListen == null && switchDispatch == null) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "缺少可更新字段（workStatus、switchConsult、switchListen、switchDispatch）");
        }
        if (workStatus != null) {
            try {
                WorkStatus.valueOf(workStatus.trim());
            } catch (IllegalArgumentException e) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "工作状态取值不合法（ONLINE / BUSY / OFFLINE）");
            }
        }
        CounselorAccount current = byId(counselorId);
        String nextWork = workStatus == null ? current.workStatus() : workStatus.trim();
        boolean nextConsult = switchConsult == null ? current.switchConsult() : switchConsult;
        boolean nextListen = switchListen == null ? current.switchListen() : switchListen;
        boolean nextDispatch = switchDispatch == null ? current.switchDispatch() : switchDispatch;
        counselors.updateWorkStatus(counselorId, nextWork, CounselorRow.bool(nextConsult),
                CounselorRow.bool(nextListen), CounselorRow.bool(nextDispatch));
        return byId(counselorId);
    }

    /** API-COUNSELOR-08：聊天设置（preSale 开关 + 新消息提醒开关，至少一项）。 */
    public CounselorAccount updateChatSettings(long counselorId, Boolean presaleEnabled, Boolean messageNotify) {
        return updateChatSettings(counselorId, presaleEnabled, messageNotify, null, null, null, null, null, null);
    }

    /**
     * 聊天设置扩展（DCF-044）：首次私聊回复 / 离线自动回复（≤500 字，可清空）+ 消息提醒四项细项。
     * 任意一项非空即可更新；未传字段保持原值。
     */
    public CounselorAccount updateChatSettings(long counselorId, Boolean presaleEnabled, Boolean messageNotify,
                                               String firstReply, String offlineReply,
                                               Boolean notifyShowDetail, Boolean notifyVisitorRemind,
                                               Boolean notifySound, Boolean notifyVibrate) {
        boolean hasReply = firstReply != null || offlineReply != null;
        if (presaleEnabled == null && messageNotify == null && !hasReply
                && notifyShowDetail == null && notifyVisitorRemind == null
                && notifySound == null && notifyVibrate == null) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "缺少可更新字段（presaleEnabled、messageNotify、firstReply、offlineReply 等）");
        }
        CounselorAccount current = byId(counselorId);
        boolean nextPresale = presaleEnabled == null ? current.presaleEnabled() : presaleEnabled;
        boolean nextNotify = messageNotify == null ? current.messageNotify() : messageNotify;
        String nextFirst = firstReply == null ? current.firstReply() : normalizeReply(firstReply, "首次私聊回复");
        String nextOffline = offlineReply == null ? current.offlineReply() : normalizeReply(offlineReply, "离线自动回复");
        boolean nextShowDetail = notifyShowDetail == null ? current.notifyShowDetail() : notifyShowDetail;
        boolean nextVisitorRemind = notifyVisitorRemind == null ? current.notifyVisitorRemind() : notifyVisitorRemind;
        boolean nextSound = notifySound == null ? current.notifySound() : notifySound;
        boolean nextVibrate = notifyVibrate == null ? current.notifyVibrate() : notifyVibrate;
        counselors.updateChatSettings(counselorId, CounselorRow.bool(nextPresale), CounselorRow.bool(nextNotify),
                nextFirst, nextOffline, CounselorRow.bool(nextShowDetail), CounselorRow.bool(nextVisitorRemind),
                CounselorRow.bool(nextSound), CounselorRow.bool(nextVibrate));
        return byId(counselorId);
    }

    private static String normalizeReply(String raw, String label) {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) return null;
        if (text.length() > 500) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "不能超过 500 字");
        return text;
    }

    /** 通知模块查询：关闭新消息提醒后不再推送（TC-096）。 */
    public boolean isMessageNotifyEnabled(long counselorId) {
        return byId(counselorId).messageNotify();
    }

    /** 专业信息 / 执业档案回写基础资料。 */
    public void updateBasics(long counselorId, String name, String avatar, String bio) {
        counselors.updateBasics(counselorId, name, avatar, bio);
    }

    public void updateProfileBasics(long counselorId, String name, String gender, String ageRange, String education,
                                    String city, String yearsExp) {
        counselors.updateProfileBasics(counselorId, name, gender, ageRange, education, city, yearsExp);
    }

    public void updateTitleTags(long counselorId, List<String> titles) {
        counselors.updateTitleTags(counselorId, CounselorRow.json(titles));
    }

    public void updateSpecialties(long counselorId, List<String> specialties) {
        counselors.updateSpecialties(counselorId, CounselorRow.json(specialties));
    }
}