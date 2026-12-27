package com.ruoyi.zhishan.auth;

import java.time.Instant;

/** 用户账号核心字段（对应 DATA-001 user 表；PII 只保留 phone_hash，不存明文手机号）。 */
public record AppUser(
        long id,
        String phoneHash,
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
        return new AppUser(newId, phoneHash, nickname, status, wechatOpenId, privacyVersion, agreedAt, lastLoginAt);
    }

    public AppUser withLastLoginAt(Instant at) {
        return new AppUser(id, phoneHash, nickname, status, wechatOpenId, privacyVersion, agreedAt, at);
    }
}