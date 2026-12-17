package com.ruoyi.zhishan.product;
public final class ConsultProductService {
    private String status = "待审核";
    private int reviewLogs;
    public void submit() { status = "待审核"; }
    public boolean visibleToUser() { return "已上架".equals(status); }
    public void approve() { if ("待审核".equals(status)) { status = "已上架"; reviewLogs++; } }
    public void forceOffShelf(String reason) { if ("已上架".equals(status) && reason != null && !reason.isBlank()) status = "已下架"; }
    public boolean canCreateNewOrder() { return "已上架".equals(status); }
    public boolean existingPaidOrderStillDelivers() { return true; }
    public String status() { return status; }
    public int reviewLogCount() { return reviewLogs; }
}
