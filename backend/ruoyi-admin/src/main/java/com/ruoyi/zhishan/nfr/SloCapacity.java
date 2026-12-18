package com.ruoyi.zhishan.nfr;

/** TC-221 SLO budget and TC-222 capacity assumption gates. */
public final class SloCapacity {
    public static final int MINUTES_30_DAYS = 30 * 24 * 60;
    public static final double MIN_AVAILABILITY = 0.999;
    public static final int USERS = 100_000, DAU = 10_000, DAILY_ORDERS = 2_000, ACTIVE_COUNSELORS = 2_000;
    public static final int PEAK_READ_QPS = 200, PEAK_WRITE_QPS = 50, WS_CONNECTIONS = 10_000;
    public static boolean meetsAvailability(double downtimeMinutes) { return 1.0 - downtimeMinutes / MINUTES_30_DAYS >= MIN_AVAILABILITY; }
    public static boolean withinCapacity(int readQps, int writeQps, int wsConnections) { return readQps <= PEAK_READ_QPS && writeQps <= PEAK_WRITE_QPS && wsConnections <= WS_CONNECTIONS; }
}
