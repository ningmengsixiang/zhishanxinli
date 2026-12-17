package com.ruoyi.zhishan.nfr;

import java.util.*;

/** NFR-212/213/215 helpers. */
public final class NfrGovernance {
    private static final Map<String, Set<String>> MENUS = Map.of(
        "客服", Set.of("工单", "会话调阅申请"),
        "财务", Set.of("财务看板", "提现审核", "退款审核"),
        "风控", Set.of("审核", "退款复核", "调阅审批"),
        "运营", Set.of("工作台", "待办中心") );
    public static List<String> visibleMenus(String role) { return new ArrayList<>(MENUS.getOrDefault(role, Set.of())); }
    public static int access(String role, String menu) { return visibleMenus(role).contains(menu) ? 200 : 403; }

    public static final class AuditLedger {
        private final List<String> entries = new ArrayList<>();
        public boolean append(String actor, String reason) { if (actor==null||reason==null||reason.isBlank()) return false; entries.add(actor+"|"+reason); return true; }
        public int size() { return entries.size(); }
        public String at(int i) { return entries.get(i); }
    }

    public static boolean requiresDualReview(long amountCent, long paidCent) {
        return amountCent >= 50000 || amountCent * 2 >= paidCent; // >=500元 or >= paid 50%
    }
}
