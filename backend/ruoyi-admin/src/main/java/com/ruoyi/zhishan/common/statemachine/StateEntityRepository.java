package com.ruoyi.zhishan.common.statemachine;

import java.util.Optional;

/** 实体状态仓储抽象：后续由 MyBatis 表实现替换，本阶段提供确定性内存实现用于单测与流程验证。 */
public interface StateEntityRepository {
    Optional<EntityState> find(String entityType, long entityId);

    EntityState create(String entityType, long entityId, String state);

    /** CAS：仅当当前 state 与 version 都匹配时才更新，成功返回新版本，失败返回 -1。 */
    int compareAndSet(String entityType, long entityId, String expectedState, int expectedVersion, String newState);
}
