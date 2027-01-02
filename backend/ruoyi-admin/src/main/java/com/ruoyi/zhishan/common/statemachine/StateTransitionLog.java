package com.ruoyi.zhishan.common.statemachine;

import java.time.Instant;

/** 状态迁移审计日志（对应 state_transition_log：实体、迁移前后、事件、操作人、原因、幂等键、时间）。 */
public record StateTransitionLog(String entityType, long entityId, String fromState, String toState,
                                 String event, String actor, String reason, String idempotencyKey, Instant occurredAt) {}
