package com.ruoyi.zhishan.common.pii;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Base64;
import org.junit.jupiter.api.Test;

/** PII 字段加密（AES-256-GCM）：随机 IV、密文前缀、篡改/错密钥失败关闭、密钥文本两种形态。 */
class PhoneCipherTest {
    private final PhoneCipher cipher = PhoneCipher.fromKeyText("unit-test-pii-key");

    @Test void encryptsWithRandomIvAndPrefixThenDecrypts() {
        String phone = "13800001234";
        String c1 = cipher.encrypt(phone);
        String c2 = cipher.encrypt(phone);
        assertTrue(c1.startsWith(PhoneCipher.PREFIX), "密文必须带版本前缀 v1:");
        assertFalse(c1.contains(phone), "密文不得包含明文手机号");
        assertNotEquals(c1, c2, "每次加密必须使用随机 IV，相同明文密文不同");
        assertEquals(phone, cipher.decrypt(c1));
        assertEquals(phone, cipher.decrypt(c2));
        assertTrue(PhoneCipher.isEncrypted(c1));
        assertFalse(PhoneCipher.isEncrypted(phone));
    }

    @Test void tamperedCiphertextOrWrongKeyFailsClosed() {
        String c = cipher.encrypt("13800001234");
        String tampered = c.substring(0, c.length() - 2) + (c.endsWith("A") ? "BB" : "AA");
        assertThrows(IllegalArgumentException.class, () -> cipher.decrypt(tampered));
        PhoneCipher other = PhoneCipher.fromKeyText("another-key-material");
        assertThrows(IllegalArgumentException.class, () -> other.decrypt(c));
        assertThrows(IllegalArgumentException.class, () -> cipher.decrypt("13800001234"), "非 v1: 密文必须拒绝");
        assertThrows(IllegalArgumentException.class, () -> cipher.decrypt("v1:"));
    }

    @Test void accepts32ByteBase64KeyAndDerivesFromText() {
        byte[] raw = new byte[32];
        for (int i = 0; i < 32; i++) raw[i] = (byte) i;
        String b64 = Base64.getEncoder().encodeToString(raw);
        PhoneCipher a = PhoneCipher.fromKeyText(b64);
        PhoneCipher b = PhoneCipher.fromKeyText(b64);
        assertEquals("13800001234", b.decrypt(a.encrypt("13800001234")));
        assertEquals("13800001234", cipher.decrypt(cipher.encrypt("13800001234")));
        assertThrows(IllegalArgumentException.class, () -> PhoneCipher.fromKeyText(" "));
        assertThrows(IllegalArgumentException.class, () -> new PhoneCipher(new byte[16]), "非 32 字节密钥必须拒绝");
    }

    @Test void nullsArePassedThrough() {
        assertNull(cipher.encrypt(null));
        assertNull(cipher.decrypt(null));
        assertFalse(PhoneCipher.isEncrypted(null));
    }
}