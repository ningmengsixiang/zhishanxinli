package com.ruoyi.zhishan.notify;

/** 确认短信手机号解析口（M8 TK-038）：仅授权场景解密 phone_cipher，不落日志。 */
@FunctionalInterface
public interface UserPhoneLookup {
    String findPhone(long userId);
}
