package com.ruoyi.zhishan.counselor;

import com.ruoyi.zhishan.account.AccountProfileService;
import com.ruoyi.zhishan.account.mapper.AccountCancelLogMapper;
import com.ruoyi.zhishan.account.mapper.UnfinishedOrderMapper;
import com.ruoyi.zhishan.auth.UserStore;
import com.ruoyi.zhishan.common.auth.AppTokenService;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import com.ruoyi.zhishan.counselor.mapper.CounselorAlbumMapper;
import com.ruoyi.zhishan.counselor.mapper.CounselorCertMapper;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.counselor.mapper.CounselorProfileItemMapper;
import com.ruoyi.zhishan.counselor.mapper.ReviewMapper;
import com.ruoyi.zhishan.counselor.mapper.WorkbenchMapper;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** S3 账号与咨询师装配（TK-007 / TK-008 / TK-009 / TK-010）：控制器 + MyBatis Mapper + 领域服务。 */
@Configuration
public class ZhishanS3Configuration {

    @Bean
    public AccountProfileService accountProfileService(UserStore userStore,
                                                       UnfinishedOrderMapper unfinishedOrderMapper,
                                                       AccountCancelLogMapper accountCancelLogMapper,
                                                       AppTokenService appTokenService,
                                                       PhoneCipher phoneCipher) {
        return new AccountProfileService(userStore, unfinishedOrderMapper, accountCancelLogMapper,
                appTokenService, phoneCipher, Clock.systemUTC());
    }

    @Bean
    public CounselorAccountService counselorAccountService(CounselorMapper counselorMapper) {
        return new CounselorAccountService(counselorMapper);
    }

    @Bean
    public CounselorCertificationService counselorCertificationService(CounselorAccountService counselorAccountService,
                                                                       CounselorCertMapper counselorCertMapper,
                                                                       ReviewMapper reviewMapper,
                                                                       PhoneCipher phoneCipher) {
        return new CounselorCertificationService(counselorAccountService, counselorCertMapper, reviewMapper,
                phoneCipher, Clock.systemUTC());
    }

    @Bean
    public CounselorProfileService counselorProfileService(CounselorAccountService counselorAccountService,
                                                           CounselorProfileItemMapper counselorProfileItemMapper,
                                                           ReviewMapper reviewMapper) {
        return new CounselorProfileService(counselorAccountService, counselorProfileItemMapper, reviewMapper,
                Clock.systemUTC());
    }

    @Bean
    public CounselorAlbumService counselorAlbumService(CounselorAccountService counselorAccountService,
                                                       CounselorAlbumMapper counselorAlbumMapper) {
        return new CounselorAlbumService(counselorAccountService, counselorAlbumMapper, Clock.systemUTC());
    }

    @Bean
    public CounselorWorkbenchService counselorWorkbenchService(CounselorAccountService counselorAccountService,
                                                               CounselorCertificationService counselorCertificationService,
                                                               WorkbenchMapper workbenchMapper) {
        return new CounselorWorkbenchService(counselorAccountService, counselorCertificationService,
                workbenchMapper, Clock.systemUTC());
    }
}