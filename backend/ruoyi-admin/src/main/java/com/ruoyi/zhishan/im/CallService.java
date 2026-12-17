package com.ruoyi.zhishan.im;

/** TC-038..040 domain slice: call only in serving window; connected call bills duration; rejected/unanswered not billed. */
public final class CallService {
    public static final String NOT_IN_SERVICE = "当前不在服务时间内";
    private boolean serving, readOnly;
    private int remainingSec = 3000;
    private String state = "IDLE";
    private String type;
    private int billedSec;

    public void setServing(boolean v) { serving = v; }
    public void setReadOnly(boolean v) { readOnly = v; }
    public void setRemainingSec(int s) { remainingSec = s; }
    public String startCall(String callType) {
        if (!serving || readOnly) return NOT_IN_SERVICE;
        type = callType; state = "RINGING"; return "";
    }
    public String answer() { if (!"RINGING".equals(state)) return "INVALID"; state = "CONNECTED"; return ""; }
    public String hangup(int durationSec) {
        if (!"CONNECTED".equals(state)) return "INVALID";
        billedSec += durationSec; remainingSec = Math.max(0, remainingSec - durationSec);
        state = "ENDED"; return "";
    }
    public String reject() { if (!"RINGING".equals(state)) return "INVALID"; state="REJECTED"; return "对方已拒绝"; }
    public String noAnswer() { if (!"RINGING".equals(state)) return "INVALID"; state="NO_ANSWER"; return "对方无应答"; }
    public String state() { return state; }
    public String type() { return type; }
    public int billedSec() { return billedSec; }
    public int remainingSec() { return remainingSec; }
    public boolean isInputEnabled() { return serving && !readOnly; }
}
