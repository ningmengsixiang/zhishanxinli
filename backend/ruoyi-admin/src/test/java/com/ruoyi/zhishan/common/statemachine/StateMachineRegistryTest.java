package com.ruoyi.zhishan.common.statemachine;

import com.ruoyi.zhishan.common.enums.*;
import com.ruoyi.zhishan.common.statemachine.StateMachineRegistry.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.ruoyi.zhishan.common.statemachine.StateMachineRegistry.*;
import static org.junit.jupiter.api.Assertions.*;

/** TK-003：状态机注册表穷举测试（合法迁移逐一 MOVED，其余 状态×事件 组合全部 CONFLICT）。 */
class StateMachineRegistryTest {

    @Test
    void allEntityTypesHaveRegisteredMachines() {
        Map<EntityType, StateMachine<?, ?>> all = StateMachineRegistry.all();
        assertEquals(EntityType.values().length, all.size());
        assertEquals(11, all.size());
        for (EntityType t : EntityType.values()) {
            assertNotNull(all.get(t), "EntityType 未注册状态机: " + t);
            assertNotNull(t.conflictCode());
            assertNotNull(t.guardRejectedCode());
        }
    }

    @Test
    void consultOrderHappyPathAndAfterSaleRefund() {
        StateMachine<ConsultOrderStatus, ConsultOrderEvent> m = consultOrder();
        ConsultOrderStatus s = ConsultOrderStatus.PENDING_PAY;
        s = assertMoved(m, s, ConsultOrderEvent.PAY_SUCCESS, ConsultOrderStatus.PENDING_CONFIRM);
        s = assertMoved(m, s, ConsultOrderEvent.COUNSELOR_CONFIRM, ConsultOrderStatus.PENDING_CONSULT);
        s = assertMoved(m, s, ConsultOrderEvent.START_SERVICE, ConsultOrderStatus.PENDING_CONSULT);
        s = assertMoved(m, s, ConsultOrderEvent.SERVICE_END, ConsultOrderStatus.PENDING_EVALUATE);
        s = assertMoved(m, s, ConsultOrderEvent.EVALUATE, ConsultOrderStatus.COMPLETED);
        s = assertMoved(m, s, ConsultOrderEvent.AFTER_SALE_REFUND, ConsultOrderStatus.REFUNDED);
        assertEquals(ConsultOrderStatus.REFUNDED, s);
        assertTrue(m.isTerminal(ConsultOrderStatus.REFUNDED));
        assertTrue(m.isTerminal(ConsultOrderStatus.CANCELED));
        assertFalse(m.isTerminal(ConsultOrderStatus.COMPLETED), "COMPLETED 仍可售后退款");
        assertFalse(m.isTerminal(ConsultOrderStatus.PENDING_PAY));
    }

    @Test
    void illegalTransitionsReturnConflictAndDoNotChangeState() {
        StateMachine<ConsultOrderStatus, ConsultOrderEvent> m = consultOrder();
        for (ConsultOrderEvent ev : ConsultOrderEvent.values()) {
            if (ev == ConsultOrderEvent.PAY_SUCCESS || ev == ConsultOrderEvent.USER_CANCEL || ev == ConsultOrderEvent.PAY_TIMEOUT) continue;
            StateMachine.Result<ConsultOrderStatus> r = m.fire(ConsultOrderStatus.PENDING_PAY, ev, TransitionContext.empty());
            assertFalse(r.moved(), "PENDING_PAY + " + ev + " 不应合法");
            assertEquals(ConsultOrderStatus.PENDING_PAY, r.from());
            assertEquals(ConsultOrderStatus.PENDING_PAY, r.to());
            assertTrue(r.reason().startsWith("NO_TRANSITION:"), r.reason());
        }
        StateMachine.Result<ConsultOrderStatus> jump = m.fire(ConsultOrderStatus.PENDING_PAY, ConsultOrderEvent.SERVICE_END, null);
        assertFalse(jump.moved());
        assertEquals("NO_TRANSITION:PENDING_PAY+SERVICE_END", jump.reason());
        // 终态拒绝一切事件
        for (ConsultOrderEvent ev : ConsultOrderEvent.values()) {
            assertFalse(m.fire(ConsultOrderStatus.REFUNDED, ev, TransitionContext.empty()).moved(), "REFUNDED + " + ev);
        }
    }

    @Test
    void guardRejectsRejectWithoutReasonAndAcceptsWithReason() {
        StateMachine<ReviewStatus, ReviewEvent> review = reviewTask();
        StateMachine.Result<ReviewStatus> noReason = review.fire(ReviewStatus.PENDING, ReviewEvent.REJECT, TransitionContext.of("admin-1"));
        assertFalse(noReason.moved());
        assertTrue(noReason.reason().startsWith("GUARD_REJECTED:"));
        assertFalse(review.fire(ReviewStatus.PENDING, ReviewEvent.REJECT, TransitionContext.of("admin-1").withReason("   ")).moved());
        assertMoved(review, ReviewStatus.PENDING, ReviewEvent.REJECT, ReviewStatus.REJECTED, TransitionContext.of("admin-1").withReason("材料不清晰"));

        StateMachine<RefundStatus, RefundEvent> refund = refundOrder();
        assertFalse(refund.fire(RefundStatus.PENDING_REVIEW, RefundEvent.REJECT, TransitionContext.of("fin")).moved());
        assertMoved(refund, RefundStatus.PENDING_REVIEW, RefundEvent.REJECT, RefundStatus.REJECTED, TransitionContext.of("fin").withReason("不符合退款条件"));

        StateMachine<WithdrawStatus, WithdrawalEvent> wd = withdrawal();
        assertFalse(wd.fire(WithdrawStatus.PENDING, WithdrawalEvent.REJECT, TransitionContext.of("fin")).moved());
        assertMoved(wd, WithdrawStatus.PENDING, WithdrawalEvent.REJECT, WithdrawStatus.REJECTED, TransitionContext.of("fin").withReason("账户异常"));

        StateMachine<ConsultOrderStatus, ConsultOrderEvent> consult = consultOrder();
        assertFalse(consult.fire(ConsultOrderStatus.PENDING_CONFIRM, ConsultOrderEvent.COUNSELOR_REJECT, TransitionContext.of("c-1")).moved());
        assertMoved(consult, ConsultOrderStatus.PENDING_CONFIRM, ConsultOrderEvent.COUNSELOR_REJECT, ConsultOrderStatus.CANCELED, TransitionContext.of("c-1").withReason("临时停诊"));
    }

    @Test
    void everyStateTimesEventCombinationIsDecidedWithoutException() {
        assertEquals(14, exhaustiveConsult());
        assertEquals(13, exhaustiveListening());
        assertEquals(6, exhaustiveAssessment());
        assertEquals(5, exhaustiveAppointment());
        assertEquals(5, exhaustiveConversation());
        assertEquals(5, exhaustiveCall());
        assertEquals(3, exhaustiveDispatch());
        assertEquals(4, exhaustiveExtraTime());
        assertEquals(4, exhaustiveRefund());
        assertEquals(3, exhaustiveWithdrawal());
        assertEquals(3, exhaustiveReview());
    }

    private int exhaustiveConsult() {
        var m = consultOrder();
        int legal = 0;
        for (ConsultOrderStatus s : ConsultOrderStatus.values()) {
            for (ConsultOrderEvent e : ConsultOrderEvent.values()) {
                legal += assertDecisionMatchesTransitionTable(m, s, e);
            }
        }
        assertEquals(14, m.transitions().size());
        return legal;
    }

    private int exhaustiveListening() {
        var m = listeningOrder();
        int legal = 0;
        for (ListeningOrderStatus s : ListeningOrderStatus.values()) {
            for (ListeningOrderEvent e : ListeningOrderEvent.values()) legal += assertDecisionMatchesTransitionTable(m, s, e);
        }
        assertEquals(13, m.transitions().size());
        return legal;
    }

    private int exhaustiveAssessment() {
        var m = assessmentOrder();
        int legal = 0;
        for (AssessmentOrderStatus s : AssessmentOrderStatus.values()) {
            for (AssessmentOrderEvent e : AssessmentOrderEvent.values()) legal += assertDecisionMatchesTransitionTable(m, s, e);
        }
        assertEquals(6, m.transitions().size());
        return legal;
    }

    private int exhaustiveAppointment() {
        var m = appointment();
        int legal = 0;
        for (AppointmentStatus s : AppointmentStatus.values()) {
            for (AppointmentEvent e : AppointmentEvent.values()) legal += assertDecisionMatchesTransitionTable(m, s, e);
        }
        assertEquals(5, m.transitions().size());
        return legal;
    }

    private int exhaustiveConversation() {
        var m = conversation();
        int legal = 0;
        for (ConversationStatus s : ConversationStatus.values()) {
            for (ConversationEvent e : ConversationEvent.values()) legal += assertDecisionMatchesTransitionTable(m, s, e);
        }
        assertEquals(5, m.transitions().size());
        return legal;
    }

    private int exhaustiveCall() {
        var m = callRecord();
        int legal = 0;
        for (CallStatus s : CallStatus.values()) {
            for (CallEvent e : CallEvent.values()) legal += assertDecisionMatchesTransitionTable(m, s, e);
        }
        assertEquals(5, m.transitions().size());
        return legal;
    }

    private int exhaustiveDispatch() {
        var m = dispatchRecord();
        int legal = 0;
        for (DispatchStatus s : DispatchStatus.values()) {
            for (DispatchEvent e : DispatchEvent.values()) legal += assertDecisionMatchesTransitionTable(m, s, e);
        }
        assertEquals(3, m.transitions().size());
        return legal;
    }

    private int exhaustiveExtraTime() {
        var m = extraTimeRequest();
        int legal = 0;
        for (ExtraTimeStatus s : ExtraTimeStatus.values()) {
            for (ExtraTimeEvent e : ExtraTimeEvent.values()) legal += assertDecisionMatchesTransitionTable(m, s, e);
        }
        assertEquals(4, m.transitions().size());
        return legal;
    }

    private int exhaustiveRefund() {
        var m = refundOrder();
        int legal = 0;
        TransitionContext withReason = TransitionContext.of("fin").withReason("reason");
        for (RefundStatus s : RefundStatus.values()) {
            for (RefundEvent e : RefundEvent.values()) legal += assertDecisionMatchesTransitionTable(m, s, e, withReason);
        }
        assertEquals(4, m.transitions().size());
        return legal;
    }

    private int exhaustiveWithdrawal() {
        var m = withdrawal();
        int legal = 0;
        TransitionContext withReason = TransitionContext.of("fin").withReason("reason");
        for (WithdrawStatus s : WithdrawStatus.values()) {
            for (WithdrawalEvent e : WithdrawalEvent.values()) legal += assertDecisionMatchesTransitionTable(m, s, e, withReason);
        }
        assertEquals(3, m.transitions().size());
        return legal;
    }

    private int exhaustiveReview() {
        var m = reviewTask();
        int legal = 0;
        TransitionContext withReason = TransitionContext.of("rev").withReason("reason");
        for (ReviewStatus s : ReviewStatus.values()) {
            for (ReviewEvent e : ReviewEvent.values()) legal += assertDecisionMatchesTransitionTable(m, s, e, withReason);
        }
        assertEquals(3, m.transitions().size());
        return legal;
    }

    private static <S extends Enum<S>, E extends Enum<E>> int assertDecisionMatchesTransitionTable(
            StateMachine<S, E> m, S state, E event) {
        return assertDecisionMatchesTransitionTable(m, state, event, TransitionContext.of("tester").withReason("ok"));
    }

    private static <S extends Enum<S>, E extends Enum<E>> int assertDecisionMatchesTransitionTable(
            StateMachine<S, E> m, S state, E event, TransitionContext ctx) {
        var expected = m.transition(state, event);
        var result = m.fire(state, event, ctx);
        if (expected.isPresent()) {
            assertTrue(result.moved(), state + " + " + event + " 应合法");
            assertEquals(expected.get().to(), result.to());
            assertEquals(state, result.from());
            return 1;
        }
        assertFalse(result.moved(), state + " + " + event + " 应冲突");
        assertEquals(state, result.to());
        assertTrue(result.reason().startsWith("NO_TRANSITION:"));
        return 0;
    }

    private static <S extends Enum<S>, E extends Enum<E>> S assertMoved(StateMachine<S, E> m, S from, E event, S to) {
        StateMachine.Result<S> r = m.fire(from, event, TransitionContext.of("tester").withReason("ok"));
        assertTrue(r.moved(), from + " + " + event + " 应合法: " + r.reason());
        assertEquals(to, r.to());
        return r.to();
    }

    private static <S extends Enum<S>, E extends Enum<E>> S assertMoved(StateMachine<S, E> m, S from, E event, S to, TransitionContext ctx) {
        StateMachine.Result<S> r = m.fire(from, event, ctx);
        assertTrue(r.moved(), from + " + " + event + " 应合法: " + r.reason());
        assertEquals(to, r.to());
        return r.to();
    }

    @Test
    void builderRejectsDuplicateTransitionForSameFromAndEvent() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> StateMachine
                .builder(ExtraTimeStatus.class, ExtraTimeEvent.class)
                .on(ExtraTimeStatus.PENDING, ExtraTimeEvent.ACCEPT, ExtraTimeStatus.ACCEPTED)
                .on(ExtraTimeStatus.PENDING, ExtraTimeEvent.ACCEPT, ExtraTimeStatus.REJECTED)
                .build());
        assertTrue(ex.getMessage().contains("duplicate transition"));
    }

    @Test
    void helperQueriesWork() {
        var m = extraTimeRequest();
        assertEquals(List.of(ExtraTimeStatus.ACCEPTED, ExtraTimeStatus.REJECTED, ExtraTimeStatus.EXPIRED, ExtraTimeStatus.CANCELED),
                m.targets(ExtraTimeStatus.PENDING));
        assertTrue(m.targets(ExtraTimeStatus.EXPIRED).isEmpty());
        assertTrue(m.isTerminal(ExtraTimeStatus.EXPIRED));
        assertTrue(m.canFire(ExtraTimeStatus.PENDING, ExtraTimeEvent.CANCEL, TransitionContext.empty()));
        assertFalse(m.canFire(ExtraTimeStatus.ACCEPTED, ExtraTimeEvent.CANCEL, TransitionContext.empty()));
    }
}
