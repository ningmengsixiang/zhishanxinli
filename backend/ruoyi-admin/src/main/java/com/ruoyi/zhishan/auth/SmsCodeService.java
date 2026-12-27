package com.ruoyi.zhishan.auth;

import com.ruoyi.zhishan.common.ApiException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

/**
 * 短信验证码：300 秒有效、60 秒重发间隔、同手机号连续 5 次错误后 15 分钟内不再校验验证码。
 * 验证码只在内存保存并交给 SmsSender（默认 Mock），不打印日志。
 */
public final class SmsCodeService {
    public static final int TTL_SECONDS = 300;
    public static final int RESEND_SECONDS = 60;
    public static final int MAX_FAILURES = 5;
    public static final long LOCK_SECONDS = 15 * 60;

    public static final String AGREEMENT_REQUIRED_MESSAGE = "请先阅读并同意《用户协议》《隐私政策》";
    public static final String CODE_INVALID_MESSAGE = "验证码错误，请重新输入";
    public static final String CODE_EXPIRED_MESSAGE = "验证码错误或已过期";
    public static final String RATE_LIMITED_MESSAGE = "操作过于频繁，请稍后再试";

    private final SmsSender sender;
    private final Clock clock;
    private final SecureRandom random;
    private final Map<String, Entry> entries = new HashMap<>();
    private final Map<String, Guard> guards = new HashMap<>();

    private record Entry(String code, long expiresAtEpochSec, long lastSentAtEpochSec) {}

    private static final class Guard {
        int failures;
        long lockedUntilEpochSec;
    }

    public SmsCodeService(SmsSender sender, Clock clock) {
        this(sender, clock, new SecureRandom());
    }

    SmsCodeService(SmsSender sender, Clock clock, SecureRandom random) {
        this.sender = sender;
        this.clock = clock;
        this.random = random;
    }

    public synchronized SendResult send(String phone, String scene, boolean agreed) {
        if (!agreed) {
            throw new ApiException("AUTH_AGREEMENT_REQUIRED", 400, AGREEMENT_REQUIRED_MESSAGE);
        }
        long now = clock.instant().getEpochSecond();
        String key = key(phone, scene);
        Entry previous = entries.get(key);
        if (previous != null && now - previous.lastSentAtEpochSec() < RESEND_SECONDS) {
            throw new ApiException("COMMON_RATE_LIMITED", 429, RATE_LIMITED_MESSAGE);
        }
        String code = String.format("%06d", random.nextInt(1_000_000));
        sender.send(phone, scene, code);
        entries.put(key, new Entry(code, now + TTL_SECONDS, now));
        return new SendResult(true, TTL_SECONDS, RESEND_SECONDS);
    }

    public synchronized void verify(String phone, String scene, String code) {
        long now = clock.instant().getEpochSecond();
        String key = key(phone, scene);
        Guard guard = guards.computeIfAbsent(key, k -> new Guard());
        if (guard.lockedUntilEpochSec > now) {
            throw new ApiException("COMMON_RATE_LIMITED", 429, RATE_LIMITED_MESSAGE);
        }
        if (guard.lockedUntilEpochSec != 0 && guard.lockedUntilEpochSec <= now) {
            guard.lockedUntilEpochSec = 0;
            guard.failures = 0;
        }
        Entry entry = entries.get(key);
        if (entry == null || entry.expiresAtEpochSec() <= now) {
            throw new ApiException("AUTH_CODE_EXPIRED", 400, CODE_EXPIRED_MESSAGE);
        }
        if (!entry.code().equals(code)) {
            guard.failures++;
            if (guard.failures >= MAX_FAILURES) {
                guard.lockedUntilEpochSec = now + LOCK_SECONDS;
            }
            throw new ApiException("AUTH_CODE_INVALID", 400, CODE_INVALID_MESSAGE);
        }
        entries.remove(key);
        guard.failures = 0;
    }

    public record SendResult(boolean sent, int expiresIn, int nextSendIn) {}

    private static String key(String phone, String scene) {
        return phone + "#" + scene;
    }
}