package com.ruoyi.zhishan.common.statemachine;

import com.ruoyi.zhishan.common.enums.*;
import com.ruoyi.zhishan.common.error.ErrorCode;

import java.util.EnumMap;
import java.util.Map;

/**
 * 状态机注册表（TK-003）：逐条按 SDD §4 / PRD 3.7 / AI 文档 7.5 定义各领域状态机的合法迁移。
 * 任何状态机新增迁移必须先改 SDD 条目再改这里；Registry 测试对全部 (状态 × 事件) 组合做穷举断言。
 */
public final class StateMachineRegistry {
    private StateMachineRegistry() {}

    public enum EntityType {
        CONSULT_ORDER(ErrorCode.ORDER_STATE_CONFLICT, ErrorCode.COMMON_PARAM_INVALID),
        LISTENING_ORDER(ErrorCode.ORDER_STATE_CONFLICT, ErrorCode.COMMON_PARAM_INVALID),
        ASSESSMENT_ORDER(ErrorCode.ORDER_STATE_CONFLICT, ErrorCode.COMMON_PARAM_INVALID),
        APPOINTMENT(ErrorCode.ORDER_STATE_CONFLICT, ErrorCode.COMMON_PARAM_INVALID),
        CONVERSATION(ErrorCode.ORDER_STATE_CONFLICT, ErrorCode.COMMON_PARAM_INVALID),
        CALL_RECORD(ErrorCode.ORDER_STATE_CONFLICT, ErrorCode.COMMON_PARAM_INVALID),
        DISPATCH_RECORD(ErrorCode.ORDER_STATE_CONFLICT, ErrorCode.COMMON_PARAM_INVALID),
        EXTRA_TIME_REQUEST(ErrorCode.EXTRA_TIME_STATE_CONFLICT, ErrorCode.COMMON_PARAM_INVALID),
        REFUND_ORDER(ErrorCode.REFUND_STATE_CONFLICT, ErrorCode.REVIEW_REASON_REQUIRED),
        WITHDRAWAL(ErrorCode.REFUND_STATE_CONFLICT, ErrorCode.REVIEW_REASON_REQUIRED),
        REVIEW_TASK(ErrorCode.REVIEW_STATE_CONFLICT, ErrorCode.REVIEW_REASON_REQUIRED);

        private final ErrorCode conflictCode;
        private final ErrorCode guardRejectedCode;

        EntityType(ErrorCode conflictCode, ErrorCode guardRejectedCode) {
            this.conflictCode = conflictCode;
            this.guardRejectedCode = guardRejectedCode;
        }

        public ErrorCode conflictCode() { return conflictCode; }
        public ErrorCode guardRejectedCode() { return guardRejectedCode; }
    }

    public enum ConsultOrderEvent {
        PAY_SUCCESS, USER_CANCEL, PAY_TIMEOUT, COUNSELOR_CONFIRM, COUNSELOR_REJECT, CONFIRM_TIMEOUT,
        START_SERVICE, CANCEL_NEGOTIATE, SERVICE_END, EVALUATE, EVALUATION_TIMEOUT, REFUND_SUCCESS, AFTER_SALE_REFUND
    }

    public enum ListeningOrderEvent {
        PAY_SUCCESS, PAY_TIMEOUT, CANCEL, ACCEPT_DISPATCH, DISPATCH_TIMEOUT,
        SERVICE_END, TIME_EXHAUSTED, EVALUATE, EVALUATION_TIMEOUT, REFUND_SUCCESS
    }

    public enum AssessmentOrderEvent { PAY_SUCCESS, PAY_TIMEOUT, CANCEL, SUBMIT, REFUND_SUCCESS }

    public enum AppointmentEvent { CONFIRM, START_SERVICE, FINISH, CANCEL }

    public enum ConversationEvent { START_SERVICE, END }

    public enum CallEvent { ACCEPT, REJECT, MISS_TIMEOUT, CANCEL, END }

    public enum ExtraTimeEvent { ACCEPT, REJECT, EXPIRE, CANCEL }

    public enum DispatchEvent { ACCEPT, TIMEOUT, CANCEL }

    public enum RefundEvent { APPROVE, REJECT, REFUND_SUCCESS, REFUND_FAIL }

    public enum WithdrawalEvent { PAY_SUCCESS, REJECT, PAY_FAIL }

    public enum ReviewEvent { APPROVE, REJECT, CANCEL }

    private static final StateMachine<ConsultOrderStatus, ConsultOrderEvent> CONSULT_ORDER = StateMachine
            .builder(ConsultOrderStatus.class, ConsultOrderEvent.class)
            .on(ConsultOrderStatus.PENDING_PAY, ConsultOrderEvent.PAY_SUCCESS, ConsultOrderStatus.PENDING_CONFIRM)
            .on(ConsultOrderStatus.PENDING_PAY, ConsultOrderEvent.USER_CANCEL, ConsultOrderStatus.CANCELED)
            .on(ConsultOrderStatus.PENDING_PAY, ConsultOrderEvent.PAY_TIMEOUT, ConsultOrderStatus.CANCELED)
            .on(ConsultOrderStatus.PENDING_CONFIRM, ConsultOrderEvent.COUNSELOR_CONFIRM, ConsultOrderStatus.PENDING_CONSULT)
            .on(ConsultOrderStatus.PENDING_CONFIRM, ConsultOrderEvent.COUNSELOR_REJECT, ConsultOrderStatus.CANCELED, Guards.reasonRequired(), "CANCELED_BY_COUNSELOR")
            .on(ConsultOrderStatus.PENDING_CONFIRM, ConsultOrderEvent.CONFIRM_TIMEOUT, ConsultOrderStatus.CANCELED)
            .on(ConsultOrderStatus.PENDING_CONFIRM, ConsultOrderEvent.REFUND_SUCCESS, ConsultOrderStatus.REFUNDED)
            .on(ConsultOrderStatus.PENDING_CONSULT, ConsultOrderEvent.START_SERVICE, ConsultOrderStatus.PENDING_CONSULT, Guards.always(), "SERVING")
            .on(ConsultOrderStatus.PENDING_CONSULT, ConsultOrderEvent.CANCEL_NEGOTIATE, ConsultOrderStatus.CANCELED)
            .on(ConsultOrderStatus.PENDING_CONSULT, ConsultOrderEvent.SERVICE_END, ConsultOrderStatus.PENDING_EVALUATE)
            .on(ConsultOrderStatus.PENDING_CONSULT, ConsultOrderEvent.REFUND_SUCCESS, ConsultOrderStatus.REFUNDED)
            .on(ConsultOrderStatus.PENDING_EVALUATE, ConsultOrderEvent.EVALUATE, ConsultOrderStatus.COMPLETED)
            .on(ConsultOrderStatus.PENDING_EVALUATE, ConsultOrderEvent.EVALUATION_TIMEOUT, ConsultOrderStatus.COMPLETED)
            .on(ConsultOrderStatus.COMPLETED, ConsultOrderEvent.AFTER_SALE_REFUND, ConsultOrderStatus.REFUNDED)
            .build();

    private static final StateMachine<ListeningOrderStatus, ListeningOrderEvent> LISTENING_ORDER = StateMachine
            .builder(ListeningOrderStatus.class, ListeningOrderEvent.class)
            .on(ListeningOrderStatus.PENDING_PAY, ListeningOrderEvent.PAY_SUCCESS, ListeningOrderStatus.PENDING_SERVE)
            .on(ListeningOrderStatus.PENDING_PAY, ListeningOrderEvent.CANCEL, ListeningOrderStatus.CANCELED)
            .on(ListeningOrderStatus.PENDING_PAY, ListeningOrderEvent.PAY_TIMEOUT, ListeningOrderStatus.CANCELED)
            .on(ListeningOrderStatus.PENDING_SERVE, ListeningOrderEvent.ACCEPT_DISPATCH, ListeningOrderStatus.SERVING)
            .on(ListeningOrderStatus.PENDING_SERVE, ListeningOrderEvent.DISPATCH_TIMEOUT, ListeningOrderStatus.CANCELED)
            .on(ListeningOrderStatus.PENDING_SERVE, ListeningOrderEvent.CANCEL, ListeningOrderStatus.CANCELED)
            .on(ListeningOrderStatus.PENDING_SERVE, ListeningOrderEvent.REFUND_SUCCESS, ListeningOrderStatus.REFUNDED)
            .on(ListeningOrderStatus.SERVING, ListeningOrderEvent.SERVICE_END, ListeningOrderStatus.PENDING_EVALUATE)
            .on(ListeningOrderStatus.SERVING, ListeningOrderEvent.TIME_EXHAUSTED, ListeningOrderStatus.PENDING_EVALUATE)
            .on(ListeningOrderStatus.SERVING, ListeningOrderEvent.REFUND_SUCCESS, ListeningOrderStatus.REFUNDED)
            .on(ListeningOrderStatus.PENDING_EVALUATE, ListeningOrderEvent.EVALUATE, ListeningOrderStatus.COMPLETED)
            .on(ListeningOrderStatus.PENDING_EVALUATE, ListeningOrderEvent.EVALUATION_TIMEOUT, ListeningOrderStatus.COMPLETED)
            .on(ListeningOrderStatus.PENDING_EVALUATE, ListeningOrderEvent.REFUND_SUCCESS, ListeningOrderStatus.REFUNDED)
            .build();

    private static final StateMachine<AssessmentOrderStatus, AssessmentOrderEvent> ASSESSMENT_ORDER = StateMachine
            .builder(AssessmentOrderStatus.class, AssessmentOrderEvent.class)
            .on(AssessmentOrderStatus.PENDING_PAY, AssessmentOrderEvent.PAY_SUCCESS, AssessmentOrderStatus.IN_PROGRESS)
            .on(AssessmentOrderStatus.PENDING_PAY, AssessmentOrderEvent.CANCEL, AssessmentOrderStatus.CANCELED)
            .on(AssessmentOrderStatus.PENDING_PAY, AssessmentOrderEvent.PAY_TIMEOUT, AssessmentOrderStatus.CANCELED)
            .on(AssessmentOrderStatus.PENDING_PAY, AssessmentOrderEvent.REFUND_SUCCESS, AssessmentOrderStatus.REFUNDED)
            .on(AssessmentOrderStatus.IN_PROGRESS, AssessmentOrderEvent.SUBMIT, AssessmentOrderStatus.COMPLETED)
            .on(AssessmentOrderStatus.IN_PROGRESS, AssessmentOrderEvent.REFUND_SUCCESS, AssessmentOrderStatus.REFUNDED)
            .build();

    private static final StateMachine<AppointmentStatus, AppointmentEvent> APPOINTMENT = StateMachine
            .builder(AppointmentStatus.class, AppointmentEvent.class)
            .on(AppointmentStatus.PENDING_CONFIRM, AppointmentEvent.CONFIRM, AppointmentStatus.CONFIRMED)
            .on(AppointmentStatus.PENDING_CONFIRM, AppointmentEvent.CANCEL, AppointmentStatus.CANCELED)
            .on(AppointmentStatus.CONFIRMED, AppointmentEvent.START_SERVICE, AppointmentStatus.SERVING)
            .on(AppointmentStatus.CONFIRMED, AppointmentEvent.CANCEL, AppointmentStatus.CANCELED)
            .on(AppointmentStatus.SERVING, AppointmentEvent.FINISH, AppointmentStatus.DONE)
            .build();

    private static final StateMachine<ConversationStatus, ConversationEvent> CONVERSATION = StateMachine
            .builder(ConversationStatus.class, ConversationEvent.class)
            .on(ConversationStatus.OPEN, ConversationEvent.START_SERVICE, ConversationStatus.SERVING)
            .on(ConversationStatus.OPEN, ConversationEvent.END, ConversationStatus.ENDED)
            .on(ConversationStatus.PENDING, ConversationEvent.START_SERVICE, ConversationStatus.SERVING)
            .on(ConversationStatus.PENDING, ConversationEvent.END, ConversationStatus.ENDED)
            .on(ConversationStatus.SERVING, ConversationEvent.END, ConversationStatus.ENDED)
            .build();

    private static final StateMachine<CallStatus, CallEvent> CALL_RECORD = StateMachine
            .builder(CallStatus.class, CallEvent.class)
            .on(CallStatus.RINGING, CallEvent.ACCEPT, CallStatus.ACCEPTED)
            .on(CallStatus.RINGING, CallEvent.REJECT, CallStatus.REJECTED)
            .on(CallStatus.RINGING, CallEvent.MISS_TIMEOUT, CallStatus.MISSED)
            .on(CallStatus.RINGING, CallEvent.CANCEL, CallStatus.CANCELED)
            .on(CallStatus.ACCEPTED, CallEvent.END, CallStatus.ENDED)
            .build();

    private static final StateMachine<DispatchStatus, DispatchEvent> DISPATCH_RECORD = StateMachine
            .builder(DispatchStatus.class, DispatchEvent.class)
            .on(DispatchStatus.WAITING, DispatchEvent.ACCEPT, DispatchStatus.ACCEPTED)
            .on(DispatchStatus.WAITING, DispatchEvent.TIMEOUT, DispatchStatus.FAILED_TIMEOUT)
            .on(DispatchStatus.WAITING, DispatchEvent.CANCEL, DispatchStatus.CANCELED)
            .build();

    private static final StateMachine<ExtraTimeStatus, ExtraTimeEvent> EXTRA_TIME_REQUEST = StateMachine
            .builder(ExtraTimeStatus.class, ExtraTimeEvent.class)
            .on(ExtraTimeStatus.PENDING, ExtraTimeEvent.ACCEPT, ExtraTimeStatus.ACCEPTED)
            .on(ExtraTimeStatus.PENDING, ExtraTimeEvent.REJECT, ExtraTimeStatus.REJECTED)
            .on(ExtraTimeStatus.PENDING, ExtraTimeEvent.EXPIRE, ExtraTimeStatus.EXPIRED)
            .on(ExtraTimeStatus.PENDING, ExtraTimeEvent.CANCEL, ExtraTimeStatus.CANCELED)
            .build();

    private static final StateMachine<RefundStatus, RefundEvent> REFUND_ORDER = StateMachine
            .builder(RefundStatus.class, RefundEvent.class)
            .on(RefundStatus.PENDING_REVIEW, RefundEvent.APPROVE, RefundStatus.APPROVED)
            .on(RefundStatus.PENDING_REVIEW, RefundEvent.REJECT, RefundStatus.REJECTED, Guards.reasonRequired(), "REJECT_WITH_REASON")
            .on(RefundStatus.APPROVED, RefundEvent.REFUND_SUCCESS, RefundStatus.REFUNDED)
            .on(RefundStatus.APPROVED, RefundEvent.REFUND_FAIL, RefundStatus.FAILED)
            .build();

    private static final StateMachine<WithdrawStatus, WithdrawalEvent> WITHDRAWAL = StateMachine
            .builder(WithdrawStatus.class, WithdrawalEvent.class)
            .on(WithdrawStatus.PENDING, WithdrawalEvent.PAY_SUCCESS, WithdrawStatus.PAID)
            .on(WithdrawStatus.PENDING, WithdrawalEvent.REJECT, WithdrawStatus.REJECTED, Guards.reasonRequired(), "REJECT_WITH_REASON")
            .on(WithdrawStatus.PENDING, WithdrawalEvent.PAY_FAIL, WithdrawStatus.FAILED)
            .build();

    private static final StateMachine<ReviewStatus, ReviewEvent> REVIEW_TASK = StateMachine
            .builder(ReviewStatus.class, ReviewEvent.class)
            .on(ReviewStatus.PENDING, ReviewEvent.APPROVE, ReviewStatus.APPROVED)
            .on(ReviewStatus.PENDING, ReviewEvent.REJECT, ReviewStatus.REJECTED, Guards.reasonRequired(), "REJECT_WITH_REASON")
            .on(ReviewStatus.PENDING, ReviewEvent.CANCEL, ReviewStatus.CANCELED)
            .build();

    private static final Map<EntityType, StateMachine<?, ?>> ALL = new EnumMap<>(EntityType.class);

    static {
        ALL.put(EntityType.CONSULT_ORDER, CONSULT_ORDER);
        ALL.put(EntityType.LISTENING_ORDER, LISTENING_ORDER);
        ALL.put(EntityType.ASSESSMENT_ORDER, ASSESSMENT_ORDER);
        ALL.put(EntityType.APPOINTMENT, APPOINTMENT);
        ALL.put(EntityType.CONVERSATION, CONVERSATION);
        ALL.put(EntityType.CALL_RECORD, CALL_RECORD);
        ALL.put(EntityType.DISPATCH_RECORD, DISPATCH_RECORD);
        ALL.put(EntityType.EXTRA_TIME_REQUEST, EXTRA_TIME_REQUEST);
        ALL.put(EntityType.REFUND_ORDER, REFUND_ORDER);
        ALL.put(EntityType.WITHDRAWAL, WITHDRAWAL);
        ALL.put(EntityType.REVIEW_TASK, REVIEW_TASK);
    }

    public static StateMachine<ConsultOrderStatus, ConsultOrderEvent> consultOrder() { return CONSULT_ORDER; }
    public static StateMachine<ListeningOrderStatus, ListeningOrderEvent> listeningOrder() { return LISTENING_ORDER; }
    public static StateMachine<AssessmentOrderStatus, AssessmentOrderEvent> assessmentOrder() { return ASSESSMENT_ORDER; }
    public static StateMachine<AppointmentStatus, AppointmentEvent> appointment() { return APPOINTMENT; }
    public static StateMachine<ConversationStatus, ConversationEvent> conversation() { return CONVERSATION; }
    public static StateMachine<CallStatus, CallEvent> callRecord() { return CALL_RECORD; }
    public static StateMachine<DispatchStatus, DispatchEvent> dispatchRecord() { return DISPATCH_RECORD; }
    public static StateMachine<ExtraTimeStatus, ExtraTimeEvent> extraTimeRequest() { return EXTRA_TIME_REQUEST; }
    public static StateMachine<RefundStatus, RefundEvent> refundOrder() { return REFUND_ORDER; }
    public static StateMachine<WithdrawStatus, WithdrawalEvent> withdrawal() { return WITHDRAWAL; }
    public static StateMachine<ReviewStatus, ReviewEvent> reviewTask() { return REVIEW_TASK; }

    public static Map<EntityType, StateMachine<?, ?>> all() { return Map.copyOf(ALL); }

    @SuppressWarnings("unchecked")
    public static <S extends Enum<S>, E extends Enum<E>> StateMachine<S, E> get(EntityType type) {
        return (StateMachine<S, E>) ALL.get(type);
    }
}