package com.ruoyi.zhishan.s3;

import com.ruoyi.zhishan.account.AccountProfileService;
import com.ruoyi.zhishan.account.ZhishanUserController;
import com.ruoyi.zhishan.auth.AppUser;
import com.ruoyi.zhishan.auth.InMemoryUserStore;
import com.ruoyi.zhishan.auth.PhoneHasher;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AppTokenService;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.auth.AuthContextFilter;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import com.ruoyi.zhishan.counselor.CounselorAccountService;
import com.ruoyi.zhishan.counselor.CounselorAlbumController;
import com.ruoyi.zhishan.counselor.CounselorAlbumService;
import com.ruoyi.zhishan.counselor.CounselorCertificationController;
import com.ruoyi.zhishan.counselor.CounselorCertificationService;
import com.ruoyi.zhishan.counselor.CounselorProfileController;
import com.ruoyi.zhishan.counselor.CounselorProfileService;
import com.ruoyi.zhishan.counselor.CounselorWorkbenchController;
import com.ruoyi.zhishan.counselor.CounselorWorkbenchService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** S3 测试装配：全部内存 Mapper + 真实服务 + 真实鉴权过滤器（TraceIdFilter → AuthContextFilter）+ MockMvc。 */
public final class S3TestStack {
    public static final class MutableClock extends Clock {
        public Instant now;
        public MutableClock(Instant now) { this.now = now; }
        public void advanceSeconds(long seconds) { now = now.plusSeconds(seconds); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    public final MutableClock clock;
    public final InMemoryUserStore users = new InMemoryUserStore();
    public final S3Fakes.UnfinishedOrdersFake unfinishedOrders = new S3Fakes.UnfinishedOrdersFake();
    public final S3Fakes.CancelLogsFake cancelLogs = new S3Fakes.CancelLogsFake();
    public final S3Fakes.CounselorsFake counselorMapper = new S3Fakes.CounselorsFake();
    public final S3Fakes.CertsFake certMapper = new S3Fakes.CertsFake();
    public final S3Fakes.ReviewsFake reviewMapper = new S3Fakes.ReviewsFake();
    public final S3Fakes.ProfilesFake profileMapper = new S3Fakes.ProfilesFake();
    public final S3Fakes.AlbumsFake albumMapper = new S3Fakes.AlbumsFake();
    public final S3Fakes.WorkbenchFake workbenchMapper = new S3Fakes.WorkbenchFake();
    public final PhoneCipher cipher = PhoneCipher.fromKeyText("test-pii-key-material");
    public final AppTokenService tokens;
    public final AccountProfileService accounts;
    public final CounselorAccountService counselors;
    public final CounselorCertificationService certs;
    public final CounselorProfileService profiles;
    public final CounselorAlbumService albums;
    public final CounselorWorkbenchService workbench;
    public final MockMvc mvc;

    public S3TestStack() {
        this(Instant.parse("2026-12-27T08:00:00Z"));
    }

    public S3TestStack(Instant now) {
        this.clock = new MutableClock(now);
        this.tokens = new AppTokenService("test-secret-1234567890", Duration.ofDays(7), clock);
        this.accounts = new AccountProfileService(users, unfinishedOrders, cancelLogs, tokens, cipher, clock);
        this.counselors = new CounselorAccountService(counselorMapper);
        this.certs = new CounselorCertificationService(counselors, certMapper, reviewMapper, cipher, clock);
        this.profiles = new CounselorProfileService(counselors, profileMapper, reviewMapper, clock);
        this.albums = new CounselorAlbumService(counselors, albumMapper, clock);
        this.workbench = new CounselorWorkbenchService(counselors, certs, workbenchMapper, clock);
        this.mvc = MockMvcBuilders.standaloneSetup(
                        new ZhishanUserController(accounts),
                        new CounselorCertificationController(certs),
                        new CounselorProfileController(profiles),
                        new CounselorAlbumController(albums),
                        new CounselorWorkbenchController(workbench, counselors))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AuthContextFilter(tokens))
                .build();
    }

    /** 新建 ACTIVE 用户（带手机号密文/哈希），返回 userId。 */
    public long newUser(String phone) {
        AppUser user = users.save(new AppUser(0, new PhoneHasher("test-pepper").hash(phone),
                cipher.encrypt(phone), "用户" + phone.substring(phone.length() - 4), null, null, null, null,
                AppUser.STATUS_ACTIVE, null, "2026-12", clock.instant(), null));
        return user.id();
    }

    public String token(long userId) {
        return tokens.issue(userId, AuthContext.ROLE_USER);
    }

    public static ApiException expectApiError(org.junit.jupiter.api.function.Executable action) {
        try {
            action.execute();
        } catch (ApiException e) {
            return e;
        } catch (Throwable t) {
            throw new AssertionError("期望 ApiException，实际抛出 " + t, t);
        }
        throw new AssertionError("期望抛出 ApiException，但未抛出");
    }
}