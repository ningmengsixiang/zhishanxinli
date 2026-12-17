package com.ruoyi.zhishan.auth;

import java.util.*;

/** In-memory auth domain slice for TC-002..TC-006 (L1 only). */
public final class AuthFlowService {
    public static final String BAD_CODE = "验证码错误，请重新输入";
    public static final String RATE_LIMITED = "操作过于频繁，请稍后再试";
    public static final String CANCEL_BLOCKED = "存在未完成订单，暂不能注销";

    private final Map<String, String> codes = new HashMap<>();
    private final Map<String, Integer> failures = new HashMap<>();
    private final Set<String> users = new HashSet<>();
    private final Set<String> pendingOrders = new HashSet<>();
    private final Map<String, Set<String>> tokensByPhone = new HashMap<>();
    private final Set<String> anonymizedPhones = new HashSet<>();
    private final Set<String> canceledPhones = new HashSet<>();
    private final List<String> loginLogs = new ArrayList<>();
    private final List<String> cancellationLogs = new ArrayList<>();

    public void issueCode(String phone, String code) { codes.put(phone, code); }
    public void addPendingOrder(String phone) { pendingOrders.add(phone); }

    public LoginResult login(String phone, String code) {
        if (canceledPhones.contains(phone)) return new LoginResult(false, false, "账号已注销", null, false, false);
        if (failures.getOrDefault(phone, 0) >= 5) return new LoginResult(false, false, RATE_LIMITED, null, false, false);
        if (!Objects.equals(codes.get(phone), code)) {
            failures.merge(phone, 1, Integer::sum);
            return new LoginResult(false, false, BAD_CODE, null, false, false);
        }
        boolean created = users.add(phone);
        String token = "tok-" + (users.size() + tokensByPhone.values().stream().mapToInt(Set::size).sum() + 1);
        tokensByPhone.computeIfAbsent(phone, k -> new HashSet<>()).add(token);
        loginLogs.add("LOGIN " + phone);
        return new LoginResult(true, created, "", token, true, created);
    }

    public boolean isValidToken(String token) { return tokensByPhone.values().stream().anyMatch(s -> s.contains(token)); }
    public int failureCount(String phone) { return failures.getOrDefault(phone, 0); }
    public int loginLogCount(String phone) { return (int) loginLogs.stream().filter(x -> x.endsWith(phone)).count(); }
    public boolean isUser(String phone) { return users.contains(phone); }

    public String requestCancel(String phone) {
        if (pendingOrders.contains(phone)) { failures.putIfAbsent(phone + "#cancelBlocked", 1); return CANCEL_BLOCKED; }
        canceledPhones.add(phone); anonymizedPhones.add(phone);
        tokensByPhone.remove(phone);
        cancellationLogs.add("CANCEL " + phone);
        return "";
    }

    public boolean isCancelled(String phone) { return canceledPhones.contains(phone); }
    public boolean isAnonymized(String phone) { return anonymizedPhones.contains(phone); }
    public int cancellationLogCount(String phone) { return (int) cancellationLogs.stream().filter(x -> x.endsWith(phone)).count(); }

    public record LoginResult(boolean success, boolean isNew, String message, String token, boolean home, boolean profileGuide) {}
}
