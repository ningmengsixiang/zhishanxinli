package com.ruoyi.zhishan.notify;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** 本地推送占位实现：不调用外部渠道，只记录已受理的推送事件（供测试与本地联调）。 */
public class MockPushGateway implements PushGateway {
    private final List<OutboxEventRow> sent = new CopyOnWriteArrayList<>();

    @Override
    public void send(OutboxEventRow event) {
        sent.add(event);
    }

    public List<OutboxEventRow> sent() { return List.copyOf(sent); }

    public void clear() { sent.clear(); }
}
