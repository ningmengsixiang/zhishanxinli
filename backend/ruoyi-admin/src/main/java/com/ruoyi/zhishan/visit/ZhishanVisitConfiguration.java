package com.ruoyi.zhishan.visit;

import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.visit.mapper.VisitorMapper;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 来访管理装配（TK-054 / API-COUNSELOR-16）。 */
@Configuration
public class ZhishanVisitConfiguration {
    @Bean
    public VisitorService visitorService(VisitorMapper visitorMapper, CounselorMapper counselorMapper) {
        return new VisitorService(visitorMapper, counselorMapper, Clock.systemUTC());
    }
}
