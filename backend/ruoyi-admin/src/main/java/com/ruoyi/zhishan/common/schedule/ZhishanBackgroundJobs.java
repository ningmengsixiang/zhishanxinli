package com.ruoyi.zhishan.common.schedule;

import com.ruoyi.zhishan.evaluation.OrderEvaluationService;
import com.ruoyi.zhishan.listen.ListeningOrderService;
import com.ruoyi.zhishan.order.OrderService;
import com.ruoyi.zhishan.serving.CallService;
import com.ruoyi.zhishan.serving.ExtraTimeService;
import com.ruoyi.zhishan.serving.ServiceTimerService;
import com.ruoyi.zhishan.wallet.WalletService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 生产后台任务：把 SDD §7 的超时任务与钱包结算任务真正跑起来。
 * 任务方法均幂等；调度间隔比单测中的确定性时钟更宽松，避免影响请求线程。
 */
@Component
@ConditionalOnProperty(name = "zhishan.jobs.enabled", havingValue = "true", matchIfMissing = true)
public class ZhishanBackgroundJobs {
    private final OrderService orderService;
    private final ListeningOrderService listeningOrderService;
    private final ServiceTimerService serviceTimerService;
    private final ExtraTimeService extraTimeService;
    private final CallService callService;
    private final OrderEvaluationService evaluationService;
    private final WalletService walletService;

    public ZhishanBackgroundJobs(OrderService orderService, ListeningOrderService listeningOrderService,
                                 ServiceTimerService serviceTimerService, ExtraTimeService extraTimeService,
                                 CallService callService, OrderEvaluationService evaluationService,
                                 WalletService walletService) {
        this.orderService = orderService;
        this.listeningOrderService = listeningOrderService;
        this.serviceTimerService = serviceTimerService;
        this.extraTimeService = extraTimeService;
        this.callService = callService;
        this.evaluationService = evaluationService;
        this.walletService = walletService;
    }

    /** 高优先级超时：派单超时、服务开始/到期、剩余提醒、加时、来电响铃、支付/确认超时。 */
    @Scheduled(initialDelay = 15_000, fixedDelay = 15_000)
    public void runShortTimeoutJobs() {
        safe("dispatchTimeoutJob", () -> listeningOrderService.scanDispatchTimeouts());
        safe("serviceStartJob", () -> serviceTimerService.scanServiceStart());
        safe("serviceExpireJob", () -> serviceTimerService.scanServiceExpire());
        safe("remainingNotifyJob", () -> serviceTimerService.scanRemainingNotify());
        safe("extraTimeTimeoutJob", () -> extraTimeService.scanTimeouts());
        safe("callRingTimeoutJob", () -> callService.scanRingTimeouts());
        safe("orderPayTimeoutJob", () -> orderService.scanPayTimeouts());
        safe("orderConfirmTimeoutJob", () -> orderService.scanConfirmTimeouts());
    }

    /** 订单完成结算：已完成、已支付且未入账的订单一律补结算（幂等）。 */
    @Scheduled(initialDelay = 20_000, fixedDelay = 30_000)
    public void runSettlementJob() {
        safe("walletSettlementJob", () -> walletService.scanSettlement());
    }

    /** 评价期到期自动完成（默认 7 天），完成后同步结算。 */
    @Scheduled(initialDelay = 60_000, fixedDelay = 300_000)
    public void runEvaluationTimeoutJob() {
        safe("evaluationTimeoutJob", () -> evaluationService.scanEvaluationTimeouts());
    }

    private static void safe(String name, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException e) {
            System.getLogger(ZhishanBackgroundJobs.class.getName())
                    .log(System.Logger.Level.WARNING, "background job failed: " + name, e);
        }
    }
}
