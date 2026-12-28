package com.ruoyi.zhishan.m5;

import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AuthContextFilter;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.evaluation.EvaluationController;
import com.ruoyi.zhishan.evaluation.OrderEvaluationService;
import com.ruoyi.zhishan.m4.M4TestStack;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.s4.S4TestStack;
import java.time.Instant;
import java.time.LocalDateTime;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M5 评价测试装配：M4 测试栈 + 内存 EvaluationMapper + OrderEvaluationService + standalone MockMvc。 */
public final class M5TestStack {
    public final M4TestStack m4;
    public final EvaluationFakes.EvaluationMapperFake evaluations;
    public final OrderEvaluationService service;
    public final MockMvc mvc;

    public M5TestStack() {
        this(S4TestStack.DEFAULT_NOW);
    }

    public M5TestStack(Instant now) {
        this.m4 = new M4TestStack(now);
        this.evaluations = new EvaluationFakes.EvaluationMapperFake();
        this.service = new OrderEvaluationService(evaluations, m4.im3.m2.orderMapper, m4.im3.m2.s4.counselorMapper,
                m4.im3.m2.s4.users, 7, m4.im3.m2.s4.clock);
        this.mvc = MockMvcBuilders.standaloneSetup(new EvaluationController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AuthContextFilter(m4.im3.m2.s4.tokens))
                .build();
    }

    public LocalDateTime nowLocal() { return m4.nowLocal(); }

    public void advanceSeconds(long seconds) { m4.advanceSeconds(seconds); }

    public long newUser(String phone) { return m4.newUser(phone); }

    public String token(long userId) { return m4.token(userId); }

    public CounselorAccount newCounselor(String phone, String name) { return m4.newCounselor(phone, name); }

    public String counselorToken(CounselorAccount acc) { return m4.counselorToken(acc); }

    /** 种一笔“待评价”咨询订单（PENDING_EVALUATE，updated_at=now，供评价期计时起点）。 */
    public long seedPendingEvaluate(long userId, CounselorAccount counselor) {
        return seedOrder(userId, counselor, "PENDING_EVALUATE", nowLocal());
    }

    public long seedOrder(long userId, CounselorAccount counselor, String status, LocalDateTime updatedAt) {
        OrderRow o = new OrderRow();
        o.setType("CONSULT");
        o.setOrderNo("ZC-M5-" + System.nanoTime());
        o.setUserId(userId);
        o.setCounselorId(counselor.id());
        o.setServiceMode("VIDEO");
        o.setQuantity("1");
        o.setUsedCount("1");
        o.setStatus(status);
        o.setSubStatus("PENDING_SERVE");
        o.setVersion(0);
        o.setCreatedAt(updatedAt);
        o.setUpdatedAt(updatedAt);
        m4.im3.m2.orderMapper.insert(o);
        return o.getId();
    }
}