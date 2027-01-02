package com.ruoyi.zhishan.common.schedule;

/** SDD §7 定时任务表（8 个核心超时/提醒任务）的任务名与周期；调度实现可换 Quartz/ShedLock，名称与周期是契约。 */
public final class ZhishanJobs {
    private ZhishanJobs() {}

    public static final String ORDER_PAY_TIMEOUT = "orderPayTimeoutJob";
    public static final String ORDER_CONFIRM_TIMEOUT = "orderConfirmTimeoutJob";
    public static final String DISPATCH_TIMEOUT = "dispatchTimeoutJob";
    public static final String SERVICE_START = "serviceStartJob";
    public static final String SERVICE_EXPIRE = "serviceExpireJob";
    public static final String REMAINING_NOTIFY = "remainingNotifyJob";
    public static final String EXTRA_TIME_TIMEOUT = "extraTimeTimeoutJob";
    public static final String EVALUATION_TIMEOUT = "evaluationTimeoutJob";

    public record Spec(String name, long intervalSeconds) {}

    public static final Spec PAY_TIMEOUT_SPEC = new Spec(ORDER_PAY_TIMEOUT, 30);
    public static final Spec CONFIRM_TIMEOUT_SPEC = new Spec(ORDER_CONFIRM_TIMEOUT, 60);
    public static final Spec DISPATCH_TIMEOUT_SPEC = new Spec(DISPATCH_TIMEOUT, 15);
    public static final Spec SERVICE_START_SPEC = new Spec(SERVICE_START, 15);
    public static final Spec SERVICE_EXPIRE_SPEC = new Spec(SERVICE_EXPIRE, 15);
    public static final Spec REMAINING_NOTIFY_SPEC = new Spec(REMAINING_NOTIFY, 15);
    public static final Spec EXTRA_TIME_TIMEOUT_SPEC = new Spec(EXTRA_TIME_TIMEOUT, 15);
    public static final Spec EVALUATION_TIMEOUT_SPEC = new Spec(EVALUATION_TIMEOUT, 300);

    public static java.util.List<Spec> all() {
        return java.util.List.of(PAY_TIMEOUT_SPEC, CONFIRM_TIMEOUT_SPEC, DISPATCH_TIMEOUT_SPEC, SERVICE_START_SPEC,
                SERVICE_EXPIRE_SPEC, REMAINING_NOTIFY_SPEC, EXTRA_TIME_TIMEOUT_SPEC, EVALUATION_TIMEOUT_SPEC);
    }
}
