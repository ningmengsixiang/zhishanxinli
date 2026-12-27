package com.ruoyi.zhishan.common.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

/** S1：令牌撤销存储（Redis 实现 + 内存实现）与 AppTokenService 撤销委托。 */
class TokenRevocationStoreTest {

    static final class MutableClock extends Clock {
        Instant now;
        MutableClock(Instant now) { this.now = now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    static final class RecordingStore implements TokenRevocationStore {
        final Map<String, Long> revoked = new HashMap<>();
        @Override public void revoke(String jti, long ttlSeconds) { revoked.put(jti, ttlSeconds); }
        @Override public boolean isRevoked(String jti) { return revoked.containsKey(jti); }
    }

    @Test void redisStoreWritesKeyWithRemainingTtlAndChecksExistence() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);

        RedisTokenRevocationStore store = new RedisTokenRevocationStore(redis);
        store.revoke("jti-1", 120);
        verify(ops).set("zhishan:token:revoked:jti-1", "1", Duration.ofSeconds(120));

        store.revoke("jti-1", 0);
        store.revoke("jti-1", -5);
        store.revoke(null, 100);
        verifyNoMoreInteractions(ops);

        when(redis.hasKey("zhishan:token:revoked:jti-1")).thenReturn(true);
        assertTrue(store.isRevoked("jti-1"));
        assertFalse(store.isRevoked("jti-2"));
        assertFalse(store.isRevoked(null));
    }

    @Test void inMemoryStoreRevokesAndIgnoresBlank() {
        InMemoryTokenRevocationStore store = new InMemoryTokenRevocationStore();
        assertFalse(store.isRevoked("jti-x"));
        store.revoke("jti-x", 60);
        assertTrue(store.isRevoked("jti-x"));
        store.revoke("", 60);
        store.revoke(null, 60);
        assertFalse(store.isRevoked(null));
    }

    @Test void appTokenServiceDelegatesRevocationWithRemainingTtl() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-27T08:00:00Z"));
        RecordingStore store = new RecordingStore();
        AppTokenService svc = new AppTokenService("test-secret-1234567890", Duration.ofDays(1), clock, store);

        String token = svc.issue(7, AuthContext.ROLE_USER);
        assertTrue(svc.verify(token).isPresent());
        svc.revoke(token);

        assertEquals(1, store.revoked.size());
        long ttl = store.revoked.values().iterator().next();
        assertEquals(86400L, ttl, "撤销 TTL 应为令牌剩余有效期");
        assertTrue(svc.verify(token).isEmpty(), "撤销后 verify 必须失败（委托给撤销存储）");

        // 签名非法的 token 不写撤销存储
        svc.revoke(token + "tampered");
        assertEquals(1, store.revoked.size());
        svc.revoke(null);
        assertEquals(1, store.revoked.size());
    }
}