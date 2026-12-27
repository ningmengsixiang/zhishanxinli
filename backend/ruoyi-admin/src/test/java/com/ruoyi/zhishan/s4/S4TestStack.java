package com.ruoyi.zhishan.s4;

import com.ruoyi.zhishan.auth.AppUser;
import com.ruoyi.zhishan.auth.InMemoryUserStore;
import com.ruoyi.zhishan.auth.PhoneHasher;
import com.ruoyi.zhishan.catalog.CatalogRow;
import com.ruoyi.zhishan.catalog.CounselorCatalogController;
import com.ruoyi.zhishan.catalog.CounselorCatalogService;
import com.ruoyi.zhishan.catalog.CounselorProductController;
import com.ruoyi.zhishan.catalog.CounselorProductService;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AppTokenService;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.auth.AuthContextFilter;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.counselor.CounselorAccountService;
import com.ruoyi.zhishan.counselor.CounselorCertRow;
import com.ruoyi.zhishan.counselor.CounselorCertificationService;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.presale.PresaleChatService;
import com.ruoyi.zhishan.presale.PresaleController;
import com.ruoyi.zhishan.s3.S3Fakes;
import com.ruoyi.zhishan.s3.S3TestStack;
import com.ruoyi.zhishan.schedule.CounselorScheduleController;
import com.ruoyi.zhishan.schedule.ScheduleService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** S4 测试装配：S3 认证/账户真实服务 + S4 服务 + 内存 Mapper 假实现 + 真实鉴权过滤器 + MockMvc。 */
public final class S4TestStack {
    public static final Instant DEFAULT_NOW = Instant.parse("2026-12-27T02:00:00Z"); // 上海时间 2026-12-27 10:00

    public final S3TestStack.MutableClock clock;
    public final InMemoryUserStore users = new InMemoryUserStore();
    public final PhoneCipher cipher = PhoneCipher.fromKeyText("test-pii-key-material");
    public final AppTokenService tokens;

    public final S3Fakes.CounselorsFake counselorMapper = new S3Fakes.CounselorsFake();
    public final S3Fakes.CertsFake certMapper = new S3Fakes.CertsFake();
    public final S3Fakes.ReviewsFake reviewMapper = new S3Fakes.ReviewsFake();
    public final S4Fakes.ProductMapperFake productMapper = new S4Fakes.ProductMapperFake();
    public final S4Fakes.ScheduleMapperFake scheduleMapper = new S4Fakes.ScheduleMapperFake();
    public final S4Fakes.CatalogMapperFake catalogMapper = new S4Fakes.CatalogMapperFake();
    public final S4Fakes.PresaleMapperFake presaleMapper = new S4Fakes.PresaleMapperFake();

    public final CounselorAccountService counselors;
    public final CounselorCertificationService certs;
    public final CounselorCatalogService catalog;
    public final CounselorProductService products;
    public final ScheduleService schedules;
    public final PresaleChatService presale;
    public final MockMvc mvc;

    public S4TestStack() {
        this(DEFAULT_NOW);
    }

    public S4TestStack(Instant now) {
        this.clock = new S3TestStack.MutableClock(now);
        this.tokens = new AppTokenService("test-secret-1234567890", Duration.ofDays(7), clock);
        this.catalogMapper.productMapper = productMapper;
        this.catalogMapper.scheduleMapper = scheduleMapper;
        this.catalogMapper.certs = certMapper;
        this.counselors = new CounselorAccountService(counselorMapper);
        this.certs = new CounselorCertificationService(counselors, certMapper, reviewMapper, cipher, clock);
        this.catalog = new CounselorCatalogService(catalogMapper, productMapper, scheduleMapper, clock);
        this.products = new CounselorProductService(counselors, certs, catalog, productMapper, scheduleMapper, reviewMapper, clock);
        this.schedules = new ScheduleService(counselors, catalogMapper, scheduleMapper, clock);
        this.presale = new PresaleChatService(presaleMapper, counselorMapper, catalogMapper, 20, clock);
        this.mvc = MockMvcBuilders.standaloneSetup(
                        new CounselorCatalogController(catalog),
                        new CounselorProductController(products),
                        new CounselorScheduleController(schedules),
                        new PresaleController(presale))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AuthContextFilter(tokens))
                .build();
    }

    public long newUser(String phone) {
        AppUser user = users.save(new AppUser(0, new PhoneHasher("test-pepper").hash(phone),
                cipher.encrypt(phone), "用户" + phone.substring(phone.length() - 4), null, null, null, null,
                AppUser.STATUS_ACTIVE, null, "2026-12", clock.instant(), null));
        return user.id();
    }

    public String token(long userId) {
        return tokens.issue(userId, AuthContext.ROLE_USER);
    }

    /** 将用户注册为已认证咨询师（实名 + COUNSELOR 职业认证通过、基础资料齐全、售前私聊开启）并同步目录行。 */
    public CounselorAccount certifyCounselor(long userId, String name, String city, List<String> specialties) {
        CounselorAccount account = counselors.ensureForUser(userId);
        addApprovedCert(account.id(), "REAL_NAME");
        addApprovedCert(account.id(), "COUNSELOR");
        counselors.updateBasics(account.id(), name, "https://cdn.example.com/avatar-" + account.id() + ".png", "专注心理咨询多年");
        counselors.updateTitleTags(account.id(), List.of("国家二级心理咨询师"));
        counselors.updateSpecialties(account.id(), specialties);
        counselors.updateWorkStatus(account.id(), "ONLINE", true, false, false);
        counselors.updateChatSettings(account.id(), true, true);
        seedCatalog(account.id());
        return counselors.byId(account.id());
    }

    public void addApprovedCert(long counselorId, String type) {
        CounselorCertRow row = new CounselorCertRow();
        row.setCounselorId(counselorId);
        row.setType(type);
        row.setStatus("APPROVED");
        Instant now = clock.instant();
        row.setSubmittedAt(now);
        row.setApprovedAt(now);
        row.setReviewedAt(now);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        certMapper.insert(row);
    }

    /** 把 counselor 行同步进目录假表（FakeCatalogMapper 模拟 SQL 查询结果）。 */
    public CatalogRow seedCatalog(long counselorId) {
        CounselorRow r = counselorMapper.findById(counselorId);
        CatalogRow c = new CatalogRow();
        c.setId(r.getId());
        c.setUserId(r.getUserId());
        c.setName(r.getName());
        c.setAvatar(r.getAvatar());
        c.setBio(r.getBio());
        c.setCity(r.getCity());
        c.setWorkStatus(r.getWorkStatus());
        c.setPresaleEnabled(r.getPresaleEnabled());
        c.setTitleTags(r.getTitleTags());
        c.setSpecialties(r.getSpecialties());
        catalogMapper.seed(c);
        return c;
    }

    /** 直接写入一条已上架商品（用于列表/搜索结果构造）。 */
    public long seedOnSaleProduct(long counselorId, String title, String category, String mode, int priceCent, int durationMin) {
        com.ruoyi.zhishan.catalog.ProductRow row = new com.ruoyi.zhishan.catalog.ProductRow();
        row.setCounselorId(counselorId);
        row.setCategory(category);
        row.setTitle(title);
        row.setTopicTags("[\"情绪压力\"]");
        row.setDescription("商品说明");
        row.setMinDurationMin(durationMin);
        row.setModes("[{\"mode\":\"" + mode + "\",\"priceCent\":" + priceCent + "}]");
        row.setDurationOptions("[" + durationMin + "]");
        row.setStatus(com.ruoyi.zhishan.catalog.ProductRow.ON_SALE);
        row.setAuditStatus("APPROVED");
        row.setSortOrder(0);
        row.setUpdatedAt(clock.instant().atZone(CounselorCatalogService.SHANGHAI).toLocalDateTime());
        row.setCreatedAt(row.getUpdatedAt());
        productMapper.insert(row);
        return row.getId();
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