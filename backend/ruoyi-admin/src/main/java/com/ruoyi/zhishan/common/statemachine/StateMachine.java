package com.ruoyi.zhishan.common.statemachine;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * 集中状态机库（TK-003）：所有领域状态迁移必须经由此库，禁止业务代码手写 if/else 改状态。
 * 语义：只有显式登记的 (from, event, to) 才允许迁移；未登记或守卫不通过一律返回 CONFLICT，
 * 调用方据此映射 409 冲突错误码（ORDER_STATE_CONFLICT / EXTRA_TIME_STATE_CONFLICT 等），
 * 并保证"不写审计日志以外的任何副作用"（PRD 3.7）。
 */
public final class StateMachine<S extends Enum<S>, E extends Enum<E>> {

    public record Transition<S, E>(S from, E event, S to, Predicate<TransitionContext> guard, String action) {}

    public enum Outcome { MOVED, CONFLICT }

    public record Result<S>(Outcome outcome, S from, S to, String reason) {
        public boolean moved() { return outcome == Outcome.MOVED; }
    }

    private final Class<S> stateType;
    private final Class<E> eventType;
    private final List<Transition<S, E>> transitions;

    private StateMachine(Class<S> stateType, Class<E> eventType, List<Transition<S, E>> transitions) {
        this.stateType = stateType;
        this.eventType = eventType;
        this.transitions = List.copyOf(transitions);
    }

    public static <S extends Enum<S>, E extends Enum<E>> Builder<S, E> builder(Class<S> stateType, Class<E> eventType) {
        return new Builder<>(stateType, eventType);
    }

    public static final class Builder<S extends Enum<S>, E extends Enum<E>> {
        private final Class<S> stateType;
        private final Class<E> eventType;
        private final java.util.List<Transition<S, E>> list = new java.util.ArrayList<>();

        private Builder(Class<S> stateType, Class<E> eventType) {
            this.stateType = Objects.requireNonNull(stateType);
            this.eventType = Objects.requireNonNull(eventType);
        }

        public Builder<S, E> on(S from, E event, S to) {
            return on(from, event, to, Guards.always(), event.name());
        }

        public Builder<S, E> on(S from, E event, S to, Predicate<TransitionContext> guard, String action) {
            list.add(new Transition<>(from, event, to, Objects.requireNonNull(guard), action));
            return this;
        }

        public StateMachine<S, E> build() {
            // 同一 (from, event) 不允许两条迁移，避免不确定路由
            Map<String, Boolean> seen = new java.util.HashMap<>();
            for (Transition<S, E> t : list) {
                String key = t.from().name() + "|" + t.event().name();
                if (seen.put(key, Boolean.TRUE) != null) {
                    throw new IllegalStateException("duplicate transition: " + key);
                }
            }
            return new StateMachine<>(stateType, eventType, list);
        }
    }

    public Class<S> stateType() { return stateType; }
    public Class<E> eventType() { return eventType; }
    public List<Transition<S, E>> transitions() { return transitions; }

    public Optional<Transition<S, E>> transition(S from, E event) {
        for (Transition<S, E> t : transitions) {
            if (t.from() == from && t.event() == event) return Optional.of(t);
        }
        return Optional.empty();
    }

    /** 纯函数：不产生任何副作用，只裁决该迁移是否成立与目标状态。 */
    public Result<S> fire(S current, E event, TransitionContext ctx) {
        Objects.requireNonNull(current, "current");
        Objects.requireNonNull(event, "event");
        TransitionContext context = ctx == null ? TransitionContext.empty() : ctx;
        Optional<Transition<S, E>> found = transition(current, event);
        if (found.isEmpty()) {
            return new Result<>(Outcome.CONFLICT, current, current, "NO_TRANSITION:" + current + "+" + event);
        }
        Transition<S, E> t = found.get();
        if (!t.guard().test(context)) {
            return new Result<>(Outcome.CONFLICT, current, current, "GUARD_REJECTED:" + current + "+" + event);
        }
        return new Result<>(Outcome.MOVED, current, t.to(), t.action());
    }

    public boolean canFire(S current, E event, TransitionContext ctx) {
        return fire(current, event, ctx).moved();
    }

    public List<S> targets(S from) {
        return transitions.stream().filter(t -> t.from() == from).map(Transition::to).distinct().toList();
    }

    public boolean isTerminal(S state) {
        return transitions.stream().noneMatch(t -> t.from() == state);
    }
}