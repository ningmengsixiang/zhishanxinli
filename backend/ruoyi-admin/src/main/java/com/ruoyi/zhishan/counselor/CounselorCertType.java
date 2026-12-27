package com.ruoyi.zhishan.counselor;

import com.ruoyi.zhishan.common.enums.ReviewTargetType;

/**
 * 咨询师认证类型（PRD 5.1「六类认证」= 实名认证 + 5 类职业认证；TK-008）。
 * 取值同时作为 counselor_cert.type 与 API-COUNSELOR-12 入参 type。
 */
public enum CounselorCertType {
    REAL_NAME("实名认证", ReviewTargetType.REAL_NAME_CERT),
    PUBLIC_WELFARE("公益解答师认证", ReviewTargetType.PROFESSIONAL_CERT),
    LISTENER("倾听师认证", ReviewTargetType.PROFESSIONAL_CERT),
    COUNSELOR("心理咨询师认证", ReviewTargetType.PROFESSIONAL_CERT),
    SUPERVISOR("督导师认证", ReviewTargetType.PROFESSIONAL_CERT),
    PSYCHIATRIST("精神科医师认证", ReviewTargetType.PROFESSIONAL_CERT);

    private final String label;
    private final ReviewTargetType reviewTarget;

    CounselorCertType(String label, ReviewTargetType reviewTarget) {
        this.label = label;
        this.reviewTarget = reviewTarget;
    }

    public String label() { return label; }
    public ReviewTargetType reviewTarget() { return reviewTarget; }
    public boolean professional() { return this != REAL_NAME; }

    public static CounselorCertType parse(String raw) {
        if (raw == null) return null;
        try {
            return valueOf(raw.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** 5 类职业认证。 */
    public static CounselorCertType[] professionalTypes() {
        return new CounselorCertType[]{PUBLIC_WELFARE, LISTENER, COUNSELOR, SUPERVISOR, PSYCHIATRIST};
    }
}