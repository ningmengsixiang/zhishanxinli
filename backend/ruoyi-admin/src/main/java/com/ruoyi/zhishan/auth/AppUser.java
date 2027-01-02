package com.ruoyi.zhishan.auth;

import java.time.Instant;

/**
 * 用户账号核心字段（对应 DATA-001 user 表）。
 * PII 口径：{@code phoneHash} 为不可逆检索哈希；{@code phoneCipher} 为 AES-256-GCM 密文（{@code v1:...}，仅授权场景解密）；不存明文手机号。
 * S3（TK-007）：补齐个人资料字段 avatar / gender / ageRange / city（V1 user 表已有列）。
 */
public record AppUser(
        long id,
        String phoneHash,
        String phoneCipher,
        String nickname,
        String avatar,
        String gender,
        String ageRange,
        String city,
        String status,
        String wechatOpenId,
        String privacyVersion,
        Instant agreedAt,
        Instant lastLoginAt) {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_FROZEN = "FROZEN";
    public static final String STATUS_CANCELED = "CANCELED";

    public AppUser withId(long newId) {
        return new AppUser(newId, phoneHash, phoneCipher, nickname, avatar, gender, ageRange, city, status,
                wechatOpenId, privacyVersion, agreedAt, lastLoginAt);
    }

    public AppUser withLastLoginAt(Instant at) {
        return new AppUser(id, phoneHash, phoneCipher, nickname, avatar, gender, ageRange, city, status,
                wechatOpenId, privacyVersion, agreedAt, at);
    }

    /** 更新个人资料（昵称 / 头像 / 性别 / 年龄段 / 城市），其余字段不变。 */
    public AppUser withProfile(String newNickname, String newAvatar, String newGender, String newAgeRange, String newCity) {
        return new AppUser(id, phoneHash, phoneCipher, newNickname, newAvatar, newGender, newAgeRange, newCity,
                status, wechatOpenId, privacyVersion, agreedAt, lastLoginAt);
    }

    /**
     * 注销匿名化：清除手机号密文、微信绑定与可删个人资料；保留 phoneHash 用于阻止同一手机号再次登录（TC-006 无法再次登录）。
     */
    public AppUser canceled(String anonymizedNickname) {
        return new AppUser(id, phoneHash, null, anonymizedNickname, null, null, null, null, STATUS_CANCELED,
                null, privacyVersion, agreedAt, lastLoginAt);
    }
}