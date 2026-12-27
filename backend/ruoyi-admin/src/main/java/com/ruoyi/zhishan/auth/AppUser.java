package com.ruoyi.zhishan.auth;

import java.time.Instant;

/**
 * 用户账号核心字段（对应 DATA-001 user 表）。
 * PII 口径：{@code phoneHash} 为不可逆检索哈希；{@code phoneCipher} 为 AES-256-GCM 密文（{@code v1:...}，仅授权场景解密）；不存明文手机号。
 */
public record AppUser(
        long id,
        String phoneHash,
        String phoneCipher,
        String nickname,
        String status,
        String wechatOpenId,
        String privacyVersion,
        Instant agreedAt,
        Instant lastLoginAt) {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_FROZEN = "FROZEN";
    public static final String STATUS_CANCELED = "CANCELED";

    public AppUser withId(long newId) {
        return new AppUser(newId, phoneHash, phoneCipher, nickname, status, wechatOpenId, privacyVersion, agreedAt, lastLoginAt);
    }

    public AppUser withLastLoginAt(Instant at) {
        return new AppUser(id, phoneHash, phoneCipher, nickname, status, wechatOpenId, privacyVersion, agreedAt, at);
    }
}