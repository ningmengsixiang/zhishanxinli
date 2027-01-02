package com.ruoyi.zhishan.m2;

import com.ruoyi.zhishan.catalog.CounselorCatalogController;
import com.ruoyi.zhishan.catalog.CounselorProductController;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AuthContextFilter;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.order.OrderController;
import com.ruoyi.zhishan.order.OrderQueryService;
import com.ruoyi.zhishan.order.OrderService;
import com.ruoyi.zhishan.order.PaymentCallbackController;
import com.ruoyi.zhishan.order.PaymentService;
import com.ruoyi.zhishan.order.PaymentSigner;
import com.ruoyi.zhishan.order.RefundService;
import com.ruoyi.zhishan.presale.PresaleController;
import com.ruoyi.zhishan.s4.S4TestStack;
import com.ruoyi.zhishan.schedule.CounselorScheduleController;
import com.ruoyi.zhishan.schedule.ScheduleSlotRow;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M2 测试装配：S4 测试栈（用户/认证/目录/商品/排期/售前）+ M2 服务 + M2 内存 Mapper 假实现 + 真实鉴权过滤器 + MockMvc。 */
public final class M2TestStack {
    public static final String SIGN_SECRET = "m2-test-pay-secret";

    public final S4TestStack s4;
    public final M2Fakes.OrderMapperFake orderMapper;
    public final M2Fakes.PaymentMapperFake paymentMapper = new M2Fakes.PaymentMapperFake();
    public final M2Fakes.RefundMapperFake refundMapper = new M2Fakes.RefundMapperFake();
    public final M2Fakes.RefundGatewayFake gateway = new M2Fakes.RefundGatewayFake();
    public final PaymentSigner signer = new PaymentSigner(SIGN_SECRET);
    public final RefundService refundService;
    public final OrderService orders;
    public final PaymentService payments;
    public final OrderQueryService queries;
    public final MockMvc mvc;

    public M2TestStack() {
        this(S4TestStack.DEFAULT_NOW);
    }

    public M2TestStack(Instant now) {
        this.s4 = new S4TestStack(now);
        this.orderMapper = new M2Fakes.OrderMapperFake(s4.scheduleMapper, s4.presaleMapper);
        this.refundService = new RefundService(refundMapper, orderMapper, paymentMapper, gateway);
        this.orders = new OrderService(orderMapper, s4.productMapper, s4.catalogMapper, s4.scheduleMapper, s4.schedules,
                s4.counselorMapper, refundService, 15, 24, 24, 2000, s4.clock);
        this.payments = new PaymentService(orderMapper, paymentMapper, s4.counselorMapper, orders, refundService,
                signer, s4.clock);
        this.queries = new OrderQueryService(orderMapper, refundMapper, s4.counselorMapper, s4.users, orders, s4.clock);
        this.mvc = MockMvcBuilders.standaloneSetup(
                        new CounselorCatalogController(s4.catalog),
                        new CounselorProductController(s4.products),
                        new CounselorScheduleController(s4.schedules),
                        new PresaleController(s4.presale),
                        new OrderController(orders, payments, queries),
                        new PaymentCallbackController(payments))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AuthContextFilter(s4.tokens))
                .build();
    }

    public long newUser(String phone) {
        return s4.newUser(phone);
    }

    public String token(long userId) {
        return s4.token(userId);
    }

    public CounselorAccount newCounselor(String phone, String name) {
        long userId = s4.newUser(phone);
        return s4.certifyCounselor(userId, name, "杭州", List.of("情绪压力"));
    }

    public String counselorToken(CounselorAccount account) {
        return s4.token(account.userId());
    }

    public long onSaleProduct(long counselorId, String title, String mode, int priceCent, int durationMin) {
        return s4.seedOnSaleProduct(counselorId, title, "情绪压力", mode, priceCent, durationMin);
    }

    /** 新增一个未来可约时段（默认在 DEFAULT_NOW 之后 2 天，上海时间 2026-12-29 10:00 起）。 */
    public ScheduleSlotRow seedSlot(long counselorId, LocalDateTime startAt, int minutes) {
        return s4.scheduleMapper.seedSlot(counselorId, startAt.toLocalDate().toString(), startAt,
                startAt.plusMinutes(minutes), ScheduleSlotRow.AVAILABLE);
    }

    public static Map<String, Object> createBody(long productId, String mode, int quantity, long slotId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("productId", productId);
        body.put("serviceMode", mode);
        body.put("quantity", quantity);
        body.put("appointmentSlotId", slotId);
        body.put("consultationPerson", "张三");
        body.put("questionDesc", "最近压力较大，希望得到专业疏导。");
        return body;
    }

    /** 建单并返回 orderId。 */
    public long createOrder(long userId, long productId, String mode, int quantity, long slotId) {
        Map<String, Object> out = orders.createOrder(userId, createBody(productId, mode, quantity, slotId), null);
        return ((Number) out.get("orderId")).longValue();
    }

    public Map<String, Object> callbackBody(String channel, String paymentNo, String tradeNo, String tradeState,
                                            long amountCent) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("paymentNo", paymentNo);
        body.put("channelTradeNo", tradeNo);
        body.put("tradeState", tradeState);
        body.put("amountCent", amountCent);
        body.put("sign", signer.sign(channel, paymentNo, tradeNo, tradeState, amountCent));
        return body;
    }
}