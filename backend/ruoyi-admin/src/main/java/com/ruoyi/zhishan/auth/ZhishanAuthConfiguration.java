package com.ruoyi.zhishan.auth;

import com.ruoyi.zhishan.auth.mapper.AppUserMapper;
import com.ruoyi.zhishan.auth.mapper.ConsentRecordMapper;
import com.ruoyi.zhishan.auth.mapper.UserLoginLogMapper;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AppTokenService;
import com.ruoyi.zhishan.common.auth.AuthContextFilter;
import com.ruoyi.zhishan.common.auth.RedisTokenRevocationStore;
import com.ruoyi.zhishan.common.auth.TokenRevocationStore;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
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
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 智善移动端认证装配（M1）：App token（Redis 撤销黑名单）、短信验证码、
 * 用户 / 登录日志 / 协议同意的 MyBatis 持久化实现、微信 / 小程序 Mock 适配器与 /api/v1/** 鉴权过滤器。
 */
@Configuration
public class ZhishanAuthConfiguration {
    private static final Logger log = LoggerFactory.getLogger(ZhishanAuthConfiguration.class);

    @Bean
    public TokenRevocationStore tokenRevocationStore(StringRedisTemplate stringRedisTemplate) {
        return new RedisTokenRevocationStore(stringRedisTemplate);
    }

    @Bean
    public AppTokenService appTokenService(@Value("${token.secret:}") String secret,
                                           TokenRevocationStore tokenRevocationStore) {
        String effective = secret;
        if (effective == null || effective.length() < 16) {
            effective = UUID.randomUUID().toString();
            log.warn("token.secret 未配置或长度不足 16，已为本次进程生成临时签名密钥（重启后 token 失效）");
        }
        return new AppTokenService(effective, Duration.ofDays(7), Clock.systemUTC(), tokenRevocationStore);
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
    public UserStore userStore(AppUserMapper appUserMapper) {
        return new MybatisUserStore(appUserMapper);
    }

    @Bean
    public LoginLogStore loginLogStore(UserLoginLogMapper userLoginLogMapper) {
        return new MybatisLoginLogStore(userLoginLogMapper);
    }

    @Bean
    public ConsentStore consentStore(ConsentRecordMapper consentRecordMapper) {
        return new MybatisConsentStore(consentRecordMapper);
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

    /** PII 加密（AES-256-GCM）：优先 zhishan.pii.enc-key / 环境变量 PII_ENC_KEY（32 字节 Base64）；未配置时用本地开发密钥并告警。 */
    @Bean
    public PhoneCipher phoneCipher(@Value("${zhishan.pii.enc-key:${PII_ENC_KEY:}}") String key) {
        String effective = key;
        if (effective == null || effective.isBlank()) {
            effective = "zhishan-local-dev-pii-key";
            log.warn("zhishan.pii.enc-key / PII_ENC_KEY 未配置，使用本地开发默认密钥（生产必须配置 32 字节 Base64 密钥）");
        }
        return PhoneCipher.fromKeyText(effective);
    }

    @Bean
    public AppAuthService appAuthService(SmsCodeService smsCodeService, UserStore userStore,
                                         LoginLogStore loginLogStore, ConsentStore consentStore,
                                         AppTokenService appTokenService, WechatAuthPort wechatAuthPort,
                                         MiniappPhonePort miniappPhonePort, PhoneHasher phoneHasher,
                                         PhoneCipher phoneCipher) {
        return new AppAuthService(smsCodeService, userStore, loginLogStore, consentStore, appTokenService,
                wechatAuthPort, miniappPhonePort, phoneHasher, phoneCipher, Clock.systemUTC());
    }

    /** 真实应用注册 traceId 过滤器（须早于 AuthContextFilter 执行，便于 403 响应也带 traceId）。 */
    @Bean
    public FilterRegistrationBean<TraceIdFilter> traceIdFilter() {
        FilterRegistrationBean<TraceIdFilter> registration = new FilterRegistrationBean<>(new TraceIdFilter());
        registration.setName("zhishanTraceIdFilter");
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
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