package com.ruoyi.zhishan.common.statemachine;

import java.util.function.Predicate;

/** 可复用的迁移守卫。 */
public final class Guards {
    private Guards() {}

    public static Predicate<TransitionContext> always() { return ctx -> true; }

    /** 驳回/拒绝类迁移必须填写原因（对应 REVIEW_REASON_REQUIRED）。 */
    public static Predicate<TransitionContext> reasonRequired() { return TransitionContext::hasReason; }
}
