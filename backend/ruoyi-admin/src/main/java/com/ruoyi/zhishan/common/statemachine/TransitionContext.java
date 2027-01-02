package com.ruoyi.zhishan.common.statemachine;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** 状态迁移上下文：操作人、原因（驳回/取消必填校验）、扩展属性。 */
public record TransitionContext(String actor, String reason, Map<String, Object> attributes) {
    public TransitionContext {
        attributes = attributes == null ? Map.of() : Collections.unmodifiableMap(new HashMap<>(attributes));
    }

    public static TransitionContext empty() { return new TransitionContext(null, null, Map.of()); }

    public static TransitionContext of(String actor) { return new TransitionContext(actor, null, Map.of()); }

    public TransitionContext withActor(String newActor) { return new TransitionContext(newActor, reason, attributes); }

    public TransitionContext withReason(String newReason) { return new TransitionContext(actor, newReason, attributes); }

    public TransitionContext with(String key, Object value) {
        Map<String, Object> next = new HashMap<>(attributes);
        next.put(key, value);
        return new TransitionContext(actor, reason, next);
    }

    public boolean hasReason() { return reason != null && !reason.isBlank(); }
}
