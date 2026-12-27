package com.ruoyi.zhishan.common.auth;

import java.time.Duration;
import java.util.Objects;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Redis 令牌撤销存储（多实例共享）：key = {@code zhishan:token:revoked:<jti>}，TTL = 令牌剩余有效期；
 * 用户级失效水位 key = {@code zhishan:token:user-revoked-before:<userId>}（S3 注销，API-USER-02）。
 */
public final class RedisTokenRevocationStore implements TokenRevocationStore {
    public static final String KEY_PREFIX = "zhishan:token:revoked:";
    public static final String USER_KEY_PREFIX = "zhishan:token:user-revoked-before:";

    private final StringRedisTemplate redis;

    public RedisTokenRevocationStore(StringRedisTemplate redis) {
        this.redis = Objects.requireNonNull(redis);
    }

    @Override
    public void revoke(String jti, long ttlSeconds) {
        if (jti == null || jti.isEmpty() || ttlSeconds <= 0) return;
        redis.opsForValue().set(KEY_PREFIX + jti, "1", Duration.ofSeconds(ttlSeconds));
    }

    @Override
    public boolean isRevoked(String jti) {
        if (jti == null || jti.isEmpty()) return false;
        return Boolean.TRUE.equals(redis.hasKey(KEY_PREFIX + jti));
    }

    @Override
    public void revokeAllForUser(long userId, long epochSecond, long ttlSeconds) {
        if (userId <= 0 || epochSecond <= 0 || ttlSeconds <= 0) return;
        redis.opsForValue().set(USER_KEY_PREFIX + userId, String.valueOf(epochSecond), Duration.ofSeconds(ttlSeconds));
    }

    @Override
    public long userRevokedBefore(long userId) {
        if (userId <= 0) return 0L;
        String value = redis.opsForValue().get(USER_KEY_PREFIX + userId);
        if (value == null || value.isBlank()) return 0L;
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}