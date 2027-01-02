package com.ruoyi.zhishan.common.enums;

/** SDD §2 枚举字典：RefundStatus。取值与契约/文档保持一致，不得随意增删。 */
public enum RefundStatus {
    PENDING_REVIEW,
    APPROVED,
    REJECTED,
    REFUNDED,
    FAILED
}
