package com.ruoyi.zhishan.order;

/** TC-021/022 domain slice: 24h cancellation window. */
public final class ConsultCancelPolicy {
    public static final String NEGOTIATE_MESSAGE = "请先与咨询师协商，并联系客服";
    public record Result(boolean canceled, boolean fullRefund, boolean slotReleased, boolean readOnly, boolean contactSupport, String message) {}
    public static Result requestCancel(boolean isPendingConsult, long hoursBeforeStart, long paidCent) {
        if (!isPendingConsult) return new Result(false,false,false,false,false,"订单当前不可取消");
        if (hoursBeforeStart < 24) return new Result(false,false,false,false,true,NEGOTIATE_MESSAGE);
        return new Result(true, paidCent > 0, true, true, false, "");
    }
}
