package com.ruoyi.zhishan.common.auth;

import java.time.Duration;
import java.util.Objects;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Redis 令牌撤销存储（多实例共享）：key = {@code zhishan:token:revoked:<jti>}，TTL = 令牌剩余有效期。
 */
public final class RedisTokenRevocationStore implements TokenRevocationStore {
    public static final String KEY_PREFIX = "zhishan:token:revoked:";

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
}