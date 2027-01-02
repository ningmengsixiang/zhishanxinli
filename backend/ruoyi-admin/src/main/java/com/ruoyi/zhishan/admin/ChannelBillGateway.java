package com.ruoyi.zhishan.admin;

import java.time.LocalDate;
import java.util.List;

/**
 * 渠道账单适配层（TK-048）：按渠道 + 业务日拉取渠道侧支付/退款流水用于对账。
 * 本地默认实现 {@link MockChannelBillGateway} 以本地账本作为渠道账单占位（不调用真实微信/支付宝账单接口）；
 * 接入真实渠道时只替换本接口实现，服务层与持久化不变。接入真实账单前对账结果恒为一致（差异 0），
 * 异常/单边账通过替换实现或在测试中注入差异账单验证。
 */
public interface ChannelBillGateway {
    /** 返回指定渠道与业务日的渠道账单明细（refType ∈ PAY/REFUND，refNo 为支付单号/退款单号，金额分）。 */
    List<AdminBillItem> fetch(String channel, LocalDate bizDate);
}