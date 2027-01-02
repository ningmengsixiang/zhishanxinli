package com.ruoyi.zhishan.common.schedule;

import com.ruoyi.zhishan.common.time.MutableClock;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** TK-004：确定性时钟 + 调度器测试（不 sleep，拨表验证周期/合并/异常隔离）。 */
class DeterministicSchedulerTest {
    private static final Instant T0 = Instant.parse("2026-12-27T02:00:00Z");

    @Test
    void allSddJobsAreRegisteredWithContractIntervals() {
        MutableClock clock = new MutableClock(T0, java.time.ZoneOffset.UTC);
        DeterministicScheduler scheduler = new DeterministicScheduler(clock);
        Map<String, Integer> runs = new HashMap<>();
        scheduler.registerAll(name -> () -> runs.merge(name, 1, Integer::sum));
        assertEquals(8, scheduler.jobNames().size());
        for (ZhishanJobs.Spec spec : ZhishanJobs.all()) {
            assertTrue(scheduler.jobNames().contains(spec.name()));
            assertEquals(spec.intervalSeconds(), scheduler.nextRunAt(spec.name()).getEpochSecond() - T0.getEpochSecond());
        }
        assertEquals(0, scheduler.runDue(), "未到任何周期不应执行");
        assertTrue(runs.isEmpty());
    }

    @Test
    void jobsFireOnTheirOwnIntervals() {
        MutableClock clock = new MutableClock(T0, java.time.ZoneOffset.UTC);
        DeterministicScheduler scheduler = new DeterministicScheduler(clock);
        Map<String, Integer> runs = new HashMap<>();
        scheduler.registerAll(name -> () -> runs.merge(name, 1, Integer::sum));

        int executed = scheduler.advanceAndRun(clock, Duration.ofSeconds(30));
        assertEquals(11, executed, "15s×5 任务各 2 次 + 30s 任务 1 次");
        assertEquals(2, runs.get(ZhishanJobs.SERVICE_START));
        assertEquals(2, runs.get(ZhishanJobs.SERVICE_EXPIRE));
        assertEquals(2, runs.get(ZhishanJobs.REMAINING_NOTIFY));
        assertEquals(2, runs.get(ZhishanJobs.EXTRA_TIME_TIMEOUT));
        assertEquals(2, runs.get(ZhishanJobs.DISPATCH_TIMEOUT));
        assertEquals(1, runs.get(ZhishanJobs.ORDER_PAY_TIMEOUT));
        assertNull(runs.get(ZhishanJobs.ORDER_CONFIRM_TIMEOUT), "60s 任务在 30s 时不应执行");
        assertNull(runs.get(ZhishanJobs.EVALUATION_TIMEOUT), "300s 任务在 30s 时不应执行");
        assertEquals(T0.plusSeconds(30), clock.instant());

        int next = scheduler.advanceAndRun(clock, Duration.ofSeconds(30));
        assertEquals(12, next, "30s→60s：15s×5 再 2 次(10) + pay 1 次 + confirm 1 次");
        assertEquals(2, runs.get(ZhishanJobs.ORDER_PAY_TIMEOUT));
        assertEquals(1, runs.get(ZhishanJobs.ORDER_CONFIRM_TIMEOUT));
        assertEquals(4, runs.get(ZhishanJobs.SERVICE_EXPIRE));

        scheduler.advanceAndRun(clock, Duration.ofSeconds(240));
        assertEquals(1, runs.get(ZhishanJobs.EVALUATION_TIMEOUT), "300s 时评价超时任务执行一次");
    }

    @Test
    void missedIntervalsCoalesceIntoOneRun() {
        MutableClock clock = new MutableClock(T0, java.time.ZoneOffset.UTC);
        DeterministicScheduler scheduler = new DeterministicScheduler(clock);
        int[] runs = {0};
        scheduler.register(new SchedulerJob("j15", 15, () -> runs[0]++));
        clock.advance(Duration.ofSeconds(600));
        assertEquals(1, scheduler.runDue(), "跨 40 个周期只补跑一次");
        assertEquals(1, runs[0]);
        assertEquals(clock.instant().plusSeconds(15), scheduler.nextRunAt("j15"));

        clock.advance(Duration.ofSeconds(14));
        assertEquals(0, scheduler.runDue());
        clock.advance(Duration.ofSeconds(1));
        assertEquals(1, scheduler.runDue());
        assertEquals(2, runs[0]);
    }

    @Test
    void failingJobIsIsolatedAndRecovers() {
        MutableClock clock = new MutableClock(T0, java.time.ZoneOffset.UTC);
        DeterministicScheduler scheduler = new DeterministicScheduler(clock);
        boolean[] fail = {true};
        int[] goodRuns = {0};
        scheduler.register(new SchedulerJob("bad", 15, () -> { if (fail[0]) throw new IllegalStateException("boom"); }));
        scheduler.register(new SchedulerJob("good", 15, () -> goodRuns[0]++));
        clock.advance(Duration.ofSeconds(15));
        assertEquals(2, scheduler.runDue());
        assertEquals(1, scheduler.runs("bad"));
        assertEquals(1, goodRuns[0], "失败任务不影响其他任务");
        assertInstanceOf(IllegalStateException.class, scheduler.lastError("bad"));
        assertNull(scheduler.lastError("good"));

        fail[0] = false;
        clock.advance(Duration.ofSeconds(15));
        assertEquals(2, scheduler.runDue());
        assertEquals(2, scheduler.runs("bad"));
        assertNull(scheduler.lastError("bad"), "成功后错误状态清除");
        assertEquals(2, goodRuns[0]);
    }

    @Test
    void duplicateRegistrationAndUnknownJobsAreRejected() {
        MutableClock clock = new MutableClock(T0, java.time.ZoneOffset.UTC);
        DeterministicScheduler scheduler = new DeterministicScheduler(clock);
        scheduler.register(new SchedulerJob("a", 15, () -> {}));
        assertThrows(IllegalStateException.class, () -> scheduler.register(new SchedulerJob("a", 30, () -> {})));
        assertThrows(IllegalArgumentException.class, () -> scheduler.runs("missing"));
        assertThrows(IllegalArgumentException.class, () -> scheduler.lastError("missing"));
        assertThrows(IllegalArgumentException.class, () -> scheduler.nextRunAt("missing"));
        assertThrows(IllegalArgumentException.class, () -> new SchedulerJob("", 15, () -> {}));
        assertThrows(IllegalArgumentException.class, () -> new SchedulerJob("x", 0, () -> {}));
        assertThrows(IllegalArgumentException.class, () -> new SchedulerJob("x", 15, null));
    }

    @Test
    void manualRunDueWithoutAdvancingClockIsNoOp() {
        MutableClock clock = new MutableClock(T0, java.time.ZoneOffset.UTC);
        DeterministicScheduler scheduler = new DeterministicScheduler(clock);
        int[] runs = {0};
        scheduler.register(new SchedulerJob("only", 15, () -> runs[0]++));
        assertEquals(0, scheduler.runDue());
        clock.advance(Duration.ofSeconds(15));
        assertEquals(1, scheduler.runDue());
        assertEquals(0, scheduler.runDue(), "同一时刻相同任务只执行一次");
        assertEquals(1, runs[0]);
    }
}
