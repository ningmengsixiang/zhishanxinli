package com.ruoyi.zhishan.common.schedule;

/** 一个周期任务的定义：唯一名称、固定间隔（秒）、执行体。 */
public record SchedulerJob(String name, long intervalSeconds, Runnable task) {
    public SchedulerJob {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name required");
        if (intervalSeconds <= 0) throw new IllegalArgumentException("intervalSeconds must be > 0");
        if (task == null) throw new IllegalArgumentException("task required");
    }
}
