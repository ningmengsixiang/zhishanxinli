package com.ruoyi.zhishan.feedback;

import com.ruoyi.zhishan.feedback.mapper.FeedbackMapper;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** TK-056 意见反馈与关于我们装配。 */
@Configuration
public class ZhishanFeedbackConfiguration {

    @Bean
    public FeedbackService feedbackService(FeedbackMapper feedbackMapper,
                                           @Value("${zhishan.admin.ticket.first-response-hours:24}") long firstResponseHours,
                                           @Value("${zhishan.admin.ticket.resolve-hours:72}") long resolveHours) {
        return new FeedbackService(feedbackMapper, Clock.systemUTC(), firstResponseHours, resolveHours);
    }
}
