package com.ruoyi.zhishan.auth;

/** App 微信登录授权端口（第三方适配器隔离，默认 Mock 实现）。 */
public interface WechatAuthPort {
    WechatIdentity exchangeCode(String code);

    record WechatIdentity(String openId, String unionId) {}
}