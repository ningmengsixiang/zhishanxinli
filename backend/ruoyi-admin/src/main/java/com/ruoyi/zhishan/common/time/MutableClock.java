package com.ruoyi.zhishan.common.time;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

/** 可注入、可拨动的测试时钟：定时任务/超时用例不 sleep，直接拨表验证。 */
public final class MutableClock extends Clock {
    private final AtomicReference<Instant> current;
    private final ZoneId zone;

    public MutableClock(Instant initial, ZoneId zone) {
        this.current = new AtomicReference<>(initial);
        this.zone = zone;
    }

    public static MutableClock at(String isoInstant) {
        return new MutableClock(Instant.parse(isoInstant), ZoneOffset.UTC);
    }

    public MutableClock advance(Duration d) {
        if (d.isNegative()) throw new IllegalArgumentException("cannot move clock backwards");
        current.updateAndGet(t -> t.plus(d));
        return this;
    }

    public void set(Instant instant) { current.set(instant); }

    @Override public ZoneId getZone() { return zone; }
    @Override public Clock withZone(ZoneId zone) { return new MutableClock(current.get(), zone); }
    @Override public Instant instant() { return current.get(); }
}
