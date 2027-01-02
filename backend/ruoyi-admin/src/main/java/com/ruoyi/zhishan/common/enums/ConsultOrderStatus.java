package com.ruoyi.zhishan.common.enums;

/** SDD §2 枚举字典：ConsultOrderStatus。取值与契约/文档保持一致，不得随意增删。 */
public enum ConsultOrderStatus {
    PENDING_PAY,
    PENDING_CONFIRM,
    PENDING_CONSULT,
    PENDING_EVALUATE,
    COMPLETED,
    CANCELED,
    REFUNDED
}
