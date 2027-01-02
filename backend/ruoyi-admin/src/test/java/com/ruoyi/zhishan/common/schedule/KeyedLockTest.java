package com.ruoyi.zhishan.common.schedule;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KeyedLockTest {
    @Test
    void sameKeyIsMutuallyExclusiveUntilReleased() {
        InMemoryKeyedLock lock = new InMemoryKeyedLock();
        assertTrue(lock.tryLock("lock:order:1001"));
        assertFalse(lock.tryLock("lock:order:1001"));
        assertTrue(lock.isHeld("lock:order:1001"));
        lock.unlock("lock:order:1001");
        assertFalse(lock.isHeld("lock:order:1001"));
        assertTrue(lock.tryLock("lock:order:1001"));
    }

    @Test
    void differentKeysDoNotBlockEachOther() {
        InMemoryKeyedLock lock = new InMemoryKeyedLock();
        assertTrue(lock.tryLock("lock:order:1"));
        assertTrue(lock.tryLock("lock:order:2"));
        assertTrue(lock.tryLock("lock:slot:9:2026-12-27"));
        lock.unlock("lock:order:1");
        assertTrue(lock.isHeld("lock:order:2"));
    }

    @Test
    void blankKeysAreRejected() {
        InMemoryKeyedLock lock = new InMemoryKeyedLock();
        assertThrows(IllegalArgumentException.class, () -> lock.tryLock(""));
        assertThrows(IllegalArgumentException.class, () -> lock.tryLock(null));
        lock.unlock("never-held");
        assertFalse(lock.isHeld("never-held"));
    }
}
