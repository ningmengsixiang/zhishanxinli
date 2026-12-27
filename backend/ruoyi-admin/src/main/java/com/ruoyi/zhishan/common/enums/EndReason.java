package com.ruoyi.zhishan.common.enums;

/** SDD §2 枚举字典：EndReason。取值与契约/文档保持一致，不得随意增删。 */
public enum EndReason {
    COUNSELOR_ENDED,
    USER_ENDED,
    TIME_EXHAUSTED,
    ORDER_CANCELED,
    ORDER_REFUNDED,
    RECORD_TIMEOUT
}
