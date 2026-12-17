package com.ruoyi.zhishan.session;

import java.util.*;

/** TC-016..020 domain slice: service timer, reminder, extra-time request, end service. */
public final class SessionTimerService {
    public static final String PENDING_CONSULT = "待咨询";
    public static final String SERVING = "服务中";
    public static final String PENDING_EVALUATE = "待评价";
    public static final String REMINDER = "剩余 5 分钟";

    private String state = PENDING_CONSULT;
    private int remainingSec;
    private int graceRemaining = 5;
    private boolean reminded;
    private boolean readOnly;
    private final List<String> systemMessages = new ArrayList<>();
    private boolean evaluationAvailable;
    private ExtraRequest extra;
    private Long extraFee = null;

    public record ExtraRequest(int minutes, String status) {}

    public void startService() { if (PENDING_CONSULT.equals(state)) { state = SERVING; remainingSec = 3000; } }

    public void tick(int seconds) {
        if (!SERVING.equals(state)) return;
        int used = Math.min(seconds, Math.max(remainingSec, 0));
        remainingSec -= used; seconds -= used;
        if (remainingSec <= 300 && !reminded) { reminded = true; systemMessages.add(REMINDER); systemMessages.add(REMINDER); }
        if (remainingSec <= 0) {
            graceRemaining -= seconds;
            if (graceRemaining <= 0) { state = PENDING_EVALUATE; readOnly = true; evaluationAvailable = true; }
        }
    }

    public void requestExtra(int minutes) { extra = new ExtraRequest(minutes, "PENDING"); }

    public void acceptExtra(long unitPriceCentPerMinute) {
        if (extra == null || !"PENDING".equals(extra.status())) return;
        extra = new ExtraRequest(extra.minutes(), "ACCEPTED");
        remainingSec += extra.minutes() * 60;
        extraFee = extra.minutes() * unitPriceCentPerMinute;
        systemMessages.add("加时成功"); systemMessages.add("加时成功");
    }

    public void rejectExtra() { if (extra != null) extra = new ExtraRequest(extra.minutes(), "REJECTED"); }
    public void expireExtra() { if (extra != null) extra = new ExtraRequest(extra.minutes(), "EXPIRED"); }

    public void endService() {
        if (SERVING.equals(state)) { state = PENDING_EVALUATE; readOnly = true; evaluationAvailable = true; }
    }

    public String state() { return state; }
    public int remainingSec() { return remainingSec; }
    public boolean isReminded() { return reminded; }
    public List<String> systemMessages() { return List.copyOf(systemMessages); }
    public boolean isReadOnly() { return readOnly; }
    public boolean isMessageAllowed() { return SERVING.equals(state) && !readOnly; }
    public boolean isEvaluationAvailable() { return evaluationAvailable; }
    public ExtraRequest extra() { return extra; }
    public Long extraFee() { return extraFee; }
}
