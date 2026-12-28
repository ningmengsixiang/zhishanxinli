package com.ruoyi.zhishan.visit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.visit.mapper.VisitorMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** TK-054 来访管理 L1：有服务关系列表/筛选/排序/快捷标签/分页与主页访问校验。 */
class VisitorServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T02:00:00Z"), ZoneOffset.UTC); // 上海 10:00
    private static final ZoneId SH = ZoneId.of("Asia/Shanghai");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 28);

    private VisitorMapper mapper;
    private CounselorMapper counselors;
    private VisitorService service;
    private final List<VisitorAggregateRow> rows = new ArrayList<>();

    @BeforeEach void setUp() {
        mapper = mock(VisitorMapper.class);
        counselors = mock(CounselorMapper.class);
        CounselorRow me = new CounselorRow();
        me.setId(12L);
        me.setUserId(26L);
        when(counselors.findByUserId(26L)).thenReturn(me);
        when(mapper.aggregateVisitors(12L)).thenReturn(rows);
        service = new VisitorService(mapper, counselors, CLOCK);
    }

    private static VisitorAggregateRow row(long id, String nickname, int total, int consult, int listening,
                                           int completed, int serving, int pending, int pendingEval, int canceled, int refunded,
                                           LocalDateTime lastService, LocalDateTime lastOrder) {
        VisitorAggregateRow r = new VisitorAggregateRow();
        r.setVisitorId(id);
        r.setNickname(nickname);
        r.setTotalOrders(total);
        r.setConsultOrders(consult);
        r.setListeningOrders(listening);
        r.setCompletedOrders(completed);
        r.setServingOrders(serving);
        r.setPendingOrders(pending);
        r.setPendingEvaluateOrders(pendingEval);
        r.setCanceledOrders(canceled);
        r.setRefundedOrders(refunded);
        r.setLastServiceAt(lastService);
        r.setLastOrderAt(lastOrder);
        return r;
    }

    private Map<String, Object> list(String keyword, String progress, String lastService, String tag, String sort, String cursor) {
        return service.visitors(26L, null, keyword, progress, lastService, tag, sort, cursor);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> items(Map<String, Object> out) {
        return (List<Map<String, Object>>) out.get("items");
    }

    @Test void tc095_listFiltersSortsAndShowsCardFields() {
        rows.add(row(101, "小夏", 2, 2, 0, 1, 1, 0, 0, 0, 0,
                LocalDateTime.of(2026, 12, 20, 10, 0), LocalDateTime.of(2026, 12, 26, 9, 0)));
        rows.add(row(102, "阿川", 1, 0, 1, 0, 0, 1, 0, 0, 0,
                null, LocalDateTime.of(2026, 12, 27, 9, 0)));
        rows.add(row(103, "老周", 3, 1, 2, 3, 0, 0, 0, 0, 0,
                LocalDateTime.of(2026, 10, 1, 10, 0), LocalDateTime.of(2026, 10, 2, 9, 0)));

        // 全部列表：默认按距上一次服务倒序（无服务记录排后），卡片字段齐全
        Map<String, Object> all = list(null, null, null, null, null, null);
        assertEquals(3, all.get("total"));
        List<Map<String, Object>> its = items(all);
        assertEquals(101L, its.get(0).get("visitorId"));
        assertEquals("小夏", its.get(0).get("nickname"));
        assertEquals(2L, its.get(0).get("totalOrders"));
        assertEquals(List.of("CONSULT"), its.get(0).get("bizTypes"));
        assertEquals(List.of("心理咨询"), its.get(0).get("bizTypeLabels"));
        assertEquals("SERVING", its.get(0).get("progress"));
        assertEquals("服务中", its.get(0).get("progressLabel"));
        assertEquals(8, its.get(0).get("lastServiceDays"));
        assertEquals("8天前", its.get(0).get("lastServiceLabel"));
        assertTrue(((List<?>) its.get(0).get("quickTags")).toString().contains("IN_SERVICE"));
        assertEquals(103L, its.get(1).get("visitorId"));
        assertEquals(102L, its.get(2).get("visitorId"));
        assertNull(its.get(2).get("lastServiceAt"));
        assertEquals("暂无服务记录", its.get(2).get("lastServiceLabel"));

        // 履约进度筛选：待服务 / 已完成
        assertEquals(List.of(102L), items(list(null, "PENDING_SERVICE", null, null, null, null)).stream().map(m -> m.get("visitorId")).toList());
        assertEquals(List.of(103L), items(list(null, "COMPLETED", null, null, null, null)).stream().map(m -> m.get("visitorId")).toList());

        // 距上一次服务：7D / 30D / ABOVE_30D / NEVER
        assertEquals(List.of(), items(list(null, null, "7D", null, null, null)).stream().map(m -> m.get("visitorId")).toList());
        assertEquals(List.of(101L), items(list(null, null, "30D", null, null, null)).stream().map(m -> m.get("visitorId")).toList());
        assertEquals(List.of(103L), items(list(null, null, "ABOVE_30D", null, null, null)).stream().map(m -> m.get("visitorId")).toList());
        assertEquals(List.of(102L), items(list(null, null, "NEVER", null, null, null)).stream().map(m -> m.get("visitorId")).toList());

        // 快捷标签：新来访 / 复购 / 久未见
        assertEquals(List.of(102L), items(list(null, null, null, "NEW_VISITOR", null, null)).stream().map(m -> m.get("visitorId")).toList());
        assertEquals(List.of(101L, 103L), items(list(null, null, null, "REPEAT_VISITOR", null, null)).stream().map(m -> m.get("visitorId")).toList());
        assertEquals(List.of(103L), items(list(null, null, null, "LONG_TIME_NO_SEE", null, null)).stream().map(m -> m.get("visitorId")).toList());

        // 关键词（昵称/来访者 ID）
        assertEquals(List.of(101L), items(list("小夏", null, null, null, null, null)).stream().map(m -> m.get("visitorId")).toList());
        assertEquals(List.of(102L), items(list("102", null, null, null, null, null)).stream().map(m -> m.get("visitorId")).toList());

        // 排序：总订单数倒序
        assertEquals(List.of(103L, 101L, 102L), items(list(null, null, null, null, "TOTAL_ORDERS_DESC", null)).stream().map(m -> m.get("visitorId")).toList());

        // quickTags 计数：全部 3；服务中 1；待服务 1；新来访 1；复购 2；近30天服务 1；久未见 1；未完成服务 1
        List<Map<String, Object>> qt = (List<Map<String, Object>>) all.get("quickTags");
        assertEquals(3, qt.get(0).get("count"));
        assertEquals(1, qt.stream().filter(m -> "IN_SERVICE".equals(m.get("key"))).findFirst().orElseThrow().get("count"));
        assertEquals(2, qt.stream().filter(m -> "REPEAT_VISITOR".equals(m.get("key"))).findFirst().orElseThrow().get("count"));
        assertEquals(1, qt.stream().filter(m -> "NEVER_COMPLETED".equals(m.get("key"))).findFirst().orElseThrow().get("count"));
    }

    @Test void tc095_paginationCursorAndInvalidParams() {
        for (int i = 0; i < 25; i++) {
            rows.add(row(200 + i, "来访" + i, 1, 1, 0, 1, 0, 0, 0, 0, 0,
                    LocalDateTime.of(2026, 12, 1, 10, 0).plusDays(i), LocalDateTime.of(2026, 12, 1, 10, 0).plusDays(i)));
        }
        Map<String, Object> page1 = list(null, null, null, null, "TOTAL_ORDERS_DESC", null);
        assertEquals(20, items(page1).size());
        assertEquals(25, page1.get("total"));
        assertEquals("v:20", page1.get("nextCursor"));
        Map<String, Object> page2 = list(null, null, null, null, "TOTAL_ORDERS_DESC", "v:20");
        assertEquals(5, items(page2).size());
        assertNull(page2.get("nextCursor"));

        // 非法筛选/排序/游标 → 400 COMMON_PARAM_INVALID
        ApiException e1 = assertThrows(ApiException.class, () -> list(null, "BAD", null, null, null, null));
        assertEquals(400, e1.httpStatus());
        assertEquals("COMMON_PARAM_INVALID", e1.errorCode());
        ApiException e2 = assertThrows(ApiException.class, () -> list(null, null, "BAD", null, null, null));
        assertEquals(400, e2.httpStatus());
        ApiException e3 = assertThrows(ApiException.class, () -> list(null, null, null, "BAD", null, null));
        assertEquals(400, e3.httpStatus());
        ApiException e4 = assertThrows(ApiException.class, () -> list(null, null, null, null, "BAD", null));
        assertEquals(400, e4.httpStatus());
        ApiException e5 = assertThrows(ApiException.class, () -> list(null, null, null, null, null, "x:1"));
        assertEquals(400, e5.httpStatus());
    }

    @Test void tc095_detailReturnsHistoryAndHidden404ForUnrelatedVisitor() {
        VisitorAggregateRow detailRow = row(101, "小夏", 2, 2, 0, 1, 0, 0, 0, 0, 0,
                LocalDateTime.of(2026, 12, 20, 10, 0), LocalDateTime.of(2026, 12, 26, 9, 0));
        detailRow.setTotalPaidCent(50000L);
        rows.add(detailRow);
        VisitorOrderRow o = new VisitorOrderRow();
        o.setOrderId(9001L);
        o.setOrderNo("ORD-9001");
        o.setType("CONSULT");
        o.setServiceMode("VIDEO");
        o.setStatus("COMPLETED");
        o.setPaidAmountCent(50000L);
        o.setCreatedAt(LocalDateTime.of(2026, 12, 19, 9, 0));
        o.setPaidAt(LocalDateTime.of(2026, 12, 19, 9, 5));
        o.setCompletedAt(LocalDateTime.of(2026, 12, 20, 10, 0));
        o.setEvaluationRating(5);
        when(mapper.listVisitorOrders(12L, 101L)).thenReturn(List.of(o));
        VisitorRecordRow rec = new VisitorRecordRow();
        rec.setRecordId(3L); rec.setOrderId(9001L); rec.setSubmittedAt(LocalDateTime.of(2026, 12, 20, 10, 5));
        when(mapper.listVisitorRecords(12L, 101L)).thenReturn(List.of(rec));
        VisitorEvaluationRow ev = new VisitorEvaluationRow();
        ev.setEvaluationId(4L); ev.setOrderId(9001L); ev.setRating(5); ev.setTags("[\"专业耐心\",\"思路清晰\"]");
        ev.setContent("很有帮助"); ev.setAnonymousFlag(0); ev.setCreatedAt(LocalDateTime.of(2026, 12, 20, 11, 0));
        when(mapper.listVisitorEvaluations(12L, 101L)).thenReturn(List.of(ev));

        Map<String, Object> detail = service.visitors(26L, 101L, null, null, null, null, null, null);
        assertEquals(101L, detail.get("visitorId"));
        assertEquals("小夏", ((Map<?, ?>) detail.get("profile")).get("nickname"));
        Map<?, ?> stats = (Map<?, ?>) detail.get("stats");
        assertEquals(2L, stats.get("totalOrders"));
        assertEquals(50000L, stats.get("totalPaidCent"));
        List<Map<String, Object>> orders = (List<Map<String, Object>>) detail.get("orders");
        assertEquals(9001L, orders.get(0).get("orderId"));
        assertEquals("已完成", orders.get(0).get("statusLabel"));
        assertEquals("视频", orders.get(0).get("serviceModeLabel"));
        assertEquals(5, orders.get(0).get("evaluationRating"));
        List<?> records = (List<?>) detail.get("records");
        assertEquals(1, records.size());
        List<?> evaluations = (List<?>) detail.get("evaluations");
        assertEquals(1, evaluations.size());
        assertEquals(List.of("专业耐心", "思路清晰"), ((Map<?, ?>) evaluations.get(0)).get("tags"));

        // 无服务关系来访者：404 隐藏，不泄露对象是否存在
        ApiException hidden = assertThrows(ApiException.class,
                () -> service.visitors(26L, 999L, null, null, null, null, null, null));
        assertEquals(404, hidden.httpStatus());
        assertEquals("AUTH_FORBIDDEN", hidden.errorCode());
        assertEquals("资源不存在", hidden.getMessage());
        assertThrows(ApiException.class, () -> service.visitors(26L, 0L, null, null, null, null, null, null));

        // 非咨询师：403 AUTH_FORBIDDEN
        when(counselors.findByUserId(anyLong())).thenReturn(null);
        ApiException denied = assertThrows(ApiException.class,
                () -> service.visitors(88L, null, null, null, null, null, null, null));
        assertEquals(403, denied.httpStatus());
        assertEquals("AUTH_FORBIDDEN", denied.errorCode());
    }
}
