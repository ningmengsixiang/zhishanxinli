package com.ruoyi.zhishan.common.schedule;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 确定性调度器（TK-004）：以注入的 Clock 为唯一时间源，按 SDD §7 的固定周期触发任务。
 * - 单进程串行执行，天然避免同一时刻并发重复跑同一任务；
 * - 若时钟一次跨过多个周期（卡顿/停机恢复），只补跑一次并顺延到 now + interval（合并防风暴）；
 * - 单个任务异常隔离，记录 lastError 不影响其他任务。
 */
public final class DeterministicScheduler {
    private static final System.Logger LOG = System.getLogger(DeterministicScheduler.class.getName());

    private static final class JobState {
        final SchedulerJob job;
        Instant nextRunAt;
        long runs;
        Throwable lastError;
        JobState(SchedulerJob job, Instant nextRunAt) { this.job = job; this.nextRunAt = nextRunAt; }
    }

    private final Clock clock;
    private final Map<String, JobState> jobs = new LinkedHashMap<>();

    public DeterministicScheduler(Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock);
    }

    public synchronized void register(SchedulerJob job) {
        if (jobs.containsKey(job.name())) throw new IllegalStateException("duplicate job: " + job.name());
        jobs.put(job.name(), new JobState(job, clock.instant().plusSeconds(job.intervalSeconds())));
    }

    /** 注册 SDD §7 全部核心任务（同名周期任务），task 由调用方按任务名绑定。 */
    public synchronized void registerAll(java.util.function.Function<String, Runnable> taskFactory) {
        for (ZhishanJobs.Spec spec : ZhishanJobs.all()) {
            register(new SchedulerJob(spec.name(), spec.intervalSeconds(), taskFactory.apply(spec.name())));
        }
    }

    /** 执行所有已到期任务，返回本次实际执行的任务数。 */
    public synchronized int runDue() {
        Instant now = clock.instant();
        int executed = 0;
        for (JobState st : jobs.values()) {
            if (!st.nextRunAt.isAfter(now)) {
                try {
                    st.job.task().run();
                    st.lastError = null;
                } catch (RuntimeException e) {
                    st.lastError = e;
                    LOG.log(System.Logger.Level.WARNING, "scheduled job failed: " + st.job.name(), e);
                }
                st.runs++;
                executed++;
                // 合并错过的周期：从当前时刻重新计算下一次，不补跑风暴
                st.nextRunAt = now.plusSeconds(st.job.intervalSeconds());
            }
        }
        return executed;
    }

    /** 重复推进时钟并执行到期任务，直到经过指定时长。返回累计执行次数。 */
    public synchronized int advanceAndRun(java.time.Clock mutableClock, Duration duration) {
        Instant target = clock.instant().plus(duration);
        int total = 0;
        while (true) {
            Instant next = earliestNextRun();
            if (next == null || next.isAfter(target)) break;
            moveClockTo(mutableClock, next);
            total += runDue();
        }
        moveClockTo(mutableClock, target);
        return total;
    }

    private void moveClockTo(Clock mutableClock, Instant instant) {
        if (mutableClock instanceof com.ruoyi.zhishan.common.time.MutableClock mc) {
            Duration step = Duration.between(mc.instant(), instant);
            if (!step.isNegative()) mc.advance(step);
        } else if (mutableClock != clock) {
            throw new IllegalArgumentException("advanceAndRun requires the scheduler clock to be a MutableClock");
        }
    }

    private Instant earliestNextRun() {
        Instant earliest = null;
        for (JobState st : jobs.values()) {
            if (earliest == null || st.nextRunAt.isBefore(earliest)) earliest = st.nextRunAt;
        }
        return earliest;
    }

    public synchronized long runs(String name) {
        JobState st = jobs.get(name);
        if (st == null) throw new IllegalArgumentException("unknown job: " + name);
        return st.runs;
    }

    public synchronized Throwable lastError(String name) {
        JobState st = jobs.get(name);
        if (st == null) throw new IllegalArgumentException("unknown job: " + name);
        return st.lastError;
    }

    public synchronized List<String> jobNames() { return List.copyOf(jobs.keySet()); }

    public synchronized Instant nextRunAt(String name) {
        JobState st = jobs.get(name);
        if (st == null) throw new IllegalArgumentException("unknown job: " + name);
        return st.nextRunAt;
    }
}
