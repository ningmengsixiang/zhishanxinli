package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.admin.mapper.AdminAccountMapper;
import com.ruoyi.zhishan.admin.mapper.AdminCatalogMapper;
import com.ruoyi.zhishan.admin.mapper.AdminConfigMapper;
import com.ruoyi.zhishan.admin.mapper.AdminDashboardMapper;
import com.ruoyi.zhishan.admin.mapper.AdminDashboardMetricsMapper;
import com.ruoyi.zhishan.admin.mapper.AdminFinanceMapper;
import com.ruoyi.zhishan.admin.mapper.AdminOrderMapper;
import com.ruoyi.zhishan.admin.mapper.AdminReviewMapper;
import com.ruoyi.zhishan.admin.mapper.AdminTicketMapper;
import com.ruoyi.zhishan.catalog.CounselorProductService;
import com.ruoyi.zhishan.catalog.mapper.ProductMapper;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import com.ruoyi.zhishan.admin.mapper.AdminMapper;
import com.ruoyi.zhishan.content.ContentService;
import com.ruoyi.zhishan.content.mapper.ContentMapper;
import com.ruoyi.zhishan.counselor.CounselorCertificationService;
import com.ruoyi.zhishan.counselor.CounselorProfileService;
import com.ruoyi.zhishan.counselor.mapper.CounselorCertMapper;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.evaluation.mapper.EvaluationMapper;
import com.ruoyi.zhishan.order.RefundGateway;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.order.mapper.PaymentMapper;
import com.ruoyi.zhishan.order.mapper.RefundMapper;
import com.ruoyi.zhishan.serving.mapper.ServiceSessionMapper;
import com.ruoyi.zhishan.counselor.mapper.CounselorProfileItemMapper;
import com.ruoyi.zhishan.counselor.mapper.ReviewMapper;
import com.ruoyi.zhishan.wallet.WalletService;
import com.ruoyi.zhishan.wallet.mapper.WalletMapper;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/** M11 管理端底座装配（TK-041）：AdminTokenService / AdminService / AdminAuthFilter（/admin/*）。 */
@Configuration
public class ZhishanAdminConfiguration {

    @Bean
    public AdminTokenService adminTokenService(@Value("${token.secret}") String tokenSecret) {
        return new AdminTokenService(tokenSecret, Clock.systemUTC());
    }

    @Bean
    public AdminService adminService(AdminMapper adminMapper, AdminTokenService adminTokenService) {
        return new AdminService(adminMapper, adminTokenService, Clock.systemUTC());
    }

    @Bean
    public AdminDashboardService adminDashboardService(AdminService adminService, AdminDashboardMapper adminDashboardMapper,
                                                       AdminDashboardMetricsMapper adminDashboardMetricsMapper) {
        return new AdminDashboardService(adminService, adminDashboardMapper, adminDashboardMetricsMapper, Clock.systemUTC());
    }

    @Bean
    public AdminAccountService adminAccountService(AdminService adminService, AdminAccountMapper adminAccountMapper,
                                                   PhoneCipher phoneCipher) {
        return new AdminAccountService(adminService, adminAccountMapper, phoneCipher, Clock.systemUTC());
    }

    @Bean
    public AdminReviewService adminReviewService(AdminService adminService, AdminReviewMapper adminReviewMapper,
                                                 CounselorCertificationService certService,
                                                 CounselorProfileService profileService,
                                                 CounselorProductService productService,
                                                 ContentService contentService, ContentMapper contentMapper,
                                                 CounselorCertMapper certMapper,
                                                 CounselorProfileItemMapper profileMapper,
                                                 ProductMapper productMapper, ReviewMapper reviewMapper) {
        return new AdminReviewService(adminService, adminReviewMapper, certService, profileService, productService,
                contentService, contentMapper, certMapper, profileMapper, productMapper, reviewMapper,
                Clock.systemUTC());
    }

    @Bean
    public AdminListeningPackageService adminListeningPackageService(AdminService adminService,
                                                                     com.ruoyi.zhishan.listen.mapper.ListenMapper listenMapper) {
        return new AdminListeningPackageService(adminService, listenMapper, Clock.systemUTC());
    }

    @Bean
    public AdminCatalogService adminCatalogService(AdminService adminService, ContentService contentService,
                                                   CounselorProductService productService,
                                                   ContentMapper contentMapper, ProductMapper productMapper,
                                                   AdminCatalogMapper adminCatalogMapper) {
        return new AdminCatalogService(adminService, contentService, productService, contentMapper, productMapper,
                adminCatalogMapper, Clock.systemUTC());
    }

    @Bean
    public AdminOrderService adminOrderService(AdminService adminService, AdminOrderMapper adminOrderMapper,
                                               OrderMapper orderMapper, PaymentMapper paymentMapper,
                                               RefundMapper refundMapper, EvaluationMapper evaluationMapper,
                                               ServiceSessionMapper serviceSessionMapper,
                                               CounselorMapper counselorMapper, RefundGateway refundGateway,
                                               PhoneCipher phoneCipher,
                                               @Value("${zhishan.admin.refund.dual-review-cent:50000}") long dualReviewCent,
                                               @Value("${zhishan.admin.refund.dual-review-ratio:0.5}") double dualReviewRatio) {
        return new AdminOrderService(adminService, adminOrderMapper, orderMapper, paymentMapper, refundMapper,
                evaluationMapper, serviceSessionMapper, counselorMapper, refundGateway, phoneCipher,
                Clock.systemUTC(), dualReviewCent, dualReviewRatio);
    }

    @Bean
    public AdminTicketService adminTicketService(AdminService adminService, AdminTicketMapper adminTicketMapper,
                                                 AdminMapper adminMapper, OrderMapper orderMapper,
                                                 @Value("${zhishan.admin.ticket.first-response-hours:24}") long firstResponseHours,
                                                 @Value("${zhishan.admin.ticket.resolve-hours:72}") long resolveHours,
                                                 @Value("${zhishan.admin.access.expire-hours:24}") long accessExpireHours) {
        return new AdminTicketService(adminService, adminTicketMapper, adminMapper, orderMapper, Clock.systemUTC(),
                firstResponseHours, resolveHours, accessExpireHours);
    }

    @Bean
    public AdminFinanceService adminFinanceService(AdminService adminService, AdminFinanceMapper adminFinanceMapper,
                                                   WalletMapper walletMapper, WalletService walletService,
                                                   AdminMapper adminMapper, CounselorMapper counselorMapper,
                                                   AdminDashboardService adminDashboardService,
                                                   ChannelBillGateway channelBillGateway,
                                                   @Value("${zhishan.admin.export.max-rows:10000}") int maxExportRows,
                                                   @Value("${zhishan.admin.export.rate-per-minute:5}") int exportRatePerMinute) {
        return new AdminFinanceService(adminService, adminFinanceMapper, walletMapper, walletService, adminMapper,
                counselorMapper, adminDashboardService, channelBillGateway, Clock.systemUTC(), maxExportRows,
                exportRatePerMinute);
    }

    @Bean
    public AdminConfigService adminConfigService(AdminService adminService, AdminConfigMapper adminConfigMapper,
                                                 AdminMapper adminMapper) {
        return new AdminConfigService(adminService, adminConfigMapper, adminMapper, Clock.systemUTC());
    }

    /** 渠道账单占位（本地账本模拟渠道账单）；接入真实账单时替换为真实 ChannelBillGateway 实现。 */
    @Bean
    public ChannelBillGateway channelBillGateway(AdminFinanceMapper adminFinanceMapper) {
        return new MockChannelBillGateway(adminFinanceMapper);
    }

    @Bean
    public FilterRegistrationBean<AdminAuthFilter> adminAuthFilter(AdminTokenService adminTokenService) {
        FilterRegistrationBean<AdminAuthFilter> registration =
                new FilterRegistrationBean<>(new AdminAuthFilter(adminTokenService));
        registration.setName("zhishanAdminAuthFilter");
        registration.addUrlPatterns("/admin/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }
}