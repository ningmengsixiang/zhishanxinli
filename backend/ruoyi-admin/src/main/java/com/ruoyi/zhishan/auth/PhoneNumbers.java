package com.ruoyi.zhishan.auth;

import java.util.regex.Pattern;

/** 中国大陆手机号校验（登录注册入参共用）。 */
final class PhoneNumbers {
    private static final Pattern MAINLAND_MOBILE = Pattern.compile("^1[3-9]\\d{9}$");

    private PhoneNumbers() {}

    static boolean isValid(String phone) {
        return phone != null && MAINLAND_MOBILE.matcher(phone).matches();
    }
}