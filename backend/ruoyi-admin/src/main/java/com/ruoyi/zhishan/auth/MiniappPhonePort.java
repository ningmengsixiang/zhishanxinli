package com.ruoyi.zhishan.auth;

/** 小程序手机号授权端口（第三方适配器隔离，默认 Mock 实现）。 */
public interface MiniappPhonePort {
    /** 用小程序 code 与 phoneCode 换取手机号。 */
    String resolvePhone(String code, String phoneCode);
}