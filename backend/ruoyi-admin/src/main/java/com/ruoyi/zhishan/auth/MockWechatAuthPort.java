package com.ruoyi.zhishan.auth;

import com.ruoyi.zhishan.common.ApiException;

/** 默认 Mock 微信授权适配器：按 code 派生稳定的 openId（不访问微信开放平台）。 */
public final class MockWechatAuthPort implements WechatAuthPort {
    @Override
    public WechatIdentity exchangeCode(String code) {
        if (code == null || code.isBlank()) {
            throw new ApiException("AUTH_FORBIDDEN", 403, "微信授权失败，请重试");
        }
        return new WechatIdentity("wx-openid-" + code, null);
    }
}