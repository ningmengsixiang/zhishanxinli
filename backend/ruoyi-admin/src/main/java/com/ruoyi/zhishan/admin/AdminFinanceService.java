package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.admin.mapper.AdminFinanceMapper;
import com.ruoyi.zhishan.admin.mapper.AdminMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.error.ErrorCode;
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
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.transaction.annotation.Transactional;

/**
 * M11-TK048 提现审核、财务对账与受控导出（API-ADMIN-24~27）。
 * - 提现列表/详情（WITHDRAWAL_READ）：状态/时间范围/金额区间/分页；银行卡仅开户行 + 卡号后 4 位；
 *   详情聚合钱包余额、收支流水、历史提现；仅财务/风控/超管（V16 为 RISK 补 WITHDRAWAL_READ）。
 * - 提现审核（WITHDRAWAL_REVIEW）：委托 {@link WalletService#review} 执行状态机/冻结核销/释放/打款（Mock 适配层）；
 *   驳回必填原因码 + 说明；达双人复核阈值（need_second_review，创建时固化）初审通过转 SECOND，
 *   复核仅 SUPER_ADMIN（财务负责人岗位未独立建模）且发起人不可复核（WALLET_SAME_REVIEWER）；
 *   每次动作写 WITHDRAWAL_REVIEW 审计（含原因码/说明/前后状态/复核人/角色）。
 * - 财务对账（RECONCILIATION_READ）：按日（YYYY-MM-DD）/月（YYYY-MM）与渠道汇总订单实收、加时收入、退款、佣金、
 *   提现与平台（钱包）余额；按日懒生成 reconciliation_batch（渠道 + 业务日唯一）并匹配 mismatch/missing/extra 差异入
 *   reconciliation_diff；渠道账单默认 {@link MockChannelBillGateway}（本地账占位）。
 * - 受控导出（EXPORT + 对应报表读权限）：DASHBOARD / RECONCILIATION / REVIEW_STATS；必填原因、管理员限流、
 *   带操作人 + 时间 + 原因水印的 CSV 落 export_task 并写 EXPORT 审计；不导出会话原文。
 */
public class AdminFinanceService {
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static final int PAGE_SIZE = 20;
    public static final List<String> WITHDRAWAL_STATUSES = List.of("PENDING", "PAID", "REJECTED", "FAILED");
    public static final List<String> TIME_RANGES = List.of("TODAY", "7D", "30D", "ALL");
    public static final List<String> CHANNELS = List.of("WECHAT", "ALIPAY");
    public static final List<String> REPORT_TYPES = List.of(
            AdminExportTaskRow.REPORT_DASHBOARD, AdminExportTaskRow.REPORT_RECONCILIATION, AdminExportTaskRow.REPORT_REVIEW_STATS);
    public static final String ROLE_SUPER_ADMIN = "SUPER_ADMIN";

    private final AdminService admin;
    private final AdminFinanceMapper mapper;
    private final WalletMapper walletMapper;
    private final WalletService walletService;
    private final AdminMapper adminMapper;
    private final CounselorMapper counselorMapper;
    private final AdminDashboardService dashboardService;
    private final ChannelBillGateway channelBillGateway;
    private final Clock clock;
    private final int maxExportRows;
    private final int exportRatePerMinute;

    public AdminFinanceService(AdminService admin, AdminFinanceMapper mapper, WalletMapper walletMapper,
                               WalletService walletService, AdminMapper adminMapper, CounselorMapper counselorMapper,
                               AdminDashboardService dashboardService, ChannelBillGateway channelBillGateway, Clock clock,
                               int maxExportRows, int exportRatePerMinute) {
        this.admin = admin;
        this.mapper = mapper;
        this.walletMapper = walletMapper;
        this.walletService = walletService;
        this.adminMapper = adminMapper;
        this.counselorMapper = counselorMapper;
        this.dashboardService = dashboardService;
        this.channelBillGateway = channelBillGateway;
        this.clock = clock;
        this.maxExportRows = Math.max(1, maxExportRows);
        this.exportRatePerMinute = Math.max(1, exportRatePerMinute);
    }

    // ============================================================ API-ADMIN-24 提现列表 / 详情

    public Map<String, Object> listWithdrawals(String statusRaw, String timeRangeRaw, String pageRaw,
                                               String minAmountRaw, String maxAmountRaw) {
        admin.requirePermission("WITHDRAWAL_READ");
        String status = up(statusRaw);
        if (status != null && !WITHDRAWAL_STATUSES.contains(status)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "status 不合法");
        }
        String timeRange = up(timeRangeRaw);
        if (timeRange == null) timeRange = "ALL";
        if (!TIME_RANGES.contains(timeRange)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "timeRange 不合法");
        }
        int page = parsePage(pageRaw);
        Long minAmount = parseOptionalAmount(minAmountRaw, "minAmountCent");
        Long maxAmount = parseOptionalAmount(maxAmountRaw, "maxAmountCent");
        if (minAmount != null && maxAmount != null && minAmount > maxAmount) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "金额区间不合法");
        }
        LocalDateTime nowUtc = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        LocalDateTime nowSh = LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
        LocalDateTime since = switch (timeRange) {
            case "TODAY" -> toUtcLocal(nowSh.toLocalDate().atStartOfDay());
            case "7D" -> nowUtc.minusDays(7);
            case "30D" -> nowUtc.minusDays(30);
            default -> null;
        };
        long total = mapper.countWithdrawals(status, since, minAmount, maxAmount);
        int offset = (page - 1) * PAGE_SIZE;
        List<WithdrawalRow> rows = mapper.listWithdrawals(status, since, minAmount, maxAmount, PAGE_SIZE, offset);
        List<Map<String, Object>> items = new ArrayList<>();
        for (WithdrawalRow r : rows) items.add(withdrawalItemView(r));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("page", page);
        out.put("pageSize", PAGE_SIZE);
        out.put("hasMore", offset + rows.size() < total);
        return out;
    }

    public Map<String, Object> withdrawalDetail(String idRaw) {
        admin.requirePermission("WITHDRAWAL_READ");
        WithdrawalRow row = resolveWithdrawal(idRaw);
        Map<String, Object> withdrawal = withdrawalItemView(row);
        CounselorRow counselor = counselorMapper.findById(row.getCounselorId());
        Map<String, Object> counselorView = new LinkedHashMap<>();
        counselorView.put("counselorId", row.getCounselorId());
        counselorView.put("name", counselor == null ? null : counselor.getName());

        WalletAccountRow account = walletMapper.findAccountByCounselorId(row.getCounselorId());
        Map<String, Object> wallet = new LinkedHashMap<>();
        long platform = account == null ? 0L : account.platform();
        long wechat = account == null ? 0L : account.wechat();
        long frozen = account == null ? 0L : account.frozen();
        wallet.put("counselorId", row.getCounselorId());
        wallet.put("platformBalanceCent", platform);
        wallet.put("wechatBalanceCent", wechat);
        wallet.put("frozenCent", frozen);
        wallet.put("availableCent", platform + wechat);
        wallet.put("totalBalanceCent", platform + wechat + frozen);

        List<Map<String, Object>> transactions = new ArrayList<>();
        if (account != null) {
            for (WalletTransactionRow tx : walletMapper.listTransactions(account.getId(), null, 20, 0)) {
                transactions.add(transactionView(tx));
            }
        }
        List<Map<String, Object>> historyItems = new ArrayList<>();
        long historyTotal = walletMapper.countWithdrawals(row.getCounselorId());
        for (WithdrawalRow h : walletMapper.listWithdrawals(row.getCounselorId(), 10, 0)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("withdrawalId", h.getId());
            m.put("withdrawNo", h.getWithdrawNo());
            m.put("amountCent", h.getAmountCent());
            m.put("status", h.getStatus());
            m.put("statusLabel", withdrawalStatusLabel(h.getStatus()));
            m.put("createdAt", ts(h.getCreatedAt()));
            m.put("paidAt", ts(h.getPaidAt()));
            historyItems.add(m);
        }
        Map<String, Object> history = new LinkedHashMap<>();
        history.put("items", historyItems);
        history.put("total", historyTotal);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("withdrawal", withdrawal);
        out.put("counselor", counselorView);
        out.put("wallet", wallet);
        out.put("transactions", transactions);
        out.put("withdrawalHistory", history);
        return out;
    }

    // ============================================================ API-ADMIN-25 提现审核 / 复核

    @Transactional
    public Map<String, Object> reviewWithdrawal(String idRaw, Map<String, Object> rawBody, String traceId) {
        AdminContextHolder.AdminContext ctx = admin.requirePermission("WITHDRAWAL_REVIEW");
        Map<String, Object> body = rawBody == null ? Map.of() : rawBody;
        String decision = up(body.get("decision"));
        if (!"APPROVE".equals(decision) && !"REJECT".equals(decision)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "decision 不合法");
        }
        String reasonCode = trimToNull(str(body.get("reasonCode")));
        String note = trimToNull(str(body.get("note")));
        if (reasonCode != null && reasonCode.length() > 64) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "reasonCode 不能超过 64 字");
        }
        if (note != null && note.length() > 500) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "note 不能超过 500 字");
        }
        if ("REJECT".equals(decision) && (reasonCode == null || note == null)) {
            throw new ApiException(ErrorCode.REVIEW_REASON_REQUIRED, "请填写驳回原因码与说明");
        }
        WithdrawalRow row = resolveWithdrawal(idRaw);
        if (!WithdrawalRow.STATUS_PENDING.equals(row.getStatus())) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "提现单状态不允许该操作");
        }
        String stage = row.getReviewStage();
        if (!WithdrawalRow.STAGE_FIRST.equals(stage) && !WithdrawalRow.STAGE_SECOND.equals(stage)) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "提现单状态不允许该操作");
        }
        if (WithdrawalRow.STAGE_SECOND.equals(stage) && !ROLE_SUPER_ADMIN.equals(ctx.roleCode())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅超级管理员可复核大额提现");
        }
        if (WithdrawalRow.STAGE_SECOND.equals(stage) && row.getFirstReviewerId() != null
                && row.getFirstReviewerId() == ctx.adminId()) {
            throw new ApiException(ErrorCode.WALLET_SAME_REVIEWER);
        }

        Map<String, Object> result = walletService.review(ctx.adminId(), row.getId(), decision, reasonCode, note);
        WithdrawalRow updated = mapper.findWithdrawalById(row.getId());
        if (updated == null) updated = row;
        if (result != null) {
            if (updated.getStatus() == null && result.get("status") != null) updated.setStatus(str(result.get("status")));
            if (updated.getReviewStage() == null && result.get("reviewStage") != null) updated.setReviewStage(str(result.get("reviewStage")));
        }
        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("withdrawalId", row.getId());
        audit.put("withdrawNo", row.getWithdrawNo());
        audit.put("decision", decision);
        audit.put("reasonCode", reasonCode);
        audit.put("note", note);
        audit.put("amountCent", row.getAmountCent());
        audit.put("needSecondReview", row.needSecond());
        audit.put("prevStatus", WithdrawalRow.STATUS_PENDING);
        audit.put("prevStage", stage);
        audit.put("status", updated.getStatus());
        audit.put("reviewStage", updated.getReviewStage());
        audit.put("channelTxnNo", updated.getChannelTxnNo());
        audit.put("rejectReason", updated.getRejectReason());
        audit.put("reviewerId", ctx.adminId());
        audit.put("reviewerRole", ctx.roleCode());
        admin.recordAudit("WITHDRAWAL_REVIEW", "WITHDRAWAL", String.valueOf(row.getId()), JsonUtil.toJson(audit), traceId);
        return withdrawalItemView(updated);
    }

    // ============================================================ API-ADMIN-26 财务对账

    @Transactional
    public Map<String, Object> reconciliation(String periodRaw, String channelRaw) {
        admin.requirePermission("RECONCILIATION_READ");
        String channel = up(channelRaw);
        if (channel == null || channel.isEmpty()) channel = "ALL";
        if (!"ALL".equals(channel) && !CHANNELS.contains(channel)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "channel 不合法");
        }
        LocalDate today = LocalDateTime.ofInstant(clock.instant(), SHANGHAI).toLocalDate();
        String periodText = trimToNull(periodRaw);
        LocalDate from;
        LocalDate to;
        String periodType;
        String periodOut;
        if (periodText == null) {
            from = today;
            to = today;
            periodType = "DAY";
            periodOut = today.toString();
        } else if (periodText.matches("\\d{4}-\\d{2}-\\d{2}")) {
            LocalDate d;
            try {
                d = LocalDate.parse(periodText);
            } catch (DateTimeParseException e) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "period 不合法");
            }
            if (d.isAfter(today)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "period 不能晚于当前日期");
            from = d;
            to = d;
            periodType = "DAY";
            periodOut = d.toString();
        } else if (periodText.matches("\\d{4}-\\d{2}")) {
            YearMonth ym;
            try {
                ym = YearMonth.parse(periodText);
            } catch (DateTimeParseException e) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "period 不合法");
            }
            if (ym.atDay(1).isAfter(today)) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "period 不能晚于当前日期");
            }
            from = ym.atDay(1);
            to = ym.atEndOfMonth().isAfter(today) ? today : ym.atEndOfMonth();
            periodType = "MONTH";
            periodOut = ym.toString();
        } else {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "period 不合法");
        }

        List<String> channels = "ALL".equals(channel) ? CHANNELS : List.of(channel);
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            for (String ch : channels) {
                if (mapper.findReconBatch(ch, d, "DAY") == null) {
                    runDailyReconciliation(ch, d);
                }
            }
        }
        String channelFilter = "ALL".equals(channel) ? null : channel;
        List<AdminReconBatchRow> batches = mapper.listReconBatches(channelFilter, from, to);
        List<AdminReconDiffRow> diffs = mapper.listReconDiffs(channelFilter, from, to);

        LocalDateTime shFrom = from.atStartOfDay();
        LocalDateTime shTo = to.plusDays(1).atStartOfDay();
        LocalDateTime utcFrom = toUtcLocal(shFrom);
        LocalDateTime utcTo = toUtcLocal(shTo);
        long orderIncome = 0L;
        long refund = 0L;
        for (String ch : channels) {
            for (AdminBillItem p : mapper.listPaymentBills(ch, shFrom, shTo)) orderIncome += p.amount();
            for (AdminBillItem r : mapper.listRefundBills(ch, shFrom, shTo)) refund += r.amount();
        }
        long extraTimeIncome = mapper.sumExtraTimeIncomeCent(shFrom, shTo);
        long commission = mapper.sumCommissionCent(shFrom, shTo);
        long withdrawalPaid = mapper.sumPaidWithdrawalCent(utcFrom, utcTo);
        Map<String, Object> wallets = mapper.sumWalletBalances();
        long wPlatform = mapLong(wallets, "platformCent");
        long wWechat = mapLong(wallets, "wechatCent");
        long wFrozen = mapLong(wallets, "frozenCent");

        long localNet = 0L;
        long channelNet = 0L;
        int diffCount = 0;
        int totalCount = 0;
        List<Map<String, Object>> batchViews = new ArrayList<>();
        for (AdminReconBatchRow b : batches) {
            localNet += b.getLocalAmountCent() == null ? 0L : b.getLocalAmountCent();
            channelNet += b.getChannelAmountCent() == null ? 0L : b.getChannelAmountCent();
            diffCount += b.getDiffCount() == null ? 0 : b.getDiffCount();
            totalCount += b.getTotalCount() == null ? 0 : b.getTotalCount();
            batchViews.add(batchView(b));
        }
        List<Map<String, Object>> diffViews = new ArrayList<>();
        for (AdminReconDiffRow d : diffs) diffViews.add(diffView(d));

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("orderIncomeCent", orderIncome);
        summary.put("extraTimeIncomeCent", extraTimeIncome);
        summary.put("refundCent", refund);
        summary.put("commissionCent", commission);
        summary.put("withdrawalCent", withdrawalPaid);
        summary.put("platformBalanceCent", wPlatform + wWechat + wFrozen);
        summary.put("walletPlatformCent", wPlatform);
        summary.put("walletWechatCent", wWechat);
        summary.put("walletFrozenCent", wFrozen);
        summary.put("localNetCent", localNet);
        summary.put("channelBillAmountCent", channelNet);
        summary.put("diffAmountCent", localNet - channelNet);
        summary.put("totalCount", totalCount);
        summary.put("batchCount", batches.size());
        summary.put("diffCount", diffCount);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("period", periodOut);
        out.put("periodType", periodType);
        out.put("fromDate", from.toString());
        out.put("toDate", to.toString());
        out.put("channel", channel);
        out.put("generatedAt", LocalDateTime.ofInstant(clock.instant(), SHANGHAI).toString());
        out.put("summary", summary);
        out.put("batches", batchViews);
        out.put("diffs", diffViews);
        return out;
    }

    /** 对账任务入口（每日 03:00 任务 / 查询懒生成共用）：按渠道 + 业务日生成一个对账批次及差异；已存在则直接返回。 */
    @Transactional
    public AdminReconBatchRow runDailyReconciliation(String channel, LocalDate bizDate) {
        if (channel == null || !CHANNELS.contains(channel) || bizDate == null) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "对账参数不合法");
        }
        AdminReconBatchRow existing = mapper.findReconBatch(channel, bizDate, "DAY");
        if (existing != null) return existing;
        LocalDateTime from = bizDate.atStartOfDay();
        LocalDateTime to = bizDate.plusDays(1).atStartOfDay();
        List<AdminBillItem> local = new ArrayList<>();
        local.addAll(nullSafe(mapper.listPaymentBills(channel, from, to)));
        local.addAll(nullSafe(mapper.listRefundBills(channel, from, to)));
        List<AdminBillItem> bill = channelBillGateway.fetch(channel, bizDate);
        if (bill == null) bill = List.of();

        Map<String, AdminBillItem> localMap = new LinkedHashMap<>();
        for (AdminBillItem it : local) localMap.put(it.key(), it);
        Map<String, AdminBillItem> billMap = new LinkedHashMap<>();
        for (AdminBillItem it : bill) billMap.put(it.key(), it);
        Set<String> keys = new LinkedHashSet<>(localMap.keySet());
        keys.addAll(billMap.keySet());

        List<AdminReconDiffRow> diffs = new ArrayList<>();
        for (String key : keys) {
            AdminBillItem l = localMap.get(key);
            AdminBillItem b = billMap.get(key);
            String diffType = null;
            long expected = 0L;
            long actual = 0L;
            if (l != null && b == null) {
                diffType = AdminReconDiffRow.TYPE_MISSING;
                expected = l.amount();
            } else if (l == null) {
                diffType = AdminReconDiffRow.TYPE_EXTRA;
                actual = b.amount();
            } else if (l.amount() != b.amount()) {
                diffType = AdminReconDiffRow.TYPE_MISMATCH;
                expected = l.amount();
                actual = b.amount();
            }
            if (diffType == null) continue;
            AdminReconDiffRow d = new AdminReconDiffRow();
            AdminBillItem src = l != null ? l : b;
            d.setRefType(truncate(src.getRefType(), 16));
            d.setRefNo(truncate(src.getRefNo(), 64));
            d.setExpectedAmountCent(expected);
            d.setActualAmountCent(actual);
            d.setDiffType(diffType);
            d.setStatus(AdminReconDiffRow.STATUS_OPEN);
            diffs.add(d);
        }

        long localPay = sumType(local, AdminBillItem.TYPE_PAY);
        long localRefund = sumType(local, AdminBillItem.TYPE_REFUND);
        long channelPay = sumType(bill, AdminBillItem.TYPE_PAY);
        long channelRefund = sumType(bill, AdminBillItem.TYPE_REFUND);
        LocalDateTime nowSh = LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
        AdminReconBatchRow batch = new AdminReconBatchRow();
        batch.setChannel(channel);
        batch.setBizDate(bizDate);
        batch.setPeriodType("DAY");
        batch.setTotalCount(local.size());
        batch.setTotalAmountCent(localPay - localRefund);
        batch.setLocalAmountCent(localPay - localRefund);
        batch.setChannelAmountCent(channelPay - channelRefund);
        batch.setDiffCount(diffs.size());
        batch.setStatus(diffs.isEmpty() ? AdminReconBatchRow.STATUS_MATCHED : AdminReconBatchRow.STATUS_DIFF);
        batch.setCreatedAt(nowSh);
        mapper.insertReconBatch(batch);
        String batchNo = "RC" + bizDate.format(DAY_FMT) + channel.charAt(0) + String.format("%06d", batch.getId());
        mapper.updateReconBatchNo(batch.getId(), batchNo);
        batch.setBatchNo(batchNo);
        for (AdminReconDiffRow d : diffs) {
            d.setBatchId(batch.getId());
            d.setCreatedAt(nowSh);
            mapper.insertReconDiff(d);
        }
        return batch;
    }

    // ============================================================ API-ADMIN-27 受控导出

    @Transactional
    public Map<String, Object> export(Map<String, Object> rawBody, String traceId) {
        AdminContextHolder.AdminContext ctx = admin.requirePermission("EXPORT");
        Map<String, Object> body = rawBody == null ? Map.of() : rawBody;
        String reportType = up(body.get("reportType"));
        if (reportType == null || !REPORT_TYPES.contains(reportType)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "reportType 不合法");
        }
        String reason = trimToNull(str(body.get("reason")));
        if (reason == null) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写导出原因");
        }
        if (reason.length() > 500) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "reason 不能超过 500 字");
        }
        Map<String, Object> filters = parseFilters(body.get("filters"));
        String filtersJson = JsonUtil.toJson(filters);
        if (filtersJson.length() > 2000) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "filters 过长");
        }
        LocalDateTime nowSh = LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
        if (mapper.countExportTasksSince(ctx.adminId(), nowSh.minusMinutes(1)) >= exportRatePerMinute) {
            throw new ApiException(ErrorCode.COMMON_RATE_LIMITED, "导出过于频繁，请稍后再试");
        }
        AdminUserRow operator = adminMapper.findAdminById(ctx.adminId());
        String operatorName = operator == null ? "admin" : (operator.getDisplayName() == null
                ? operator.getLoginName() : operator.getDisplayName());
        String loginName = operator == null ? "admin" : operator.getLoginName();
        String watermark = operatorName + "(" + loginName + ") " + nowSh.format(TS_FMT);

        // 按报表校验对应读权限，防止通过导出绕过列表权限
        ReportData data;
        if (AdminExportTaskRow.REPORT_DASHBOARD.equals(reportType)) {
            admin.requirePermission("DASHBOARD_READ");
            String type = filters.get("type") == null ? null : String.valueOf(filters.get("type"));
            String urgency = filters.get("urgency") == null ? null : String.valueOf(filters.get("urgency"));
            // TK-050：看板导出与页面同源（同一 dashboard 服务、同一指标口径与权限裁剪），支持 range/from/to/bizType/serviceMode/channel
            String range = filters.get("range") == null ? null : String.valueOf(filters.get("range"));
            String from = filters.get("from") == null ? null : String.valueOf(filters.get("from"));
            String to = filters.get("to") == null ? null : String.valueOf(filters.get("to"));
            String bizType = filters.get("bizType") == null ? null : String.valueOf(filters.get("bizType"));
            String serviceMode = filters.get("serviceMode") == null ? null : String.valueOf(filters.get("serviceMode"));
            String channel = filters.get("channel") == null ? null : String.valueOf(filters.get("channel"));
            Map<String, Object> dash = dashboardService.dashboard(type, urgency, range, from, to, bizType, serviceMode, channel);
            data = dashboardReport(dash);
        } else if (AdminExportTaskRow.REPORT_RECONCILIATION.equals(reportType)) {
            admin.requirePermission("RECONCILIATION_READ");
            String period = filters.get("period") == null ? null : String.valueOf(filters.get("period"));
            String channel = filters.get("channel") == null ? null : String.valueOf(filters.get("channel"));
            Map<String, Object> recon = reconciliation(period, channel);
            data = reconciliationReport(recon);
        } else {
            admin.requirePermission("REVIEW_READ");
            data = reviewStatsReport(mapper.countReviewTaskStats());
        }

        // 行数上限：仅数据行计数，超出截断并标记 truncated
        List<String[]> rows = data.rows;
        boolean truncated = rows.size() > maxExportRows;
        if (truncated) rows = rows.subList(0, maxExportRows);
        String content = renderCsv(watermark, reason, nowSh, data, rows);

        String fileName = "export_" + reportType.toLowerCase() + "_" + nowSh.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + ".csv";
        AdminExportTaskRow task = new AdminExportTaskRow();
        task.setReportType(reportType);
        task.setFilters(filtersJson);
        task.setReason(reason);
        task.setRequestedBy(ctx.adminId());
        task.setRequestedByName(operatorName + "(" + loginName + ")");
        task.setStatus(AdminExportTaskRow.STATUS_COMPLETED);
        task.setFileName(fileName);
        task.setRowCount(rows.size());
        task.setTruncated(truncated);
        task.setWatermark(watermark);
        task.setContent(content);
        task.setCreatedAt(nowSh);
        task.setFinishedAt(nowSh);
        mapper.insertExportTask(task);
        String taskNo = "EX" + nowSh.format(DAY_FMT) + String.format("%06d", task.getId());
        mapper.updateExportTaskNo(task.getId(), taskNo);
        task.setTaskNo(taskNo);

        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("exportTaskId", task.getId());
        audit.put("taskNo", taskNo);
        audit.put("reportType", reportType);
        audit.put("filters", filters);
        audit.put("reason", reason);
        audit.put("fileName", fileName);
        audit.put("rowCount", rows.size());
        audit.put("truncated", truncated);
        audit.put("watermark", watermark);
        admin.recordAudit("EXPORT", "EXPORT_TASK", String.valueOf(task.getId()), JsonUtil.toJson(audit), traceId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("exportTaskId", task.getId());
        out.put("taskNo", taskNo);
        out.put("reportType", reportType);
        out.put("reportTypeLabel", reportTypeLabel(reportType));
        out.put("status", task.getStatus());
        out.put("fileName", fileName);
        out.put("rowCount", rows.size());
        out.put("truncated", truncated);
        out.put("watermarkText", watermark);
        out.put("reason", reason);
        out.put("filters", filters);
        out.put("createdAt", nowSh.toString());
        out.put("content", content);
        return out;
    }

    // ============================================================ 报表数据组装

    private static final class ReportData {
        final List<String[]> rows = new ArrayList<>();
        /** 每个 section：第一项为 "## 标题"，第二项为列头（可为 null），其后为数据行。 */
        final List<Section> sections = new ArrayList<>();
    }

    private static final class Section {
        final String title;
        final String[] headers;
        final List<String[]> rows = new ArrayList<>();
        Section(String title, String... headers) { this.title = title; this.headers = headers; }
    }

    private String renderCsv(String watermark, String reason, LocalDateTime nowSh, ReportData data, List<String[]> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append("# 水印：").append(watermark).append('\n');
        sb.append("# 导出原因：").append(csvField(reason)).append('\n');
        sb.append("# 导出时间：").append(nowSh.format(TS_FMT)).append('\n');
        int remaining = rows.size();
        for (Section sec : data.sections) {
            sb.append('\n').append("## ").append(sec.title).append('\n');
            if (sec.headers != null && sec.headers.length > 0) {
                sb.append(csvLine(sec.headers)).append('\n');
            }
            for (String[] r : sec.rows) {
                if (remaining <= 0) break;
                sb.append(csvLine(r)).append('\n');
                remaining--;
            }
        }
        sb.append('\n').append("# 水印：").append(watermark).append(" 原因：").append(csvField(reason)).append('\n');
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private ReportData dashboardReport(Map<String, Object> dash) {
        ReportData data = new ReportData();
        Section overview = new Section("经营概览", "指标", "值");
        Object ov = dash.get("overview");
        if (ov instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                overview.rows.add(new String[]{String.valueOf(e.getKey()), String.valueOf(e.getValue())});
            }
        }
        Section todos = new Section("待办汇总", "业务类型", "数量");
        Object ts = dash.get("todoSummary");
        if (ts instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                todos.rows.add(new String[]{String.valueOf(e.getKey()), String.valueOf(e.getValue())});
            }
        }
        data.sections.add(overview);
        Object metrics = dash.get("metrics");
        if (metrics instanceof Map<?, ?> mm) {
            Section ms = new Section("经营指标", "指标", "值");
            for (Map.Entry<?, ?> e : mm.entrySet()) {
                ms.rows.add(new String[]{String.valueOf(e.getKey()), String.valueOf(e.getValue())});
            }
            data.sections.add(ms);
        }
        Object filters = dash.get("filters");
        if (filters instanceof Map<?, ?> fm) {
            Section fs = new Section("筛选范围", "项", "值");
            for (Map.Entry<?, ?> e : fm.entrySet()) fs.rows.add(new String[]{String.valueOf(e.getKey()), String.valueOf(e.getValue())});
            data.sections.add(fs);
        }
        data.sections.add(todos);
        Object boards = dash.get("boards");
        if (boards instanceof Map<?, ?> bm) {
            if (bm.get("orders") instanceof Map<?, ?> ob) appendOrdersBoard(data, ob);
            if (bm.get("counselors") instanceof Map<?, ?> cb) appendCounselorBoard(data, cb);
            if (bm.get("listening") instanceof Map<?, ?> lb) appendListeningBoard(data, lb);
            if (bm.get("evaluationsComplaints") instanceof Map<?, ?> eb) appendEvalComplaintBoard(data, eb);
            if (bm.get("finance") instanceof Map<?, ?> fb) appendFinanceBoard(data, fb);
        }
        for (Section s : data.sections) data.rows.addAll(s.rows);
        return data;
    }

    private void appendOrdersBoard(ReportData data, Map<?, ?> ob) {
        Section s = new Section("订单看板", "维度", "取值", "数量", "金额(分)");
        appendDim(s, "业务类型", ob.get("byType"));
        appendDim(s, "状态", ob.get("byStatus"));
        appendDim(s, "服务方式", ob.get("byServiceMode"));
        data.sections.add(s);
    }

    private void appendDim(Section s, String dimName, Object raw) {
        if (!(raw instanceof List<?> list)) return;
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> m)) continue;
            s.rows.add(new String[]{dimName, String.valueOf(m.get("label")), String.valueOf(m.get("count")), String.valueOf(m.get("amountCent"))});
        }
    }

    private void appendCounselorBoard(ReportData data, Map<?, ?> cb) {
        Section s = new Section("咨询师看板", "指标", "值");
        row(s, "总咨询师数", cb.get("totalCounselors")); row(s, "周期认证申请", cb.get("certApps"));
        row(s, "认证通过", cb.get("certApproved")); row(s, "认证驳回", cb.get("certRejected"));
        row(s, "认证待审", cb.get("certPending")); row(s, "认证通过率", cb.get("certApprovalRate"));
        row(s, "平均评分", cb.get("avgRating")); row(s, "平均接单响应(秒)", cb.get("avgResponseSeconds"));
        if (cb.get("topCounselors") instanceof List<?> tops) for (Object o : tops) {
            if (o instanceof Map<?, ?> m) {
                s.rows.add(new String[]{"TOP", String.valueOf(m.get("counselorId")), String.valueOf(m.get("counselorName")),
                        String.valueOf(m.get("orderCount")), String.valueOf(m.get("paidAmountCent")), String.valueOf(m.get("rating"))});
            }
        }
        data.sections.add(s);
    }

    private void appendListeningBoard(ReportData data, Map<?, ?> lb) {
        Section s = new Section("倾听看板", "指标", "值");
        row(s, "派单量", lb.get("totalDispatches")); row(s, "接单成功", lb.get("accepted"));
        row(s, "超时失败", lb.get("failedTimeout")); row(s, "已取消", lb.get("canceled"));
        row(s, "等待中", lb.get("waiting")); row(s, "接单成功率", lb.get("successRate"));
        row(s, "超时率", lb.get("timeoutRate")); row(s, "平均接单耗时(秒)", lb.get("avgAcceptSeconds"));
        data.sections.add(s);
    }

    private void appendEvalComplaintBoard(ReportData data, Map<?, ?> eb) {
        if (eb.get("evaluation") instanceof Map<?, ?> ev) {
            Section s = new Section("评价看板", "指标", "值");
            row(s, "评价数", ev.get("total")); row(s, "平均评分", ev.get("avgRating"));
            row(s, "好评数", ev.get("goodCount")); row(s, "好评率", ev.get("goodRate"));
            if (ev.get("distribution") instanceof List<?> dist) for (Object o : dist) {
                if (o instanceof Map<?, ?> m) row(s, m.get("rating") + "星", m.get("count"));
            }
            data.sections.add(s);
        }
        if (eb.get("complaint") instanceof Map<?, ?> cp) {
            Section s = new Section("投诉看板", "维度", "取值", "数量");
            s.rows.add(new String[]{"汇总", "投诉数", String.valueOf(cp.get("total"))});
            s.rows.add(new String[]{"汇总", "办结数", String.valueOf(cp.get("resolvedCount"))});
            s.rows.add(new String[]{"汇总", "处理中", String.valueOf(cp.get("openCount"))});
            s.rows.add(new String[]{"汇总", "办结率", String.valueOf(cp.get("closedRate"))});
            if (cp.get("byType") instanceof List<?> types) for (Object o : types) {
                if (o instanceof Map<?, ?> m) s.rows.add(new String[]{"类型", String.valueOf(m.get("label")), String.valueOf(m.get("count"))});
            }
            data.sections.add(s);
        }
    }

    private void appendFinanceBoard(ReportData data, Map<?, ?> fb) {
        Section s = new Section("财务看板", "指标", "值");
        row(s, "收入(分)", fb.get("incomeCent")); row(s, "佣金(分)", fb.get("commissionCent"));
        row(s, "退款(分)", fb.get("refundCent")); row(s, "提现(分)", fb.get("withdrawalCent"));
        row(s, "对账差异笔数", fb.get("reconDiffCount")); row(s, "对账差异金额(分)", fb.get("reconDiffAmountCent"));
        data.sections.add(s);
    }

    private static void row(Section s, String k, Object v) { s.rows.add(new String[]{k, v == null ? "" : String.valueOf(v)}); }

    @SuppressWarnings("unchecked")
    private ReportData reconciliationReport(Map<String, Object> recon) {
        ReportData data = new ReportData();
        Map<String, Object> summary = recon.get("summary") instanceof Map<?, ?> m
                ? (Map<String, Object>) m : Map.of();
        Section sum = new Section("对账汇总", "指标", "值");
        sum.rows.add(new String[]{"期间", String.valueOf(recon.get("period"))});
        sum.rows.add(new String[]{"渠道", String.valueOf(recon.get("channel"))});
        for (Map.Entry<String, Object> e : summary.entrySet()) {
            sum.rows.add(new String[]{e.getKey(), String.valueOf(e.getValue())});
        }
        Section diffs = new Section("差异清单",
                "差异ID", "渠道", "业务日", "类型", "单号", "本地金额(分)", "渠道金额(分)", "差异(分)", "差异类型", "状态");
        Object rawDiffs = recon.get("diffs");
        if (rawDiffs instanceof List<?> list) {
            for (Object o : list) {
                if (!(o instanceof Map<?, ?> d)) continue;
                diffs.rows.add(new String[]{
                        String.valueOf(d.get("diffId")), String.valueOf(d.get("channel")), String.valueOf(d.get("bizDate")),
                        String.valueOf(d.get("refType")), String.valueOf(d.get("refNo")),
                        String.valueOf(d.get("expectedAmountCent")), String.valueOf(d.get("actualAmountCent")),
                        String.valueOf(d.get("diffAmountCent")), String.valueOf(d.get("diffTypeLabel")),
                        String.valueOf(d.get("statusLabel"))});
            }
        }
        data.sections.add(sum);
        data.sections.add(diffs);
        for (Section s : data.sections) data.rows.addAll(s.rows);
        return data;
    }

    private ReportData reviewStatsReport(List<Map<String, Object>> stats) {
        ReportData data = new ReportData();
        Section s = new Section("审核统计", "业务类型", "状态", "数量");
        if (stats != null) {
            for (Map<String, Object> m : stats) {
                if (m == null) continue;
                Object biz = m.containsKey("bizType") ? m.get("bizType") : m.get("biz_type");
                Object st = m.containsKey("status") ? m.get("status") : m.get("STATUS");
                Object cnt = m.containsKey("cnt") ? m.get("cnt") : m.get("CNT");
                s.rows.add(new String[]{biz == null ? "" : String.valueOf(biz), st == null ? "" : String.valueOf(st),
                        cnt == null ? "0" : String.valueOf(cnt)});
            }
        }
        data.sections.add(s);
        data.rows.addAll(s.rows);
        return data;
    }

    // ============================================================ 视图与工具

    private WithdrawalRow resolveWithdrawal(String idRaw) {
        String raw = trimToNull(idRaw);
        if (raw == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "提现单不存在");
        WithdrawalRow row;
        if (raw.matches("\\d{1,18}")) {
            try {
                row = mapper.findWithdrawalById(Long.parseLong(raw));
            } catch (NumberFormatException e) {
                row = null;
            }
        } else {
            row = mapper.findWithdrawalByNo(raw);
        }
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "提现单不存在");
        return row;
    }

    private Map<String, Object> withdrawalItemView(WithdrawalRow r) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("withdrawalId", r.getId());
        out.put("withdrawNo", r.getWithdrawNo());
        out.put("counselorId", r.getCounselorId());
        CounselorRow c = counselorMapper.findById(r.getCounselorId());
        out.put("counselorName", c == null ? null : c.getName());
        out.put("amountCent", r.getAmountCent());
        out.put("feeCent", r.getFeeCent());
        out.put("actualAmountCent", r.getActualAmountCent());
        out.put("balanceType", r.getBalanceType());
        out.put("balanceTypeLabel", WalletTransactionRow.BALANCE_WECHAT.equals(r.getBalanceType()) ? "微信收付通余额" : "平台余额");
        out.put("bankInfo", maskedBank(r.getBankInfo()));
        out.put("status", r.getStatus());
        out.put("statusLabel", withdrawalStatusLabel(r.getStatus()));
        out.put("reviewStage", r.getReviewStage());
        out.put("reviewStageLabel", reviewStageLabel(r.getReviewStage(), r.getStatus()));
        out.put("needSecondReview", r.needSecond());
        out.put("firstReviewerId", r.getFirstReviewerId());
        out.put("firstReviewerName", adminDisplayName(r.getFirstReviewerId()));
        out.put("secondReviewerId", r.getSecondReviewerId());
        out.put("secondReviewerName", adminDisplayName(r.getSecondReviewerId()));
        out.put("rejectReason", r.getRejectReason());
        out.put("channelTxnNo", r.getChannelTxnNo());
        out.put("createdAt", ts(r.getCreatedAt()));
        out.put("reviewedAt", ts(r.getReviewedAt()));
        out.put("paidAt", ts(r.getPaidAt()));
        return out;
    }

    private Map<String, Object> maskedBank(String storedJson) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (storedJson == null || storedJson.isBlank()) return out;
        Map<String, Object> stored = JsonUtil.toMap(storedJson);
        Object bankName = stored.get("bankName");
        Object tail = stored.get("cardNoTail");
        out.put("bankName", bankName);
        out.put("cardNoTail", tail);
        out.put("cardNoMasked", tail == null ? null : "**** **** **** " + tail);
        return out;
    }

    private Map<String, Object> transactionView(WalletTransactionRow row) {
        long amount = row.getAmountCent() == null ? 0L : row.getAmountCent();
        String bizLabel;
        if (WalletTransactionRow.BIZ_SETTLEMENT_INCOME.equals(row.getBizType())) bizLabel = "咨询订单-分账收入";
        else if (WalletTransactionRow.BIZ_WITHDRAW.equals(row.getBizType())) bizLabel = "提现";
        else bizLabel = "提现退回";
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("transactionId", row.getId());
        out.put("bizType", row.getBizType());
        out.put("typeLabel", bizLabel);
        out.put("balanceType", row.getBalanceType());
        out.put("balanceTypeLabel", WalletTransactionRow.BALANCE_WECHAT.equals(row.getBalanceType()) ? "微信收付通余额" : "平台余额");
        out.put("amountCent", amount);
        out.put("direction", amount >= 0 ? "IN" : "OUT");
        out.put("balanceAfterCent", row.getBalanceAfterCent());
        out.put("orderId", row.getOrderId());
        out.put("withdrawalId", row.getWithdrawalId());
        out.put("remark", row.getRemark());
        out.put("createdAt", ts(row.getCreatedAt()));
        return out;
    }

    private Map<String, Object> batchView(AdminReconBatchRow b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("batchId", b.getId());
        m.put("batchNo", b.getBatchNo());
        m.put("channel", b.getChannel());
        m.put("bizDate", b.getBizDate() == null ? null : b.getBizDate().toString());
        m.put("totalCount", b.getTotalCount());
        m.put("localAmountCent", b.getLocalAmountCent());
        m.put("channelAmountCent", b.getChannelAmountCent());
        m.put("diffAmountCent", (b.getLocalAmountCent() == null ? 0L : b.getLocalAmountCent())
                - (b.getChannelAmountCent() == null ? 0L : b.getChannelAmountCent()));
        m.put("diffCount", b.getDiffCount());
        m.put("status", b.getStatus());
        m.put("statusLabel", AdminReconBatchRow.STATUS_DIFF.equals(b.getStatus()) ? "存在差异" : "对账一致");
        m.put("createdAt", ts(b.getCreatedAt()));
        return m;
    }

    private Map<String, Object> diffView(AdminReconDiffRow d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("diffId", d.getId());
        m.put("batchId", d.getBatchId());
        m.put("batchNo", d.getBatchNo());
        m.put("channel", d.getChannel());
        m.put("bizDate", d.getBizDate() == null ? null : d.getBizDate().toString());
        m.put("refType", d.getRefType());
        m.put("refNo", d.getRefNo());
        m.put("expectedAmountCent", d.getExpectedAmountCent());
        m.put("actualAmountCent", d.getActualAmountCent());
        m.put("diffAmountCent", d.diffAmountCent());
        m.put("diffType", d.getDiffType());
        m.put("diffTypeLabel", diffTypeLabel(d.getDiffType()));
        m.put("status", d.getStatus());
        m.put("statusLabel", AdminReconDiffRow.STATUS_OPEN.equals(d.getStatus()) ? "待处理" : "已处理");
        m.put("createdAt", ts(d.getCreatedAt()));
        return m;
    }

    private String adminDisplayName(Long adminId) {
        if (adminId == null) return null;
        AdminUserRow a = adminMapper.findAdminById(adminId);
        if (a == null) return null;
        return a.getDisplayName() == null ? a.getLoginName() : a.getDisplayName();
    }

    private static String withdrawalStatusLabel(String status) {
        if (WithdrawalRow.STATUS_PENDING.equals(status)) return "待审核";
        if (WithdrawalRow.STATUS_PAID.equals(status)) return "已打款";
        if (WithdrawalRow.STATUS_REJECTED.equals(status)) return "已驳回";
        if (WithdrawalRow.STATUS_FAILED.equals(status)) return "打款失败";
        return status;
    }

    private static String reviewStageLabel(String stage, String status) {
        if (!WithdrawalRow.STATUS_PENDING.equals(status)) return "已完成";
        if (WithdrawalRow.STAGE_SECOND.equals(stage)) return "待复核";
        return "待初审";
    }

    private static String diffTypeLabel(String type) {
        if (AdminReconDiffRow.TYPE_MISSING.equals(type)) return "渠道缺失";
        if (AdminReconDiffRow.TYPE_EXTRA.equals(type)) return "渠道多出";
        if (AdminReconDiffRow.TYPE_MISMATCH.equals(type)) return "金额不一致";
        return type;
    }

    private static String reportTypeLabel(String reportType) {
        if (AdminExportTaskRow.REPORT_DASHBOARD.equals(reportType)) return "经营看板";
        if (AdminExportTaskRow.REPORT_RECONCILIATION.equals(reportType)) return "财务对账";
        return "审核统计";
    }

    private Map<String, Object> parseFilters(Object raw) {
        if (raw == null) return new LinkedHashMap<>();
        if (raw instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : map.entrySet()) out.put(String.valueOf(e.getKey()), e.getValue());
            return out;
        }
        if (raw instanceof String s) {
            if (s.isBlank()) return new LinkedHashMap<>();
            String trimmed = s.trim();
            if (!trimmed.startsWith("{")) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "filters 不合法");
            Map<String, Object> parsed;
            try {
                parsed = JsonUtil.toMap(trimmed);
            } catch (RuntimeException e) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "filters 不合法");
            }
            if (parsed.isEmpty() && !trimmed.equals("{}")) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "filters 不合法");
            }
            return parsed;
        }
        throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "filters 不合法");
    }

    private static String csvField(String raw) {
        if (raw == null) return "";
        boolean needQuote = raw.contains(",") || raw.contains("\"") || raw.contains("\n") || raw.contains("\r");
        if (!needQuote) return raw;
        return "\"" + raw.replace("\"", "\"\"") + "\"";
    }

    private static String csvLine(String[] cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(csvField(cells[i]));
        }
        return sb.toString();
    }

    private static LocalDateTime toUtcLocal(LocalDateTime shanghaiLocal) {
        return LocalDateTime.ofInstant(shanghaiLocal.atZone(SHANGHAI).toInstant(), ZoneOffset.UTC);
    }

    private static List<AdminBillItem> nullSafe(List<AdminBillItem> list) {
        return list == null ? List.of() : list;
    }

    private static long sumType(List<AdminBillItem> items, String refType) {
        long sum = 0L;
        for (AdminBillItem it : items) {
            if (refType.equals(it.getRefType())) sum += it.amount();
        }
        return sum;
    }

    private static long mapLong(Map<String, Object> map, String key) {
        if (map == null) return 0L;
        Object v = map.get(key);
        if (v instanceof Number n) return n.longValue();
        return 0L;
    }

    private static String str(Object raw) {
        return raw == null ? null : String.valueOf(raw);
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String up(Object raw) {
        String t = trimToNull(str(raw));
        return t == null ? null : t.toUpperCase(java.util.Locale.ROOT);
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static int parsePage(String raw) {
        String t = trimToNull(raw);
        if (t == null) return 1;
        try {
            int p = Integer.parseInt(t);
            if (p < 1) throw new NumberFormatException();
            return p;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "page 不合法");
        }
    }

    private static Long parseOptionalAmount(String raw, String field) {
        String t = trimToNull(raw);
        if (t == null) return null;
        try {
            long v = Long.parseLong(t);
            if (v < 0) throw new NumberFormatException();
            return v;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 不合法");
        }
    }

    private static String ts(LocalDateTime t) {
        return t == null ? null : t.toString();
    }
}