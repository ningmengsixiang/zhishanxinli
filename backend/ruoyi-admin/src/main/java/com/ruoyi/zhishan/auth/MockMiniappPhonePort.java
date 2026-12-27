package com.ruoyi.zhishan.auth;

import com.ruoyi.zhishan.common.ApiException;

/** 默认 Mock 小程序手机号适配器：phoneCode 直接传大陆手机号时原样返回（不访问微信接口）。 */
public final class MockMiniappPhonePort implements MiniappPhonePort {
    @Override
    public String resolvePhone(String code, String phoneCode) {
        if (phoneCode == null || !PhoneNumbers.isValid(phoneCode.trim())) {
            throw new ApiException("COMMON_PARAM_INVALID", 400, "手机号授权失败，请重试");
        }
        return phoneCode.trim();
    }
}