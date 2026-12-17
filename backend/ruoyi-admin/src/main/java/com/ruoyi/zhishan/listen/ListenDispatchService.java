package com.ruoyi.zhishan.listen;

/** TC-026..030 domain slice for online listening dispatch and service end. */
public final class ListenDispatchService {
    public static final String WAITING = "等待接单";
    public static final String ACCEPTED = "接单成功";
    public static final String TIMEOUT = "接单失败：超时接单";
    public static final String PENDING_SERVICE = "待服务";
    public static final String SERVING = "服务中";
    public static final String PENDING_EVALUATE = "待评价";

    private String orderState = PENDING_SERVICE;
    private String dispatchState = WAITING;
    private int remainingSec = 1500;
    private boolean readOnly, evaluable, notified, refunded, conversationCreated;

    public void createListeningOrder() { orderState = PENDING_SERVICE; dispatchState = WAITING; }
    public boolean accept() { if (!WAITING.equals(dispatchState)) return false; dispatchState = ACCEPTED; orderState = SERVING; conversationCreated = true; notified = true; return true; }
    public void timeoutNoAccept() { if (WAITING.equals(dispatchState)) { dispatchState = TIMEOUT; refunded = true; } }
    public void timeExpired() { if (SERVING.equals(orderState)) { orderState = PENDING_EVALUATE; readOnly = true; evaluable = true; remainingSec = 0; } }
    public void userEndService() { if (SERVING.equals(orderState)) { orderState = PENDING_EVALUATE; readOnly = true; evaluable = true; notified = true; } }

    public String orderState() { return orderState; }
    public String dispatchState() { return dispatchState; }
    public int remainingSec() { return remainingSec; }
    public boolean isReadOnly() { return readOnly; }
    public boolean isEvaluable() { return evaluable; }
    public boolean isRefunded() { return refunded; }
    public boolean isNotified() { return notified; }
    public boolean isConversationCreated() { return conversationCreated; }
}
