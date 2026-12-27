package com.ruoyi.zhishan.common.statemachine;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryStateEntityRepository implements StateEntityRepository {
    private record Row(String state, int version) {}
    private final Map<String, Row> rows = new ConcurrentHashMap<>();

    private static String key(String type, long id) { return type + "#" + id; }

    @Override
    public Optional<EntityState> find(String entityType, long entityId) {
        Row r = rows.get(key(entityType, entityId));
        return r == null ? Optional.empty() : Optional.of(new EntityState(entityType, entityId, r.state(), r.version()));
    }

    @Override
    public EntityState create(String entityType, long entityId, String state) {
        String k = key(entityType, entityId);
        Row prev = rows.putIfAbsent(k, new Row(state, 1));
        if (prev != null) throw new IllegalStateException("entity exists: " + k);
        return new EntityState(entityType, entityId, state, 1);
    }

    @Override
    public int compareAndSet(String entityType, long entityId, String expectedState, int expectedVersion, String newState) {
        String k = key(entityType, entityId);
        int[] newVersion = {-1};
        rows.computeIfPresent(k, (key, row) -> {
            if (row.version() == expectedVersion && row.state().equals(expectedState)) {
                newVersion[0] = row.version() + 1;
                return new Row(newState, newVersion[0]);
            }
            return row;
        });
        return newVersion[0];
    }
}
