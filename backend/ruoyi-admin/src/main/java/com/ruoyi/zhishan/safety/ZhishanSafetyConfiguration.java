package com.ruoyi.zhishan.safety;

import com.ruoyi.zhishan.im.SessionGuard;
import com.ruoyi.zhishan.safety.mapper.SafetyMapper;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** TK-055 内容安全装配：ContentSafetyService（文本筛查 / 安全事件 / 投诉举报 / 留存清理）+ 每日留存清理定时。 */
@Configuration
@EnableScheduling
public class ZhishanSafetyConfiguration {

    @Bean
    public ContentSafetyService contentSafetyService(SafetyMapper safetyMapper, SessionGuard sessionGuard,
                                                     @Value("${zhishan.admin.ticket.first-response-hours:24}") long firstResponseHours,
                                                     @Value("${zhishan.admin.ticket.resolve-hours:72}") long resolveHours) {
        return new ContentSafetyService(safetyMapper, sessionGuard, Clock.systemUTC(), firstResponseHours, resolveHours);
    }
}