package com.ruoyi.zhishan.im;

import com.ruoyi.zhishan.auth.UserStore;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.im.mapper.ImMapper;
import com.ruoyi.zhishan.notify.NotifyEventPublisher;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.safety.ContentSafetyService;
import com.ruoyi.zhishan.serving.ServiceTimerService;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * M3-IM 装配（TK-022 ~ TK-025）。
 * 配置默认值（SDD §9）：message.recall_minutes=2（zhishan.im.recall-minutes）、
 * 售前私聊每日每会话上限 20（zhishan.presale.daily-message-limit，与 S4 PresaleChatService 同键）。
 */
@Configuration
public class ZhishanImConfiguration {

    @Bean
    public SessionGuard sessionGuard(ImMapper imMapper, CounselorMapper counselorMapper) {
        return new SessionGuard(imMapper, counselorMapper);
    }

    @Bean
    public ImSessionService imSessionService(ImMapper imMapper, SessionGuard sessionGuard, CounselorMapper counselorMapper,
                                             UserStore userStore, OrderMapper orderMapper, ServiceTimerService serviceTimerService,
                                             @Value("${zhishan.im.recall-minutes:2}") int recallMinutes) {
        return new ImSessionService(imMapper, sessionGuard, counselorMapper, userStore, orderMapper, recallMinutes,
                serviceTimerService, Clock.systemUTC());
    }

    @Bean
    public ImMessageService imMessageService(ImMapper imMapper, SessionGuard sessionGuard, CounselorMapper counselorMapper,
                                             @Value("${zhishan.im.recall-minutes:2}") int recallMinutes,
                                             @Value("${zhishan.presale.daily-message-limit:20}") int presaleDailyLimit,
                                             NotifyEventPublisher notifyEventPublisher, ContentSafetyService contentSafetyService) {
        return new ImMessageService(imMapper, sessionGuard, recallMinutes, presaleDailyLimit, Clock.systemUTC(),
                notifyEventPublisher, contentSafetyService, counselorMapper);
    }
}