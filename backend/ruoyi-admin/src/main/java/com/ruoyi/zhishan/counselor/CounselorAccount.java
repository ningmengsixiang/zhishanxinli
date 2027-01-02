package com.ruoyi.zhishan.counselor;

import java.util.List;

/** 咨询师账户聚合（counselor 表；S3 起承载工作状态三开关与聊天设置）。 */
public record CounselorAccount(
        long id,
        long userId,
        String name,
        String avatar,
        String gender,
        String bio,
        String city,
        String workStatus,
        String accountStatus,
        boolean switchConsult,
        boolean switchListen,
        boolean switchDispatch,
        boolean presaleEnabled,
        boolean messageNotify,
        String firstReply,
        String offlineReply,
        boolean notifyShowDetail,
        boolean notifyVisitorRemind,
        boolean notifySound,
        boolean notifyVibrate,
        List<String> titleTags,
        List<String> specialties) {

    public static final String ACCOUNT_ACTIVE = "ACTIVE";
    public static final String ACCOUNT_FROZEN = "FROZEN";
    public static final String ACCOUNT_RESTRICTED = "RESTRICTED";
}