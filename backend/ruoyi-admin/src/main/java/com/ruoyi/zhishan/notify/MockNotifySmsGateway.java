package com.ruoyi.zhishan.notify;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** 本地通知短信占位实现：不调用外部短信渠道，只记录已受理短信（不写日志、不落明文库）。 */
public class MockNotifySmsGateway implements NotifySmsGateway {
    public record Notice(String phone, String scene, String content) { }

    private final List<Notice> sent = new CopyOnWriteArrayList<>();

    @Override
    public void send(String phone, String scene, String content) {
        sent.add(new Notice(phone, scene, content));
    }

    public List<Notice> sent() { return List.copyOf(sent); }

    public void clear() { sent.clear(); }
}
