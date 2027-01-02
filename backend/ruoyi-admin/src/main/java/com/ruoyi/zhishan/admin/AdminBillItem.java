package com.ruoyi.zhishan.admin;

/** 对账明细项（本地账 / 渠道账单共用）：refType ∈ PAY / REFUND，金额为分。 */
public class AdminBillItem {
    public static final String TYPE_PAY = "PAY";
    public static final String TYPE_REFUND = "REFUND";

    private String refType;
    private String refNo;
    private Long amountCent;

    public AdminBillItem() { }

    public AdminBillItem(String refType, String refNo, long amountCent) {
        this.refType = refType;
        this.refNo = refNo;
        this.amountCent = amountCent;
    }

    public String key() { return (refType == null ? "" : refType) + ":" + (refNo == null ? "" : refNo); }

    public long amount() { return amountCent == null ? 0L : amountCent; }

    public String getRefType() { return refType; }
    public void setRefType(String refType) { this.refType = refType; }
    public String getRefNo() { return refNo; }
    public void setRefNo(String refNo) { this.refNo = refNo; }
    public Long getAmountCent() { return amountCent; }
    public void setAmountCent(Long amountCent) { this.amountCent = amountCent; }
}