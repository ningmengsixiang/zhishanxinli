package com.ruoyi.zhishan.m6;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.listen.DispatchRecordRow;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.s4.S4TestStack;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M6 L1 目录：API-LISTEN-01 倾诉列表与筛选 / API-LISTEN-02 详情与服务包（TK-032 / TC-026）。 */
class ListeningCatalogServiceTest {
    private M6TestStack s;
    private CounselorAccount c1;
    private CounselorAccount c2;
    private CounselorAccount c3;

    @BeforeEach void setUp() {
        s = new M6TestStack();
        c1 = s.newListeningCounselor("13900006101", "苏清和");
        s.setMeta(c1.id(), "FEMALE", "AGE_26_35", "硕士", "4.9", "120");
        s.seedPackage(c1.id(), "静听 25 分钟", 0L, 25, true);
        s.seedPackage(c1.id(), "深度倾诉 25 分钟", 5000L, 25, false);

        c2 = s.newListeningCounselor("13900006102", "周予安");
        s.setMeta(c2.id(), "MALE", "AGE_36_45", "本科", "4.7", "80");
        s.m4.im3.m2.s4.counselors.updateSpecialties(c2.id(), List.of("亲子教育", "情绪压力"));
        s.seedPackage(c2.id(), "暖心倾诉 30 分钟", 3000L, 30, false);

        c3 = s.newListeningCounselor("13900006103", "林晚");
        s.setMeta(c3.id(), "FEMALE", "AGE_26_35", "本科", "5.0", "10");
        s.seedPackage(c3.id(), "公益倾听 25 分钟", 2000L, 25, true);
        s.setWorkStatus(c3.id(), "BUSY");
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> items(Map<String, Object> out) {
        return (List<Map<String, Object>>) out.get("items");
    }

    private static List<Long> ids(Map<String, Object> out) {
        return items(out).stream().map(m -> ((Number) m.get("counselorId")).longValue()).toList();
    }

    @Test void filtersOnlyVisibleListeningCounselorsAndSupportsSortAndPaging() {
        // 非倾听师（无 LISTENER 认证 / switch_listen=false）与离线倾听师不可见
        CounselorAccount notListening = s.m4.newCounselor("13900006104", "普通咨询师");
        s.seedPackage(notListening.id(), "普通包", 1000L, 25, false);
        CounselorAccount offline = s.newListeningCounselor("13900006105", "离线倾听师");
        s.seedPackage(offline.id(), "离线包", 1000L, 25, false);
        s.setWorkStatus(offline.id(), "OFFLINE");

        Map<String, Object> all = s.catalog.list(null, null, null, null, null);
        assertEquals(3L, all.get("total"));
        assertEquals(10, all.get("pageSize"));
        assertEquals("COMPREHENSIVE", all.get("sort"));
        assertNull(all.get("nextCursor"));
        // 综合排序：在线优先（评分→服务人次），忙碌中排后
        assertEquals(List.of(c1.id(), c2.id(), c3.id()), ids(all));

        Map<String, Object> first = items(all).get(0);
        assertEquals("苏清和", first.get("name"));
        assertEquals("ONLINE", first.get("workStatus"));
        assertEquals("在线", first.get("workStatusLabel"));
        assertEquals(true, first.get("canInitiate"));
        assertEquals(0L, ((Number) first.get("priceCent")).longValue());
        assertEquals(25, ((Number) first.get("durationMin")).intValue());
        assertEquals(2, ((Number) first.get("packageCount")).intValue());
        assertEquals("4.9", first.get("rating"));
        assertEquals(120, ((Number) first.get("serviceCount")).intValue());
        assertEquals("AGE_26_35", first.get("ageRange"));
        assertEquals("硕士", first.get("education"));
        assertEquals("FEMALE", first.get("gender"));
        assertTrue(((List<?>) first.get("specialties")).contains("情绪压力"));
        assertNull(first.get("responseRate"));
        assertEquals(0, ((Number) first.get("welfareCount")).intValue());

        Map<String, Object> busy = items(all).get(2);
        assertEquals("BUSY", busy.get("workStatus"));
        assertEquals("忙碌中", busy.get("workStatusLabel"));
        assertEquals(false, busy.get("canInitiate"));

        // 价格排序（取各倾听师最低上架服务包价格）
        assertEquals(List.of(c1.id(), c3.id(), c2.id()), ids(s.catalog.list("PRICE_ASC", null, null, null, null)));
        assertEquals(List.of(c2.id(), c3.id(), c1.id()), ids(s.catalog.list("PRICE_DESC", null, null, null, null)));
        // 评分排序
        assertEquals(List.of(c3.id(), c1.id(), c2.id()), ids(s.catalog.list("RATING_DESC", null, null, null, null)));
        assertEquals(List.of(c1.id(), c2.id(), c3.id()), ids(s.catalog.list("综合排序", null, null, null, null)));

        // 性别 / 年龄段 / 擅长方向（多选任一命中）
        assertEquals(List.of(c1.id(), c3.id()), ids(s.catalog.list(null, "FEMALE", null, null, null)));
        assertEquals(List.of(c2.id()), ids(s.catalog.list(null, "MALE", null, null, null)));
        assertEquals(List.of(c2.id()), ids(s.catalog.list(null, null, "AGE_36_45", null, null)));
        assertEquals(List.of(c2.id()), ids(s.catalog.list(null, null, null, "亲子教育", null)));
        assertEquals(3L, s.catalog.list(null, null, null, "情绪压力,亲子教育", null).get("total"));

        // 分页 l:<offset>
        Map<String, Object> page2 = s.catalog.list(null, null, null, null, "l:2");
        assertEquals(3L, page2.get("total"));
        assertEquals(List.of(c3.id()), ids(page2));
        assertNull(page2.get("nextCursor"));

        // 参数校验
        assertEquals("COMMON_PARAM_INVALID", S4TestStack.expectApiError(() -> s.catalog.list("UNKNOWN", null, null, null, null)).errorCode());
        assertEquals("COMMON_PARAM_INVALID", S4TestStack.expectApiError(() -> s.catalog.list(null, "OTHER", null, null, null)).errorCode());
        assertEquals("COMMON_PARAM_INVALID", S4TestStack.expectApiError(() -> s.catalog.list(null, null, "AGE_99", null, null)).errorCode());
        assertEquals("COMMON_PARAM_INVALID", S4TestStack.expectApiError(() -> s.catalog.list(null, null, null, null, "x:1")).errorCode());
        assertEquals("COMMON_PARAM_INVALID", S4TestStack.expectApiError(() -> s.catalog.list(null, null, null, null, "l:-1")).errorCode());
    }

    @Test void detailReturnsPackagesCertificatesEvaluationsAndStats() {
        // c1：两条派单（接单成功 1 + 超时失败 1 + 等待 1）→ 响应率 50%；一笔已完成 0 元倾听订单 → 公益解答 1 次
        insertDispatch(c1.id(), 501L, DispatchRecordRow.STATUS_ACCEPTED);
        insertDispatch(c1.id(), 502L, DispatchRecordRow.STATUS_FAILED_TIMEOUT);
        insertDispatch(c1.id(), 503L, DispatchRecordRow.STATUS_WAITING);
        OrderRow welfareDone = new OrderRow();
        welfareDone.setType("LISTENING");
        welfareDone.setOrderNo("LS-DONE-1");
        welfareDone.setUserId(1001L);
        welfareDone.setCounselorId(c1.id());
        welfareDone.setStatus("COMPLETED");
        welfareDone.setPaidAmountCent(0L);
        welfareDone.setVersion(0);
        welfareDone.setCreatedAt(s.nowLocal());
        welfareDone.setUpdatedAt(s.nowLocal());
        s.m4.im3.m2.orderMapper.insert(welfareDone);

        Map<String, Object> detail = s.catalog.detail(c1.id());
        assertEquals(c1.id(), ((Number) detail.get("counselorId")).longValue());
        assertEquals("苏清和", detail.get("name"));
        assertEquals(true, detail.get("canInitiate"));
        assertEquals(50, ((Number) detail.get("responseRate")).intValue());
        assertEquals(1, ((Number) detail.get("welfareCount")).intValue());
        assertEquals("专注心理咨询多年", detail.get("bio"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> pkgs = (List<Map<String, Object>>) detail.get("packages");
        assertEquals(2, pkgs.size());
        assertEquals(0L, ((Number) pkgs.get(0).get("priceCent")).longValue());
        assertEquals(true, pkgs.get(0).get("isWelfare"));
        assertEquals(25, ((Number) pkgs.get(0).get("durationMin")).intValue());
        assertEquals(5000L, ((Number) pkgs.get(1).get("priceCent")).longValue());
        assertEquals("深度倾诉 25 分钟", pkgs.get(1).get("name"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> certs = (List<Map<String, Object>>) detail.get("certificates");
        assertTrue(certs.stream().anyMatch(c -> "LISTENER".equals(c.get("type")) && "倾听师".equals(c.get("label"))));
        assertTrue(certs.stream().anyMatch(c -> "REAL_NAME".equals(c.get("type"))));

        @SuppressWarnings("unchecked")
        Map<String, Object> evaluations = (Map<String, Object>) detail.get("evaluations");
        assertEquals(0, ((Number) evaluations.get("total")).intValue());
        assertNotNull(evaluations.get("items"));

        // 忙碌中可查看详情但不可发起
        Map<String, Object> busyDetail = s.catalog.detail(c3.id());
        assertEquals(false, busyDetail.get("canInitiate"));
        assertEquals("忙碌中", busyDetail.get("workStatusLabel"));

        // 非倾听师（离线 / 普通咨询师 / 不存在）→ 400
        CounselorAccount offline = s.newListeningCounselor("13900006106", "离线");
        s.setWorkStatus(offline.id(), "OFFLINE");
        ApiException e1 = S4TestStack.expectApiError(() -> s.catalog.detail(offline.id()));
        assertEquals("COMMON_PARAM_INVALID", e1.errorCode());
        assertEquals("倾诉师不存在", e1.getMessage());
        ApiException e2 = S4TestStack.expectApiError(() -> s.catalog.detail(999999L));
        assertEquals("COMMON_PARAM_INVALID", e2.errorCode());
    }

    private void insertDispatch(long counselorId, long orderId, String status) {
        DispatchRecordRow d = new DispatchRecordRow();
        d.setOrderId(orderId);
        d.setCounselorId(counselorId);
        d.setStatus(status);
        d.setTimeoutAt(s.nowLocal().plusSeconds(60));
        d.setCreatedAt(s.nowLocal());
        s.listenMapper.insertDispatch(d);
    }
}