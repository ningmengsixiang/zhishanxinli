package com.ruoyi.zhishan.serving;

import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.im.SessionGuard;
import com.ruoyi.zhishan.im.mapper.ImMapper;
import com.ruoyi.zhishan.notify.NotifyEventPublisher;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.serving.mapper.ServiceSessionMapper;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * M4 在线服务运行时装配（TK-026 ~ TK-030）。
 * 配置默认值（SDD §9）：call.ring_timeout_seconds=60（zhishan.call.ring-timeout-seconds）、
 * extra_time.response_timeout_seconds=120（zhishan.extra-time.response-timeout-seconds）、
 * extra_time.price_per_15min_cent=1500（zhishan.extra-time.price-per-15min-cent，业务可配，DCF-008）、
 * service.grace_seconds=5（zhishan.service.grace-seconds）。
 */
@Configuration
public class ZhishanServingConfiguration {

    @Bean
    public ServiceTimerService serviceTimerService(ServiceSessionMapper sessions, ImMapper imMapper, OrderMapper orderMapper,
                                                   CounselorMapper counselorMapper,
                                                   @Value("${zhishan.service.grace-seconds:5}") int graceSeconds,
                                                   NotifyEventPublisher notifyEventPublisher) {
        return new ServiceTimerService(sessions, imMapper, orderMapper, graceSeconds, Clock.systemUTC(), counselorMapper,
                notifyEventPublisher);
    }

    @Bean
    public CallService callService(ServiceSessionMapper sessions, ImMapper imMapper, SessionGuard sessionGuard,
                                   ServiceTimerService serviceTimerService,
                                   @Value("${zhishan.call.ring-timeout-seconds:60}") int ringTimeoutSeconds,
                                   NotifyEventPublisher notifyEventPublisher) {
        return new CallService(sessions, imMapper, sessionGuard, serviceTimerService, ringTimeoutSeconds,
                Clock.systemUTC(), notifyEventPublisher);
    }

    @Bean
    public ExtraTimeService extraTimeService(ServiceSessionMapper sessions, ImMapper imMapper, SessionGuard sessionGuard,
                                             ServiceTimerService serviceTimerService,
                                             @Value("${zhishan.extra-time.response-timeout-seconds:120}") int responseTimeoutSeconds,
                                             @Value("${zhishan.extra-time.price-per-15min-cent:1500}") long pricePer15minCent) {
        return new ExtraTimeService(sessions, imMapper, sessionGuard, serviceTimerService, responseTimeoutSeconds,
                pricePer15minCent, Clock.systemUTC());
    }

    @Bean
    public EndService endService(ServiceSessionMapper sessions, ImMapper imMapper, OrderMapper orderMapper,
                                 SessionGuard sessionGuard, ServiceTimerService serviceTimerService,
                                 CounselorMapper counselorMapper, NotifyEventPublisher notifyEventPublisher) {
        return new EndService(sessions, imMapper, orderMapper, sessionGuard, serviceTimerService, counselorMapper,
                Clock.systemUTC(), notifyEventPublisher);
    }
}