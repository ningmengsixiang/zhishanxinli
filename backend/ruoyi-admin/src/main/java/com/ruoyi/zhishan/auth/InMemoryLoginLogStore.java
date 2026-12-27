package com.ruoyi.zhishan.auth;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** 内存登录日志存储（只追加；仅用于 M1 开发与测试）。 */
public final class InMemoryLoginLogStore implements LoginLogStore {
    private final List<LoginLog> logs = new ArrayList<>();
    private final AtomicLong sequence = new AtomicLong();

    @Override
    public synchronized LoginLog append(LoginLog log) {
        LoginLog stored = new LoginLog(sequence.incrementAndGet(), log.userId(), log.phoneHash(), log.loginType(),
                log.ip(), log.userAgent(), log.result(), log.reason(), log.createdAt());
        logs.add(stored);
        return stored;
    }

    @Override
    public synchronized List<LoginLog> byUserId(long userId) {
        return logs.stream().filter(l -> l.userId() == userId).toList();
    }

    public synchronized List<LoginLog> all() {
        return List.copyOf(logs);
    }
}