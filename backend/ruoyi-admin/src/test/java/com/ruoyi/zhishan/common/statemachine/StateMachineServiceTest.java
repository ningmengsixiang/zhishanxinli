package com.ruoyi.zhishan.common.statemachine;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.statemachine.StateMachineRegistry.EntityType;
import com.ruoyi.zhishan.common.time.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** TK-003：StateMachineService 统一迁移入口——幂等、乐观锁、冲突错误码、日志与无副作用。 */
class StateMachineServiceTest {
    private InMemoryStateEntityRepository repo;
    private InMemoryStateTransitionLogStore logs;
    private MutableClock clock;
    private StateMachineService service;

    @BeforeEach
    void setUp() {
        repo = new InMemoryStateEntityRepository();
        logs = new InMemoryStateTransitionLogStore();
        clock = MutableClock.at("2026-12-27T02:00:00Z");
        service = new StateMachineService(repo, logs, clock);
    }

    @Test
    void happyPathMovesVersionAppendsLogAndUsesInjectedClock() {
        service.init(EntityType.CONSULT_ORDER, 1001L, "PENDING_PAY");
        var out = service.transit(EntityType.CONSULT_ORDER, 1001L, "PAY_SUCCESS",
                StateMachineService.Command.of("user-1").withIdempotencyKey("pay-1001"));
        assertTrue(out.moved());
        assertFalse(out.replayed());
        assertEquals("PENDING_PAY", out.fromState());
        assertEquals("PENDING_CONFIRM", out.toState());
        assertEquals(2, out.version());
        assertEquals("PENDING_CONFIRM", repo.find("CONSULT_ORDER", 1001L).orElseThrow().state());

        var list = logs.list("CONSULT_ORDER", 1001L);
        assertEquals(1, list.size());
        var log = list.get(0);
        assertEquals("PENDING_PAY", log.fromState());
        assertEquals("PENDING_CONFIRM", log.toState());
        assertEquals("PAY_SUCCESS", log.event());
        assertEquals("user-1", log.actor());
        assertEquals("pay-1001", log.idempotencyKey());
        assertEquals(clock.instant(), log.occurredAt());
    }

    @Test
    void idempotentReplayReturnsFirstOutcomeWithoutSecondLog() {
        service.init(EntityType.CONSULT_ORDER, 1002L, "PENDING_PAY");
        var cmd = StateMachineService.Command.of("user-1").withIdempotencyKey("idem-1");
        var first = service.transit(EntityType.CONSULT_ORDER, 1002L, "PAY_SUCCESS", cmd);
        clock.advance(java.time.Duration.ofSeconds(30));
        var second = service.transit(EntityType.CONSULT_ORDER, 1002L, "PAY_SUCCESS", cmd);
        assertTrue(second.replayed());
        assertEquals(first.version(), second.version());
        assertEquals(first.toState(), second.toState());
        assertEquals(1, logs.list("CONSULT_ORDER", 1002L).size());
        assertEquals(2, repo.find("CONSULT_ORDER", 1002L).orElseThrow().version());
    }

    @Test
    void staleExpectedVersionIsRejectedWithOrderStateConflict() {
        service.init(EntityType.CONSULT_ORDER, 1003L, "PENDING_PAY");
        service.transit(EntityType.CONSULT_ORDER, 1003L, "PAY_SUCCESS", StateMachineService.Command.of("u"));
        ApiException ex = assertThrows(ApiException.class, () -> service.transit(EntityType.CONSULT_ORDER, 1003L,
                "COUNSELOR_CONFIRM", StateMachineService.Command.of("c").withExpectedVersion(1)));
        assertEquals(ErrorCode.ORDER_STATE_CONFLICT.name(), ex.errorCode());
        assertEquals(409, ex.httpStatus());
        assertTrue(ex.getMessage().contains("PENDING_CONFIRM"));
        assertEquals(1, logs.list("CONSULT_ORDER", 1003L).size(), "冲突不得追加日志");
    }

    @Test
    void illegalTransitionThrowsConflictWithCurrentStateAndWritesNothing() {
        service.init(EntityType.CONSULT_ORDER, 1004L, "PENDING_PAY");
        ApiException ex = assertThrows(ApiException.class, () -> service.transit(EntityType.CONSULT_ORDER, 1004L,
                "SERVICE_END", StateMachineService.Command.of("u")));
        assertEquals("ORDER_STATE_CONFLICT", ex.errorCode());
        assertTrue(ex.getMessage().contains("当前状态 PENDING_PAY"));
        assertEquals("PENDING_PAY", repo.find("CONSULT_ORDER", 1004L).orElseThrow().state());
        assertEquals(1, repo.find("CONSULT_ORDER", 1004L).orElseThrow().version());
        assertTrue(logs.list("CONSULT_ORDER", 1004L).isEmpty());
    }

    @Test
    void guardRejectedMapsToEntityGuardErrorCode() {
        service.init(EntityType.REVIEW_TASK, 2001L, "PENDING");
        ApiException ex = assertThrows(ApiException.class, () -> service.transit(EntityType.REVIEW_TASK, 2001L,
                "REJECT", StateMachineService.Command.of("reviewer-1")));
        assertEquals(ErrorCode.REVIEW_REASON_REQUIRED.name(), ex.errorCode());
        assertEquals(400, ex.httpStatus());
        assertTrue(ex.getMessage().contains("PENDING"));
        assertTrue(logs.list("REVIEW_TASK", 2001L).isEmpty());
        assertEquals("PENDING", repo.find("REVIEW_TASK", 2001L).orElseThrow().state());

        var ok = service.transit(EntityType.REVIEW_TASK, 2001L, "REJECT",
                StateMachineService.Command.of("reviewer-1").withReason("材料不清晰"));
        assertEquals("REJECTED", ok.toState());
        assertEquals("材料不清晰", logs.list("REVIEW_TASK", 2001L).get(0).reason());
    }

    @Test
    void extraTimeAndRefundUseTheirOwnConflictCodes() {
        service.init(EntityType.EXTRA_TIME_REQUEST, 3001L, "PENDING");
        service.transit(EntityType.EXTRA_TIME_REQUEST, 3001L, "ACCEPT", StateMachineService.Command.of("u"));
        ApiException ex = assertThrows(ApiException.class, () -> service.transit(EntityType.EXTRA_TIME_REQUEST, 3001L,
                "EXPIRE", StateMachineService.Command.of("system")));
        assertEquals("EXTRA_TIME_STATE_CONFLICT", ex.errorCode());
        assertTrue(ex.getMessage().contains("ACCEPTED"));

        service.init(EntityType.REFUND_ORDER, 4001L, "PENDING_REVIEW");
        service.transit(EntityType.REFUND_ORDER, 4001L, "APPROVE", StateMachineService.Command.of("fin-1"));
        ApiException refund = assertThrows(ApiException.class, () -> service.transit(EntityType.REFUND_ORDER, 4001L,
                "APPROVE", StateMachineService.Command.of("fin-2")));
        assertEquals("REFUND_STATE_CONFLICT", refund.errorCode());
        assertTrue(refund.getMessage().contains("APPROVED"));
    }

    @Test
    void unknownEventOrStateIsBadRequestAndInitValidatesState() {
        assertThrows(IllegalArgumentException.class, () -> service.init(EntityType.EXTRA_TIME_REQUEST, 1L, "BOGUS"));
        service.init(EntityType.EXTRA_TIME_REQUEST, 2L, "PENDING");
        ApiException ex = assertThrows(ApiException.class, () -> service.transit(EntityType.EXTRA_TIME_REQUEST, 2L,
                "NOT_AN_EVENT", StateMachineService.Command.of("u")));
        assertEquals("COMMON_PARAM_INVALID", ex.errorCode());
        assertThrows(IllegalArgumentException.class, () -> service.transit(EntityType.EXTRA_TIME_REQUEST, 99L,
                "ACCEPT", StateMachineService.Command.of("u")));
        assertThrows(IllegalArgumentException.class, () -> StateMachineService.Command.of("  "));
        assertThrows(NullPointerException.class, () -> StateMachineService.Command.of(null));
    }

    @Test
    void doubleApproveWithoutIdempotencyKeyConflicts() {
        service.init(EntityType.WITHDRAWAL, 5001L, "PENDING");
        var cmd = StateMachineService.Command.of("fin-1").withReason("ok");
        service.transit(EntityType.WITHDRAWAL, 5001L, "REJECT", cmd);
        ApiException ex = assertThrows(ApiException.class, () -> service.transit(EntityType.WITHDRAWAL, 5001L,
                "PAY_SUCCESS", StateMachineService.Command.of("fin-2")));
        assertEquals("REFUND_STATE_CONFLICT", ex.errorCode());
        assertTrue(ex.getMessage().contains("REJECTED"));
        assertEquals(1, logs.list("WITHDRAWAL", 5001L).size());
    }
}
