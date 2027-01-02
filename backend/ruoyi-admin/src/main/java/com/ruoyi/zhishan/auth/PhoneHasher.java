package com.ruoyi.zhishan.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 手机号单向哈希（phone_hash，不可逆）：SHA-256(pepper + ":" + phone)。
 * pepper 由部署配置注入；可逆 PII 加密由 {@link com.ruoyi.zhishan.common.pii.PhoneCipher}（AES-256-GCM）负责，写入 user.phone_cipher。
 */
public final class PhoneHasher {
    private final String pepper;

    public PhoneHasher(String pepper) {
        this.pepper = pepper == null ? "" : pepper;
    }

    public String hash(String phone) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] out = digest.digest((pepper + ":" + phone).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(out);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}