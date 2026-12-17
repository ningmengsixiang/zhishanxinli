package com.ruoyi.zhishan.wallet;
import java.util.*;
public final class WalletSettlementService {
    private long availableCent = 0;
    private long frozenCent = 0;
    private long ledgerTotalCent = 0;
    private final List<String> withdrawals = new ArrayList<>();
    public void settleOrder(long paidCent, int commissionRateBp) { long income = paidCent * (10000 - commissionRateBp) / 10000; availableCent += income; ledgerTotalCent += income; }
    public void grantAvailable(long cent) { availableCent += cent; }
    public String withdraw(long amountCent, boolean hasValidBankCard) {
        if (!hasValidBankCard) return "请先绑定银行卡";
        if (amountCent <= 0 || amountCent > availableCent) return "可提现余额不足";
        availableCent -= amountCent; frozenCent += amountCent; withdrawals.add("待审核"); return "";
    }
    public long availableCent() { return availableCent; }
    public long frozenCent() { return frozenCent; }
    public long ledgerTotalCent() { return ledgerTotalCent; }
    public int withdrawalCount() { return withdrawals.size(); }
}
