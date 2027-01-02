package com.ruoyi.zhishan.common.money;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** TK-003：金额工具穷举测试（佣金四舍五入、净额守恒、溢出 fail-fast、元分转换边界）。 */
class MoneyCalcTest {

    @Test
    void commissionRoundingHalfUpAtCentBoundaries() {
        assertEquals(0L, MoneyCalc.commissionCent(0, 2000));
        assertEquals(0L, MoneyCalc.commissionCent(10000, 0));
        assertEquals(10000L, MoneyCalc.commissionCent(10000, 10000));
        assertEquals(2000L, MoneyCalc.commissionCent(10000, 2000));
        assertEquals(1L, MoneyCalc.commissionCent(1, 5000), "0.5 分 HALF_UP 进位到 1");
        assertEquals(0L, MoneyCalc.commissionCent(1, 4999), "0.4999 分舍去");
        assertEquals(2L, MoneyCalc.commissionCent(3, 5000), "1.5 分 HALF_UP 进位到 2");
        assertEquals(0L, MoneyCalc.commissionCent(1, 1500));
        assertEquals(2L, MoneyCalc.commissionCent(10, 1500), "1.5 分 HALF_UP 进位到 2");
        assertEquals(10L, MoneyCalc.commissionCent(333, 300), "9.99 分 -> 10");
        assertEquals(9900L, MoneyCalc.commissionCent(99000, 1000));
        assertEquals(1L, MoneyCalc.commissionCent(99, 100), "0.99 -> 1");
    }

    @Test
    void netPlusCommissionAlwaysEqualsAmountForSampledGrid() {
        long[] amounts = {0, 1, 2, 3, 7, 10, 99, 100, 333, 999, 1000, 12345, 100000, 999999999L};
        int[] rates = {0, 1, 100, 300, 500, 1000, 1500, 2000, 3333, 5000, 9999, 10000};
        for (long a : amounts) {
            for (int r : rates) {
                long commission = MoneyCalc.commissionCent(a, r);
                long net = MoneyCalc.netIncomeCent(a, r);
                assertEquals(a, commission + net, "a=" + a + " r=" + r);
                assertTrue(commission >= 0 && commission <= a, "a=" + a + " r=" + r);
                assertTrue(net >= 0 && net <= a, "a=" + a + " r=" + r);
            }
        }
        assertEquals(MoneyCalc.commissionCent(12345, 5000), MoneyCalc.commissionCent(12345, 5000));
        assertTrue(MoneyCalc.commissionCent(12345, 3000) <= MoneyCalc.commissionCent(12345, 3100));
    }

    @Test
    void hugeAmountDoesNotOverflowSilently() {
        assertEquals(200_000_000_000L, MoneyCalc.commissionCent(1_000_000_000_000L, 2000));
        assertEquals(Long.MAX_VALUE, MoneyCalc.commissionCent(Long.MAX_VALUE, 10000), "顶格费率不溢出");
        assertEquals(0L, MoneyCalc.netIncomeCent(Long.MAX_VALUE, 10000));
        assertThrows(ArithmeticException.class, () -> MoneyCalc.sumCent(Arrays.asList(Long.MAX_VALUE, 1L)));
    }

    @Test
    void invalidInputsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> MoneyCalc.commissionCent(-1, 100));
        assertThrows(IllegalArgumentException.class, () -> MoneyCalc.commissionCent(100, -1));
        assertThrows(IllegalArgumentException.class, () -> MoneyCalc.commissionCent(100, 10001));
        assertEquals(0, MoneyCalc.requireRateBp(0));
        assertEquals(10000, MoneyCalc.requireRateBp(10000));
    }

    @Test
    void sumCentIsExactAndNullSafe() {
        assertEquals(0L, MoneyCalc.sumCent(List.of()));
        assertEquals(6L, MoneyCalc.sumCent(List.of(1L, 2L, 3L)));
        assertEquals(100L, MoneyCalc.sumCent(List.of(100L, 0L, 0L)));
        assertThrows(NullPointerException.class, () -> MoneyCalc.sumCent(Arrays.asList(1L, null)));
        assertThrows(NullPointerException.class, () -> MoneyCalc.sumCent(null));
    }

    @Test
    void yuanToCentAcceptsValidAmountsOnly() {
        assertEquals(0L, MoneyCalc.yuanToCent("0"));
        assertEquals(0L, MoneyCalc.yuanToCent("0.00"));
        assertEquals(1L, MoneyCalc.yuanToCent("0.01"));
        assertEquals(1200L, MoneyCalc.yuanToCent("12"));
        assertEquals(1230L, MoneyCalc.yuanToCent("12.3"));
        assertEquals(1234L, MoneyCalc.yuanToCent("12.34"));
        assertEquals(1234L, MoneyCalc.yuanToCent(" 12.34 "));
        assertEquals(99999999999999L, MoneyCalc.yuanToCent("999999999999.99"));
        for (String bad : List.of("", " ", "-1", "-0.01", "1.234", "abc", "1e3", "1.", ".5", "1,000", "+1", "1 2", "１２")) {
            assertThrows(IllegalArgumentException.class, () -> MoneyCalc.yuanToCent(bad), "应拒绝: [" + bad + "]");
        }
        assertThrows(IllegalArgumentException.class, () -> MoneyCalc.yuanToCent(null));
        assertThrows(IllegalArgumentException.class, () -> MoneyCalc.yuanToCent("1234567890123"));
    }

    @Test
    void centToYuanFormatsTwoDecimals() {
        assertEquals("0.00", MoneyCalc.centToYuan(0));
        assertEquals("0.01", MoneyCalc.centToYuan(1));
        assertEquals("0.10", MoneyCalc.centToYuan(10));
        assertEquals("12.34", MoneyCalc.centToYuan(1234));
        assertEquals("-0.05", MoneyCalc.centToYuan(-5));
        assertEquals("-12.34", MoneyCalc.centToYuan(-1234));
        assertEquals("92233720368547758.07", MoneyCalc.centToYuan(Long.MAX_VALUE));
        assertEquals("0.00", MoneyCalc.centToYuan(MoneyCalc.yuanToCent("0.00")));
    }

    @Test
    void roundTripYuanToCentToYuanForSamples() {
        for (String y : List.of("0.00", "0.01", "0.99", "1.00", "12.30", "12.34", "1000.00", "999999999999.99")) {
            assertEquals(y, MoneyCalc.centToYuan(MoneyCalc.yuanToCent(y)));
        }
    }
}
