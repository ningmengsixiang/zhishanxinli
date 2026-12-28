package com.ruoyi.zhishan.content;

import com.ruoyi.zhishan.content.mapper.ContentMapper;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** M10 内容与首页运营位装配（TK-040）：ContentService（DCF-014）。 */
@Configuration
public class ZhishanContentConfiguration {
    @Bean
    public ContentService contentService(ContentMapper contentMapper) {
        return new ContentService(contentMapper, Clock.systemUTC());
    }
}