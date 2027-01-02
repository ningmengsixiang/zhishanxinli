package com.ruoyi.zhishan.notify;

/** 通知类短信端口（M8 TK-038）：短信仅咨询师确认接单（CONSULT_CONFIRMED，CLAR-011）。 */
public interface NotifySmsGateway {
    void send(String phone, String scene, String content);
}
