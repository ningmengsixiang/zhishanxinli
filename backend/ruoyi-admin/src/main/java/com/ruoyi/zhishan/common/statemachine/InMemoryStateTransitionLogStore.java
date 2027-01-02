package com.ruoyi.zhishan.common.statemachine;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class InMemoryStateTransitionLogStore implements StateTransitionLogStore {
    private final Map<String, List<StateTransitionLog>> logs = new ConcurrentHashMap<>();

    private static String key(String type, long id) { return type + "#" + id; }

    @Override
    public void append(StateTransitionLog log) {
        logs.computeIfAbsent(key(log.entityType(), log.entityId()), k -> new CopyOnWriteArrayList<>()).add(log);
    }

    @Override
    public List<StateTransitionLog> list(String entityType, long entityId) {
        List<StateTransitionLog> l = logs.get(key(entityType, entityId));
        return l == null ? List.of() : List.copyOf(new ArrayList<>(l));
    }
}
