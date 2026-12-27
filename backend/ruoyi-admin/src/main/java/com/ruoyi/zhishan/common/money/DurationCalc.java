package com.ruoyi.zhishan.common.money;

import java.time.Duration;
import java.time.Instant;

/**
 * 时长/倒计时工具（TK-003）：服务时长、剩余时间、宽限期、过期时间统一走这里，避免各端自写取整逻辑。
 * 展示口径 mm:ss（分钟可超过 59，如 3600 秒显示 "60:00"），负数一律钳制为 0。
 */
public final class DurationCalc {
    private DurationCalc() {}

    public static long addMinutes(int minutes) {
        if (minutes < 0) throw new IllegalArgumentException("minutes must be >= 0");
        return Math.multiplyExact((long) minutes, 60L);
    }

    public static long remainingSeconds(Instant start, long totalSeconds, Instant now) {
        if (totalSeconds < 0) throw new IllegalArgumentException("totalSeconds must be >= 0");
        long elapsed = Duration.between(start, now).getSeconds();
        return Math.max(0L, totalSeconds - Math.max(0L, elapsed));
    }

    /** 剩余秒数展示为 mm:ss（向零取整，负数显示 00:00）。 */
    public static String formatMmSs(long seconds) {
        long s = Math.max(0L, seconds);
        long mm = s / 60;
        long ss = s % 60;
        return String.format("%02d:%02d", mm, ss);
    }

    /** 服务到期时刻 = 开始时刻 + 服务时长 + 宽限期（宽限期默认 5 秒，SDD §4.3）。 */
    public static Instant expireAt(Instant start, long totalSeconds, long graceSeconds) {
        if (totalSeconds < 0 || graceSeconds < 0) throw new IllegalArgumentException("negative duration");
        return start.plusSeconds(totalSeconds).plusSeconds(graceSeconds);
    }

    public static boolean isExpired(Instant deadline, Instant now) {
        return !now.isBefore(deadline);
    }
}
