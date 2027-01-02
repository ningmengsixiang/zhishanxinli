package com.ruoyi.zhishan.common.error;

/**
 * 业务错误码注册表（唯一来源：docs/02-design/API-001.openapi.yaml info.x-error-codes，共 30 个）。
 * 每个错误码绑定 HTTP 状态与默认用户提示，口径取自 SDD §11 / §5.1。
 * 任何新错误码必须先在 API-001 登记再改这里；契约一致性测试与 check_api_contract.py 会双向校验。
 */
public enum ErrorCode {
    ACCESS_EXPIRED(410, "调阅授权已过期，请重新申请"),
    ACCESS_NOT_APPROVED(403, "调阅未审批，无权查看"),
    AUTH_ACCOUNT_CANCELED(403, "账号已注销"),
    AUTH_ACCOUNT_FROZEN(403, "账号已被限制，请联系客服"),
    AUTH_AGREEMENT_REQUIRED(400, "请先阅读并同意协议"),
    AUTH_CODE_EXPIRED(400, "验证码已过期"),
    AUTH_CODE_INVALID(400, "验证码错误"),
    AUTH_FORBIDDEN(403, "无权执行该操作"),
    CALL_OUTSIDE_SERVICE(409, "当前不在服务时间内"),
    COMMON_PARAM_INVALID(400, "请检查输入内容"),
    COMMON_RATE_LIMITED(429, "操作过于频繁，请稍后再试"),
    CONFIG_APPROVAL_REQUIRED(202, "已提交复核，复核通过后生效"),
    CONFIG_VERSION_CONFLICT(409, "配置已被更新，请刷新后重试"),
    EXTRA_TIME_STATE_CONFLICT(409, "加时申请已处理，请刷新"),
    MESSAGE_RECALL_EXPIRED(409, "消息已超过撤回时间"),
    ORDER_AMOUNT_MISMATCH(400, "订单金额已变化，请重新确认"),
    ORDER_IDEMPOTENT_REPLAY(409, "请勿重复提交"),
    ORDER_PAY_EXPIRED(410, "订单已超时关闭"),
    ORDER_PRODUCT_UNAVAILABLE(409, "该服务暂不可预约"),
    ORDER_SLOT_UNAVAILABLE(409, "该时间已被预约，请选择其他时间"),
    ORDER_STATE_CONFLICT(409, "当前状态不可操作，请刷新后重试"),
    PAYMENT_VERIFY_FAILED(401, "支付回调验签失败"),
    REFUND_SAME_REVIEWER(403, "初审人不能复核该申请"),
    REFUND_STATE_CONFLICT(409, "退款状态已变化，请刷新"),
    REVIEW_REASON_REQUIRED(400, "请填写驳回原因"),
    REVIEW_STATE_CONFLICT(409, "该记录已被处理，请刷新"),
    SESSION_READ_ONLY(409, "会话已结束，仅可查看"),
    SYSTEM_INTERNAL_ERROR(500, "系统繁忙，请稍后重试"),
    WALLET_INSUFFICIENT(400, "可提现余额不足"),
    WALLET_SAME_REVIEWER(403, "初审人不能复核该申请");

    private final int httpStatus;
    private final String defaultMessage;

    ErrorCode(int httpStatus, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }

    public int httpStatus() { return httpStatus; }
    public String defaultMessage() { return defaultMessage; }

    /** 旧名/别名映射（API-001 x-error-code-aliases）：AUTH_RATE_LIMITED -> COMMON_RATE_LIMITED。 */
    public static ErrorCode resolve(String code) {
        if ("AUTH_RATE_LIMITED".equals(code)) return COMMON_RATE_LIMITED;
        return valueOf(code);
    }
}