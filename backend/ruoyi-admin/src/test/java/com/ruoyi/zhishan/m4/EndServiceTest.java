package com.ruoyi.zhishan.m4;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.ImMessageRow;
import com.ruoyi.zhishan.order.NotificationRow;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M4 L1：结束服务与咨询记录（TK-030；API-SESSION-12 / API-ORDER-09 / 10；TC-END-01）。 */
class EndServiceTest {
    private M4TestStack s;
    private long user;
    private CounselorAccount counselor;
    private M4TestStack.Seeded seeded;

    @BeforeEach void setUp() {
        s = new M4TestStack();
        user = s.newUser("13800004301");
        counselor = s.newCounselor("13900004301", "温以宁");
        seeded = s.seedServing(user, counselor, 50);
    }

    private Map<String, Object> body(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }

    private void expect(String code, org.junit.jupiter.api.function.Executable ex) {
        ApiException e = assertThrows(ApiException.class, ex);
        assertEquals(code, e.errorCode());
    }

    private Map<String, Object> validPayload() {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("clientName", "张三");
        p.put("gender", "男");
        p.put("age", 28);
        p.put("occupation", "工程师");
        p.put("maritalStatus", "未婚");
        p.put("familyBackground", "家庭关系和睦，近期工作压力较大");
        p.put("topic", "职业压力");
        p.put("problemDesc", "近一月入睡困难，工作焦虑");
        p.put("summary", "本次咨询完成压力来源梳理与放松训练，来访者配合良好");
        return p;
    }

    // ------------------------------------------------------------------ 结束服务

    @Test void consultOrderOnlyCounselorCanEnd() {
        expect("AUTH_FORBIDDEN", () -> s.endService.end(user, seeded.sessionId()));
        Map<String, Object> out = s.endService.end(counselor.userId(), seeded.sessionId());
        assertEquals("ENDED", out.get("status"));
        assertEquals(true, out.get("readOnly"));
        assertEquals("COUNSELOR_ENDED", out.get("endReason"));
        assertEquals("PENDING_EVALUATE", out.get("orderStatus"));
        assertEquals(true, out.get("evaluationAvailable"));

        ImConversationRow c = s.conv(seeded.sessionId());
        assertEquals(ImConversationRow.STATUS_ENDED, c.getStatus());
        assertTrue(c.getReadOnly());
        assertEquals("COUNSELOR_ENDED", c.getEndReason());
        assertEquals("PENDING_EVALUATE", s.order(seeded.orderId()).getStatus());
        assertEquals("DONE", s.im3.m2.orderMapper.findAppointment(seeded.appointmentId()).getStatus());
        List<ImMessageRow> msgs = s.im3.imMapper.messagesOf(seeded.sessionId());
        assertEquals("服务已结束，会话已转为只读", msgs.get(msgs.size() - 1).getContent());
        assertEquals(1, s.im3.m2.orderMapper.notifications.size());
        NotificationRow n = s.im3.m2.orderMapper.notifications.get(0);
        assertEquals("SERVICE_ENDED", n.getType());
        assertEquals(user, n.getUserId());
        // 结束后再结束 → 只读冲突
        expect("SESSION_READ_ONLY", () -> s.endService.end(counselor.userId(), seeded.sessionId()));
    }

    @Test void listeningOrderBothPartiesCanEnd() {
        long user2 = s.newUser("13800004302");
        CounselorAccount counselor2 = s.newCounselor("13900004302", "白芷柔");
        M4TestStack.Seeded listening = s.seedListeningServing(user2, counselor2, 25);
        Map<String, Object> out = s.endService.end(user2, listening.sessionId());
        assertEquals("USER_ENDED", out.get("endReason"));
        assertEquals("PENDING_EVALUATE", s.order(listening.orderId()).getStatus());
        assertEquals(ImConversationRow.STATUS_ENDED, s.conv(listening.sessionId()).getStatus());

        M4TestStack.Seeded listening2 = s.seedListeningServing(user2, counselor2, 25);
        Map<String, Object> out2 = s.endService.end(counselor2.userId(), listening2.sessionId());
        assertEquals("COUNSELOR_ENDED", out2.get("endReason"));
        assertEquals("PENDING_EVALUATE", s.order(listening2.orderId()).getStatus());
    }

    @Test void endValidatesStateAndParticipation() {
        M4TestStack.Seeded pending = s.seedConsult(user, counselor, "CONFIRMED", s.nowLocal().plusHours(1), 50, ImConversationRow.STATUS_PENDING);
        expect("CALL_OUTSIDE_SERVICE", () -> s.endService.end(counselor.userId(), pending.sessionId()));
        long stranger = s.newUser("13800004303");
        expect("AUTH_FORBIDDEN", () -> s.endService.end(stranger, seeded.sessionId()));
        long presale = s.im3.seedPresale(user, counselor.id());
        expect("COMMON_PARAM_INVALID", () -> s.endService.end(counselor.userId(), presale));
    }

    @Test void endCancelsPendingExtraAndActiveCall() {
        Map<String, Object> extra = s.extraTime.request(user, seeded.sessionId(), body("minutes", 15));
        Map<String, Object> call = s.calls.startCall(user, seeded.sessionId(), body("callType", "VOICE"));
        long callId = Long.parseLong(String.valueOf(call.get("callId")));
        s.calls.hangup(counselor.userId(), body("callId", callId, "action", "ACCEPT"));
        s.advanceSeconds(20);
        s.endService.end(counselor.userId(), seeded.sessionId());
        assertEquals("CANCELED", s.servingMapper.findExtra(Long.parseLong(String.valueOf(extra.get("requestId")))).getStatus());
        assertEquals("ENDED", s.servingMapper.findCall(callId).getStatus());
        assertEquals(20, Integer.parseInt(s.servingMapper.findCall(callId).getBillableSec()));
    }

    // ------------------------------------------------------------------ 咨询记录

    @Test void submitRecordByCounselorEndsServiceAndTransitionsOrder() {
        Map<String, Object> out = s.endService.submitRecord(counselor.userId(), seeded.orderId(),
                body("appointmentId", seeded.appointmentId(), "payload", validPayload()));
        assertNotNull(out.get("recordId"));
        assertEquals("PENDING_EVALUATE", out.get("orderStatus"));
        assertEquals(true, out.get("evaluationAvailable"));
        assertEquals(1, s.servingMapper.records.size());
        assertEquals("PENDING_EVALUATE", s.order(seeded.orderId()).getStatus());
        ImConversationRow c = s.conv(seeded.sessionId());
        assertEquals(ImConversationRow.STATUS_ENDED, c.getStatus());
        assertEquals("COUNSELOR_ENDED", c.getEndReason());
        // 同一预约重复提交 → 冲突
        expect("ORDER_STATE_CONFLICT", () -> s.endService.submitRecord(counselor.userId(), seeded.orderId(),
                body("appointmentId", seeded.appointmentId(), "payload", validPayload())));
    }

    @Test void submitRecordWithoutAppointmentIdPicksServingAppointment() {
        Map<String, Object> out = s.endService.submitRecord(counselor.userId(), seeded.orderId(), body("payload", validPayload()));
        assertEquals(seeded.appointmentId(), out.get("appointmentId"));
    }

    @Test void submitRecordValidatesOwnerPayloadAndState() {
        // 非本订单咨询师
        CounselorAccount other = s.newCounselor("13900004304", "他方咨询师");
        expect("AUTH_FORBIDDEN", () -> s.endService.submitRecord(other.userId(), seeded.orderId(), body("payload", validPayload())));
        // 用户不能提交
        expect("AUTH_FORBIDDEN", () -> s.endService.submitRecord(user, seeded.orderId(), body("payload", validPayload())));
        // 缺 payload
        expect("COMMON_PARAM_INVALID", () -> s.endService.submitRecord(counselor.userId(), seeded.orderId(), body()));
        // 缺必填字段
        Map<String, Object> bad = validPayload();
        bad.remove("summary");
        expect("COMMON_PARAM_INVALID", () -> s.endService.submitRecord(counselor.userId(), seeded.orderId(), body("payload", bad)));
        // 不存在的预约
        expect("COMMON_PARAM_INVALID", () -> s.endService.submitRecord(counselor.userId(), seeded.orderId(),
                body("appointmentId", 99999, "payload", validPayload())));
        // 订单已取消不可提交
        M4TestStack.Seeded canceled = s.seedConsult(user, counselor, "CONFIRMED", s.nowLocal().minusHours(1), 50, ImConversationRow.STATUS_ENDED);
        s.im3.m2.orderMapper.orders.get(canceled.orderId()).setStatus("CANCELED");
        expect("ORDER_STATE_CONFLICT", () -> s.endService.submitRecord(counselor.userId(), canceled.orderId(), body("payload", validPayload())));
    }

    @Test void submitRecordAfterTimeExhaustedKeepsPendingEvaluate() {
        // 到期自动结束后再提交咨询记录：仍可提交并保持 PENDING_EVALUATE
        s.advanceSeconds(3006);
        assertEquals(1, s.timer.scanServiceExpire());
        assertEquals("PENDING_EVALUATE", s.order(seeded.orderId()).getStatus());
        Map<String, Object> out = s.endService.submitRecord(counselor.userId(), seeded.orderId(), body("payload", validPayload()));
        assertEquals("PENDING_EVALUATE", out.get("orderStatus"));
        assertEquals("PENDING_EVALUATE", s.order(seeded.orderId()).getStatus());
        assertEquals(1, s.servingMapper.records.size());
    }

    @Test void listRecordsVisibleToBothPartiesOnly() {
        s.endService.submitRecord(counselor.userId(), seeded.orderId(), body("payload", validPayload()));
        Map<String, Object> asUser = s.endService.listRecords(user, seeded.orderId());
        assertEquals(1, asUser.get("total"));
        @SuppressWarnings("unchecked") List<Map<String, Object>> items = (List<Map<String, Object>>) asUser.get("items");
        @SuppressWarnings("unchecked") Map<String, Object> payload = (Map<String, Object>) items.get(0).get("payload");
        assertEquals("张三", payload.get("clientName"));
        assertEquals("职业压力", payload.get("topic"));
        Map<String, Object> asCounselor = s.endService.listRecords(counselor.userId(), seeded.orderId());
        assertEquals(1, asCounselor.get("total"));
        long stranger = s.newUser("13800004305");
        expect("AUTH_FORBIDDEN", () -> s.endService.listRecords(stranger, seeded.orderId()));
        expect("COMMON_PARAM_INVALID", () -> s.endService.listRecords(user, 99999));
    }
}