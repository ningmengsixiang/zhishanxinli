package com.ruoyi.zhishan.nfr;

import java.util.*;

/** TC-230 observability: traceId logs, redaction and immediate alert rules. */
public final class ObservabilityGuard {
    public static final List<String> ALERT_RULES = List.of(
        "PAY_CALLBACK_FAILURE_RATE_GT_1_PERCENT", "PAY_SUCCESS_NOT_CONFIRMED_TIMEOUT", "REFUND_FAILED",
        "WITHDRAW_PAYOUT_FAILED", "SCHEDULED_TASK_CONSECUTIVE_FAILURE", "STATE_INCONSISTENT",
        "HIGH_RISK_CONTENT_UNHANDLED", "ACCESS_REVIEW_ABNORMAL", "AUDIT_WRITE_FAILED");
    private final String traceId = UUID.randomUUID().toString();
    private final List<String> logs = new ArrayList<>();
    private final Set<String> fired = new LinkedHashSet<>();

    public String traceId() { return traceId; }
    public void log(String message) { logs.add(traceId + " " + redact(message)); }
    public boolean fire(String rule) { if (!ALERT_RULES.contains(rule)) throw new IllegalArgumentException(rule); fired.add(rule); return true; }
    public List<String> logs() { return List.copyOf(logs); }
    public int firedCount() { return fired.size(); }
    public boolean evaluatePaymentCallbackFailureRate(double percent) { if (percent > 1.0) { fire("PAY_CALLBACK_FAILURE_RATE_GT_1_PERCENT"); return true; } return false; }

    public static String redact(String s) {
        return s.replaceAll("1\\d{10}", "138****1234").replaceAll("\\d{17}[\\dXx]", "**************");
    }
}
