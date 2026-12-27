package com.ruoyi.zhishan.common.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Objects;

/**
 * 金额工具（TK-003）：全链路以"分"为单位的 long 计算，禁止 double/float。
 * 佣金/结算按万分比（bp）计算并四舍五入到分；任何溢出都 fail-fast 抛 ArithmeticException。
 */
public final class MoneyCalc {
    private static final BigDecimal TEN_THOUSAND = BigDecimal.valueOf(10000);
    private MoneyCalc() {}

    /** 校验费率万分比：0 <= rateBp <= 10000。 */
    public static int requireRateBp(int rateBp) {
        if (rateBp < 0 || rateBp > 10000) throw new IllegalArgumentException("rateBp out of range: " + rateBp);
        return rateBp;
    }

    /** 平台佣金 = amountCent * rateBp / 10000，HALF_UP 到分。 */
    public static long commissionCent(long amountCent, int rateBp) {
        if (amountCent < 0) throw new IllegalArgumentException("amountCent must be >= 0");
        requireRateBp(rateBp);
        return BigDecimal.valueOf(amountCent).multiply(BigDecimal.valueOf(rateBp))
                .divide(TEN_THOUSAND, 0, RoundingMode.HALF_UP).longValueExact();
    }

    /** 咨询师结算净额 = amountCent - commissionCent。 */
    public static long netIncomeCent(long amountCent, int rateBp) {
        return Math.subtractExact(amountCent, commissionCent(amountCent, rateBp));
    }

    /** 严格求和，溢出抛 ArithmeticException。 */
    public static long sumCent(Collection<Long> cents) {
        Objects.requireNonNull(cents);
        long total = 0L;
        for (Long c : cents) total = Math.addExact(total, Objects.requireNonNull(c));
        return total;
    }

    /** "12.34" -> 1234；最多两位小数，禁止负号/科学计数/空白。 */
    public static long yuanToCent(String yuan) {
        if (yuan == null) throw new IllegalArgumentException("yuan is null");
        String s = yuan.trim();
        if (!s.matches("\\d{1,12}(\\.\\d{1,2})?")) throw new IllegalArgumentException("invalid yuan amount: " + yuan);
        return new BigDecimal(s).movePointRight(2).longValueExact();
    }

    /** 分 -> 两位小数字符串（无货币符号），如 1234 -> "12.34"，-5 -> "-0.05"。 */
    public static String centToYuan(long cents) {
        BigDecimal v = BigDecimal.valueOf(cents).movePointLeft(2).setScale(2, RoundingMode.UNNECESSARY);
        return v.toPlainString();
    }
}
