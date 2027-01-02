package com.ruoyi.zhishan.common.statemachine;

import java.util.List;

public interface StateTransitionLogStore {
    void append(StateTransitionLog log);

    List<StateTransitionLog> list(String entityType, long entityId);
}
