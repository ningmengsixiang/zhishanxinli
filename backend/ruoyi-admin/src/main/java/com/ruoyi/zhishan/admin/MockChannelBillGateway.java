package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.admin.mapper.AdminFinanceMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** 渠道账单占位实现（TK-048）：以本地 payment_record / refund_order 作为渠道账单（未接真实渠道账单前恒一致）。 */
public class MockChannelBillGateway implements ChannelBillGateway {
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final AdminFinanceMapper mapper;

    public MockChannelBillGateway(AdminFinanceMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<AdminBillItem> fetch(String channel, LocalDate bizDate) {
        LocalDateTime from = bizDate.atStartOfDay();
        LocalDateTime to = bizDate.plusDays(1).atStartOfDay();
        List<AdminBillItem> items = new ArrayList<>();
        items.addAll(mapper.listPaymentBills(channel, from, to));
        items.addAll(mapper.listRefundBills(channel, from, to));
        return items;
    }
}