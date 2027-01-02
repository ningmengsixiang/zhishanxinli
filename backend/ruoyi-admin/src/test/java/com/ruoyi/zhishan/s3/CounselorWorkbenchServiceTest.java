package com.ruoyi.zhishan.s3;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** TK-010 / TC-091 / TC-096：工作台聚合（三开关、待办、今日预计收益、指标）、聊天设置。 */
class CounselorWorkbenchServiceTest {
    private S3TestStack stack;
    private long userId;
    private long counselorId;

    @BeforeEach void setUp() {
        stack = new S3TestStack();
        userId = stack.newUser("13800001234");
        counselorId = stack.counselors.ensureForUser(userId).id();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> entries(Map<String, Object> wb) {
        return (List<Map<String, Object>>) wb.get("entries");
    }

    @SuppressWarnings("unchecked")
    private static List<String> entryKeys(Map<String, Object> wb) {
        return entries(wb).stream().map(e -> String.valueOf(e.get("key"))).toList();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> mapOf(Map<String, Object> wb, String key) {
        return (Map<String, Object>) wb.get(key);
    }

    private void approveCertifications() {
        Map<String, Object> real = new LinkedHashMap<>();
        real.put("type", "REAL_NAME");
        real.put("payload", CounselorCertificationServiceTest.realNamePayload());
        long realId = ((Number) stack.certs.submit(userId, real).get("recordId")).longValue();
        stack.certs.approve(realId, 9001);
        Map<String, Object> pro = new LinkedHashMap<>();
        pro.put("type", "COUNSELOR");
        pro.put("payload", CounselorCertificationServiceTest.professionalPayload("心理咨询师证书"));
        long proId = ((Number) stack.certs.submit(userId, pro).get("recordId")).longValue();
        stack.certs.approve(proId, 9001);
    }

    @Test void tc091_closingListenSwitchHidesListeningEntryAndStopsListeningDispatch() {
        approveCertifications();
        stack.workbenchMapper.pendingPay = 2;
        stack.workbenchMapper.pendingConsult = 3;
        stack.workbenchMapper.pendingEvaluate = 1;
        stack.workbenchMapper.allOrders = 9;
        stack.workbenchMapper.listening = 4;
        stack.workbenchMapper.todayIncomeCent = 28500;
        stack.workbenchMapper.todayConsults = 2;

        Map<String, Object> opened = stack.workbench.workbench(userId);
        assertEquals("ONLINE".equals(opened.get("workStatus")) ? "ONLINE" : "OFFLINE", opened.get("workStatus"));
        assertTrue(entries(opened).isEmpty(), "默认三开关全部关闭，不展示接单入口");

        stack.counselors.updateWorkStatus(counselorId, "ONLINE", true, true, true);
        Map<String, Object> allOn = stack.workbench.workbench(userId);
        assertEquals("ONLINE", allOn.get("workStatus"));
        assertEquals(List.of("PENDING_PAY", "PENDING_CONSULT", "PENDING_EVALUATE", "ALL_ORDERS", "VISITORS",
                "DISPATCH_RECORDS", "LISTENING_ORDERS"), entryKeys(allOn));
        assertEquals(true, mapOf(allOn, "accepting").get("consult"));
        assertEquals(true, mapOf(allOn, "accepting").get("listen"));
        assertEquals(true, mapOf(allOn, "accepting").get("dispatch"));
        // 待办计数与今日预计收益
        Map<String, Object> todos = mapOf(allOn, "todos");
        assertEquals(2, todos.get("pendingPay"));
        assertEquals(3, todos.get("pendingConsult"));
        assertEquals(1, todos.get("pendingEvaluate"));
        assertEquals(9, todos.get("allOrders"));
        assertEquals(4, todos.get("listeningOrders"));
        Map<String, Object> today = mapOf(allOn, "today");
        assertEquals(28500L, today.get("todayIncomeCent"));
        assertEquals("285.00", today.get("todayIncomeYuan"));
        assertEquals(2, today.get("consultCount"));
        assertEquals(0, today.get("profileVisitors"));
        // 咨询数据指标 3 项 + 常用功能 7 项
        assertEquals(3, ((List<?>) allOn.get("metrics")).size());
        assertEquals(7, ((List<?>) allOn.get("commonFunctions")).size());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> metrics = (List<Map<String, Object>>) allOn.get("metrics");
        assertEquals("FIRST_ORDER_DROP_RATE", metrics.get(0).get("key"));
        assertNull(metrics.get(0).get("value"), "订单 / IM / 评价未建，指标不伪造数值");

        // 关闭「倾听」分开关
        stack.counselors.updateWorkStatus(counselorId, null, null, false, null);
        Map<String, Object> listenedOff = stack.workbench.workbench(userId);
        assertFalse(entryKeys(listenedOff).contains("LISTENING_ORDERS"), "关闭倾听后不再展示倾听订单入口");
        assertTrue(entryKeys(listenedOff).containsAll(List.of("PENDING_PAY", "DISPATCH_RECORDS")));
        assertEquals(false, mapOf(listenedOff, "accepting").get("listen"), "关闭倾听后不再接收倾听派单");
        assertEquals(true, mapOf(listenedOff, "accepting").get("consult"));
        assertEquals(4, mapOf(listenedOff, "todos").get("listeningOrders"), "历史待办计数仍可查");
        assertEquals(false, mapOf(listenedOff, "switches").get("switchListen"));
        assertEquals(true, mapOf(listenedOff, "switches").get("switchConsult"));

        // 关闭派单开关 → 派单记录入口隐藏
        stack.counselors.updateWorkStatus(counselorId, null, null, null, false);
        assertFalse(entryKeys(stack.workbench.workbench(userId)).contains("DISPATCH_RECORDS"));
    }

    @Test void uncertifiedCounselorCannotAcceptOrdersEvenWhenOnline() {
        stack.counselors.updateWorkStatus(counselorId, "ONLINE", true, true, true);
        Map<String, Object> wb = stack.workbench.workbench(userId);
        assertEquals(false, mapOf(wb, "accepting").get("consult"));
        assertEquals(false, mapOf(wb, "accepting").get("listen"));
        assertEquals(false, mapOf(wb, "accepting").get("dispatch"));
        Map<String, Object> cert = mapOf(wb, "certification");
        assertEquals(false, cert.get("canReceiveDispatch"));
        assertEquals(false, cert.get("canListProduct"));

        stack.counselors.updateWorkStatus(counselorId, "BUSY", null, null, null);
        Map<String, Object> busy = stack.workbench.workbench(userId);
        assertEquals("BUSY", busy.get("workStatus"));
        assertEquals(false, mapOf(busy, "accepting").get("consult"));
    }

    @Test void tc096_chatSettingsTogglePresaleAndMessageNotify() {
        Map<String, Object> initial = stack.workbench.workbench(userId);
        assertEquals(false, mapOf(initial, "chatSettings").get("presaleEnabled"));
        assertEquals(true, mapOf(initial, "chatSettings").get("messageNotify"));

        stack.counselors.updateChatSettings(counselorId, true, null);
        Map<String, Object> afterPresale = stack.workbench.workbench(userId);
        assertEquals(true, mapOf(afterPresale, "chatSettings").get("presaleEnabled"));
        assertEquals(true, mapOf(afterPresale, "chatSettings").get("messageNotify"));

        stack.counselors.updateChatSettings(counselorId, null, false);
        Map<String, Object> afterNotifyOff = stack.workbench.workbench(userId);
        assertEquals(false, mapOf(afterNotifyOff, "chatSettings").get("messageNotify"));
        assertEquals(false, stack.counselors.isMessageNotifyEnabled(counselorId), "关闭新消息提醒后通知模块不再推送");
        assertEquals(true, mapOf(afterNotifyOff, "chatSettings").get("presaleEnabled"), "未传字段保持不变");
    }

    @Test void workStatusAndChatSettingsValidateInput() {
        ApiException empty = S3TestStack.expectApiError(
                () -> stack.counselors.updateWorkStatus(counselorId, null, null, null, null));
        assertEquals("COMMON_PARAM_INVALID", empty.errorCode());
        assertEquals("工作状态取值不合法（ONLINE / BUSY / OFFLINE）", S3TestStack.expectApiError(
                () -> stack.counselors.updateWorkStatus(counselorId, "AWAY", null, null, null)).getMessage());
        assertEquals("缺少可更新字段（presaleEnabled、messageNotify、firstReply、offlineReply 等）", S3TestStack.expectApiError(
                () -> stack.counselors.updateChatSettings(counselorId, null, null)).getMessage());
    }
}