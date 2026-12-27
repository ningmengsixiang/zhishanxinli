package com.ruoyi.zhishan.auth;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

/** 默认 Mock 短信发送器：在内存中保留最近 100 条消息（不打印验证码到日志）。 */
public final class MockSmsSender implements SmsSender {
    public record Message(String phone, String scene, String code) {}

    private static final int MAX_KEPT = 100;
    private final Deque<Message> messages = new ArrayDeque<>();

    @Override
    public synchronized void send(String phone, String scene, String code) {
        messages.addLast(new Message(phone, scene, code));
        while (messages.size() > MAX_KEPT) messages.removeFirst();
    }

    public synchronized Optional<Message> last(String phone) {
        return messages.stream().filter(m -> m.phone().equals(phone)).reduce((first, second) -> second);
    }

    public synchronized Optional<String> lastCode(String phone) {
        return last(phone).map(Message::code);
    }

    public synchronized int count(String phone) {
        return (int) messages.stream().filter(m -> m.phone().equals(phone)).count();
    }
}