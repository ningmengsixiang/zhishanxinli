package com.ruoyi.zhishan.wallet;

/** 本地打款网关：同步受理成功并返回幂等渠道流水号（PAY + 提现单号），不发起真实资金划转。 */
public class MockPayoutGateway implements PayoutGateway {
    @Override
    public PayoutResult payout(WithdrawalRow withdrawal) {
        return PayoutResult.success("PAY" + withdrawal.getWithdrawNo());
    }
}
