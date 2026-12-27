package com.ruoyi.zhishan.common.auth;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** 内存令牌撤销存储（单测 / 本地兜底；多实例不共享，生产走 Redis）。 */
public final class InMemoryTokenRevocationStore implements TokenRevocationStore {
    private final Set<String> revoked = new HashSet<>();
    private final Map<Long, Long> userRevokedBefore = new HashMap<>();

    @Override
    public synchronized void revoke(String jti, long ttlSeconds) {
        if (jti == null || jti.isEmpty()) return;
        revoked.add(jti);
    }

    @Override
    public synchronized boolean isRevoked(String jti) {
        return jti != null && revoked.contains(jti);
    }

    @Override
    public synchronized void revokeAllForUser(long userId, long epochSecond, long ttlSeconds) {
        userRevokedBefore.merge(userId, epochSecond, Math::max);
    }

    @Override
    public synchronized long userRevokedBefore(long userId) {
        return userRevokedBefore.getOrDefault(userId, 0L);
    }
}