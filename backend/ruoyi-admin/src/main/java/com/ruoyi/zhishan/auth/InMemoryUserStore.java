package com.ruoyi.zhishan.auth;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/** 内存用户存储（默认 Mock 适配器；仅用于 M1 开发与测试，重启即清空）。 */
public final class InMemoryUserStore implements UserStore {
    private final Map<Long, AppUser> byId = new HashMap<>();
    private final AtomicLong sequence = new AtomicLong(1000);

    @Override
    public synchronized Optional<AppUser> findById(long id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public synchronized Optional<AppUser> findByPhoneHash(String phoneHash) {
        if (phoneHash == null) return Optional.empty();
        return byId.values().stream().filter(u -> phoneHash.equals(u.phoneHash())).findFirst();
    }

    @Override
    public synchronized Optional<AppUser> findByWechatOpenId(String openId) {
        if (openId == null) return Optional.empty();
        return byId.values().stream().filter(u -> openId.equals(u.wechatOpenId())).findFirst();
    }

    @Override
    public synchronized AppUser save(AppUser user) {
        AppUser stored = user.id() == 0 ? user.withId(sequence.incrementAndGet()) : user;
        byId.put(stored.id(), stored);
        return stored;
    }
}