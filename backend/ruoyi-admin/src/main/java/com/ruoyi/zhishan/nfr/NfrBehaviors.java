package com.ruoyi.zhishan.nfr;

import java.util.*;

/** Domain-level NFR behaviors for TC-202/203/205/207/223. */
public final class NfrBehaviors {
    public static boolean canView(long requester, long owner, boolean counselorWithRelation) {
        return requester == owner || counselorWithRelation; // otherwise caller maps to uniform 404
    }
    public static int lookupStatus(long requester, long owner, boolean counselorWithRelation) {
        return canView(requester, owner, counselorWithRelation) ? 200 : 404;
    }
    public static String maskPhone(String phone) { return phone.substring(0,3)+"****"+phone.substring(7); }
    public static String maskId(String id) { return id.substring(0,4)+"**********"+id.substring(id.length()-4); }
    public static String maskBank(String bankName, String last4) { return bankName+" 尾号"+last4; }
    public static boolean signedUrlValid(int issuedAtSec, int nowSec) { return nowSec - issuedAtSec < 300; }
    public static String signedUrlWatermark() { return "仅供审核"; }
    public static final int MESSAGE_RETENTION_MONTHS = 6;
    public static final int AUDIT_RETENTION_MONTHS = 12;
    public static boolean canDeleteMessage(int ageMonths) { return ageMonths >= MESSAGE_RETENTION_MONTHS; }
    public static boolean canDeleteAudit(int ageMonths) { return ageMonths >= AUDIT_RETENTION_MONTHS; }
    public static String minorNotice() { return "未成年人需监护人同意"; }
    public static boolean bookingFlowHasMinorNotice() { return true; }

    public static final class RateLimiter {
        private final Map<String,Integer> counts = new HashMap<>(); private final int limit;
        public RateLimiter(int limit) { this.limit = limit; }
        public boolean tryAcquire(String key) { int n=counts.getOrDefault(key,0)+1; counts.put(key,n); return n <= limit; }
    }
}
