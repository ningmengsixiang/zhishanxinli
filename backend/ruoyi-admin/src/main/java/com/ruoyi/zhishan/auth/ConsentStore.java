package com.ruoyi.zhishan.auth;

import java.time.Instant;

/** 协议同意记录存储端口（对应 DATA-001 consent_record；user_id + doc_type + version 唯一）。 */
public interface ConsentStore {
    void record(long userId, String docType, String version, Instant agreedAt, String ip);

    boolean has(long userId, String docType, String version);
}