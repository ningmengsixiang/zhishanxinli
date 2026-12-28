package com.ruoyi.zhishan.notify;

/** 通知事件发布口（M8 TK-038）：业务事件写入 outbox_event，由通知分发器统一推送 / 确认短信。 */
public interface NotifyEventPublisher {
    void publish(String eventType, String aggregateType, Long aggregateId, String payloadJson);

    static NotifyEventPublisher noop() {
        return (eventType, aggregateType, aggregateId, payloadJson) -> { };
    }
}
