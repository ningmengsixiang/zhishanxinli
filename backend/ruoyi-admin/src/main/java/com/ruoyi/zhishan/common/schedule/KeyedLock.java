package com.ruoyi.zhishan.common.schedule;

/** 实体级互斥锁（SDD §8 lock:order:{orderId} / lock:slot:{counselorId}:{date}）：按 key 串行化，防并发重复处理。 */
public interface KeyedLock {
    /** 尝试获取锁；成功返回 true，已被占用返回 false（不阻塞）。 */
    boolean tryLock(String key);

    void unlock(String key);
}
