package com.ruoyi.zhishan.common.pii;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * PII 字段应用层加密（AES-256-GCM；TDD §安全：手机号等敏感信息加密存储，密钥由环境变量注入）。
 *
 * <p>存储格式：{@code v1:Base64(12 字节 IV || 密文 || 16 字节认证标签)}；同一明文每次加密使用随机 IV，密文不同。
 * 可逆密文（{@code phone_cipher}）只用于授权场景回显/脱敏，检索一律走不可逆的 {@code phone_hash}。</p>
 */
public final class PhoneCipher {
    public static final String PREFIX = "v1:";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public PhoneCipher(byte[] keyBytes) {
        if (keyBytes == null || keyBytes.length != 32) {
            throw new IllegalArgumentException("PII 加密密钥必须为 32 字节（AES-256）");
        }
        this.key = new SecretKeySpec(keyBytes, "AES");
    }

    /**
     * 由配置文本构造：优先按 Base64 解码为 32 字节；否则对文本做 SHA-256 派生 32 字节密钥（便于本地开发配置）。
     */
    public static PhoneCipher fromKeyText(String keyText) {
        if (keyText == null || keyText.isBlank()) {
            throw new IllegalArgumentException("PII 加密密钥不能为空");
        }
        byte[] decoded = null;
        try {
            decoded = Base64.getDecoder().decode(keyText.trim());
        } catch (IllegalArgumentException ignored) {
            // 非 Base64 文本，按开发口令做 SHA-256 派生
        }
        if (decoded != null && decoded.length == 32) {
            return new PhoneCipher(decoded);
        }
        try {
            return new PhoneCipher(MessageDigest.getInstance("SHA-256").digest(keyText.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public String encrypt(String plaintext) {
        if (plaintext == null) return null;
        try {
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] ct = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            return PREFIX + Base64.getEncoder().encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PII 加密失败", e);
        }
    }

    public String decrypt(String stored) {
        if (stored == null) return null;
        if (!stored.startsWith(PREFIX)) {
            throw new IllegalArgumentException("不支持的密文格式");
        }
        try {
            byte[] raw = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
            if (raw.length <= IV_LENGTH) {
                throw new IllegalArgumentException("密文长度非法");
            }
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, raw, 0, IV_LENGTH));
            return new String(cipher.doFinal(raw, IV_LENGTH, raw.length - IV_LENGTH), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalArgumentException("PII 解密失败（密钥不匹配或密文被篡改）", e);
        }
    }

    public static boolean isEncrypted(String value) {
        return value != null && value.startsWith(PREFIX);
    }
}