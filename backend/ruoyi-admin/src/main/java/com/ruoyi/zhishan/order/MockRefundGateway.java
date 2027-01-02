package com.ruoyi.zhishan.order;

/** 本地 / 测试环境退款网关：渠道退款单号 = CHNRF-{refundNo}，恒受理成功（DCF-006）。 */
public class MockRefundGateway implements RefundGateway {

    @Override
    public RefundResult refund(String refundNo, String channel, long amountCent) {
        return RefundResult.ok("CHNRF-" + refundNo);
    }
}