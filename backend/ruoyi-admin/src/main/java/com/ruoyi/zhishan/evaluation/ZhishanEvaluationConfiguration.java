package com.ruoyi.zhishan.evaluation;

import com.ruoyi.zhishan.auth.UserStore;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.evaluation.mapper.EvaluationMapper;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.wallet.WalletService;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** M5 评价装配（TK-031）：评价期默认 7 天（SDD §9 / PRD 默认参数 评价期 7 天；zhishan.evaluation.period-days）。 */
@Configuration
public class ZhishanEvaluationConfiguration {

    @Bean
    public OrderEvaluationService orderEvaluationService(EvaluationMapper evaluations, OrderMapper orders,
                                                         CounselorMapper counselors, UserStore users,
                                                         WalletService walletService,
                                                         @Value("${zhishan.evaluation.period-days:7}") int periodDays) {
        return new OrderEvaluationService(evaluations, orders, counselors, users, walletService, periodDays, Clock.systemUTC());
    }
}