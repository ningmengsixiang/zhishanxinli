package com.ruoyi.zhishan.counselor;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CounselorDirectoryTest {
    @Test
    void tc007_filterShowsOnlyMatchingCategoryAndMode() {
        var a = new CounselorDirectory.Counselor(1, Set.of("情绪压力"), Set.of("视频","图文"), true);
        var b = new CounselorDirectory.Counselor(2, Set.of("恋爱"), Set.of("图文"), false);
        var out = CounselorDirectory.filter(List.of(a,b), "情绪压力", "视频");
        assertTrue(out.contains(a)); assertFalse(out.contains(b));
        assertEquals(List.of(a), out);
    }

    @Test
    void tc008_unavailableCounselorShowsNoSlotAndKeepsPresale() {
        var b = new CounselorDirectory.Counselor(2, Set.of("恋爱"), Set.of("图文"), false);
        var v = CounselorDirectory.availability(b);
        assertFalse(v.bookingEnabled()); assertEquals("暂无可约时间", v.message()); assertTrue(v.presaleEnabled());
    }
}
