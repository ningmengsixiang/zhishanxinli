package com.ruoyi.zhishan.wallet;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.wallet.mapper.WalletMapper;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * M7 钱包装配（TK-036 / TK-037）。
 * 配置默认值（DCF-011）：zhishan.wallet.min-withdraw-cent=1000、second-review-threshold-cent=50000；
 * 打款网关默认本地 MockPayoutGateway（同步受理，不发真实资金划转）。
 */
@Configuration
public class ZhishanWalletConfiguration {

    @Bean
    public WalletService walletService(WalletMapper walletMapper, OrderMapper orderMapper, CounselorMapper counselorMapper,
                                       PhoneCipher phoneCipher,
                                       @Value("${zhishan.wallet.min-withdraw-cent:1000}") long minWithdrawCent,
                                       @Value("${zhishan.wallet.second-review-threshold-cent:50000}") long secondReviewThresholdCent) {
        return new WalletService(walletMapper, orderMapper, counselorMapper, new MockPayoutGateway(), phoneCipher,
                new ObjectMapper(), Clock.systemUTC(), minWithdrawCent, secondReviewThresholdCent);
    }
}
