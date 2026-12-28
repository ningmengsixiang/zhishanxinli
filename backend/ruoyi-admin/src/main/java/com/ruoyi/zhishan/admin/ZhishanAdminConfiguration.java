package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.admin.mapper.AdminAccountMapper;
import com.ruoyi.zhishan.admin.mapper.AdminCatalogMapper;
import com.ruoyi.zhishan.admin.mapper.AdminDashboardMapper;
import com.ruoyi.zhishan.admin.mapper.AdminReviewMapper;
import com.ruoyi.zhishan.catalog.CounselorProductService;
import com.ruoyi.zhishan.catalog.mapper.ProductMapper;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import com.ruoyi.zhishan.admin.mapper.AdminMapper;
import com.ruoyi.zhishan.content.ContentService;
import com.ruoyi.zhishan.content.mapper.ContentMapper;
import com.ruoyi.zhishan.counselor.CounselorCertificationService;
import com.ruoyi.zhishan.counselor.CounselorProfileService;
import com.ruoyi.zhishan.counselor.mapper.CounselorCertMapper;
import com.ruoyi.zhishan.counselor.mapper.CounselorProfileItemMapper;
import com.ruoyi.zhishan.counselor.mapper.ReviewMapper;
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
    public AdminDashboardService adminDashboardService(AdminService adminService, AdminDashboardMapper adminDashboardMapper) {
        return new AdminDashboardService(adminService, adminDashboardMapper, Clock.systemUTC());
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
    public AdminCatalogService adminCatalogService(AdminService adminService, ContentService contentService,
                                                   CounselorProductService productService,
                                                   ContentMapper contentMapper, ProductMapper productMapper,
                                                   AdminCatalogMapper adminCatalogMapper) {
        return new AdminCatalogService(adminService, contentService, productService, contentMapper, productMapper,
                adminCatalogMapper, Clock.systemUTC());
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