package com.ruoyi.zhishan.catalog;

import com.ruoyi.zhishan.catalog.mapper.CatalogMapper;
import com.ruoyi.zhishan.catalog.mapper.ProductMapper;
import com.ruoyi.zhishan.counselor.CounselorAccountService;
import com.ruoyi.zhishan.counselor.CounselorCertificationService;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.counselor.mapper.ReviewMapper;
import com.ruoyi.zhishan.presale.PresaleChatService;
import com.ruoyi.zhishan.presale.mapper.PresaleMapper;
import com.ruoyi.zhishan.schedule.ScheduleService;
import com.ruoyi.zhishan.schedule.mapper.ScheduleMapper;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** S4 商品与排期装配（TK-011 / TK-012 / TK-013 / TK-014 / TK-015）。 */
@Configuration
public class ZhishanS4Configuration {

    @Bean
    public CounselorCatalogService counselorCatalogService(CatalogMapper catalogMapper, ProductMapper productMapper,
                                                           ScheduleMapper scheduleMapper) {
        return new CounselorCatalogService(catalogMapper, productMapper, scheduleMapper, Clock.systemUTC());
    }

    @Bean
    public CounselorProductService counselorProductService(CounselorAccountService counselorAccountService,
                                                           CounselorCertificationService counselorCertificationService,
                                                           CounselorCatalogService counselorCatalogService,
                                                           ProductMapper productMapper,
                                                           ScheduleMapper scheduleMapper,
                                                           ReviewMapper reviewMapper) {
        return new CounselorProductService(counselorAccountService, counselorCertificationService,
                counselorCatalogService, productMapper, scheduleMapper, reviewMapper, Clock.systemUTC());
    }

    @Bean
    public ScheduleService scheduleService(CounselorAccountService counselorAccountService,
                                           CatalogMapper catalogMapper, ScheduleMapper scheduleMapper) {
        return new ScheduleService(counselorAccountService, catalogMapper, scheduleMapper, Clock.systemUTC());
    }

    @Bean
    public PresaleChatService presaleChatService(PresaleMapper presaleMapper, CounselorMapper counselorMapper,
                                                 CatalogMapper catalogMapper,
                                                 @Value("${zhishan.presale.daily-message-limit:20}") int dailyMessageLimit) {
        return new PresaleChatService(presaleMapper, counselorMapper, catalogMapper, dailyMessageLimit, Clock.systemUTC());
    }
}