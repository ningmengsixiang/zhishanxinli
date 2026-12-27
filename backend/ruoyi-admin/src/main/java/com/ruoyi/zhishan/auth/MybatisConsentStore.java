package com.ruoyi.zhishan.auth;

import com.ruoyi.zhishan.auth.mapper.ConsentRecordMapper;
import java.time.Instant;
import java.util.Objects;

/** consent_record 表的 MyBatis 实现（user_id + doc_type + version 唯一）。 */
public final class MybatisConsentStore implements ConsentStore {
    private final ConsentRecordMapper mapper;

    public MybatisConsentStore(ConsentRecordMapper mapper) {
        this.mapper = Objects.requireNonNull(mapper);
    }

    @Override
    public void record(long userId, String docType, String version, Instant agreedAt, String ip) {
        mapper.insertIgnore(userId, docType, version, agreedAt, ip);
    }

    @Override
    public boolean has(long userId, String docType, String version) {
        return mapper.countExists(userId, docType, version) > 0;
    }
}