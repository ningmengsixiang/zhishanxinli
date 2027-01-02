package com.ruoyi.zhishan.assessment;

import com.ruoyi.zhishan.assessment.mapper.AssessmentMapper;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** M9 在线测评装配（TK-039）：OnlineAssessmentService（本地直接支付受理，不接真实支付渠道；DCF-013）。 */
@Configuration
public class ZhishanAssessmentConfiguration {
    @Bean
    public OnlineAssessmentService onlineAssessmentService(AssessmentMapper assessmentMapper) {
        return new OnlineAssessmentService(assessmentMapper, Clock.systemUTC());
    }
}
