package com.ruoyi.zhishan.m7;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AuthContextFilter;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.m6.M6TestStack;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.wallet.MockPayoutGateway;
import com.ruoyi.zhishan.wallet.PayoutGateway;
import com.ruoyi.zhishan.wallet.WalletAccountRow;
import com.ruoyi.zhishan.wallet.WalletController;
import com.ruoyi.zhishan.wallet.WalletService;
import java.time.Instant;
import java.time.LocalDateTime;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M7 钱包测试装配：M6 测试栈 + 内存 WalletMapper + WalletService（默认阈值 1000 / 50000）+ 独立 MockMvc。 */
public final class M7TestStack {
    public final M6TestStack m6;
    public final M7Fakes.WalletMapperFake walletMapper;
    public final PhoneCipher cipher;
    public final MockPayoutGateway payoutGateway;
    public final WalletService wallet;
    public final MockMvc mvc;

    public M7TestStack() { this(Instant.parse("2026-12-28T02:00:00Z")); }

    public M7TestStack(Instant now) {
        this.m6 = new M6TestStack(now);
        this.walletMapper = new M7Fakes.WalletMapperFake();
        this.cipher = PhoneCipher.fromKeyText("zhishan-local-dev-pii-key");
        this.payoutGateway = new MockPayoutGateway();
        this.wallet = buildService(payoutGateway);
        this.mvc = MockMvcBuilders.standaloneSetup(new WalletController(wallet))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AuthContextFilter(m6.m4.im3.m2.s4.tokens))
                .build();
    }

    public WalletService buildService(PayoutGateway gateway) {
        return new WalletService(walletMapper, m6.m4.im3.m2.orderMapper, m6.m4.im3.m2.s4.counselorMapper, gateway,
                cipher, new ObjectMapper(), m6.m4.im3.m2.s4.clock, 1000, 50000);
    }

    public CounselorAccount newCounselor(String phone, String name) { return m6.m4.newCounselor(phone, name); }

    public String counselorToken(CounselorAccount acc) { return m6.m4.counselorToken(acc); }

    public long newUser(String phone) { return m6.newUser(phone); }

    public String token(long userId) { return m6.token(userId); }

    public void advanceSeconds(long seconds) { m6.m4.advanceSeconds(seconds); }

    public LocalDateTime nowLocal() { return m6.nowLocal(); }

    public void seedAccount(long counselorId, long platformCent, long wechatCent, long frozenCent) {
        WalletAccountRow a = new WalletAccountRow();
        a.setCounselorId(counselorId);
        a.setPlatformBalanceCent(platformCent);
        a.setWechatBalanceCent(wechatCent);
        a.setFrozenCent(frozenCent);
        a.setVersion(0);
        a.setCreatedAt(nowLocal());
        a.setUpdatedAt(nowLocal());
        walletMapper.insertAccount(a);
    }

    public long seedOrder(long counselorId, String type, String status, long paidCent, int commissionRateBp,
                          String channel, String refundStatus) {
        OrderRow o = new OrderRow();
        o.setType(type);
        o.setStatus(status);
        o.setUserId(1L);
        o.setCounselorId(counselorId);
        o.setPaidAmountCent(paidCent);
        o.setCommissionRateBp(commissionRateBp);
        o.setPayChannel(channel);
        o.setRefundStatus(refundStatus == null ? OrderRow.REFUND_NONE : refundStatus);
        o.setVersion(0);
        o.setCreatedAt(nowLocal());
        o.setUpdatedAt(nowLocal());
        m6.m4.im3.m2.orderMapper.insert(o);
        return o.getId();
    }

    public static java.util.Map<String, Object> bankInfo() {
        java.util.Map<String, Object> bank = new java.util.LinkedHashMap<>();
        bank.put("bankName", "招商银行");
        bank.put("accountName", "苏清和");
        bank.put("cardNo", "6225880137778888");
        bank.put("reservedPhone", "13900001234");
        return bank;
    }

    public static java.util.Map<String, Object> withdrawReq(long amountCent) {
        java.util.Map<String, Object> req = new java.util.LinkedHashMap<>();
        req.put("amountCent", amountCent);
        req.put("bankInfo", bankInfo());
        return req;
    }
}
