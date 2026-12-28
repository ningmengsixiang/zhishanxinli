package com.ruoyi.zhishan.notify;

import com.ruoyi.zhishan.auth.mapper.AppUserMapper;
import com.ruoyi.zhishan.auth.mapper.UserRow;
import com.ruoyi.zhishan.common.pii.PhoneCipher;

/** phone_cipher 解密手机号（仅确认短信使用）。 */
public class AppUserPhoneLookup implements UserPhoneLookup {
    private final AppUserMapper users;
    private final PhoneCipher cipher;

    public AppUserPhoneLookup(AppUserMapper users, PhoneCipher cipher) {
        this.users = users;
        this.cipher = cipher;
    }

    @Override
    public String findPhone(long userId) {
        UserRow row = users.findById(userId);
        if (row == null || row.getPhoneCipher() == null || row.getPhoneCipher().isBlank()) return null;
        return cipher.decrypt(row.getPhoneCipher());
    }
}
