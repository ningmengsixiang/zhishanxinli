package com.ruoyi.zhishan.schedule;

import com.ruoyi.zhishan.catalog.CounselorCatalogService;
import com.ruoyi.zhishan.catalog.mapper.CatalogMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.counselor.CounselorAccountService;
import com.ruoyi.zhishan.schedule.mapper.ScheduleMapper;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.transaction.annotation.Transactional;

/**
 * 可约时间 / 日程 / 特殊约定服务（TK-014）。
 * 口径：API-COUNSELOR-05（用户侧可约时段）、API-COUNSELOR-09（日程月历）、API-COUNSELOR-10（可约时间管理）、
 * API-COUNSELOR-11（特殊约定）；PRD 5.7 / 5.15；TC-008 / TC-048 / TC-049 / TC-050 / TC-051 / TC-092。
 * 时间口径：日期 YYYY-MM-DD、时刻 HH:mm，均按 Asia/Shanghai 本地时间存储与展示（schedule_slot.start_at/end_at 为本地 DATETIME）。
 */
public class ScheduleService {
    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter YMD = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter YM = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final int MAX_BATCH_DAYS = 31;
    private static final int MAX_SLOTS_PER_DAY = 20;
    private static final int MAX_RANGE_DAYS = 92;
    private static final int MAX_CUSTOM_RULES = 10;
    private static final int MAX_RULE_CONTENT = 300;
    public static final String PLATFORM_CANCEL_TEXT = "如需取消或变更预约，需提前 24 小时与咨询师协商";
    public static final String PLATFORM_DELAY_TEXT = "如需延迟开始，需提前 24 小时与咨询师协商";

    private final CounselorAccountService accounts;
    private final CatalogMapper catalogMapper;
    private final ScheduleMapper schedule;
    private final Clock clock;

    public ScheduleService(CounselorAccountService accounts, CatalogMapper catalogMapper, ScheduleMapper schedule, Clock clock) {
        this.accounts = Objects.requireNonNull(accounts);
        this.catalogMapper = Objects.requireNonNull(catalogMapper);
        this.schedule = Objects.requireNonNull(schedule);
        this.clock = Objects.requireNonNull(clock);
    }

    // ---------- API-COUNSELOR-05：用户侧可约时段（仅 AVAILABLE 且晚于当前时间） ----------

    public Map<String, Object> userSlots(long counselorId, String from, String to) {
        if (counselorId <= 0 || catalogMapper.findVisibleCounselor(counselorId) == null) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询师不存在");
        }
        LocalDateTime now = nowLocal();
        LocalDate fromDate = from == null || from.isBlank() ? now.toLocalDate() : CounselorCatalogService.parseDate(from, "from");
        LocalDate toDate = to == null || to.isBlank() ? fromDate.plusDays(30) : CounselorCatalogService.parseDate(to, "to");
        validateRange(fromDate, toDate);
        LocalDateTime lower = fromDate.atStartOfDay().isBefore(now) ? now : fromDate.atStartOfDay();
        LocalDateTime upper = toDate.plusDays(1).atStartOfDay();
        List<ScheduleSlotRow> rows = schedule.listByRange(counselorId, lower, upper, ScheduleSlotRow.AVAILABLE);
        List<Map<String, Object>> slots = new ArrayList<>();
        for (ScheduleSlotRow s : rows) slots.add(slotView(s));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("counselorId", counselorId);
        out.put("from", fromDate.toString());
        out.put("to", toDate.toString());
        out.put("available", !slots.isEmpty());
        out.put("message", slots.isEmpty() ? "暂无可约时间" : null);
        out.put("slots", slots);
        return out;
    }

    // ---------- API-COUNSELOR-10：咨询师可约时间管理（GET / POST / DELETE） ----------

    public Map<String, Object> mySlots(long userId, String from, String to) {
        CounselorAccount counselor = accounts.ensureForUser(userId);
        LocalDateTime now = nowLocal();
        LocalDate fromDate = from == null || from.isBlank() ? now.toLocalDate() : CounselorCatalogService.parseDate(from, "from");
        LocalDate toDate = to == null || to.isBlank() ? fromDate.plusDays(30) : CounselorCatalogService.parseDate(to, "to");
        validateRange(fromDate, toDate);
        List<ScheduleSlotRow> rows = schedule.listByRange(counselor.id(), fromDate.atStartOfDay(),
                toDate.plusDays(1).atStartOfDay(), null);
        List<Map<String, Object>> slots = new ArrayList<>();
        for (ScheduleSlotRow s : rows) slots.add(slotView(s));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("from", fromDate.toString());
        out.put("to", toDate.toString());
        out.put("slots", slots);
        return out;
    }

    /**
     * 新增可约时段（单日或批量，TC-048 / TC-049）：先全量校验（格式、晚于当前时间、内部不重叠、与已有不重叠），再统一写入。
     * body：{date, slots:[{start:"09:00", end:"10:00"}]} 或 {startDate, endDate, slots:[...]}（批量逐日套用，≤31 天）。
     */
    @Transactional
    public Map<String, Object> addSlots(long userId, Map<String, Object> body) {
        CounselorAccount counselor = accounts.ensureForUser(userId);
        Map<String, Object> req = body == null ? Map.of() : body;
        LocalDate startDate;
        LocalDate endDate;
        if (req.get("date") != null && !String.valueOf(req.get("date")).isBlank()) {
            startDate = CounselorCatalogService.parseDate(String.valueOf(req.get("date")).trim(), "date");
            endDate = startDate;
        } else if (req.get("startDate") != null && !String.valueOf(req.get("startDate")).isBlank()) {
            startDate = CounselorCatalogService.parseDate(String.valueOf(req.get("startDate")).trim(), "startDate");
            endDate = req.get("endDate") == null || String.valueOf(req.get("endDate")).isBlank()
                    ? startDate : CounselorCatalogService.parseDate(String.valueOf(req.get("endDate")).trim(), "endDate");
        } else {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请选择日期（date 或 startDate/endDate）");
        }
        if (endDate.isBefore(startDate)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "结束日期不能早于开始日期");
        long days = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate) + 1;
        if (days > MAX_BATCH_DAYS) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "批量设置最多支持 " + MAX_BATCH_DAYS + " 天");

        List<LocalTime[]> times = parseTimePairs(req.get("slots"));
        List<LocalTime[]> sorted = new ArrayList<>(times);
        sorted.sort(Comparator.comparing(t -> t[0]));
        for (int i = 1; i < sorted.size(); i++) {
            if (sorted.get(i)[0].isBefore(sorted.get(i - 1)[1])) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "所选时段存在重叠，请调整后重试");
            }
        }
        LocalDateTime now = nowLocal();
        List<ScheduleSlotRow> toInsert = new ArrayList<>();
        for (LocalDate d = startDate; !d.isAfter(endDate); d = d.plusDays(1)) {
            for (LocalTime[] pair : sorted) {
                LocalDateTime sAt = LocalDateTime.of(d, pair[0]);
                LocalDateTime eAt = LocalDateTime.of(d, pair[1]);
                if (!sAt.isAfter(now)) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "可约时间需晚于当前时间");
                }
                if (!schedule.listOverlapping(counselor.id(), sAt, eAt).isEmpty()) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "时段与已有可约时间重叠，请调整后重试");
                }
                ScheduleSlotRow row = new ScheduleSlotRow();
                row.setCounselorId(counselor.id());
                row.setDate(d.format(YMD));
                row.setStartAt(sAt);
                row.setEndAt(eAt);
                row.setStatus(ScheduleSlotRow.AVAILABLE);
                row.setSource("COUNSELOR");
                row.setCreatedAt(now);
                row.setUpdatedAt(now);
                toInsert.add(row);
            }
        }
        List<Map<String, Object>> views = new ArrayList<>();
        for (ScheduleSlotRow row : toInsert) {
            schedule.insert(row);
            views.add(slotView(row));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("added", views.size());
        out.put("slots", views);
        return out;
    }

    /** 删除可约时段：body {ids:[...]} 或 {date:"YYYY-MM-DD"}；已锁定/已预约时段不可删（ORDER_SLOT_UNAVAILABLE）。 */
    @Transactional
    public Map<String, Object> deleteSlots(long userId, Map<String, Object> body) {
        CounselorAccount counselor = accounts.ensureForUser(userId);
        Map<String, Object> req = body == null ? Map.of() : body;
        int deleted = 0;
        if (req.get("ids") != null) {
            if (!(req.get("ids") instanceof List<?> rawIds) || rawIds.isEmpty()) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请选择要删除的时段");
            }
            if (rawIds.size() > 200) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "单次最多删除 200 个时段");
            List<Long> ids = new ArrayList<>();
            for (Object o : rawIds) ids.add(toLong(o, "ids"));
            // 先全量校验再删除：任一不可删则整体不删除（保证原数据不变）
            for (Long id : ids) {
                ScheduleSlotRow row = schedule.findById(id);
                if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "时段不存在");
                if (row.getCounselorId() == null || row.getCounselorId() != counselor.id()) {
                    throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权执行该操作");
                }
                if (!ScheduleSlotRow.AVAILABLE.equals(row.getStatus())) {
                    throw new ApiException(ErrorCode.ORDER_SLOT_UNAVAILABLE, "该时段已被预约或锁定，无法删除");
                }
            }
            for (Long id : ids) deleted += schedule.deleteAvailable(id, counselor.id());
        } else if (req.get("date") != null && !String.valueOf(req.get("date")).isBlank()) {
            LocalDate d = CounselorCatalogService.parseDate(String.valueOf(req.get("date")).trim(), "date");
            deleted = schedule.deleteAvailableByDate(counselor.id(), d.format(YMD));
        } else {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请提供 ids 或 date");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("deleted", deleted);
        return out;
    }

    // ---------- API-COUNSELOR-09：日程月历（按上午/下午/晚上分组） ----------

    public Map<String, Object> schedule(long userId, String month) {
        CounselorAccount counselor = accounts.ensureForUser(userId);
        LocalDateTime now = nowLocal();
        YearMonth ym;
        if (month == null || month.isBlank()) {
            ym = YearMonth.from(now);
        } else {
            try {
                ym = YearMonth.parse(month.trim(), YM);
            } catch (DateTimeParseException e) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "month 需为 YYYY-MM 格式");
            }
        }
        LocalDateTime from = ym.atDay(1).atStartOfDay();
        LocalDateTime to = ym.plusMonths(1).atDay(1).atStartOfDay();
        List<ScheduleSlotRow> rows = schedule.listByRange(counselor.id(), from, to, null);
        Map<Long, Map<String, Object>> hints = new LinkedHashMap<>();
        for (Map<String, Object> h : schedule.appointmentHints(counselor.id(), from, to)) {
            Object sid = h.get("slotId");
            if (sid instanceof Number n) hints.put(n.longValue(), h);
        }
        Map<LocalDate, List<ScheduleSlotRow>> byDate = new LinkedHashMap<>();
        for (ScheduleSlotRow s : rows) {
            LocalDate d = s.getStartAt().toLocalDate();
            byDate.computeIfAbsent(d, k -> new ArrayList<>()).add(s);
        }
        List<Map<String, Object>> days = new ArrayList<>();
        int total = 0, available = 0, booked = 0, locked = 0;
        for (Map.Entry<LocalDate, List<ScheduleSlotRow>> e : byDate.entrySet()) {
            Map<String, List<Map<String, Object>>> groups = new LinkedHashMap<>();
            groups.put("MORNING", new ArrayList<>());
            groups.put("AFTERNOON", new ArrayList<>());
            groups.put("EVENING", new ArrayList<>());
            int dayTotal = 0, dayAvailable = 0;
            for (ScheduleSlotRow s : e.getValue()) {
                Map<String, Object> v = scheduleCard(s, hints.get(s.getId()));
                groups.get(periodOf(s.getStartAt())).add(v);
                dayTotal++;
                if (ScheduleSlotRow.AVAILABLE.equals(s.getStatus())) dayAvailable++;
            }
            Map<String, Object> day = new LinkedHashMap<>();
            day.put("date", e.getKey().toString());
            day.put("total", dayTotal);
            day.put("available", dayAvailable);
            day.put("groups", groups);
            days.add(day);
            total += dayTotal;
            available += dayAvailable;
            for (ScheduleSlotRow s : e.getValue()) {
                if (ScheduleSlotRow.BOOKED.equals(s.getStatus())) booked++;
                if (ScheduleSlotRow.LOCKED.equals(s.getStatus())) locked++;
            }
        }
        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("total", total);
        totals.put("available", available);
        totals.put("booked", booked);
        totals.put("locked", locked);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("month", ym.toString());
        out.put("totals", totals);
        out.put("days", days);
        out.put("note", "咨询主题 / 来访者昵称 / 咨询方式来自订单，随订单模块（M5）接入；当前 BOOKED 卡片仅给出时段与状态");
        return out;
    }

    // ---------- API-COUNSELOR-11：特殊约定 ----------

    public Map<String, Object> agreements(long userId) {
        CounselorAccount counselor = accounts.ensureForUser(userId);
        return agreementsView(counselor.id());
    }

    /**
     * 保存自拟特殊约定（整体替换）：
     * - 平台约定固定开启（取消约定 / 延迟约定：提前 24 小时协商），不可关闭；
     * - 自拟约定：主题必填（≤30 字）、说明 ≤300 字、可开关、minSessions 可选（1–20，如「家庭咨询需预约 2 节以上」）。
     */
    @Transactional
    public Map<String, Object> saveAgreements(long userId, Map<String, Object> body) {
        CounselorAccount counselor = accounts.ensureForUser(userId);
        Map<String, Object> req = body == null ? Map.of() : body;
        Object rawRules = req.containsKey("customRules") ? req.get("customRules") : req.get("rules");
        if (rawRules != null && !(rawRules instanceof List<?>)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "customRules 需为数组");
        }
        List<?> list = rawRules == null ? List.of() : (List<?>) rawRules;
        if (list.size() > MAX_CUSTOM_RULES) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "自拟约定最多 " + MAX_CUSTOM_RULES + " 条");
        }
        List<SpecialRuleRow> parsed = new ArrayList<>();
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> m)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "自拟约定格式不正确");
            String title = m.get("title") == null ? "" : String.valueOf(m.get("title")).trim();
            if (title.isEmpty() || title.length() > 30) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "自拟约定主题必填（不超过 30 字）");
            }
            String content = m.get("content") == null ? "" : String.valueOf(m.get("content")).trim();
            if (content.length() > MAX_RULE_CONTENT) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "自拟约定说明不能超过 " + MAX_RULE_CONTENT + " 字");
            }
            boolean enabled = true;
            if (m.get("enabled") != null) {
                Object en = m.get("enabled");
                if (en instanceof Boolean b) enabled = b;
                else if ("true".equalsIgnoreCase(String.valueOf(en))) enabled = true;
                else if ("false".equalsIgnoreCase(String.valueOf(en))) enabled = false;
                else throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "enabled 需为布尔值");
            }
            Integer minSessions = null;
            if (m.get("minSessions") != null && !String.valueOf(m.get("minSessions")).isBlank()) {
                int v;
                try {
                    v = m.get("minSessions") instanceof Number n ? n.intValue()
                            : Integer.parseInt(String.valueOf(m.get("minSessions")).trim());
                } catch (NumberFormatException e) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "minSessions 需为整数");
                }
                if (v < 1 || v > 20) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "最少预约节数需在 1–20 之间");
                minSessions = v;
            }
            SpecialRuleRow row = new SpecialRuleRow();
            row.setCounselorId(counselor.id());
            row.setRuleType("CUSTOM");
            row.setTitle(title);
            row.setContent(content);
            row.setEnabled(enabled);
            row.setMinSessions(minSessions);
            parsed.add(row);
        }
        LocalDateTime now = nowLocal();
        schedule.deleteRules(counselor.id());
        int sort = 0;
        for (SpecialRuleRow row : parsed) {
            row.setSort(sort++);
            row.setCreatedAt(now);
            row.setUpdatedAt(now);
            schedule.insertRule(row);
        }
        return agreementsView(counselor.id());
    }

    /**
     * 最少预约节数校验（供下单/预约环节调用，TC-051）：取已开启自拟约定中最大的 minSessions；
     * sessions 不满足时 satisfied=false 并给出提示。
     */
    public MinSessionsCheck checkMinSessions(long counselorId, int sessions) {
        int required = 0;
        for (SpecialRuleRow r : schedule.listRules(counselorId)) {
            if (Boolean.TRUE.equals(r.getEnabled()) && r.getMinSessions() != null && r.getMinSessions() > required) {
                required = r.getMinSessions();
            }
        }
        boolean satisfied = sessions >= required;
        return new MinSessionsCheck(required, sessions, satisfied,
                satisfied ? null : "该咨询师要求至少预约 " + required + " 节");
    }

    public record MinSessionsCheck(int required, int sessions, boolean satisfied, String message) {}

    // ---------- 内部 ----------

    private Map<String, Object> agreementsView(long counselorId) {
        List<Map<String, Object>> platform = new ArrayList<>();
        Map<String, Object> cancel = new LinkedHashMap<>();
        cancel.put("type", "CANCEL");
        cancel.put("title", "取消约定");
        cancel.put("content", PLATFORM_CANCEL_TEXT);
        cancel.put("enabled", true);
        cancel.put("locked", true);
        platform.add(cancel);
        Map<String, Object> delay = new LinkedHashMap<>();
        delay.put("type", "DELAY");
        delay.put("title", "延迟约定");
        delay.put("content", PLATFORM_DELAY_TEXT);
        delay.put("enabled", true);
        delay.put("locked", true);
        platform.add(delay);

        List<Map<String, Object>> custom = new ArrayList<>();
        for (SpecialRuleRow r : schedule.listRules(counselorId)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("title", r.getTitle());
            m.put("content", r.getContent());
            m.put("enabled", Boolean.TRUE.equals(r.getEnabled()));
            m.put("minSessions", r.getMinSessions());
            custom.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("platform", platform);
        out.put("customRules", custom);
        MinSessionsCheck check = checkMinSessions(counselorId, 1);
        out.put("minSessionsRequired", check.required());
        return out;
    }

    private static String periodOf(LocalDateTime startAt) {
        int hour = startAt.getHour();
        if (hour < 12) return "MORNING";
        if (hour < 18) return "AFTERNOON";
        return "EVENING";
    }

    private Map<String, Object> scheduleCard(ScheduleSlotRow s, Map<String, Object> hint) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("date", s.getDate());
        m.put("startAt", s.getStartAt());
        m.put("endAt", s.getEndAt());
        m.put("startTime", s.getStartAt() == null ? null : s.getStartAt().format(HHMM));
        m.put("endTime", s.getEndAt() == null ? null : s.getEndAt().format(HHMM));
        m.put("period", s.getStartAt() == null ? null : periodOf(s.getStartAt()));
        m.put("status", s.getStatus());
        m.put("orderId", s.getOrderId());
        m.put("topic", hint == null ? null : hint.get("topic"));
        m.put("visitorNickname", hint == null ? null : hint.get("visitorNickname"));
        m.put("serviceMode", hint == null ? null : hint.get("serviceMode"));
        m.put("contactName", hint == null ? null : hint.get("contactName"));
        return m;
    }

    private Map<String, Object> slotView(ScheduleSlotRow s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("date", s.getDate());
        m.put("startAt", s.getStartAt());
        m.put("endAt", s.getEndAt());
        m.put("startTime", s.getStartAt() == null ? null : s.getStartAt().format(HHMM));
        m.put("endTime", s.getEndAt() == null ? null : s.getEndAt().format(HHMM));
        m.put("status", s.getStatus());
        m.put("source", s.getSource());
        return m;
    }

    private List<LocalTime[]> parseTimePairs(Object raw) {
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请至少添加一个可约时段");
        }
        if (list.size() > MAX_SLOTS_PER_DAY) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "单日最多添加 " + MAX_SLOTS_PER_DAY + " 个时段");
        }
        List<LocalTime[]> out = new ArrayList<>();
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> m)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "时段格式需为 {start, end}");
            String start = m.get("start") == null ? "" : String.valueOf(m.get("start")).trim();
            String end = m.get("end") == null ? "" : String.valueOf(m.get("end")).trim();
            LocalTime s = parseTime(start, "start");
            LocalTime e = parseTime(end, "end");
            if (!e.isAfter(s)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "时段结束时间需晚于开始时间");
            if (java.time.Duration.between(s, e).toMinutes() < 15) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "单个时段不少于 15 分钟");
            }
            out.add(new LocalTime[]{s, e});
        }
        return out;
    }

    private static LocalTime parseTime(String value, String field) {
        try {
            if (value.length() == 5) return LocalTime.parse(value, HHMM);
            return LocalTime.parse(value);
        } catch (DateTimeParseException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 需为 HH:mm 格式");
        }
    }

    private static void validateRange(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "结束日期不能早于开始日期");
        if (java.time.temporal.ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "查询区间不能超过 " + MAX_RANGE_DAYS + " 天");
        }
    }

    private static long toLong(Object raw, String field) {
        if (raw == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 含空值");
        try {
            if (raw instanceof Number n) return n.longValue();
            return Long.parseLong(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 需为整数数组");
        }
    }

    private LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), CounselorCatalogService.SHANGHAI);
    }
}