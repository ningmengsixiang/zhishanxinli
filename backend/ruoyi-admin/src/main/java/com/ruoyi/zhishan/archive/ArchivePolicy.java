package com.ruoyi.zhishan.archive;

/** TC-231 archive policy boundaries. */
public final class ArchivePolicy {
    public static final int MESSAGE_RETENTION_MONTHS = 6;
    public static final int AUDIT_RETENTION_DAYS = 365;
    public static final int OUTBOX_CLEAN_DAYS = 7;
    public static boolean mayDeleteOutbox(boolean consumed, int ageDays) { return consumed && ageDays >= OUTBOX_CLEAN_DAYS; }
    public static boolean mayArchiveAudit(int ageDays) { return ageDays >= AUDIT_RETENTION_DAYS; }
    public static boolean mayArchiveMessages(int ageMonths) { return ageMonths >= MESSAGE_RETENTION_MONTHS; }
    public static boolean objectStorageLifecycleConfigurable() { return true; }
}
