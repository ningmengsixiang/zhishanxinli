package com.ruoyi.zhishan.auth;

import java.util.Objects;
import java.util.function.Consumer;

/** TC-001 slice: no SMS code may be sent before the user agrees to both agreements. */
public final class SmsCodeGuard {
    public static final String AGREEMENT_REQUIRED_MESSAGE = "请先阅读并同意《用户协议》《隐私政策》";
    private final Consumer<String> smsSender;
    private int sentCount;

    public SmsCodeGuard(Consumer<String> smsSender) {
        this.smsSender = Objects.requireNonNull(smsSender);
    }

    public Result requestCode(String phone, boolean agreed) {
        if (!agreed) {
            return new Result(false, AGREEMENT_REQUIRED_MESSAGE);
        }
        smsSender.accept(phone);
        sentCount++;
        return new Result(true, "");
    }

    public int sentCount() { return sentCount; }

    public record Result(boolean sent, String message) {}
}
