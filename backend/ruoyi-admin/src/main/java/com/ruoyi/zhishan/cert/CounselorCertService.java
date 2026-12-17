package com.ruoyi.zhishan.cert;
import java.util.*;
public final class CounselorCertService {
    public enum Status { NONE, PENDING, APPROVED, REJECTED }
    private Status status = Status.NONE;
    private int reviewLogCount;
    private boolean notified, profileShown;
    private String rejectReason;
    private int appSeq;
    private int newRecordLinked = 0;
    public void submit(boolean hasRealName, boolean hasIdUpload, String occupation) {
        if (!hasRealName || !hasIdUpload || occupation==null || occupation.isBlank()) return;
        status = Status.PENDING; appSeq++;
    }
    public boolean canListProduct() { return status == Status.APPROVED; }
    public boolean canReceiveDispatch() { return status == Status.APPROVED; }
    public void approve() { if (status == Status.PENDING) { status = Status.APPROVED; reviewLogCount++; notified = true; profileShown = true; } }
    public boolean reject(String code, String text) { if (status != Status.PENDING || code==null || code.isBlank() || text==null || text.isBlank()) return false; status=Status.REJECTED; rejectReason=text; reviewLogCount++; notified=true; return true; }
    public void resubmit() { if (status == Status.REJECTED) { status = Status.PENDING; newRecordLinked = appSeq; } }
    public boolean duplicateApprove() { if (status == Status.APPROVED) return false; approve(); return true; }
    public Status status() { return status; }
    public int reviewLogCount() { return reviewLogCount; }
    public String rejectReason() { return rejectReason; }
    public boolean isNotified() { return notified; }
    public boolean isProfileShown() { return profileShown; }
    public int linkedRecord() { return newRecordLinked; }
}
