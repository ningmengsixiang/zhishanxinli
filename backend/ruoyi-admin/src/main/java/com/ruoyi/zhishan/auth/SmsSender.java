package com.ruoyi.zhishan.auth;

/** 短信网关端口（第三方适配器隔离，默认 Mock 实现）。 */
public interface SmsSender {
    void send(String phone, String scene, String code);
}