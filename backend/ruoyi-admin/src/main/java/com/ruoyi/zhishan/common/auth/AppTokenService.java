package com.ruoyi.zhishan.common.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 移动端访问令牌（HMAC-SHA256 签名）：载荷 {@code uid|role|expEpochSec|jti|iatEpochSec}，默认 7 天有效，支持撤销。
 * 撤销存储可注入：默认内存实现（单测），S1 起生产装配 Redis（{@link RedisTokenRevocationStore}，多实例共享）。
 * S3（API-USER-02 注销）：新增签发时刻 iat 与用户级失效水位校验——{@link #revokeAllForUser(long)} 后该用户所有已签发令牌立即失效。
 */
public final class AppTokenService {
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String SEPARATOR = "|";

    private final byte[] secret;
    private final Duration ttl;
    private final Clock clock;
    private final TokenRevocationStore revocation;

    public AppTokenService(String secret, Duration ttl, Clock clock) {
        this(secret, ttl, clock, new InMemoryTokenRevocationStore());
    }

    public AppTokenService(String secret, Duration ttl, Clock clock, TokenRevocationStore revocation) {
        if (secret == null || secret.length() < 16) {
            throw new IllegalArgumentException("token secret must be at least 16 chars");
        }
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("token ttl must be positive");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.ttl = ttl;
        this.clock = Objects.requireNonNull(clock);
        this.revocation = Objects.requireNonNull(revocation);
    }

    public String issue(long userId, String role) {
        long nowEpochSec = clock.instant().getEpochSecond();
        long expEpochSec = nowEpochSec + ttl.getSeconds();
        String jti = UUID.randomUUID().toString().replace("-", "");
        String payload = userId + SEPARATOR + role + SEPARATOR + expEpochSec + SEPARATOR + jti + SEPARATOR + nowEpochSec;
        String body = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return body + "." + sign(body);
    }

    public Optional<AuthContext> verify(String token) {
        String[] fields = verifiedFields(token);
        if (fields == null || fields.length != 5) return Optional.empty();
        try {
            long userId = Long.parseLong(fields[0]);
            long expEpochSec = Long.parseLong(fields[2]);
            String jti = fields[3];
            long iatEpochSec = Long.parseLong(fields[4]);
            if (jti.isEmpty() || revocation.isRevoked(jti)) return Optional.empty();
            if (iatEpochSec <= revocation.userRevokedBefore(userId)) return Optional.empty();
            if (!clock.instant().isBefore(Instant.ofEpochSecond(expEpochSec))) return Optional.empty();
            return Optional.of(new AuthContext(userId, fields[1], token));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    /** 使 token 立即失效（退出登录）；幂等。仅对签名合法且未过期的 token 生效。 */
    public void revoke(String token) {
        String[] fields = verifiedFields(token);
        if (fields == null || fields.length != 5) return;
        try {
            long expEpochSec = Long.parseLong(fields[2]);
            long remaining = expEpochSec - clock.instant().getEpochSecond();
            if (remaining > 0) revocation.revoke(fields[3], remaining);
        } catch (NumberFormatException ignored) {
            // 非法载荷不写撤销存储
        }
    }

    /** 用户级全量失效（注销账号）：此刻及之前签发的所有令牌立即失效；水位保留一个令牌有效期。 */
    public void revokeAllForUser(long userId) {
        revocation.revokeAllForUser(userId, clock.instant().getEpochSecond(), ttl.getSeconds());
    }

    public long expiresInSeconds() { return ttl.getSeconds(); }

    /** 校验签名并拆出 uid|role|exp|jti|iat；非法返回 null。 */
    private String[] verifiedFields(String token) {
        if (token == null || token.isBlank()) return null;
        int dot = token.indexOf('.');
        if (dot <= 0 || dot != token.lastIndexOf('.') || dot == token.length() - 1) return null;
        String body = token.substring(0, dot);
        String signature = token.substring(dot + 1);
        if (!MessageDigest.isEqual(sign(body).getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        return decode(body).split("\\" + SEPARATOR, -1);
    }

    private static String decode(String body) {
        try {
            return new String(Base64.getUrlDecoder().decode(body), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    private String sign(String body) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret, HMAC_ALGORITHM));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("token signing unavailable", e);
        }
    }
}