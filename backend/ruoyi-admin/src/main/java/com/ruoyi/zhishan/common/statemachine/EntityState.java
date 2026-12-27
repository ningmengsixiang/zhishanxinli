package com.ruoyi.zhishan.common.statemachine;

/** 实体当前状态与乐观锁版本号（对应 state_transition_log 主体的 current_state/version 口径）。 */
public record EntityState(String entityType, long entityId, String state, int version) {}
