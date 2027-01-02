package com.ruoyi.zhishan.counselor;

import com.ruoyi.zhishan.common.money.MoneyCalc;
import com.ruoyi.zhishan.counselor.mapper.WorkbenchMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 咨询师工作台聚合（TK-010；API-COUNSELOR-06；PRD 5.2；TC-091）。
 * - 工作状态 + 三开关（咨询 / 倾听 / 派单）：关闭「倾听」后工作台不再展示倾诉订单入口，且 accepting.listen=false（不再接倾听派单）。
 * - 咨询数据 3 项指标（首单脱落率 / 响应率 / 满意度）来源模块（订单 / IM / 评价）未建，value / rank 返回 null（不伪造数据）。
 * - 今日预计收益：按 service_order 当日已支付咨询订单的 counselor_income_cent 汇总；主页访客数暂无埋点表，返回 0。
 * - 待办计数：service_order 中 CONSULT 的待付款 / 待咨询（含待确认）/ 待评价 / 全部订单，以及 LISTENING 全部订单。
 */
public final class CounselorWorkbenchService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final CounselorAccountService accounts;
    private final CounselorCertificationService certifications;
    private final WorkbenchMapper workbench;
    private final Clock clock;

    public CounselorWorkbenchService(CounselorAccountService accounts, CounselorCertificationService certifications,
                                     WorkbenchMapper workbench, Clock clock) {
        this.accounts = Objects.requireNonNull(accounts);
        this.certifications = Objects.requireNonNull(certifications);
        this.workbench = Objects.requireNonNull(workbench);
        this.clock = Objects.requireNonNull(clock);
    }

    /** API-COUNSELOR-06：工作台聚合。 */
    public Map<String, Object> workbench(long userId) {
        CounselorAccount c = accounts.ensureForUser(userId);
        CounselorCertificationService.CertState cert = certifications.certState(c.id());
        boolean online = "ONLINE".equals(c.workStatus());
        boolean certified = cert.canReceiveDispatch();

        Map<String, Object> switches = new LinkedHashMap<>();
        switches.put("switchConsult", c.switchConsult());
        switches.put("switchListen", c.switchListen());
        switches.put("switchDispatch", c.switchDispatch());

        Map<String, Object> accepting = new LinkedHashMap<>();
        accepting.put("consult", online && c.switchConsult() && certified);
        accepting.put("listen", online && c.switchListen() && certified);
        accepting.put("dispatch", online && c.switchDispatch() && certified);

        int pendingPay = workbench.countConsultPendingPay(c.id());
        int pendingConsult = workbench.countConsultPending(c.id());
        int pendingEvaluate = workbench.countConsultPendingEvaluate(c.id());
        int allOrders = workbench.countConsultAll(c.id());
        int listeningOrders = workbench.countListeningAll(c.id());

        LocalDate today = LocalDate.ofInstant(clock.instant(), ZONE);
        Instant dayStart = today.atStartOfDay(ZONE).toInstant();
        Instant dayEnd = today.plusDays(1).atStartOfDay(ZONE).toInstant();
        long todayIncomeCent = workbench.sumTodayIncomeCent(c.id(), dayStart, dayEnd);
        int todayConsults = workbench.countTodayConsult(c.id(), dayStart, dayEnd);

        Map<String, Object> todos = new LinkedHashMap<>();
        todos.put("pendingPay", pendingPay);
        todos.put("pendingConsult", pendingConsult);
        todos.put("pendingEvaluate", pendingEvaluate);
        todos.put("allOrders", allOrders);
        todos.put("listeningOrders", listeningOrders);

        List<Map<String, Object>> entries = new ArrayList<>();
        if (c.switchConsult()) {
            entries.add(entry("PENDING_PAY", "待付款", pendingPay));
            entries.add(entry("PENDING_CONSULT", "待咨询", pendingConsult));
            entries.add(entry("PENDING_EVALUATE", "待评价", pendingEvaluate));
            entries.add(entry("ALL_ORDERS", "全部订单", allOrders));
            entries.add(entry("VISITORS", "来访管理", null));
        }
        if (c.switchDispatch()) entries.add(entry("DISPATCH_RECORDS", "派单记录", null));
        if (c.switchListen()) entries.add(entry("LISTENING_ORDERS", "倾诉订单", listeningOrders));

        Map<String, Object> out = new LinkedHashMap<>();
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("id", c.id());
        profile.put("name", c.name());
        profile.put("avatar", c.avatar());
        profile.put("workStatus", c.workStatus());
        profile.put("accountStatus", c.accountStatus());
        out.put("counselor", profile);
        out.put("greeting", "Hi, " + (c.name() == null || c.name().isBlank() ? "咨询师" : c.name()));
        out.put("workStatus", c.workStatus());
        out.put("switches", switches);
        out.put("accepting", accepting);
        out.put("certification", certMap(cert));
        out.put("metrics", metrics());
        Map<String, Object> todayView = new LinkedHashMap<>();
        todayView.put("todayIncomeCent", todayIncomeCent);
        todayView.put("todayIncomeYuan", MoneyCalc.centToYuan(todayIncomeCent));
        todayView.put("consultCount", todayConsults);
        todayView.put("profileVisitors", 0);
        out.put("today", todayView);
        out.put("todos", todos);
        out.put("entries", entries);
        out.put("commonFunctions", commonFunctions());
        out.put("chatSettings", chatSettingsView(c));
        return out;
    }

    static Map<String, Object> chatSettingsView(CounselorAccount c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("presaleEnabled", c.presaleEnabled());
        m.put("messageNotify", c.messageNotify());
        m.put("firstReply", c.firstReply() == null ? "" : c.firstReply());
        m.put("offlineReply", c.offlineReply() == null ? "" : c.offlineReply());
        m.put("notifyShowDetail", c.notifyShowDetail());
        m.put("notifyVisitorRemind", c.notifyVisitorRemind());
        m.put("notifySound", c.notifySound());
        m.put("notifyVibrate", c.notifyVibrate());
        return m;
    }

    private static Map<String, Object> certMap(CounselorCertificationService.CertState cert) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("realNameVerified", cert.realNameVerified());
        m.put("professionalVerified", cert.professionalVerified());
        m.put("canListProduct", cert.canListProduct());
        m.put("canReceiveDispatch", cert.canReceiveDispatch());
        return m;
    }

    private static Map<String, Object> entry(String key, String label, Integer count) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("label", label);
        m.put("count", count);
        return m;
    }

    /** PRD 5.2 咨询数据 3 项指标及排名；依赖订单 / IM / 评价模块，S3 占位返回 null（不伪造值）。 */
    private static List<Map<String, Object>> metrics() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(metric("FIRST_ORDER_DROP_RATE", "首单脱落率"));
        list.add(metric("RESPONSE_RATE", "响应率"));
        list.add(metric("SATISFACTION", "满意度"));
        return list;
    }

    private static Map<String, Object> metric(String key, String label) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("label", label);
        m.put("value", null);
        m.put("rank", null);
        return m;
    }

    private static List<Map<String, Object>> commonFunctions() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(entry("TIME_SETTINGS", "时间设置", null));
        list.add(entry("PRODUCTS", "咨询商品", null));
        list.add(entry("EVALUATIONS", "服务评价", null));
        list.add(entry("CHAT_SETTINGS", "聊天设置", null));
        list.add(entry("MESSAGE_SETTINGS", "消息设置", null));
        list.add(entry("WALLET", "我的钱包", null));
        list.add(entry("SPECIAL_RULES", "特殊约定", null));
        return list;
    }
}