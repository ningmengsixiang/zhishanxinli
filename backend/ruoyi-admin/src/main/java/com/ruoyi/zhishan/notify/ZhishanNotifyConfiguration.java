package com.ruoyi.zhishan.notify;

import com.ruoyi.zhishan.auth.mapper.AppUserMapper;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import com.ruoyi.zhishan.notify.mapper.NotifyMapper;
import java.time.Clock;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * M8 通知中心装配（TK-038）。
 * 配置默认值（CLAR-011）：zhishan.notify.push.enabled=true；zhishan.notify.sms.events=CONSULT_CONFIRMED。
 */
@Configuration
public class ZhishanNotifyConfiguration {

    @Bean
    public PushGateway pushGateway() {
        return new MockPushGateway();
    }

    @Bean
    public NotifySmsGateway notifySmsGateway() {
        return new MockNotifySmsGateway();
    }

    @Bean
    public UserPhoneLookup userPhoneLookup(AppUserMapper users, PhoneCipher cipher) {
        return new AppUserPhoneLookup(users, cipher);
    }

    @Bean
    public NotificationService notificationService(NotifyMapper mapper, UserPhoneLookup phoneLookup,
                                                   PushGateway pushGateway, NotifySmsGateway smsGateway,
                                                   @Value("${zhishan.notify.push.enabled:true}") boolean pushEnabled,
                                                   @Value("${zhishan.notify.sms.events:CONSULT_CONFIRMED}") String smsEvents) {
        Set<String> events = Arrays.stream(smsEvents == null ? new String[0] : smsEvents.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toUnmodifiableSet());
        return new NotificationService(mapper, phoneLookup, pushGateway, smsGateway, Clock.systemUTC(), pushEnabled, events);
    }
}
