package com.ruoyi.zhishan.common.money;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/** TK-003：时长/倒计时工具穷举测试。 */
class DurationCalcTest {
    private static final Instant T0 = Instant.parse("2026-12-27T02:00:00Z");

    @Test
    void addMinutesConvertsToSeconds() {
        assertEquals(0L, DurationCalc.addMinutes(0));
        assertEquals(60L, DurationCalc.addMinutes(1));
        assertEquals(1500L, DurationCalc.addMinutes(25));
        assertEquals(50L * 60L, DurationCalc.addMinutes(50));
        assertEquals(300L, DurationCalc.addMinutes(5));
        assertThrows(IllegalArgumentException.class, () -> DurationCalc.addMinutes(-1));
    }

    @Test
    void remainingSecondsClampsAtZeroAndBeforeStart() {
        assertEquals(3000L, DurationCalc.remainingSeconds(T0, 3000, T0));
        assertEquals(2999L, DurationCalc.remainingSeconds(T0, 3000, T0.plusSeconds(1)));
        assertEquals(1500L, DurationCalc.remainingSeconds(T0, 3000, T0.plusSeconds(1500)));
        assertEquals(1L, DurationCalc.remainingSeconds(T0, 3000, T0.plusMillis(2999_000)));
        assertEquals(0L, DurationCalc.remainingSeconds(T0, 3000, T0.plusSeconds(3000)));
        assertEquals(0L, DurationCalc.remainingSeconds(T0, 3000, T0.plusSeconds(9999)));
        assertEquals(3000L, DurationCalc.remainingSeconds(T0, 3000, T0.minusSeconds(10)), "时钟早于开始按满额");
        assertEquals(0L, DurationCalc.remainingSeconds(T0, 0, T0));
        assertThrows(IllegalArgumentException.class, () -> DurationCalc.remainingSeconds(T0, -1, T0));
    }

    @Test
    void formatMmSsCoversBoundaries() {
        assertEquals("00:00", DurationCalc.formatMmSs(0));
        assertEquals("00:00", DurationCalc.formatMmSs(-3));
        assertEquals("00:05", DurationCalc.formatMmSs(5));
        assertEquals("00:59", DurationCalc.formatMmSs(59));
        assertEquals("01:00", DurationCalc.formatMmSs(60));
        assertEquals("04:59", DurationCalc.formatMmSs(299));
        assertEquals("05:00", DurationCalc.formatMmSs(300), "剩余 5 分钟提醒点");
        assertEquals("50:00", DurationCalc.formatMmSs(3000));
        assertEquals("59:59", DurationCalc.formatMmSs(3599));
        assertEquals("60:00", DurationCalc.formatMmSs(3600), "超过 1 小时分钟继续累加");
        assertEquals("100:00", DurationCalc.formatMmSs(6000));
    }

    @Test
    void expireAtAddsServiceDurationAndGrace() {
        assertEquals(T0.plusSeconds(3005), DurationCalc.expireAt(T0, 3000, 5));
        assertEquals(T0.plusSeconds(3000), DurationCalc.expireAt(T0, 3000, 0));
        assertEquals(T0.plusSeconds(120), DurationCalc.expireAt(T0, 120, 0));
        assertThrows(IllegalArgumentException.class, () -> DurationCalc.expireAt(T0, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> DurationCalc.expireAt(T0, 0, -1));
    }

    @Test
    void isExpiredIsInclusiveAtDeadline() {
        Instant deadline = T0.plusSeconds(3005);
        assertFalse(DurationCalc.isExpired(deadline, T0.plusSeconds(3004)));
        assertTrue(DurationCalc.isExpired(deadline, deadline));
        assertTrue(DurationCalc.isExpired(deadline, deadline.plusSeconds(1)));
    }
}
