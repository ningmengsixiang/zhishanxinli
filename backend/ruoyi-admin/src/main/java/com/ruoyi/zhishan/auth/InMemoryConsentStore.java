package com.ruoyi.zhishan.auth;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/** 内存协议同意记录（user_id + doc_type + version 去重；仅用于 M1 开发与测试）。 */
public final class InMemoryConsentStore implements ConsentStore {
    private final Set<String> keys = new HashSet<>();

    @Override
    public synchronized void record(long userId, String docType, String version, Instant agreedAt, String ip) {
        keys.add(key(userId, docType, version));
    }

    @Override
    public synchronized boolean has(long userId, String docType, String version) {
        return keys.contains(key(userId, docType, version));
    }

    private static String key(long userId, String docType, String version) {
        return userId + "|" + docType + "|" + version;
    }
}