package com.ruoyi.zhishan.listen;

import com.ruoyi.zhishan.auth.UserStore;
import com.ruoyi.zhishan.counselor.mapper.CounselorCertMapper;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.evaluation.OrderEvaluationService;
import com.ruoyi.zhishan.im.mapper.ImMapper;
import com.ruoyi.zhishan.listen.mapper.ListenMapper;
import com.ruoyi.zhishan.order.RefundService;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * M6 倾听装配（TK-032 ~ TK-035）。
 * 配置默认值（DCF-010）：zhishan.listen.commission-rate-bp=2000、pay-timeout-minutes=15、dispatch-timeout-seconds=60。
 * 说明：ListeningOrderService 同时作为 PaymentService 的 OrderPaidHook，支付成功即创建派单记录并通知倾听师。
 */
@Configuration
public class ZhishanListenConfiguration {

    @Bean
    public ListeningPackageService listeningPackageService(ListenMapper listenMapper, CounselorMapper counselorMapper,
                                                           CounselorCertMapper certMapper) {
        return new ListeningPackageService(listenMapper, counselorMapper, certMapper);
    }

    @Bean
    public ListeningCatalogService listeningCatalogService(ListenMapper listenMapper, CounselorCertMapper certMapper,
                                                           OrderEvaluationService evaluationService) {
        return new ListeningCatalogService(listenMapper, certMapper, evaluationService, Clock.systemUTC());
    }

    @Bean
    public ListeningOrderService listeningOrderService(ListenMapper listenMapper, OrderMapper orderMapper, ImMapper imMapper,
                                                       CounselorMapper counselorMapper, RefundService refundService,
                                                       UserStore userStore,
                                                       @Value("${zhishan.listen.commission-rate-bp:2000}") int commissionRateBp,
                                                       @Value("${zhishan.listen.pay-timeout-minutes:15}") int payTimeoutMinutes,
                                                       @Value("${zhishan.listen.dispatch-timeout-seconds:60}") int dispatchTimeoutSeconds) {
        return new ListeningOrderService(listenMapper, orderMapper, imMapper, counselorMapper, refundService, userStore,
                Clock.systemUTC(), commissionRateBp, payTimeoutMinutes, dispatchTimeoutSeconds);
    }
}