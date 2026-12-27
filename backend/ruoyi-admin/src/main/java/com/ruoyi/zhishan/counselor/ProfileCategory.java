package com.ruoyi.zhishan.counselor;

/**
 * 咨询师专业信息 / 执业档案分类（TK-009；PRD 5.9 / 5.10；API-COUNSELOR-13 category 取值）。
 * audited=true：条目需平台审核（PENDING → APPROVED / REJECTED）；
 * single=true：每咨询师仅一条（再次保存覆盖）；module=true：计入专业信息完成度（10 个模块）。
 */
public enum ProfileCategory {
    QUALIFICATION("资质证书", true, false, true),
    SPECIALTY("擅长领域", false, true, true),
    EDUCATION("教育背景", true, false, true),
    HONOR("荣誉", true, false, true),
    TRAINING("培训经历", true, false, true),
    CONSULTING_EXPERIENCE("咨询经历", true, false, true),
    SUPERVISION("督导经历", true, false, true),
    WORK_EXPERIENCE("工作经历", true, false, true),
    PERSONAL_EXPERIENCE("个人体验", true, false, true),
    PATENT("专利著作经历", true, false, true),
    PRACTICE_INTRO("执业档案-介绍寄语与场地", false, true, false),
    PRACTICE_BASIC("执业档案-基本信息", true, true, false),
    PRACTICE_TITLES("执业档案-个人头衔", true, true, false);

    private final String label;
    private final boolean audited;
    private final boolean single;
    private final boolean module;

    ProfileCategory(String label, boolean audited, boolean single, boolean module) {
        this.label = label;
        this.audited = audited;
        this.single = single;
        this.module = module;
    }

    public String label() { return label; }
    public boolean audited() { return audited; }
    public boolean single() { return single; }
    public boolean module() { return module; }
    public boolean practiceArchive() { return name().startsWith("PRACTICE_"); }

    public static ProfileCategory parse(String raw) {
        if (raw == null) return null;
        try {
            return valueOf(raw.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}