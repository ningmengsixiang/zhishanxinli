package com.ruoyi.zhishan.order;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 支付回调验签器（TK-017 / API-PAY-01）：HMAC-SHA256 hex。
 * canonical = channel|paymentNo|channelTradeNo|tradeState|amountCent；secret 来自 zhishan.payment.callback-secret。
 * DCF-006：真实微信/支付宝验签在渠道接入时替换本实现，方法签名不变。
 */
public class PaymentSigner {
    private final String secret;

    public PaymentSigner(String secret) {
        if (secret == null || secret.isBlank()) throw new IllegalArgumentException("callback secret must not be blank");
        this.secret = secret;
    }

    public String sign(String channel, String paymentNo, String channelTradeNo, String tradeState, long amountCent) {
        String canonical = canonical(channel, paymentNo, channelTradeNo, tradeState, amountCent);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(raw.length * 2);
            for (byte b : raw) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", e);
        }
    }

    /** 常量时间比较，防时序侧信道。 */
    public boolean verify(String channel, String paymentNo, String channelTradeNo, String tradeState,
                          long amountCent, String sign) {
        if (sign == null || sign.isBlank()) return false;
        String expected = sign(channel, paymentNo, channelTradeNo, tradeState, amountCent);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                sign.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    public static String canonical(String channel, String paymentNo, String channelTradeNo, String tradeState,
                                   long amountCent) {
        return String.valueOf(channel) + "|" + nullToEmpty(paymentNo) + "|" + nullToEmpty(channelTradeNo) + "|"
                + nullToEmpty(tradeState) + "|" + amountCent;
    }

    private static String nullToEmpty(String s) { return s == null ? "" : s; }
}