package com.ruoyi.zhishan.common.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 移动端访问令牌（HMAC-SHA256 签名）：载荷 {@code uid|role|expEpochSec|jti}，默认 7 天有效，支持撤销。
 * 内存实现撤销集合（jti 黑名单）；后续接 Redis 时替换 revoked 存储即可。
 */
public final class AppTokenService {
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String SEPARATOR = "|";

    private final byte[] secret;
    private final Duration ttl;
    private final Clock clock;
    private final Set<String> revoked = new HashSet<>();

    public AppTokenService(String secret, Duration ttl, Clock clock) {
        if (secret == null || secret.length() < 16) {
            throw new IllegalArgumentException("token secret must be at least 16 chars");
        }
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("token ttl must be positive");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.ttl = ttl;
        this.clock = Objects.requireNonNull(clock);
    }

    public synchronized String issue(long userId, String role) {
        long expEpochSec = clock.instant().plus(ttl).getEpochSecond();
        String jti = UUID.randomUUID().toString().replace("-", "");
        String payload = userId + SEPARATOR + role + SEPARATOR + expEpochSec + SEPARATOR + jti;
        String body = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return body + "." + sign(body);
    }

    public synchronized Optional<AuthContext> verify(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        int dot = token.indexOf('.');
        if (dot <= 0 || dot != token.lastIndexOf('.') || dot == token.length() - 1) return Optional.empty();
        String body = token.substring(0, dot);
        String signature = token.substring(dot + 1);
        if (!MessageDigest.isEqual(sign(body).getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8))) {
            return Optional.empty();
        }
        String[] fields = decode(body).split("\\" + SEPARATOR, -1);
        if (fields.length != 4) return Optional.empty();
        try {
            long userId = Long.parseLong(fields[0]);
            long expEpochSec = Long.parseLong(fields[2]);
            String jti = fields[3];
            if (jti.isEmpty() || revoked.contains(jti)) return Optional.empty();
            if (!clock.instant().isBefore(Instant.ofEpochSecond(expEpochSec))) return Optional.empty();
            return Optional.of(new AuthContext(userId, fields[1], token));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    /** 使 token 立即失效（退出登录）；幂等。 */
    public synchronized void revoke(String token) {
        if (token == null) return;
        int dot = token.indexOf('.');
        if (dot <= 0) return;
        String body = token.substring(0, dot);
        String decoded;
        try {
            decoded = decode(body);
        } catch (IllegalArgumentException e) {
            return;
        }
        String[] fields = decoded.split("\\" + SEPARATOR, -1);
        if (fields.length == 4 && !fields[3].isEmpty()) revoked.add(fields[3]);
    }

    public long expiresInSeconds() { return ttl.getSeconds(); }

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