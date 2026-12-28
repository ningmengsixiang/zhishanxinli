package com.ruoyi.zhishan.wallet;

/** 打款网关受理结果（M7 TK-037；成功返回渠道流水号，失败返回原因，由调用方置 PAID/FAILED 并释放或核销冻结）。 */
public class PayoutResult {
    private final boolean success;
    private final String channelTxnNo;
    private final String failReason;

    private PayoutResult(boolean success, String channelTxnNo, String failReason) {
        this.success = success;
        this.channelTxnNo = channelTxnNo;
        this.failReason = failReason;
    }

    public static PayoutResult success(String channelTxnNo) { return new PayoutResult(true, channelTxnNo, null); }
    public static PayoutResult failure(String failReason) { return new PayoutResult(false, null, failReason); }

    public boolean isSuccess() { return success; }
    public String getChannelTxnNo() { return channelTxnNo; }
    public String getFailReason() { return failReason; }
}
