package com.ruoyi.zhishan.notify;

/** App / 小程序推送占位端口（M8 TK-038，CLAR-011 notify.push.enabled=true）。生产接入真实推送渠道时替换实现。 */
public interface PushGateway {
    void send(OutboxEventRow event);
}
