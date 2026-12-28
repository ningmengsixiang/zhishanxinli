package com.ruoyi.zhishan.order;

/** 退款渠道网关（M2 自动全额退款；生产对接微信/支付宝退款接口，本地与测试用 MockRefundGateway）。 */
public interface RefundGateway {

    /** 发起原路退款；返回渠道是否受理成功与渠道退款单号。 */
    RefundResult refund(String refundNo, String channel, long amountCent);

    record RefundResult(boolean success, String channelRefundNo, String message) {
        public static RefundResult ok(String channelRefundNo) { return new RefundResult(true, channelRefundNo, "OK"); }
        public static RefundResult fail(String message) { return new RefundResult(false, null, message); }
    }
}