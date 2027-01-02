package com.ruoyi.zhishan.common.enums;

/** SDD §2 枚举字典：AdminAuditAction。取值与契约/文档保持一致，不得随意增删。 */
public enum AdminAuditAction {
    LOGIN,
    LOGOUT,
    REVIEW_APPROVE,
    REVIEW_REJECT,
    USER_FREEZE,
    USER_UNFREEZE,
    COUNSELOR_RESTRICT,
    PRODUCT_FORCE_OFF,
    CONTENT_STATUS,
    REFUND_APPLY,
    REFUND_REVIEW,
    TICKET_ACTION,
    ACCESS_APPLY,
    ACCESS_REVIEW,
    ACCESS_VIEW,
    WITHDRAWAL_REVIEW,
    CONFIG_PUBLISH,
    CONFIG_ROLLBACK,
    ROLE_UPDATE,
    EXPORT
}
