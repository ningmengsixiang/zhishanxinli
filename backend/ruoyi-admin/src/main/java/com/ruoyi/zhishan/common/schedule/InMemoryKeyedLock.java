package com.ruoyi.zhishan.common.schedule;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** 进程内 key 级互斥锁实现（单机等价 ShedLock 语义）；Redis 分布式实现按同一接口替换。 */
public final class InMemoryKeyedLock implements KeyedLock {
    private final Set<String> held = ConcurrentHashMap.newKeySet();

    @Override
    public boolean tryLock(String key) {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("lock key required");
        return held.add(key);
    }

    @Override
    public void unlock(String key) {
        held.remove(key);
    }

    public boolean isHeld(String key) { return held.contains(key); }
}
