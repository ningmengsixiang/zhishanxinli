package com.ruoyi.zhishan.wallet;

/** 提现打款网关抽象（M7 TK-037；本地默认 MockPayoutGateway，生产接微信收付通/银行代付）。 */
public interface PayoutGateway {
    PayoutResult payout(WithdrawalRow withdrawal);
}
