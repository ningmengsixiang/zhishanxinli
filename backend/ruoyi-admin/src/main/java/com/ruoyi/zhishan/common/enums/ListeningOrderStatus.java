package com.ruoyi.zhishan.common.enums;

/** SDD §2 枚举字典：ListeningOrderStatus。取值与契约/文档保持一致，不得随意增删。 */
public enum ListeningOrderStatus {
    PENDING_PAY,
    PENDING_SERVE,
    SERVING,
    PENDING_EVALUATE,
    COMPLETED,
    CANCELED,
    REFUNDED
}
