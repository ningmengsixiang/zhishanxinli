package com.ruoyi.zhishan.common.statemachine;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;

import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 统一状态迁移入口（SDD §4）：校验当前状态与守卫 → 幂等键去重 → CAS 更新 → 写 state_transition_log。
 * 失败抛 ApiException（409 <实体冲突码>，消息带当前状态），不产生除日志以外的副作用；
 * 迁移成功才追加审计日志。本阶段实体状态与日志用内存仓储，接口不变，后续可直接换 MyBatis 实现。
 */
public final class StateMachineService {

    /** 迁移命令：操作人必填；原因用于驳回/取消类守卫；expectedVersion 用于乐观锁；idempotencyKey 用于重试去重。 */
    public record Command(String actor, String reason, Integer expectedVersion, String idempotencyKey) {
        public Command {
            Objects.requireNonNull(actor, "actor");
            if (actor.isBlank()) throw new IllegalArgumentException("actor must not be blank");
        }

        public static Command of(String actor) { return new Command(actor, null, null, null); }
        public Command withReason(String r) { return new Command(actor, r, expectedVersion, idempotencyKey); }
        public Command withExpectedVersion(Integer v) { return new Command(actor, reason, v, idempotencyKey); }
        public Command withIdempotencyKey(String k) { return new Command(actor, reason, expectedVersion, k); }
    }

    /** 迁移结果；replayed=true 表示命中幂等键、直接返回首次结果（不再写日志、不再改状态）。 */
    public record Outcome(String entityType, long entityId, String event, String fromState, String toState,
                          int version, boolean moved, boolean replayed) {}

    private final StateEntityRepository repository;
    private final StateTransitionLogStore logStore;
    private final Clock clock;
    private final Map<StateMachineRegistry.EntityType, StateMachine<?, ?>> machines = StateMachineRegistry.all();
    private final Map<String, Outcome> idempotencyIndex = new ConcurrentHashMap<>();

    public StateMachineService(StateEntityRepository repository, StateTransitionLogStore logStore, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.logStore = Objects.requireNonNull(logStore);
        this.clock = Objects.requireNonNull(clock);
    }

    /** 建实体初始态（只允许状态机声明过的状态值）。 */
    public EntityState init(StateMachineRegistry.EntityType type, long entityId, String initialState) {
        StateMachine<?, ?> machine = machines.get(type);
        requireKnownState(type, machine, initialState);
        return repository.create(type.name(), entityId, initialState);
    }

    public Outcome transit(StateMachineRegistry.EntityType type, long entityId, String event, Command command) {
        Objects.requireNonNull(type);
        Objects.requireNonNull(event);
        Objects.requireNonNull(command);
        StateMachine<?, ?> machine = machines.get(type);

        String idemKey = command.idempotencyKey();
        if (idemKey != null && !idemKey.isBlank()) {
            Outcome prior = idempotencyIndex.get(idemKey);
            if (prior != null) return replay(prior);
        }

        EntityState current = repository.find(type.name(), entityId)
                .orElseThrow(() -> new IllegalArgumentException("entity not found: " + type + "#" + entityId));
        if (command.expectedVersion() != null && command.expectedVersion() != current.version()) {
            throw conflict(type, current.state(), "版本冲突(期望 " + command.expectedVersion() + " 实际 " + current.version() + ")");
        }

        StateMachine.Result<?> result = fire(type, machine, current.state(), event, command);

        if (!result.moved()) {
            String reason = String.valueOf(result.reason());
            if (reason.startsWith("GUARD_REJECTED")) {
                throw new ApiException(type.guardRejectedCode(), type.guardRejectedCode().defaultMessage() + "（当前状态 " + current.state() + "）");
            }
            throw conflict(type, current.state(), "当前状态 " + current.state() + " 不允许事件 " + event);
        }

        String target = ((Enum<?>) result.to()).name();
        int newVersion = repository.compareAndSet(type.name(), entityId, current.state(), current.version(), target);
        if (newVersion < 0) {
            EntityState latest = repository.find(type.name(), entityId).orElse(current);
            throw conflict(type, latest.state(), "并发迁移冲突，当前状态 " + latest.state());
        }

        logStore.append(new StateTransitionLog(type.name(), entityId, current.state(), target, event,
                command.actor(), command.reason(), idemKey, clock.instant()));

        Outcome outcome = new Outcome(type.name(), entityId, event, current.state(), target, newVersion, true, false);
        if (idemKey != null && !idemKey.isBlank()) {
            Outcome raced = idempotencyIndex.putIfAbsent(idemKey, outcome);
            if (raced != null) return replay(raced);
        }
        return outcome;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private StateMachine.Result<?> fire(StateMachineRegistry.EntityType type, StateMachine machine, String state, String event, Command command) {
        Object currentEnum = parseEnum(machine.stateType(), state, type, "未知状态: " + state);
        Object eventEnum = parseEnum(machine.eventType(), event, type, "未知事件: " + event);
        TransitionContext ctx = new TransitionContext(command.actor(), command.reason(), Map.of());
        return machine.fire((Enum) currentEnum, (Enum) eventEnum, ctx);
    }

    private static Object parseEnum(Class<?> enumType, String value, StateMachineRegistry.EntityType type, String message) {
        try {
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object parsed = Enum.valueOf((Class<? extends Enum>) enumType, value);
            return parsed;
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, message + " (" + type + ")");
        }
    }

    private static void requireKnownState(StateMachineRegistry.EntityType type, StateMachine<?, ?> machine, String state) {
        try {
            @SuppressWarnings({"unchecked", "rawtypes"})
            Enum<?> ignored = Enum.valueOf((Class<? extends Enum>) machine.stateType(), state);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("未知状态: " + state + " (" + type + ")");
        }
    }

    private static Outcome replay(Outcome prior) {
        return new Outcome(prior.entityType(), prior.entityId(), prior.event(), prior.fromState(), prior.toState(),
                prior.version(), prior.moved(), true);
    }

    private static ApiException conflict(StateMachineRegistry.EntityType type, String currentState, String detail) {
        ErrorCode code = type.conflictCode();
        return new ApiException(code, code.defaultMessage() + "；当前状态=" + currentState + "；" + detail);
    }
}
