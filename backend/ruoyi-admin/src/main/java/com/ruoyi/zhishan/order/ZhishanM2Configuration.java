package com.ruoyi.zhishan.order;

import com.ruoyi.zhishan.auth.UserStore;
import com.ruoyi.zhishan.catalog.mapper.CatalogMapper;
import com.ruoyi.zhishan.catalog.mapper.ProductMapper;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.notify.NotifyEventPublisher;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.order.mapper.PaymentMapper;
import com.ruoyi.zhishan.order.mapper.RefundMapper;
import com.ruoyi.zhishan.schedule.ScheduleService;
import com.ruoyi.zhishan.schedule.mapper.ScheduleMapper;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * M2 订单 / 支付 / 退款装配（TK-016 ~ TK-021）。
 * 配置默认值（SDD §9）：consult.pay_timeout_minutes=15、consult.confirm_timeout_hours=24、order.cancel_free_hours=24、
 * 平台佣金 commission-rate-bp=2000；回调签名密钥 zhishan.payment.callback-secret（本地默认，生产走环境变量）。
 */
@Configuration
public class ZhishanM2Configuration {

    @Bean
    public RefundGateway refundGateway() {
        return new MockRefundGateway();
    }

    @Bean
    public PaymentSigner paymentSigner(@Value("${zhishan.payment.callback-secret:zhishan-local-pay-secret}") String secret) {
        return new PaymentSigner(secret);
    }

    @Bean
    public RefundService refundService(RefundMapper refundMapper, OrderMapper orderMapper, PaymentMapper paymentMapper,
                                       RefundGateway refundGateway) {
        return new RefundService(refundMapper, orderMapper, paymentMapper, refundGateway);
    }

    @Bean
    public OrderService orderService(OrderMapper orderMapper, ProductMapper productMapper, CatalogMapper catalogMapper,
                                     ScheduleMapper scheduleMapper, ScheduleService scheduleService,
                                     CounselorMapper counselorMapper, RefundService refundService,
                                     @Value("${zhishan.order.pay-timeout-minutes:15}") int payTimeoutMinutes,
                                     @Value("${zhishan.order.confirm-timeout-hours:24}") int confirmTimeoutHours,
                                     @Value("${zhishan.order.cancel-free-hours:24}") int cancelFreeHours,
                                     @Value("${zhishan.order.commission-rate-bp:2000}") int commissionRateBp,
                                     NotifyEventPublisher notifyEventPublisher) {
        return new OrderService(orderMapper, productMapper, catalogMapper, scheduleMapper, scheduleService,
                counselorMapper, refundService, payTimeoutMinutes, confirmTimeoutHours, cancelFreeHours,
                commissionRateBp, Clock.systemUTC(), notifyEventPublisher);
    }

    @Bean
    public PaymentService paymentService(OrderMapper orderMapper, PaymentMapper paymentMapper,
                                         CounselorMapper counselorMapper, OrderService orderService,
                                         RefundService refundService, PaymentSigner paymentSigner,
                                         OrderPaidHook paidHook, NotifyEventPublisher notifyEventPublisher,
                                         org.springframework.transaction.PlatformTransactionManager txManager) {
        org.springframework.transaction.support.TransactionTemplate callbackLogTx =
                new org.springframework.transaction.support.TransactionTemplate(txManager);
        callbackLogTx.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return new PaymentService(orderMapper, paymentMapper, counselorMapper, orderService, refundService,
                paymentSigner, Clock.systemUTC(), callbackLogTx, paidHook, notifyEventPublisher);
    }

    @Bean
    public OrderQueryService orderQueryService(OrderMapper orderMapper, RefundMapper refundMapper,
                                               CounselorMapper counselorMapper, UserStore userStore,
                                               OrderService orderService) {
        return new OrderQueryService(orderMapper, refundMapper, counselorMapper, userStore, orderService,
                Clock.systemUTC());
    }
}