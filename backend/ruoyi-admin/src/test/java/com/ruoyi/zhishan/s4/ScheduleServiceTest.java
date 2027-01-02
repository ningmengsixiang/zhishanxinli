package com.ruoyi.zhishan.s4;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.schedule.ScheduleService;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** TK-014：可约时间管理、用户侧可约时段、日程月历分组、特殊约定（TC-008 / TC-048 / TC-049 / TC-050 / TC-051 / TC-092）。 */
class ScheduleServiceTest {
    private S4TestStack stack;
    private long counselorUser;
    private long otherUser;
    private long counselorId;

    @BeforeEach void setUp() {
        stack = new S4TestStack();
        counselorUser = stack.newUser("13800000021");
        otherUser = stack.newUser("13800000022");
        counselorId = stack.certifyCounselor(counselorUser, "林知远", "杭州", List.of("情绪压力")).id();
    }

    private static Map<String, Object> slot(String start, String end) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("start", start);
        m.put("end", end);
        return m;
    }

    private static Map<String, Object> singleDay(String date, List<Map<String, Object>> slots) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("date", date);
        req.put("slots", slots);
        return req;
    }

    private static Map<String, Object> batch(String startDate, String endDate, List<Map<String, Object>> slots) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("startDate", startDate);
        req.put("endDate", endDate);
        req.put("slots", slots);
        return req;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Map<String, Object> m, String key) {
        return (List<Map<String, Object>>) m.get(key);
    }

    @Test void addSlotsBatchSucceeds() {
        // TC-048：批量添加不重叠时段成功（3 天 × 2 时段 = 6）
        Map<String, Object> res = stack.schedules.addSlots(counselorUser,
                batch("2026-12-28", "2026-12-30", List.of(slot("14:00", "16:00"), slot("09:00", "11:00"))));
        assertEquals(6, ((Number) res.get("added")).intValue());
        List<Map<String, Object>> slots = list(res, "slots");
        assertEquals(6, slots.size());
        assertEquals("2026-12-28", slots.get(0).get("date"));
        assertEquals("09:00", slots.get(0).get("startTime")); // 统一按开始时间升序写入
        assertEquals("2026-12-30", slots.get(5).get("date"));
        assertEquals("AVAILABLE", slots.get(0).get("status"));
        assertEquals(6, stack.scheduleMapper.slots.size());

        Map<String, Object> mine = stack.schedules.mySlots(counselorUser, "2026-12-28", "2026-12-30");
        assertEquals(6, list(mine, "slots").size());
    }

    @Test void overlapRejectedAndOriginalDataUnchanged() {
        stack.schedules.addSlots(counselorUser, singleDay("2026-12-28", List.of(slot("09:00", "10:00"))));
        long before = stack.scheduleMapper.slots.size();

        // TC-049a：与已有可约时间重叠 → 拒绝且原数据不变
        ApiException ex = S4TestStack.expectApiError(() -> stack.schedules.addSlots(counselorUser,
                singleDay("2026-12-28", List.of(slot("09:30", "10:30")))));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), ex.errorCode());
        assertTrue(ex.getMessage().contains("重叠"));
        assertEquals(before, stack.scheduleMapper.slots.size());
        assertEquals(1, stack.scheduleMapper.slots.size());

        // TC-049b：同一次提交内部重叠 → 整批拒绝，不落库
        ApiException inner = S4TestStack.expectApiError(() -> stack.schedules.addSlots(counselorUser,
                singleDay("2026-12-29", List.of(slot("09:00", "10:30"), slot("10:00", "11:00")))));
        assertTrue(inner.getMessage().contains("重叠"));
        assertEquals(before, stack.scheduleMapper.slots.size());

        // 批量中某一天与已有重叠 → 整批拒绝（原数据不变）
        stack.schedules.addSlots(counselorUser, singleDay("2026-12-30", List.of(slot("15:00", "16:00"))));
        long afterSecond = stack.scheduleMapper.slots.size();
        ApiException batchEx = S4TestStack.expectApiError(() -> stack.schedules.addSlots(counselorUser,
                batch("2026-12-29", "2026-12-31", List.of(slot("15:30", "16:30")))));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), batchEx.errorCode());
        assertEquals(afterSecond, stack.scheduleMapper.slots.size());

        // 时段需晚于当前时间（当前上海时间 2026-12-27 10:00）
        ApiException past = S4TestStack.expectApiError(() -> stack.schedules.addSlots(counselorUser,
                singleDay("2026-12-27", List.of(slot("09:00", "10:00")))));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), past.errorCode());
        assertTrue(past.getMessage().contains("晚于当前时间"));
        // 结束早于开始 / 格式错误 / 批量超 31 天 / 单日超 20 个
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.schedules.addSlots(counselorUser,
                singleDay("2026-12-28", List.of(slot("10:00", "09:00"))))).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.schedules.addSlots(counselorUser,
                singleDay("2026/12/28", List.of(slot("10:00", "11:00"))))).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.schedules.addSlots(counselorUser,
                batch("2027-01-01", "2027-02-05", List.of(slot("10:00", "11:00"))))).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.schedules.addSlots(counselorUser,
                batch("2027-01-01", "2026-12-31", List.of(slot("10:00", "11:00"))))).errorCode());
    }

    @Test void userSlotsOnlyAvailableAndFuture() {
        LocalDateTime d27 = LocalDateTime.of(2026, 12, 27, 0, 0);
        LocalDateTime d28 = LocalDateTime.of(2026, 12, 28, 0, 0);
        stack.scheduleMapper.seedSlot(counselorId, "2026-12-27", d27.withHour(19), d27.withHour(20), "AVAILABLE");
        stack.scheduleMapper.seedSlot(counselorId, "2026-12-27", d27.withHour(20), d27.withHour(21), "BOOKED");
        stack.scheduleMapper.seedSlot(counselorId, "2026-12-28", d28.withHour(9), d28.withHour(10), "LOCKED");
        stack.scheduleMapper.seedSlot(counselorId, "2026-12-28", d28.withHour(14), d28.withHour(15), "AVAILABLE");
        stack.scheduleMapper.seedSlot(counselorId, "2026-12-26", d27.minusDays(1).withHour(14), d27.minusDays(1).withHour(15), "AVAILABLE");

        // TC-050：仅返回 AVAILABLE 且晚于当前时间（BOOKED / LOCKED / 过去时段不可选）
        Map<String, Object> res = stack.schedules.userSlots(counselorId, null, null);
        assertEquals(true, res.get("available"));
        assertNull(res.get("message"));
        List<Map<String, Object>> slots = list(res, "slots");
        assertEquals(2, slots.size());
        assertTrue(slots.stream().allMatch(s -> "AVAILABLE".equals(s.get("status"))));
        assertEquals("2026-12-27", slots.get(0).get("date"));
        assertEquals("19:00", slots.get(0).get("startTime"));
        assertEquals("2026-12-28", slots.get(1).get("date"));

        // 按日期范围过滤
        Map<String, Object> day28 = stack.schedules.userSlots(counselorId, "2026-12-28", "2026-12-28");
        assertEquals(1, list(day28, "slots").size());

        // TC-008：无可用时段 → 提示「暂无可约时间」
        long otherCounselor = stack.certifyCounselor(otherUser, "陈默", "上海", List.of("婚姻家庭")).id();
        Map<String, Object> empty = stack.schedules.userSlots(otherCounselor, null, null);
        assertEquals(false, empty.get("available"));
        assertEquals("暂无可约时间", empty.get("message"));
        assertTrue(list(empty, "slots").isEmpty());

        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.schedules.userSlots(999999L, null, null)).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.schedules.userSlots(counselorId, "2026-12-30", "2026-12-28")).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.schedules.userSlots(counselorId, "2026-01-01", "2026-12-31")).errorCode());
    }

    @Test void deleteSlotsRespectsStatusAndOwnership() {
        LocalDateTime d = LocalDateTime.of(2026, 12, 28, 0, 0);
        var available = stack.scheduleMapper.seedSlot(counselorId, "2026-12-28", d.withHour(9), d.withHour(10), "AVAILABLE");
        var booked = stack.scheduleMapper.seedSlot(counselorId, "2026-12-29", d.plusDays(1).withHour(9), d.plusDays(1).withHour(10), "BOOKED");

        // 已预约时段不可删，且整体不删除任何数据
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("ids", List.of(available.getId(), booked.getId()));
        ApiException ex = S4TestStack.expectApiError(() -> stack.schedules.deleteSlots(counselorUser, req));
        assertEquals(ErrorCode.ORDER_SLOT_UNAVAILABLE.name(), ex.errorCode());
        assertEquals(2, stack.scheduleMapper.slots.size());

        // 非本人不可删
        Map<String, Object> own = new LinkedHashMap<>();
        own.put("ids", List.of(available.getId()));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), S4TestStack.expectApiError(() -> stack.schedules.deleteSlots(otherUser, own)).errorCode());

        // 删除可用时段成功
        Map<String, Object> ok = stack.schedules.deleteSlots(counselorUser, own);
        assertEquals(1, ((Number) ok.get("deleted")).intValue());
        assertNull(stack.scheduleMapper.findById(available.getId()));

        // 按日期删除仅删除 AVAILABLE（BOOKED 保留）
        stack.scheduleMapper.seedSlot(counselorId, "2026-12-29", d.plusDays(1).withHour(14), d.plusDays(1).withHour(15), "AVAILABLE");
        Map<String, Object> byDate = new LinkedHashMap<>();
        byDate.put("date", "2026-12-29");
        Map<String, Object> res = stack.schedules.deleteSlots(counselorUser, byDate);
        assertEquals(1, ((Number) res.get("deleted")).intValue());
        assertNotNull(stack.scheduleMapper.findById(booked.getId()));
        assertEquals(1, stack.scheduleMapper.slots.size());

        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.schedules.deleteSlots(counselorUser, Map.of())).errorCode());
    }

    @Test void scheduleMonthAndPeriodGroups() {
        // TC-092：按上午 / 下午 / 晚上分组；卡片含时间段 + 状态（主题/来访者/方式字段占位 null，待订单模块接入）
        LocalDateTime d = LocalDateTime.of(2026, 12, 28, 0, 0);
        stack.scheduleMapper.seedSlot(counselorId, "2026-12-28", d.withHour(9), d.withHour(10), "AVAILABLE");
        stack.scheduleMapper.seedSlot(counselorId, "2026-12-28", d.withHour(14), d.withHour(15), "BOOKED");
        stack.scheduleMapper.seedSlot(counselorId, "2026-12-28", d.withHour(19), d.withHour(20), "AVAILABLE");
        stack.scheduleMapper.seedSlot(counselorId, "2026-12-29", d.plusDays(1).withHour(10), d.plusDays(1).withHour(11), "LOCKED");

        Map<String, Object> res = stack.schedules.schedule(counselorUser, "2026-12");
        assertEquals("2026-12", res.get("month"));
        @SuppressWarnings("unchecked")
        Map<String, Object> totals = (Map<String, Object>) res.get("totals");
        assertEquals(4, ((Number) totals.get("total")).intValue());
        assertEquals(2, ((Number) totals.get("available")).intValue());
        assertEquals(1, ((Number) totals.get("booked")).intValue());
        assertEquals(1, ((Number) totals.get("locked")).intValue());
        List<Map<String, Object>> days = list(res, "days");
        assertEquals(2, days.size());
        Map<String, Object> day1 = days.get(0);
        assertEquals("2026-12-28", day1.get("date"));
        assertEquals(3, ((Number) day1.get("total")).intValue());
        assertEquals(2, ((Number) day1.get("available")).intValue());
        @SuppressWarnings("unchecked")
        Map<String, List<Map<String, Object>>> groups = (Map<String, List<Map<String, Object>>>) day1.get("groups");
        assertEquals(1, groups.get("MORNING").size());
        assertEquals(1, groups.get("AFTERNOON").size());
        assertEquals(1, groups.get("EVENING").size());
        Map<String, Object> morning = groups.get("MORNING").get(0);
        assertEquals("09:00", morning.get("startTime"));
        assertEquals("10:00", morning.get("endTime"));
        assertEquals("MORNING", morning.get("period"));
        assertEquals("AVAILABLE", morning.get("status"));
        assertTrue(morning.containsKey("topic"));
        assertTrue(morning.containsKey("visitorNickname"));
        assertTrue(morning.containsKey("serviceMode"));
        assertEquals("BOOKED", groups.get("AFTERNOON").get(0).get("status"));
        assertNull(groups.get("AFTERNOON").get(0).get("topic"));

        // 默认当前月（2026-12）；非法 month 拒绝
        assertEquals("2026-12", stack.schedules.schedule(counselorUser, null).get("month"));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.schedules.schedule(counselorUser, "2026-13")).errorCode());
    }

    @Test void agreementsAndMinSessions() {
        // TC-051：平台约定默认开启（取消/延迟「提前 24 小时协商」）；自拟约定主题必填、说明 ≤300 字、可开关、minSessions
        Map<String, Object> initial = stack.schedules.agreements(counselorUser);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> platform = (List<Map<String, Object>>) initial.get("platform");
        assertEquals(2, platform.size());
        assertEquals("CANCEL", platform.get(0).get("type"));
        assertEquals(ScheduleService.PLATFORM_CANCEL_TEXT, platform.get(0).get("content"));
        assertEquals(true, platform.get(0).get("enabled"));
        assertEquals("DELAY", platform.get(1).get("type"));
        assertTrue(String.valueOf(platform.get(1).get("content")).contains("提前 24 小时"));
        assertEquals(List.of(), initial.get("customRules"));
        assertEquals(0, ((Number) initial.get("minSessionsRequired")).intValue());

        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("title", "家庭咨询需预约 2 节以上");
        rule.put("content", "家庭咨询建议连续预约 2 节及以上，以保证评估与干预的连续性。");
        rule.put("enabled", true);
        rule.put("minSessions", 2);
        Map<String, Object> saved = stack.schedules.saveAgreements(counselorUser, Map.of("customRules", List.of(rule)));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> custom = (List<Map<String, Object>>) saved.get("customRules");
        assertEquals(1, custom.size());
        assertEquals("家庭咨询需预约 2 节以上", custom.get(0).get("title"));
        assertEquals(2, ((Number) custom.get(0).get("minSessions")).intValue());
        assertEquals(true, custom.get(0).get("enabled"));
        assertEquals(2, ((Number) saved.get("minSessionsRequired")).intValue());
        // 平台约定不受自拟保存影响
        assertEquals(2, ((List<?>) saved.get("platform")).size());

        ScheduleService.MinSessionsCheck one = stack.schedules.checkMinSessions(counselorId, 1);
        assertEquals(2, one.required());
        assertFalse(one.satisfied());
        assertEquals("该咨询师要求至少预约 2 节", one.message());
        ScheduleService.MinSessionsCheck two = stack.schedules.checkMinSessions(counselorId, 2);
        assertTrue(two.satisfied());
        assertNull(two.message());

        // 开关关闭后不再生效
        Map<String, Object> disabled = new LinkedHashMap<>(rule);
        disabled.put("enabled", false);
        Map<String, Object> off = stack.schedules.saveAgreements(counselorUser, Map.of("rules", List.of(disabled)));
        assertEquals(1, ((List<?>) off.get("customRules")).size());
        assertEquals(0, ((Number) off.get("minSessionsRequired")).intValue());
        assertTrue(stack.schedules.checkMinSessions(counselorId, 1).satisfied());

        // 校验：主题必填、说明 ≤300 字、minSessions 1–20、最多 10 条
        Map<String, Object> noTitle = new LinkedHashMap<>();
        noTitle.put("title", " ");
        noTitle.put("content", "说明");
        ApiException titleEx = S4TestStack.expectApiError(() -> stack.schedules.saveAgreements(counselorUser, Map.of("customRules", List.of(noTitle))));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), titleEx.errorCode());
        assertTrue(titleEx.getMessage().contains("主题必填"));

        Map<String, Object> longContent = new LinkedHashMap<>();
        longContent.put("title", "长说明");
        longContent.put("content", "字".repeat(301));
        ApiException contentEx = S4TestStack.expectApiError(() -> stack.schedules.saveAgreements(counselorUser, Map.of("customRules", List.of(longContent))));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), contentEx.errorCode());
        assertTrue(contentEx.getMessage().contains("300"));

        Map<String, Object> badMin = new LinkedHashMap<>();
        badMin.put("title", "节数");
        badMin.put("minSessions", 0);
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.schedules.saveAgreements(counselorUser, Map.of("customRules", List.of(badMin)))).errorCode());

        // 校验失败不破坏已保存数据（仍为 1 条、关闭态）
        assertEquals(1, stack.scheduleMapper.listRules(counselorId).size());
        assertEquals(0, ((Number) stack.schedules.agreements(counselorUser).get("minSessionsRequired")).intValue());
    }
}