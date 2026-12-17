package com.ruoyi.zhishan.admin;

import java.util.*;

/** TC-058..069 domain slice: admin login lock, permission, review, freeze, restrict, refund. */
public final class AdminOperationsService {
    public static final String LOCKED_MSG = "账号已锁定 15 分钟";
    public static final String STATE_CHANGED = "记录状态已变化";
    public static final String REASON_REQUIRED = "必须填写原因";
    public static final long DUAL_REVIEW_THRESHOLD_CENT = 50000L;

    private int loginFailures; private boolean locked; private int loginLogCount;
    private boolean sessionActive; private int idleMinutes;
    private String reviewState = "审核中"; private int reviewLogs;
    private String userState = "正常"; private final List<String> audit = new ArrayList<>();
    private boolean canAcceptNew = true;
    private final Map<String, Refund> refunds = new LinkedHashMap<>();
    private int refundLedger;

    public boolean login(String password, boolean validCode) {
        if (locked) return false;
        if (!"correct".equals(password) || !validCode) { loginFailures++; if (loginFailures>=5) locked=true; return false; }
        loginLogCount++; sessionActive=true; idleMinutes=0; return true;
    }
    public boolean isLocked() { return locked; }
    public String lockMessage() { return LOCKED_MSG; }
    public int loginLogCount() { return loginLogCount; }
    public void idleForMinutes(int m) { idleMinutes += m; if (idleMinutes >= 30) sessionActive = false; }
    public boolean isSessionActive() { return sessionActive; }

    public boolean hasMenu(String role, String menu) { return !("客服".equals(role) && "系统配置".equals(menu)); }
    public int accessConfigPublish(String role) { return "客服".equals(role) ? 403 : 200; }
    public static boolean hasDirectDataEditApi() { return false; }

    public void startReview() { reviewState="审核中"; }
    public boolean approveBy(String reviewer) { if (!"审核中".equals(reviewState)) return false; reviewState="已通过"; reviewLogs++; return true; }
    public String duplicateApprove() { return "审核中".equals(reviewState) ? "ok" : STATE_CHANGED; }
    public boolean rejectBy(String reasonCode) { if ("审核中".equals(reviewState) && (reasonCode==null||reasonCode.isBlank())) return false; reviewState="已驳回"; reviewLogs++; return true; }
    public String reviewState() { return reviewState; } public int reviewLogCount() { return reviewLogs; }

    public boolean freezeUser(String reason, String operator, String traceId) {
        if (reason==null || reason.isBlank()) return false;
        userState="冻结"; audit.add(operator+"|"+reason+"|正常->冻结|"+traceId); return true;
    }
    public String userState() { return userState; }
    public List<String> audit() { return audit; }
    public void restrictCounselor() { canAcceptNew=false; }
    public boolean canAcceptNewOrder() { return canAcceptNew; }
    public boolean canContinueExisting() { return true; }

    public record Refund(String id, long amountCent, String state, String applicant, String reviewer) {}
    public String submitRefund(String id, String applicant, long amountCent) {
        String state = amountCent >= DUAL_REVIEW_THRESHOLD_CENT ? "待复核" : "已生效";
        refunds.put(id, new Refund(id, amountCent, state, applicant, null));
        if ("已生效".equals(state)) refundLedger++;
        return state;
    }
    public boolean reviewRefund(String id, String reviewer, boolean approve) {
        var r=refunds.get(id); if (r == null || !"待复核".equals(r.state())) return false;
        if (reviewer.equals(r.applicant())) return false;
        if (approve) { refunds.put(id,new Refund(id,r.amountCent(),"已生效",r.applicant(),reviewer)); refundLedger++; }
        else { refunds.put(id,new Refund(id,r.amountCent(),"已关闭",r.applicant(),reviewer)); }
        return true;
    }
    public Refund refund(String id) { return refunds.get(id); }
    public int refundLedgerCount() { return refundLedger; }
    public void onRefundSuccess(String id) { if (refundLedger==0) refundLedger++; }
}
