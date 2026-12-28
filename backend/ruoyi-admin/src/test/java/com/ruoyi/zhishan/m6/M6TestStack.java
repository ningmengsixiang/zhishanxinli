package com.ruoyi.zhishan.m6;

import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AuthContextFilter;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.evaluation.EvaluationController;
import com.ruoyi.zhishan.im.ImController;
import com.ruoyi.zhishan.serving.ServingController;
import com.ruoyi.zhishan.listen.ListeningCatalogService;
import com.ruoyi.zhishan.listen.ListeningController;
import com.ruoyi.zhishan.listen.ListeningOrderService;
import com.ruoyi.zhishan.m4.M4TestStack;
import com.ruoyi.zhishan.m5.M5TestStack;
import com.ruoyi.zhishan.order.OrderController;
import com.ruoyi.zhishan.order.PaymentCallbackController;
import com.ruoyi.zhishan.order.PaymentService;
import com.ruoyi.zhishan.s4.S4TestStack;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M6 倾听测试装配：M5 测试栈 + 内存 ListenMapper + 目录/订单服务 + 带倾听支付钩子的 PaymentService + standalone MockMvc。 */
public final class M6TestStack {
    public final M5TestStack m5;
    public final M4TestStack m4;
    public final ListenFakes.ListenMapperFake listenMapper;
    public final ListeningCatalogService catalog;
    public final ListeningOrderService orders;
    public final PaymentService payments;
    public final MockMvc mvc;

    public M6TestStack() {
        this(S4TestStack.DEFAULT_NOW);
    }

    public M6TestStack(Instant now) {
        this.m5 = new M5TestStack(now);
        this.m4 = m5.m4;
        this.listenMapper = new ListenFakes.ListenMapperFake(m4.im3.m2.s4.counselorMapper, m4.im3.m2.s4.certMapper,
                m4.im3.m2.orderMapper);
        this.catalog = new ListeningCatalogService(listenMapper, m4.im3.m2.s4.certMapper, m5.service, m4.im3.m2.s4.clock);
        this.orders = new ListeningOrderService(listenMapper, m4.im3.m2.orderMapper, m4.im3.imMapper,
                m4.im3.m2.s4.counselorMapper, m4.im3.m2.refundService, m4.im3.m2.s4.users, m4.im3.m2.s4.clock,
                2000, 15, 60);
        this.payments = new PaymentService(m4.im3.m2.orderMapper, m4.im3.m2.paymentMapper, m4.im3.m2.s4.counselorMapper,
                m4.im3.m2.orders, m4.im3.m2.refundService, m4.im3.m2.signer, m4.im3.m2.s4.clock, null, orders);
        this.mvc = MockMvcBuilders.standaloneSetup(
                        new ListeningController(catalog, orders),
                        new OrderController(m4.im3.m2.orders, payments, m4.im3.m2.queries),
                        new PaymentCallbackController(payments),
                        new ServingController(m4.calls, m4.extraTime, m4.endService),
                        new EvaluationController(m5.service),
                        new ImController(m4.sessions, m4.im3.messages))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AuthContextFilter(m4.im3.m2.s4.tokens))
                .build();
    }

    public LocalDateTime nowLocal() { return m4.nowLocal(); }

    public void advanceSeconds(long seconds) { m4.advanceSeconds(seconds); }

    public long newUser(String phone) { return m4.newUser(phone); }

    public String token(long userId) { return m4.token(userId); }

    /** 新建已认证倾听师：REAL_NAME + COUNSELOR + LISTENER、switch_listen=true、ONLINE，并带展示元数据。 */
    public CounselorAccount newListeningCounselor(String phone, String name) {
        CounselorAccount acc = m4.newCounselor(phone, name);
        S4TestStack s4 = m4.im3.m2.s4;
        s4.addApprovedCert(acc.id(), "LISTENER");
        s4.counselors.updateWorkStatus(acc.id(), "ONLINE", null, true, null);
        CounselorRow row = s4.counselorMapper.byId.get(acc.id());
        row.setGender("FEMALE");
        row.setAgeRange("AGE_26_35");
        row.setEducation("硕士");
        row.setRating("4.9");
        row.setServiceCount("120");
        row.setYearsExp("8年");
        return acc;
    }

    public void setMeta(long counselorId, String gender, String ageRange, String education, String rating, String serviceCount) {
        CounselorRow row = m4.im3.m2.s4.counselorMapper.byId.get(counselorId);
        row.setGender(gender);
        row.setAgeRange(ageRange);
        row.setEducation(education);
        row.setRating(rating);
        row.setServiceCount(serviceCount);
    }

    public void setWorkStatus(long counselorId, String workStatus) {
        m4.im3.m2.s4.counselors.updateWorkStatus(counselorId, workStatus, null, null, null);
    }

    public long seedPackage(long counselorId, String name, long priceCent, int durationMin, boolean welfare) {
        return listenMapper.seedPackage(counselorId, name, priceCent, durationMin, welfare);
    }

    public String counselorToken(CounselorAccount acc) { return m4.counselorToken(acc); }

    public CounselorRow counselorRow(long counselorId) { return m4.im3.m2.s4.counselorMapper.byId.get(counselorId); }

    public Map<String, Object> callbackBody(String channel, String paymentNo, String tradeNo, String tradeState, long amountCent) {
        return m4.im3.m2.callbackBody(channel, paymentNo, tradeNo, tradeState, amountCent);
    }


}