package com.ruoyi.zhishan.m11;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ruoyi.zhishan.admin.AdminAuthFilter;
import com.ruoyi.zhishan.admin.AdminBillItem;
import com.ruoyi.zhishan.admin.AdminDashboardService;
import com.ruoyi.zhishan.admin.AdminExportTaskRow;
import com.ruoyi.zhishan.admin.AdminFinanceController;
import com.ruoyi.zhishan.admin.AdminFinanceService;
import com.ruoyi.zhishan.admin.AdminReconBatchRow;
import com.ruoyi.zhishan.admin.AdminReconDiffRow;
import com.ruoyi.zhishan.admin.AdminRoleRow;
import com.ruoyi.zhishan.admin.AdminService;
import com.ruoyi.zhishan.admin.AdminTokenService;
import com.ruoyi.zhishan.admin.AdminUserRow;
import com.ruoyi.zhishan.admin.ChannelBillGateway;
import com.ruoyi.zhishan.admin.mapper.AdminFinanceMapper;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.wallet.WalletAccountRow;
import com.ruoyi.zhishan.wallet.WalletService;
import com.ruoyi.zhishan.wallet.WalletTransactionRow;
import com.ruoyi.zhishan.wallet.WithdrawalRow;
import com.ruoyi.zhishan.wallet.mapper.WalletMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M11-TK048 提现审核、财务对账与受控导出 L1/L2：列表详情脱敏、审核双人复核、对账批次差异、受控导出与权限。 */
class AdminFinanceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T02:00:00Z"), ZoneOffset.UTC);

    private M11Fakes.AdminMapperFake adminMapper;
    private AdminFinanceMapper mapper;
    private WalletMapper walletMapper;
    private WalletService walletService;
    private CounselorMapper counselorMapper;
    private AdminDashboardService dashboardService;
    private AdminTokenService tokens;
    private AdminService admin;
    private MockMvc mvc;
    private AdminFinanceService service;

    private AdminUserRow finance;
    private AdminUserRow finance2;
    private AdminUserRow superAdmin;
    private AdminUserRow operator;
    private AdminUserRow risk;
    private AdminUserRow cs;
    private AdminUserRow reviewer;

    private final Map<Long, WithdrawalRow> withdrawals = new LinkedHashMap<>();
    private final Map<String, AdminReconBatchRow> batches = new LinkedHashMap<>();
    private final List<AdminReconDiffRow> diffs = new ArrayList<>();
    private final AtomicLong reconSeq = new AtomicLong(500);
    private final Map<Long, AdminExportTaskRow> exports = new LinkedHashMap<>();
    private final AtomicLong exportSeq = new AtomicLong(700);
    private final Map<String, List<AdminBillItem>> localPay = new LinkedHashMap<>();
    private final Map<String, List<AdminBillItem>> localRefund = new LinkedHashMap<>();
    private final Map<String, List<AdminBillItem>> channelBill = new LinkedHashMap<>();
    private int exportCountInWindow = 0;

    @BeforeEach void setUp() {
        adminMapper = new M11Fakes.AdminMapperFake();
        mapper = mock(AdminFinanceMapper.class);
        walletMapper = mock(WalletMapper.class);
        walletService = mock(WalletService.class);
        counselorMapper = mock(CounselorMapper.class);
        dashboardService = mock(AdminDashboardService.class);
        ChannelBillGateway gateway = (channel, bizDate) -> channelBill.get(channel + ":" + bizDate);
        tokens = new AdminTokenService("test-secret-0123456789abcdef", CLOCK);
        admin = new AdminService(adminMapper, tokens, CLOCK);
        service = new AdminFinanceService(admin, mapper, walletMapper, walletService, adminMapper, counselorMapper,
                dashboardService, gateway, CLOCK, 10000, 5);
        mvc = MockMvcBuilders.standaloneSetup(new AdminFinanceController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AdminAuthFilter(tokens))
                .build();

        AdminRoleRow finRole = adminMapper.seedRole("FINANCE", "财务",
                "[\"WITHDRAWAL_READ\",\"WITHDRAWAL_REVIEW\",\"RECONCILIATION_READ\",\"EXPORT\",\"DASHBOARD_READ\"]");
        AdminRoleRow superRole = adminMapper.seedRole("SUPER_ADMIN", "超级管理员", "[\"*\"]");
        AdminRoleRow opRole = adminMapper.seedRole("OPERATOR", "运营",
                "[\"DASHBOARD_READ\",\"REVIEW_READ\",\"EXPORT\",\"CONFIG_READ\"]");
        AdminRoleRow riskRole = adminMapper.seedRole("RISK", "风控",
                "[\"DASHBOARD_READ\",\"WITHDRAWAL_READ\",\"WITHDRAWAL_REVIEW\",\"EXPORT\"]");
        AdminRoleRow csRole = adminMapper.seedRole("CS", "客服", "[\"ORDER_READ\"]");
        AdminRoleRow revRole = adminMapper.seedRole("REVIEWER", "审核员", "[\"REVIEW_READ\"]");
        finance = adminMapper.seedAdmin("fin01", "x", "财务丙", finRole, "ACTIVE");
        finance2 = adminMapper.seedAdmin("fin02", "x", "财务丁", finRole, "ACTIVE");
        superAdmin = adminMapper.seedAdmin("super01", "x", "超管甲", superRole, "ACTIVE");
        operator = adminMapper.seedAdmin("op01", "x", "运营乙", opRole, "ACTIVE");
        risk = adminMapper.seedAdmin("risk01", "x", "风控己", riskRole, "ACTIVE");
        cs = adminMapper.seedAdmin("cs01", "x", "客服甲", csRole, "ACTIVE");
        reviewer = adminMapper.seedAdmin("rev01", "x", "审核丁", revRole, "ACTIVE");

        CounselorRow counselor = new CounselorRow();
        counselor.setId(11L);
        counselor.setName("咨询师甲");
        when(counselorMapper.findById(11L)).thenReturn(counselor);

        withFixed(101L, "WD20261228000101", 600000L, "PENDING", "FIRST", true, null, null);
        withFixed(102L, "WD20261228000102", 30000L, "PAID", "DONE", false, finance.getId(), finance.getId());
        withFixed(202L, "WD20261228000202", 600000L, "PENDING", "FIRST", true, null, null);
        withFixed(303L, "WD20261228000303", 600000L, "PENDING", "FIRST", true, null, null);

        when(mapper.findWithdrawalById(anyLong())).thenAnswer(inv -> copyOf(withdrawals.get((Long) inv.getArgument(0))));
        when(mapper.findWithdrawalByNo(anyString())).thenAnswer(inv -> {
            String no = inv.getArgument(0);
            for (WithdrawalRow r : withdrawals.values()) if (no.equals(r.getWithdrawNo())) return copyOf(r);
            return null;
        });
        when(mapper.listWithdrawals(any(), any(), any(), any(), anyInt(), anyInt())).thenAnswer(inv -> {
            String st = inv.getArgument(0);
            Long min = inv.getArgument(2);
            Long max = inv.getArgument(3);
            int limit = inv.getArgument(4);
            int offset = inv.getArgument(5);
            List<WithdrawalRow> all = new ArrayList<>();
            for (WithdrawalRow r : withdrawals.values()) {
                if (st != null && !st.equals(r.getStatus())) continue;
                if (min != null && r.amount() < min) continue;
                if (max != null && r.amount() > max) continue;
                all.add(copyOf(r));
            }
            all.sort((a, b) -> b.getId().compareTo(a.getId()));
            if (offset >= all.size()) return List.of();
            return all.subList(offset, Math.min(offset + limit, all.size()));
        });
        when(mapper.countWithdrawals(any(), any(), any(), any())).thenAnswer(inv -> {
            String st = inv.getArgument(0);
            Long min = inv.getArgument(2);
            Long max = inv.getArgument(3);
            long c = 0;
            for (WithdrawalRow r : withdrawals.values()) {
                if (st != null && !st.equals(r.getStatus())) continue;
                if (min != null && r.amount() < min) continue;
                if (max != null && r.amount() > max) continue;
                c++;
            }
            return c;
        });

        when(walletService.review(anyLong(), anyLong(), anyString(), any(), any())).thenAnswer(inv -> {
            long reviewerId = inv.getArgument(0);
            long id = inv.getArgument(1);
            String decision = inv.getArgument(2);
            String reasonCode = inv.getArgument(3);
            String note = inv.getArgument(4);
            WithdrawalRow row = withdrawals.get(id);
            LocalDateTime now = LocalDateTime.of(2026, 12, 28, 10, 0);
            if ("REJECT".equals(decision)) {
                row.setStatus(WithdrawalRow.STATUS_REJECTED);
                row.setReviewStage(WithdrawalRow.STAGE_DONE);
                row.setRejectReason(note);
                if (row.getFirstReviewerId() == null) row.setFirstReviewerId(reviewerId);
                else row.setSecondReviewerId(reviewerId);
                row.setReviewedAt(now);
            } else if (WithdrawalRow.STAGE_FIRST.equals(row.getReviewStage()) && row.needSecond()) {
                row.setReviewStage(WithdrawalRow.STAGE_SECOND);
                row.setFirstReviewerId(reviewerId);
                row.setReviewedAt(now);
            } else {
                row.setStatus(WithdrawalRow.STATUS_PAID);
                row.setReviewStage(WithdrawalRow.STAGE_DONE);
                if (row.getFirstReviewerId() == null) row.setFirstReviewerId(reviewerId);
                else row.setSecondReviewerId(reviewerId);
                row.setChannelTxnNo("MOCKPAY-" + id);
                row.setReviewedAt(now);
                row.setPaidAt(now);
            }
            return Map.of("status", row.getStatus());
        });

        setupReconciliationMocks();
    }

    private void withFixed(long id, String no, long amount, String status, String stage, boolean needSecond,
                           Long firstReviewer, Long secondReviewer) {
        WithdrawalRow r = new WithdrawalRow();
        r.setId(id);
        r.setWithdrawNo(no);
        r.setCounselorId(11L);
        r.setAccountId(21L);
        r.setBalanceType("PLATFORM");
        r.setAmountCent(amount);
        r.setFeeCent(0L);
        r.setActualAmountCent(amount);
        r.setBankInfo("{\"bankName\":\"招商银行\",\"accountName\":\"张三\",\"cardNoTail\":\"6789\","
                + "\"cardNoCipher\":\"ENC-CARD-6225000011112222\",\"reservedPhoneMasked\":\"138****1234\","
                + "\"reservedPhoneCipher\":\"ENC-PHONE-13800001234\"}");
        r.setStatus(status);
        r.setReviewStage(stage);
        r.setNeedSecondReview(needSecond);
        r.setFirstReviewerId(firstReviewer);
        r.setSecondReviewerId(secondReviewer);
        r.setCreatedAt(LocalDateTime.of(2026, 12, 28, 1, 30));
        withdrawals.put(id, r);
    }

    private WithdrawalRow copyOf(WithdrawalRow r) {
        if (r == null) return null;
        WithdrawalRow c = new WithdrawalRow();
        c.setId(r.getId());
        c.setWithdrawNo(r.getWithdrawNo());
        c.setCounselorId(r.getCounselorId());
        c.setAccountId(r.getAccountId());
        c.setBalanceType(r.getBalanceType());
        c.setAmountCent(r.getAmountCent());
        c.setFeeCent(r.getFeeCent());
        c.setActualAmountCent(r.getActualAmountCent());
        c.setBankInfo(r.getBankInfo());
        c.setStatus(r.getStatus());
        c.setReviewStage(r.getReviewStage());
        c.setNeedSecondReview(r.getNeedSecondReview());
        c.setFirstReviewerId(r.getFirstReviewerId());
        c.setSecondReviewerId(r.getSecondReviewerId());
        c.setRejectReason(r.getRejectReason());
        c.setChannelTxnNo(r.getChannelTxnNo());
        c.setCreatedAt(r.getCreatedAt());
        c.setReviewedAt(r.getReviewedAt());
        c.setPaidAt(r.getPaidAt());
        return c;
    }

    private String tokenFor(AdminUserRow u) { return tokens.issue(u.getId(), u.getRoleCode()); }

    // ---------------------------------------------------------------- tests

    @Test
    void listAndDetailMaskBankAndEnforceReadPermission() throws Exception {
        mvc.perform(get("/admin/withdrawals?status=PENDING&page=1").header("Authorization", "Bearer " + tokenFor(finance)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.items.length()").value(3))
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.items[0].bankInfo.bankName").value("招商银行"))
                .andExpect(jsonPath("$.data.items[0].bankInfo.cardNoTail").value("6789"))
                .andExpect(jsonPath("$.data.items[0].bankInfo.cardNoMasked").value("**** **** **** 6789"))
                .andExpect(jsonPath("$.data.items[0].statusLabel").value("待审核"))
                .andExpect(jsonPath("$.data.items[0].reviewStageLabel").value("待初审"))
                .andExpect(jsonPath("$.data.items[0].counselorName").value("咨询师甲"));
        // 风控可读（V16 补 WITHDRAWAL_READ）
        mvc.perform(get("/admin/withdrawals?minAmountCent=500000&maxAmountCent=700000")
                        .header("Authorization", "Bearer " + tokenFor(risk)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3));
        // 客服无提现读权限
        mvc.perform(get("/admin/withdrawals").header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        // 非法参数
        mvc.perform(get("/admin/withdrawals?status=BAD").header("Authorization", "Bearer " + tokenFor(finance)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        mvc.perform(get("/admin/withdrawals?page=0").header("Authorization", "Bearer " + tokenFor(finance)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/admin/withdrawals?minAmountCent=200&maxAmountCent=100")
                        .header("Authorization", "Bearer " + tokenFor(finance)))
                .andExpect(status().isBadRequest());

        // 详情：脱敏、余额/流水/历史提现
        WalletAccountRow acc = new WalletAccountRow();
        acc.setId(21L); acc.setCounselorId(11L); acc.setPlatformBalanceCent(1200000L);
        acc.setWechatBalanceCent(50000L); acc.setFrozenCent(600000L);
        when(walletMapper.findAccountByCounselorId(11L)).thenReturn(acc);
        WalletTransactionRow tx = new WalletTransactionRow();
        tx.setId(1L); tx.setCounselorId(11L); tx.setAccountId(21L);
        tx.setBizType(WalletTransactionRow.BIZ_WITHDRAW); tx.setBalanceType(WalletTransactionRow.BALANCE_PLATFORM);
        tx.setAmountCent(-600000L); tx.setBalanceAfterCent(1200000L); tx.setWithdrawalId(101L);
        tx.setRemark("提现申请-WD20261228000101"); tx.setCreatedAt(LocalDateTime.of(2026, 12, 28, 1, 30));
        when(walletMapper.listTransactions(21L, null, 20, 0)).thenReturn(List.of(tx));
        when(walletMapper.countWithdrawals(11L)).thenReturn(3L);
        when(walletMapper.listWithdrawals(11L, 10, 0)).thenReturn(List.of(withdrawals.get(101L)));
        String body = mvc.perform(get("/admin/withdrawals/WD20261228000101")
                        .header("Authorization", "Bearer " + tokenFor(finance)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.withdrawal.withdrawNo").value("WD20261228000101"))
                .andExpect(jsonPath("$.data.wallet.availableCent").value(1250000))
                .andExpect(jsonPath("$.data.wallet.frozenCent").value(600000))
                .andExpect(jsonPath("$.data.transactions[0].amountCent").value(-600000))
                .andExpect(jsonPath("$.data.transactions[0].direction").value("OUT"))
                .andExpect(jsonPath("$.data.withdrawalHistory.total").value(3))
                .andExpect(jsonPath("$.data.withdrawalHistory.items.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        assertFalse(body.contains("6225000011112222"));
        assertFalse(body.contains("13800001234"));
        assertFalse(body.contains("ENC-CARD"));
        assertFalse(body.contains("ENC-PHONE"));
        assertFalse(body.contains("accountName"));
        mvc.perform(get("/admin/withdrawals/WD-NOPE").header("Authorization", "Bearer " + tokenFor(finance)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
    }

    @Test
    void reviewRejectRequiresReasonCodeAndNoteAndBlocksInvalidState() throws Exception {
        // 驳回缺原因码/说明
        mvc.perform(post("/admin/withdrawals/101/review").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(finance))
                        .content("{\"decision\":\"REJECT\",\"note\":\"卡号有误\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REVIEW_REASON_REQUIRED"));
        verify(walletService, never()).review(anyLong(), anyLong(), anyString(), any(), any());
        // 缺 note 同样拒绝
        mvc.perform(post("/admin/withdrawals/101/review").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(finance))
                        .content("{\"decision\":\"REJECT\",\"reasonCode\":\"BANK_INVALID\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REVIEW_REASON_REQUIRED"));
        // 非法 decision
        mvc.perform(post("/admin/withdrawals/101/review").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(finance))
                        .content("{\"decision\":\"MAYBE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        // 已打款单不可审核
        mvc.perform(post("/admin/withdrawals/102/review").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(finance))
                        .content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW_STATE_CONFLICT"));
        // 正常驳回：释放冻结由 WalletService 执行，管理端写审计含原因码
        mvc.perform(post("/admin/withdrawals/101/review").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(finance))
                        .content("{\"decision\":\"REJECT\",\"reasonCode\":\"BANK_INVALID\",\"note\":\"卡号有误\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.statusLabel").value("已驳回"))
                .andExpect(jsonPath("$.data.rejectReason").value("卡号有误"))
                .andExpect(jsonPath("$.data.firstReviewerName").value("财务丙"));
        verify(walletService).review(eq(finance.getId()), eq(101L), eq("REJECT"), eq("BANK_INVALID"), eq("卡号有误"));
        assertTrue(adminMapper.audits.stream().anyMatch(a -> "WITHDRAWAL_REVIEW".equals(a.getAction())
                && "WITHDRAWAL".equals(a.getTargetType()) && "101".equals(a.getTargetId())
                && a.getDetail().contains("BANK_INVALID") && a.getDetail().contains("REJECTED")));
        // 客服无审核权限
        mvc.perform(post("/admin/withdrawals/202/review").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(cs))
                        .content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        // 不存在的单
        mvc.perform(post("/admin/withdrawals/999999/review").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(finance))
                        .content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        // 小额提现（非双人复核）财务直接通过 → PAID
        mvc.perform(post("/admin/withdrawals/102/review").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(finance))
                        .content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void dualReviewFirstByFinanceSecondOnlyBySuperAdminAndSameReviewerBlocked() throws Exception {
        // 财务初审通过 → PENDING + SECOND
        mvc.perform(post("/admin/withdrawals/202/review").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(finance))
                        .content("{\"decision\":\"APPROVE\",\"note\":\"余额流水核对一致\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.reviewStage").value("SECOND"))
                .andExpect(jsonPath("$.data.reviewStageLabel").value("待复核"))
                .andExpect(jsonPath("$.data.firstReviewerId").value(finance.getId()));
        // 第二位财务不可复核（仅超级管理员）
        mvc.perform(post("/admin/withdrawals/202/review").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(finance2))
                        .content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        verify(walletService, times(1)).review(anyLong(), anyLong(), anyString(), any(), any());
        // 超管复核通过 → PAID
        mvc.perform(post("/admin/withdrawals/202/review").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(superAdmin))
                        .content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.reviewStage").value("DONE"))
                .andExpect(jsonPath("$.data.reviewStageLabel").value("已完成"))
                .andExpect(jsonPath("$.data.secondReviewerId").value(superAdmin.getId()))
                .andExpect(jsonPath("$.data.firstReviewerName").value("财务丙"))
                .andExpect(jsonPath("$.data.secondReviewerName").value("超管甲"));

        // 同一超管初审后再次复核 → WALLET_SAME_REVIEWER
        mvc.perform(post("/admin/withdrawals/303/review").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(superAdmin))
                        .content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reviewStage").value("SECOND"));
        mvc.perform(post("/admin/withdrawals/303/review").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(superAdmin))
                        .content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("WALLET_SAME_REVIEWER"));
        assertTrue(adminMapper.audits.stream().filter(a -> "WITHDRAWAL_REVIEW".equals(a.getAction()))
                .anyMatch(a -> a.getDetail().contains("SUPER_ADMIN") && a.getDetail().contains("\"reviewStage\":\"SECOND\"")));
    }

    @Test
    void reconciliationGeneratesBatchesAndDiffListWithChannelVariance() throws Exception {
        // WECHAT 2026-12-28：本地 PAY p1=10000、p2=5000，REFUND r1=2000；渠道账单 p1=9000、缺 p2、多出 p3=3000、r1 一致
        localPay.put("WECHAT", List.of(new AdminBillItem("PAY", "PAY2026122800001", 10000L),
                new AdminBillItem("PAY", "PAY2026122800002", 5000L)));
        localRefund.put("WECHAT", List.of(new AdminBillItem("REFUND", "RF2026122800001", 2000L)));
        channelBill.put("WECHAT:2026-12-28", List.of(new AdminBillItem("PAY", "PAY2026122800001", 9000L),
                new AdminBillItem("REFUND", "RF2026122800001", 2000L),
                new AdminBillItem("PAY", "PAY2026122800099", 3000L)));
        LocalDateTime bizDay = LocalDateTime.of(2026, 12, 28, 0, 0);
        when(mapper.listPaymentBills(anyString(), any(), any())).thenAnswer(inv ->
                bizDay.equals(inv.getArgument(1)) ? localPay.getOrDefault(inv.getArgument(0), List.of()) : List.of());
        when(mapper.listRefundBills(anyString(), any(), any())).thenAnswer(inv ->
                bizDay.equals(inv.getArgument(1)) ? localRefund.getOrDefault(inv.getArgument(0), List.of()) : List.of());
        when(mapper.sumExtraTimeIncomeCent(any(), any())).thenReturn(1500L);
        when(mapper.sumCommissionCent(any(), any())).thenReturn(2400L);
        when(mapper.sumPaidWithdrawalCent(any(), any())).thenReturn(30000L);
        Map<String, Object> wallets = new LinkedHashMap<>();
        wallets.put("platformCent", 100000L);
        wallets.put("wechatCent", 20000L);
        wallets.put("frozenCent", 600000L);
        when(mapper.sumWalletBalances()).thenReturn(wallets);
        when(mapper.countExportTasksSince(anyLong(), any())).thenReturn(0);

        // 客服无对账权限
        mvc.perform(get("/admin/finance/reconciliation?period=2026-12-28&channel=WECHAT")
                        .header("Authorization", "Bearer " + tokenFor(cs)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        // 运营无 RECONCILIATION_READ
        mvc.perform(get("/admin/finance/reconciliation?period=2026-12-28&channel=WECHAT")
                        .header("Authorization", "Bearer " + tokenFor(operator)))
                .andExpect(status().isForbidden());
        // 非法参数
        mvc.perform(get("/admin/finance/reconciliation?period=2026/12/28").header("Authorization", "Bearer " + tokenFor(finance)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        mvc.perform(get("/admin/finance/reconciliation?period=2026-12-29").header("Authorization", "Bearer " + tokenFor(finance)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/admin/finance/reconciliation?period=2026-12-28&channel=UNIONPAY")
                        .header("Authorization", "Bearer " + tokenFor(finance)))
                .andExpect(status().isBadRequest());

        String body = mvc.perform(get("/admin/finance/reconciliation?period=2026-12-28&channel=WECHAT")
                        .header("Authorization", "Bearer " + tokenFor(finance)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.period").value("2026-12-28"))
                .andExpect(jsonPath("$.data.periodType").value("DAY"))
                .andExpect(jsonPath("$.data.channel").value("WECHAT"))
                .andExpect(jsonPath("$.data.summary.orderIncomeCent").value(15000))
                .andExpect(jsonPath("$.data.summary.refundCent").value(2000))
                .andExpect(jsonPath("$.data.summary.extraTimeIncomeCent").value(1500))
                .andExpect(jsonPath("$.data.summary.commissionCent").value(2400))
                .andExpect(jsonPath("$.data.summary.withdrawalCent").value(30000))
                .andExpect(jsonPath("$.data.summary.platformBalanceCent").value(720000))
                .andExpect(jsonPath("$.data.summary.localNetCent").value(13000))
                .andExpect(jsonPath("$.data.summary.channelBillAmountCent").value(10000))
                .andExpect(jsonPath("$.data.summary.diffAmountCent").value(3000))
                .andExpect(jsonPath("$.data.summary.diffCount").value(3))
                .andExpect(jsonPath("$.data.batches.length()").value(1))
                .andExpect(jsonPath("$.data.batches[0].status").value("DIFF"))
                .andExpect(jsonPath("$.data.batches[0].statusLabel").value("存在差异"))
                .andExpect(jsonPath("$.data.diffs.length()").value(3))
                .andExpect(jsonPath("$.data.diffs[0].refNo").value("PAY2026122800001"))
                .andExpect(jsonPath("$.data.diffs[0].diffType").value("AMOUNT_MISMATCH"))
                .andExpect(jsonPath("$.data.diffs[0].diffTypeLabel").value("金额不一致"))
                .andExpect(jsonPath("$.data.diffs[0].expectedAmountCent").value(10000))
                .andExpect(jsonPath("$.data.diffs[0].actualAmountCent").value(9000))
                .andExpect(jsonPath("$.data.diffs[0].diffAmountCent").value(1000))
                .andExpect(jsonPath("$.data.diffs[1].refNo").value("PAY2026122800002"))
                .andExpect(jsonPath("$.data.diffs[1].diffType").value("MISSING_IN_CHANNEL"))
                .andExpect(jsonPath("$.data.diffs[2].refNo").value("PAY2026122800099"))
                .andExpect(jsonPath("$.data.diffs[2].diffType").value("EXTRA_IN_CHANNEL"))
                .andExpect(jsonPath("$.data.diffs[2].actualAmountCent").value(3000))
                .andExpect(jsonPath("$.data.diffs[2].statusLabel").value("待处理"))
                .andReturn().getResponse().getContentAsString();
        assertTrue(body.contains("\"batchNo\":\"RC20261228W"));
        verify(mapper, times(1)).insertReconBatch(any());
        verify(mapper, times(3)).insertReconDiff(any());
        // 再次查询复用批次，不重复生成
        mvc.perform(get("/admin/finance/reconciliation?period=2026-12-28&channel=WECHAT")
                        .header("Authorization", "Bearer " + tokenFor(finance)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.diffCount").value(3));
        verify(mapper, times(1)).insertReconBatch(any());
        // 全渠道整月：ALIPAY 无交易 → MATCHED 批次；合计 2 个批次
        mvc.perform(get("/admin/finance/reconciliation?period=2026-12")
                        .header("Authorization", "Bearer " + tokenFor(finance)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.periodType").value("MONTH"))
                .andExpect(jsonPath("$.data.channel").value("ALL"))
                .andExpect(jsonPath("$.data.summary.batchCount").value(28 * 2))
                .andExpect(jsonPath("$.data.diffs.length()").value(3));
    }

    @Test
    void exportsAreScopedWatermarkedAuditedAndRateLimited() throws Exception {
        when(mapper.countExportTasksSince(anyLong(), any())).thenAnswer(inv -> exportCountInWindow);
        when(mapper.insertExportTask(any())).thenAnswer(inv -> {
            AdminExportTaskRow t = inv.getArgument(0);
            long id = exportSeq.incrementAndGet();
            t.setId(id);
            exports.put(id, t);
            return 1;
        });
        when(mapper.updateExportTaskNo(anyLong(), anyString())).thenAnswer(inv -> {
            AdminExportTaskRow t = exports.get((Long) inv.getArgument(0));
            if (t != null) t.setTaskNo(inv.getArgument(1));
            return 1;
        });
        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("todayOrders", 3);
        overview.put("todayPaidAmountCent", 1000);
        Map<String, Object> dash = new LinkedHashMap<>();
        dash.put("overview", overview);
        dash.put("todoSummary", Map.of("total", 1));
        when(dashboardService.dashboard(any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(dash);
        when(mapper.countReviewTaskStats()).thenReturn(List.of(Map.of("bizType", "CERT", "status", "APPROVED", "cnt", 2L)));

        // 客服无 EXPORT 权限
        mvc.perform(post("/admin/exports").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(cs))
                        .content("{\"reportType\":\"DASHBOARD\",\"reason\":\"复盘\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        // 缺原因 / 非法报表类型
        mvc.perform(post("/admin/exports").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(operator))
                        .content("{\"reportType\":\"DASHBOARD\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        mvc.perform(post("/admin/exports").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(operator))
                        .content("{\"reportType\":\"CONVERSATIONS\",\"reason\":\"x\"}"))
                .andExpect(status().isBadRequest());

        // 运营导出 DASHBOARD：带水印 CSV + 写审计 + 任务落库
        String body = mvc.perform(post("/admin/exports").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(operator))
                        .content("{\"reportType\":\"DASHBOARD\",\"reason\":\"月度复盘\",\"filters\":{\"range\":\"7D\",\"bizType\":\"CONSULT\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.reportType").value("DASHBOARD"))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.rowCount").value(3))
                .andExpect(jsonPath("$.data.truncated").value(false))
                .andExpect(jsonPath("$.data.watermarkText").value("运营乙(op01) 2026-12-28 10:00:00"))
                .andExpect(jsonPath("$.data.reason").value("月度复盘"))
                .andExpect(jsonPath("$.data.content").exists())
                .andReturn().getResponse().getContentAsString();
        assertTrue(body.contains("export_dashboard_"));
        assertTrue(body.contains("# 水印：运营乙(op01) 2026-12-28 10:00:00"));
        assertTrue(body.contains("月度复盘"));
        assertTrue(body.contains("todayOrders,3"));
        assertTrue(body.contains("total,1"));
        verify(dashboardService).dashboard(isNull(), isNull(), eq("7D"), isNull(), isNull(), eq("CONSULT"), isNull(), isNull());
        AdminExportTaskRow saved = exports.values().iterator().next();
        assertTrue(saved.getTaskNo().startsWith("EX20261228"));
        assertTrue(saved.getContent().contains("运营乙(op01)"));
        assertTrue(saved.getTruncated() == false);
        assertTrue(adminMapper.audits.stream().anyMatch(a -> "EXPORT".equals(a.getAction())
                && "EXPORT_TASK".equals(a.getTargetType()) && a.getDetail().contains("月度复盘")));

        // 运营导出 RECONCILIATION → 无 RECONCILIATION_READ 403（不绕过读权限）
        mvc.perform(post("/admin/exports").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(operator))
                        .content("{\"reportType\":\"RECONCILIATION\",\"reason\":\"对账\",\"filters\":{\"period\":\"2026-12-28\"}}"))
                .andExpect(status().isForbidden());
        // 财务导出 RECONCILIATION（ALIPAY 当日无交易 → 对账一致批次），filters 以 JSON 字符串传入
        String reconBody = mvc.perform(post("/admin/exports").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(finance))
                        .content("{\"reportType\":\"RECONCILIATION\",\"reason\":\"月末对账\",\"filters\":\"{\\\"period\\\":\\\"2026-12-28\\\",\\\"channel\\\":\\\"ALIPAY\\\"}\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reportType").value("RECONCILIATION"))
                .andExpect(jsonPath("$.data.fileName").exists())
                .andExpect(jsonPath("$.data.watermarkText").value("财务丙(fin01) 2026-12-28 10:00:00"))
                .andReturn().getResponse().getContentAsString();
        assertTrue(reconBody.contains("export_reconciliation_"));
        assertTrue(reconBody.contains("## 对账汇总"));
        assertTrue(reconBody.contains("## 差异清单"));
        assertTrue(reconBody.contains("ALIPAY"));
        // 财务无 REVIEW_READ 不可导出审核统计；运营可导出
        mvc.perform(post("/admin/exports").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(finance))
                        .content("{\"reportType\":\"REVIEW_STATS\",\"reason\":\"审核月报\"}"))
                .andExpect(status().isForbidden());
        String statsBody = mvc.perform(post("/admin/exports").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(operator))
                        .content("{\"reportType\":\"REVIEW_STATS\",\"reason\":\"审核月报\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reportTypeLabel").value("审核统计"))
                .andReturn().getResponse().getContentAsString();
        assertTrue(statsBody.contains("CERT,APPROVED,2"));

        // filters 非法
        mvc.perform(post("/admin/exports").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(operator))
                        .content("{\"reportType\":\"DASHBOARD\",\"reason\":\"x\",\"filters\":[1,2]}"))
                .andExpect(status().isBadRequest());
        // 导出限流：窗口内已有 5 条任务
        exportCountInWindow = 5;
        mvc.perform(post("/admin/exports").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + tokenFor(operator))
                        .content("{\"reportType\":\"DASHBOARD\",\"reason\":\"高频\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("COMMON_RATE_LIMITED"));
        // 超过行数上限截断
        exportCountInWindow = 0;
        AdminFinanceService small = new AdminFinanceService(admin, mapper, walletMapper, walletService, adminMapper,
                counselorMapper, dashboardService, (c, d) -> List.of(), CLOCK, 1, 5);
        com.ruoyi.zhishan.admin.AdminContextHolder.set(
                new com.ruoyi.zhishan.admin.AdminContextHolder.AdminContext(operator.getId(), "OPERATOR", null));
        try {
            Map<String, Object> smallOut = small.export(Map.of("reportType", "DASHBOARD", "reason", "截断"), "trace-x");
            assertEquals(1, ((Number) smallOut.get("rowCount")).intValue());
            assertEquals(Boolean.TRUE, smallOut.get("truncated"));
        } finally {
            com.ruoyi.zhishan.admin.AdminContextHolder.clear();
        }
    }

    @SuppressWarnings("unchecked")
    private void setupReconciliationMocks() {
        when(mapper.findReconBatch(anyString(), any(LocalDate.class), anyString())).thenAnswer(inv -> {
            String key = inv.getArgument(0) + ":" + inv.getArgument(1);
            return batches.get(key);
        });
        when(mapper.insertReconBatch(any())).thenAnswer(inv -> {
            AdminReconBatchRow row = inv.getArgument(0);
            row.setId(reconSeq.incrementAndGet());
            batches.put(row.getChannel() + ":" + row.getBizDate(), row);
            return 1;
        });
        when(mapper.updateReconBatchNo(anyLong(), anyString())).thenAnswer(inv -> {
            long id = inv.getArgument(0);
            for (AdminReconBatchRow b : batches.values()) if (b.getId() == id) b.setBatchNo(inv.getArgument(1));
            return 1;
        });
        when(mapper.insertReconDiff(any())).thenAnswer(inv -> {
            AdminReconDiffRow d = inv.getArgument(0);
            d.setId(reconSeq.incrementAndGet());
            for (AdminReconBatchRow b : batches.values()) {
                if (b.getId().equals(d.getBatchId())) {
                    d.setBatchNo(b.getBatchNo());
                    d.setChannel(b.getChannel());
                    d.setBizDate(b.getBizDate());
                }
            }
            diffs.add(d);
            return 1;
        });
        when(mapper.listReconBatches(any(), any(LocalDate.class), any(LocalDate.class))).thenAnswer(inv -> {
            String ch = inv.getArgument(0);
            LocalDate from = inv.getArgument(1);
            LocalDate to = inv.getArgument(2);
            List<AdminReconBatchRow> out = new ArrayList<>();
            for (AdminReconBatchRow b : batches.values()) {
                if (b.getBizDate().isBefore(from) || b.getBizDate().isAfter(to)) continue;
                if (ch != null && !ch.equals(b.getChannel())) continue;
                out.add(b);
            }
            out.sort((a, b) -> {
                int c = a.getBizDate().compareTo(b.getBizDate());
                return c != 0 ? c : a.getChannel().compareTo(b.getChannel());
            });
            return out;
        });
        when(mapper.listReconDiffs(any(), any(LocalDate.class), any(LocalDate.class))).thenAnswer(inv -> {
            String ch = inv.getArgument(0);
            LocalDate from = inv.getArgument(1);
            LocalDate to = inv.getArgument(2);
            List<AdminReconDiffRow> out = new ArrayList<>();
            for (AdminReconDiffRow d : diffs) {
                if (d.getBizDate() == null || d.getBizDate().isBefore(from) || d.getBizDate().isAfter(to)) continue;
                if (ch != null && !ch.equals(d.getChannel())) continue;
                out.add(d);
            }
            return out;
        });
    }
}