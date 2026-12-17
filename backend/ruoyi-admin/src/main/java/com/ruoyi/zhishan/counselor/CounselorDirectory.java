package com.ruoyi.zhishan.counselor;

import java.util.*;

/** TC-007/008 domain slice: filter by category+mode and show availability state. */
public final class CounselorDirectory {
    public record Counselor(long id, Set<String> specialties, Set<String> modes, boolean hasAvailableSlot) {}
    public record AvailabilityView(boolean bookingEnabled, String message, boolean presaleEnabled) {}

    public static List<Counselor> filter(List<Counselor> all, String category, String mode) {
        return all.stream().filter(c -> c.specialties().contains(category) && c.modes().contains(mode)).toList();
    }

    public static AvailabilityView availability(Counselor c) {
        if (!c.hasAvailableSlot()) return new AvailabilityView(false, "暂无可约时间", true);
        return new AvailabilityView(true, "", true);
    }
}
