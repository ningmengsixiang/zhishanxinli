package com.ruoyi.zhishan.auth;

import com.ruoyi.zhishan.common.auth.AppTokenService;
import com.ruoyi.zhishan.common.auth.AuthContextFilter;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * 智善移动端认证装配（M1）：App token、短信验证码、用户/登录日志/协议同意内存 store、
 * 微信/小程序 Mock 适配器与 /api/v1/** 鉴权过滤器。
 */
@Configuration
public class ZhishanAuthConfiguration {
    private static final Logger log = LoggerFactory.getLogger(ZhishanAuthConfiguration.class);

    @Bean
    public AppTokenService appTokenService(@Value("${token.secret:}") String secret) {
        String effective = secret;
        if (effective == null || effective.length() < 16) {
            effective = UUID.randomUUID().toString();
            log.warn("token.secret 未配置或长度不足 16，已为本次进程生成临时签名密钥（重启后 token 失效）");
        }
        return new AppTokenService(effective, Duration.ofDays(7), Clock.systemUTC());
    }

    @Bean
    public SmsSender smsSender() {
        return new MockSmsSender();
    }

    @Bean
    public SmsCodeService smsCodeService(SmsSender smsSender) {
        return new SmsCodeService(smsSender, Clock.systemUTC());
    }

    @Bean
    public UserStore userStore() {
        return new InMemoryUserStore();
    }

    @Bean
    public LoginLogStore loginLogStore() {
        return new InMemoryLoginLogStore();
    }

    @Bean
    public ConsentStore consentStore() {
        return new InMemoryConsentStore();
    }

    @Bean
    public WechatAuthPort wechatAuthPort() {
        return new MockWechatAuthPort();
    }

    @Bean
    public MiniappPhonePort miniappPhonePort() {
        return new MockMiniappPhonePort();
    }

    @Bean
    public PhoneHasher phoneHasher(@Value("${zhishan.pii.phone-pepper:zhishan-local-pepper}") String pepper) {
        return new PhoneHasher(pepper);
    }

    @Bean
    public AppAuthService appAuthService(SmsCodeService smsCodeService, UserStore userStore,
                                         LoginLogStore loginLogStore, ConsentStore consentStore,
                                         AppTokenService appTokenService, WechatAuthPort wechatAuthPort,
                                         MiniappPhonePort miniappPhonePort, PhoneHasher phoneHasher) {
        return new AppAuthService(smsCodeService, userStore, loginLogStore, consentStore, appTokenService,
                wechatAuthPort, miniappPhonePort, phoneHasher, Clock.systemUTC());
    }

    @Bean
    public FilterRegistrationBean<AuthContextFilter> authContextFilter(AppTokenService appTokenService) {
        FilterRegistrationBean<AuthContextFilter> registration =
                new FilterRegistrationBean<>(new AuthContextFilter(appTokenService));
        registration.setName("zhishanAuthContextFilter");
        registration.addUrlPatterns("/api/v1/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }
}