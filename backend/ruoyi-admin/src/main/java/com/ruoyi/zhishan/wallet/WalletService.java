package com.ruoyi.zhishan.wallet;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.wallet.mapper.WalletMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

/**
 * M7 钱包与结算服务（TK-036 / TK-037）。
 * 口径（DCF-011）：结算只处理 COMPLETED 且未退款、有实付的订单；按订单快照佣金比例（counselor 收入 = 实付 * (10000 - commissionRateBp) / 10000，向下取整）；
 * 微信支付渠道订单入微信收付通余额，其它渠道入平台余额；幂等键 settle:{orderId}:INCOME / withdraw:{withdrawNo}:freeze / withdraw:{withdrawNo}:release。
 * 提现：申请即冻结对应余额（PENDING + review_stage=FIRST）；金额 >= 50000 分需双人复核（初审后 SECOND，复核人不能与初审人相同，否则 403 WALLET_SAME_REVIEWER）；
 * 审核通过调用 PayoutGateway，成功核销冻结并置 PAID，失败释放冻结并置 FAILED；驳回释放冻结并写退回流水。
 */
public class WalletService {
    public static final int PAGE_SIZE = 10;

    private final WalletMapper walletMapper;
    private final OrderMapper orderMapper;
    private final CounselorMapper counselorMapper;
    private final PayoutGateway payoutGateway;
    private final PhoneCipher phoneCipher;
    private final ObjectMapper json;
    private final Clock clock;
    private final long minWithdrawCent;
    private final long secondReviewThresholdCent;

    public WalletService(WalletMapper walletMapper, OrderMapper orderMapper, CounselorMapper counselorMapper,
                         PayoutGateway payoutGateway, PhoneCipher phoneCipher, ObjectMapper json, Clock clock,
                         long minWithdrawCent, long secondReviewThresholdCent) {
        this.walletMapper = walletMapper;
        this.orderMapper = orderMapper;
        this.counselorMapper = counselorMapper;
        this.payoutGateway = payoutGateway;
        this.phoneCipher = phoneCipher;
        this.json = json;
        this.clock = clock;
        this.minWithdrawCent = minWithdrawCent;
        this.secondReviewThresholdCent = secondReviewThresholdCent;
    }

    // ==================== TK-036 结算与钱包总览 / 流水 ====================

    /** 结算任务入口：扫描已完成未结算订单并按佣金比例入账；返回本次入账笔数（幂等，可重复执行）。 */
    @Transactional
    public int scanSettlement() {
        List<Long> ids = orderMapper.findSettlementCandidateIds(200);
        int settled = 0;
        for (Long id : ids) {
            if (id != null && settleOrder(id)) settled++;
        }
        return settled;
    }

    /** 单笔订单结算（订单完成触发 / 任务重试共用）；已完成、未退款、有实付且未入账时返回 true。 */
    @Transactional
    public boolean settleOrder(long orderId) {
        OrderRow order = orderMapper.findById(orderId);
        if (order == null || !"COMPLETED".equals(order.getStatus())) return false;
        if (OrderRow.REFUND_REFUNDED.equals(order.getRefundStatus())) return false;
        if (order.paidAmountCent() <= 0) return false;
        String idempotencyKey = "settle:" + orderId + ":INCOME";
        if (walletMapper.findTransactionByIdempotencyKey(idempotencyKey) != null) return false;
        if (order.getCounselorId() == null) return false;

        long income = order.paidAmountCent() * (10000 - order.commissionRateBp()) / 10000;
        if (income <= 0) return false;

        LocalDateTime now = now();
        WalletAccountRow account = ensureAccount(order.getCounselorId(), now);
        String balanceType = "WECHAT".equalsIgnoreCase(order.getPayChannel())
                ? WalletTransactionRow.BALANCE_WECHAT : WalletTransactionRow.BALANCE_PLATFORM;
        if (WalletTransactionRow.BALANCE_WECHAT.equals(balanceType)) {
            walletMapper.addWechatBalance(account.getId(), income, now);
        } else {
            walletMapper.addPlatformBalance(account.getId(), income, now);
        }
        WalletAccountRow after = walletMapper.findAccountById(account.getId());
        long balanceAfter = WalletTransactionRow.BALANCE_WECHAT.equals(balanceType) ? after.wechat() : after.platform();

        WalletTransactionRow tx = new WalletTransactionRow();
        tx.setAccountId(account.getId());
        tx.setCounselorId(order.getCounselorId());
        tx.setBizType(WalletTransactionRow.BIZ_SETTLEMENT_INCOME);
        tx.setBalanceType(balanceType);
        tx.setAmountCent(income);
        tx.setBalanceAfterCent(balanceAfter);
        tx.setOrderId(orderId);
        tx.setRemark("LISTENING".equals(order.getType()) ? "倾听订单-分账收入" : "咨询订单-分账收入");
        tx.setIdempotencyKey(idempotencyKey);
        tx.setCreatedAt(now);
        walletMapper.insertTransaction(tx);
        orderMapper.updateCounselorIncome(orderId, income);
        return true;
    }

    /** API-WALLET-01：我的钱包总览（总余额 = 平台余额 + 微信收付通余额 + 冻结金额；可提现 = 两余额之和）。 */
    public Map<String, Object> overview(long userId) {
        CounselorRow counselor = requireCounselor(userId);
        WalletAccountRow account = walletMapper.findAccountByCounselorId(counselor.getId());
        long platform = account == null ? 0L : account.platform();
        long wechat = account == null ? 0L : account.wechat();
        long frozen = account == null ? 0L : account.frozen();
        long available = platform + wechat;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("counselorId", counselor.getId());
        out.put("totalBalanceCent", available + frozen);
        out.put("availableCent", available);
        out.put("platformBalanceCent", platform);
        out.put("wechatBalanceCent", wechat);
        out.put("platformWithdrawableCent", platform);
        out.put("wechatWithdrawableCent", wechat);
        out.put("frozenCent", frozen);
        out.put("withdrawingCent", frozen);
        out.put("minWithdrawCent", minWithdrawCent);
        out.put("secondReviewThresholdCent", secondReviewThresholdCent);
        return out;
    }

    /** API-WALLET-03：收支明细（cursor=t:<offset>；balanceType=PLATFORM/WECHAT，缺省全部）。 */
    public Map<String, Object> transactions(long userId, String cursor, String balanceType) {
        CounselorRow counselor = requireCounselor(userId);
        String filter = normalizeBalanceTypeFilter(balanceType);
        int offset = parseCursor(cursor, "t:");
        WalletAccountRow account = walletMapper.findAccountByCounselorId(counselor.getId());
        List<Map<String, Object>> items = new ArrayList<>();
        long total = 0;
        if (account != null) {
            List<WalletTransactionRow> rows = walletMapper.listTransactions(account.getId(), filter, PAGE_SIZE, offset);
            total = walletMapper.countTransactions(account.getId(), filter);
            for (WalletTransactionRow row : rows) items.add(transactionView(row));
        }
        return page(items, total, offset, "t:");
    }

    // ==================== TK-037 提现申请 / 记录 / 审核复核 ====================

    /** API-WALLET-02：提现申请（校验银行卡完整性 + 最低金额 + 每小时 3 次 + 余额充足，冻结余额并生成 PENDING 提现单）。 */
    @Transactional
    public Map<String, Object> createWithdrawal(long userId, Map<String, Object> body, String idempotencyKey) {
        CounselorRow counselor = requireCounselor(userId);
        Map<String, Object> req = body == null ? Map.of() : body;
        long amountCent = requirePositiveAmount(req.get("amountCent"));
        if (amountCent < minWithdrawCent) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "提现金额不能低于 " + minWithdrawCent + " 分");
        }
        Map<String, Object> bank = validateBankInfo(req.get("bankInfo"));
        String requestedBalance = optionalBalanceType(req.get("balanceType"));
        LocalDateTime now = now();

        String scopedKey = null;
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            scopedKey = "withdraw:" + counselor.getId() + ":" + idempotencyKey.trim();
            if (scopedKey.length() > 120) scopedKey = scopedKey.substring(0, 120);
            WithdrawalRow existed = walletMapper.findWithdrawalByIdempotencyKey(scopedKey);
            if (existed != null) return withdrawalView(existed);
        }

        if (walletMapper.countWithdrawalsSince(counselor.getId(), now.minusHours(1)) >= 3) {
            throw new ApiException(ErrorCode.COMMON_RATE_LIMITED, "提现申请过于频繁，每小时最多 3 次");
        }

        WalletAccountRow account = walletMapper.findAccountByCounselorId(counselor.getId());
        if (account == null) throw new ApiException(ErrorCode.WALLET_INSUFFICIENT);
        String balanceType = chooseBalance(account, requestedBalance, amountCent);

        int frozen = WalletTransactionRow.BALANCE_WECHAT.equals(balanceType)
                ? walletMapper.freezeWechat(account.getId(), amountCent, now)
                : walletMapper.freezePlatform(account.getId(), amountCent, now);
        if (frozen == 0) throw new ApiException(ErrorCode.WALLET_INSUFFICIENT);
        WalletAccountRow after = walletMapper.findAccountById(account.getId());
        long balanceAfter = WalletTransactionRow.BALANCE_WECHAT.equals(balanceType) ? after.wechat() : after.platform();

        WithdrawalRow row = new WithdrawalRow();
        row.setCounselorId(counselor.getId());
        row.setAccountId(account.getId());
        row.setBalanceType(balanceType);
        row.setAmountCent(amountCent);
        row.setFeeCent(0L);
        row.setActualAmountCent(amountCent);
        row.setBankInfo(encryptBankInfo(bank));
        row.setStatus(WithdrawalRow.STATUS_PENDING);
        row.setReviewStage(WithdrawalRow.STAGE_FIRST);
        row.setNeedSecondReview(amountCent >= secondReviewThresholdCent);
        row.setIdempotencyKey(scopedKey);
        row.setCreatedAt(now);
        walletMapper.insertWithdrawal(row);
        String withdrawNo = "WD" + now.format(DateTimeFormatter.ofPattern("yyyyMMdd")) + String.format("%06d", row.getId());
        walletMapper.updateWithdrawNo(row.getId(), withdrawNo);
        row.setWithdrawNo(withdrawNo);

        WalletTransactionRow tx = new WalletTransactionRow();
        tx.setAccountId(account.getId());
        tx.setCounselorId(counselor.getId());
        tx.setBizType(WalletTransactionRow.BIZ_WITHDRAW);
        tx.setBalanceType(balanceType);
        tx.setAmountCent(-amountCent);
        tx.setBalanceAfterCent(balanceAfter);
        tx.setWithdrawalId(row.getId());
        tx.setRemark("提现申请-" + withdrawNo);
        tx.setIdempotencyKey("withdraw:" + withdrawNo + ":freeze");
        tx.setCreatedAt(now);
        walletMapper.insertTransaction(tx);
        return withdrawalView(row);
    }

    /** API-WALLET-04：提现记录（cursor=w:<offset>）。 */
    public Map<String, Object> withdrawals(long userId, String cursor) {
        CounselorRow counselor = requireCounselor(userId);
        int offset = parseCursor(cursor, "w:");
        long total = walletMapper.countWithdrawals(counselor.getId());
        List<WithdrawalRow> rows = walletMapper.listWithdrawals(counselor.getId(), PAGE_SIZE, offset);
        List<Map<String, Object>> items = new ArrayList<>();
        for (WithdrawalRow row : rows) items.add(withdrawalView(row));
        return page(items, total, offset, "w:");
    }

    /**
     * 提现审核 / 复核（API-ADMIN-25，service 层先落；admin HTTP 归 TK-041~050）。
     * decision = APPROVE / REJECT；驳回必须填写 note 或 reasonCode；需双人复核的金额初审通过转 SECOND，复核人不能与初审人相同。
     */
    @Transactional
    public Map<String, Object> review(long reviewerId, long withdrawalId, String decision, String reasonCode, String note) {
        WithdrawalRow row = walletMapper.findWithdrawalById(withdrawalId);
        if (row == null) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "提现单不存在或已处理");
        if (!WithdrawalRow.STATUS_PENDING.equals(row.getStatus())) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT);
        }
        String normalized = decision == null ? "" : decision.trim().toUpperCase();
        boolean approve;
        if ("APPROVE".equals(normalized) || "PASS".equals(normalized) || "通过".equals(normalized)) approve = true;
        else if ("REJECT".equals(normalized) || "驳回".equals(normalized)) approve = false;
        else throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "decision 不合法");
        LocalDateTime now = now();

        if (!approve) {
            String reason = note != null && !note.isBlank() ? note.trim()
                    : (reasonCode != null && !reasonCode.isBlank() ? reasonCode.trim() : null);
            if (reason == null) throw new ApiException(ErrorCode.REVIEW_REASON_REQUIRED);
            if (reason.length() > 500) reason = reason.substring(0, 500);
            releaseFrozen(row, now);
            int updated = walletMapper.finishWithdrawal(row.getId(), WithdrawalRow.STATUS_REJECTED, reviewerId, reason,
                    null, null, now, row.getReviewStage());
            if (updated == 0) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT);
            return withdrawalView(walletMapper.findWithdrawalById(row.getId()));
        }

        if (WithdrawalRow.STAGE_FIRST.equals(row.getReviewStage()) && row.needSecond()) {
            int moved = walletMapper.moveToSecondReview(row.getId(), reviewerId, now);
            if (moved == 0) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT);
            return withdrawalView(walletMapper.findWithdrawalById(row.getId()));
        }
        if (WithdrawalRow.STAGE_SECOND.equals(row.getReviewStage())
                && row.getFirstReviewerId() != null && row.getFirstReviewerId() == reviewerId) {
            throw new ApiException(ErrorCode.WALLET_SAME_REVIEWER);
        }
        if (!WithdrawalRow.STAGE_FIRST.equals(row.getReviewStage())
                && !WithdrawalRow.STAGE_SECOND.equals(row.getReviewStage())) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT);
        }

        PayoutResult result;
        try {
            result = payoutGateway.payout(row);
        } catch (RuntimeException e) {
            result = PayoutResult.failure("打款渠道异常");
        }
        if (result != null && result.isSuccess()) {
            if (walletMapper.consumeFrozen(row.getAccountId(), row.amount(), now) == 0) {
                throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "冻结金额异常，请刷新后重试");
            }
            int updated = walletMapper.finishWithdrawal(row.getId(), WithdrawalRow.STATUS_PAID, reviewerId, null,
                    result.getChannelTxnNo(), now, now, row.getReviewStage());
            if (updated == 0) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT);
        } else {
            releaseFrozen(row, now);
            String failReason = result == null || result.getFailReason() == null || result.getFailReason().isBlank()
                    ? "打款渠道受理失败" : result.getFailReason();
            int updated = walletMapper.finishWithdrawal(row.getId(), WithdrawalRow.STATUS_FAILED, reviewerId, failReason,
                    null, null, now, row.getReviewStage());
            if (updated == 0) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT);
        }
        return withdrawalView(walletMapper.findWithdrawalById(row.getId()));
    }

    // ==================== 内部工具 ====================

    private CounselorRow requireCounselor(long userId) {
        CounselorRow counselor = counselorMapper.findByUserId(userId);
        if (counselor == null) throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅咨询师可访问钱包");
        return counselor;
    }

    private WalletAccountRow ensureAccount(long counselorId, LocalDateTime now) {
        WalletAccountRow account = walletMapper.findAccountByCounselorId(counselorId);
        if (account != null) return account;
        WalletAccountRow row = new WalletAccountRow();
        row.setCounselorId(counselorId);
        row.setPlatformBalanceCent(0L);
        row.setWechatBalanceCent(0L);
        row.setFrozenCent(0L);
        row.setVersion(0);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        try {
            walletMapper.insertAccount(row);
            return row;
        } catch (DuplicateKeyException e) {
            WalletAccountRow existed = walletMapper.findAccountByCounselorId(counselorId);
            if (existed == null) throw e;
            return existed;
        }
    }

    private void releaseFrozen(WithdrawalRow row, LocalDateTime now) {
        int released = WalletTransactionRow.BALANCE_WECHAT.equals(row.getBalanceType())
                ? walletMapper.releaseWechat(row.getAccountId(), row.amount(), now)
                : walletMapper.releasePlatform(row.getAccountId(), row.amount(), now);
        if (released == 0) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "冻结金额异常，请刷新后重试");
        WalletAccountRow after = walletMapper.findAccountById(row.getAccountId());
        long balanceAfter = WalletTransactionRow.BALANCE_WECHAT.equals(row.getBalanceType()) ? after.wechat() : after.platform();
        WalletTransactionRow tx = new WalletTransactionRow();
        tx.setAccountId(row.getAccountId());
        tx.setCounselorId(row.getCounselorId());
        tx.setBizType(WalletTransactionRow.BIZ_WITHDRAW_RETURN);
        tx.setBalanceType(row.getBalanceType());
        tx.setAmountCent(row.amount());
        tx.setBalanceAfterCent(balanceAfter);
        tx.setWithdrawalId(row.getId());
        tx.setRemark("提现退回-" + row.getWithdrawNo());
        tx.setIdempotencyKey("withdraw:" + row.getWithdrawNo() + ":release");
        tx.setCreatedAt(now);
        walletMapper.insertTransaction(tx);
    }

    private String chooseBalance(WalletAccountRow account, String requested, long amountCent) {
        if (requested != null) {
            boolean enough = WalletTransactionRow.BALANCE_WECHAT.equals(requested)
                    ? account.wechat() >= amountCent : account.platform() >= amountCent;
            if (!enough) throw new ApiException(ErrorCode.WALLET_INSUFFICIENT);
            return requested;
        }
        if (account.platform() >= amountCent) return WalletTransactionRow.BALANCE_PLATFORM;
        if (account.wechat() >= amountCent) return WalletTransactionRow.BALANCE_WECHAT;
        throw new ApiException(ErrorCode.WALLET_INSUFFICIENT);
    }

    private long requirePositiveAmount(Object raw) {
        Long value = null;
        if (raw instanceof Number n) {
            double d = n.doubleValue();
            if (d == Math.rint(d)) value = n.longValue();
        } else if (raw instanceof String s && !s.isBlank()) {
            try { value = Long.parseLong(s.trim()); } catch (NumberFormatException ignored) { }
        }
        if (value == null || value <= 0) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "amountCent 不合法");
        return value;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> validateBankInfo(Object raw) {
        if (!(raw instanceof Map<?, ?> map)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请先完善银行卡信息：开户银行、银行卡号、预留手机号均为必填项");
        }
        Map<String, Object> bank = (Map<String, Object>) map;
        String bankName = str(bank.get("bankName"));
        String accountName = str(bank.get("accountName"));
        String cardNo = str(bank.get("cardNo"));
        String reservedPhone = str(bank.get("reservedPhone"));
        boolean valid = bankName != null && accountName != null && cardNo != null && reservedPhone != null
                && cardNo.matches("\\d{16,19}") && reservedPhone.matches("1\\d{10}");
        if (!valid) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请先完善银行卡信息：开户银行、银行卡号、预留手机号均为必填项");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("bankName", bankName);
        out.put("accountName", accountName);
        out.put("cardNo", cardNo);
        out.put("reservedPhone", reservedPhone);
        return out;
    }

    private String optionalBalanceType(Object raw) {
        if (raw == null) return null;
        String text = String.valueOf(raw).trim();
        if (text.isEmpty() || "ALL".equalsIgnoreCase(text)) return null;
        if ("PLATFORM".equalsIgnoreCase(text) || "平台余额".equals(text)) return WalletTransactionRow.BALANCE_PLATFORM;
        if ("WECHAT".equalsIgnoreCase(text) || "微信收付通余额".equals(text)) return WalletTransactionRow.BALANCE_WECHAT;
        throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "balanceType 不合法");
    }

    private String normalizeBalanceTypeFilter(String raw) {
        String value = optionalBalanceType(raw);
        return value;
    }

    private String encryptBankInfo(Map<String, Object> bank) {
        String cardNo = String.valueOf(bank.get("cardNo"));
        String phone = String.valueOf(bank.get("reservedPhone"));
        Map<String, Object> stored = new LinkedHashMap<>();
        stored.put("bankName", bank.get("bankName"));
        stored.put("accountName", bank.get("accountName"));
        stored.put("cardNoTail", cardNo.substring(cardNo.length() - 4));
        stored.put("cardNoCipher", phoneCipher.encrypt(cardNo));
        stored.put("reservedPhoneMasked", phone.substring(0, 3) + "****" + phone.substring(7));
        stored.put("reservedPhoneCipher", phoneCipher.encrypt(phone));
        try {
            return json.writeValueAsString(stored);
        } catch (Exception e) {
            throw new IllegalStateException("银行卡信息序列化失败", e);
        }
    }

    private String str(Object raw) {
        if (raw == null) return null;
        String s = String.valueOf(raw).trim();
        return s.isEmpty() ? null : s;
    }

    private int parseCursor(String cursor, String prefix) {
        if (cursor == null || cursor.isBlank()) return 0;
        String c = cursor.trim();
        if (!c.startsWith(prefix)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        try {
            int offset = Integer.parseInt(c.substring(prefix.length()));
            if (offset < 0) throw new NumberFormatException();
            return offset;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        }
    }

    private Map<String, Object> page(List<Map<String, Object>> items, long total, int offset, String prefix) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("nextCursor", offset + items.size() < total ? prefix + (offset + items.size()) : null);
        return out;
    }

    private Map<String, Object> transactionView(WalletTransactionRow row) {
        long amount = row.getAmountCent() == null ? 0L : row.getAmountCent();
        String bizLabel;
        String statusLabel;
        if (WalletTransactionRow.BIZ_SETTLEMENT_INCOME.equals(row.getBizType())) {
            bizLabel = "咨询订单-分账收入";
            statusLabel = "已入账";
        } else if (WalletTransactionRow.BIZ_WITHDRAW.equals(row.getBizType())) {
            bizLabel = "提现";
            WithdrawalRow w = row.getWithdrawalId() == null ? null : walletMapper.findWithdrawalById(row.getWithdrawalId());
            statusLabel = w == null ? "审核中" : statusLabel(w.getStatus());
        } else {
            bizLabel = "提现退回";
            statusLabel = "已退回";
        }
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
        out.put("statusLabel", statusLabel);
        out.put("remark", row.getRemark());
        out.put("createdAt", row.getCreatedAt() == null ? null : row.getCreatedAt().toString());
        return out;
    }

    private static String statusLabel(String status) {
        if (WithdrawalRow.STATUS_PENDING.equals(status)) return "审核中";
        if (WithdrawalRow.STATUS_PAID.equals(status)) return "提现成功";
        return "提现失败";
    }

    private Map<String, Object> withdrawalView(WithdrawalRow row) {
        Map<String, Object> bank = maskedBank(row.getBankInfo());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("withdrawalId", row.getId());
        out.put("withdrawNo", row.getWithdrawNo());
        out.put("amountCent", row.getAmountCent());
        out.put("feeCent", row.getFeeCent());
        out.put("actualAmountCent", row.getActualAmountCent());
        out.put("balanceType", row.getBalanceType());
        out.put("balanceTypeLabel", WalletTransactionRow.BALANCE_WECHAT.equals(row.getBalanceType()) ? "微信收付通余额" : "平台余额");
        out.put("bankInfo", bank);
        out.put("status", row.getStatus());
        out.put("statusLabel", statusLabel(row.getStatus()));
        out.put("reviewStage", row.getReviewStage());
        out.put("needSecondReview", row.needSecond());
        out.put("rejectReason", row.getRejectReason());
        out.put("createdAt", row.getCreatedAt() == null ? null : row.getCreatedAt().toString());
        out.put("reviewedAt", row.getReviewedAt() == null ? null : row.getReviewedAt().toString());
        out.put("paidAt", row.getPaidAt() == null ? null : row.getPaidAt().toString());
        return out;
    }

    private Map<String, Object> maskedBank(String storedJson) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (storedJson == null || storedJson.isBlank()) return out;
        try {
            Map<String, Object> stored = json.readValue(storedJson, new TypeReference<Map<String, Object>>() { });
            String tail = stored.get("cardNoTail") == null ? "" : String.valueOf(stored.get("cardNoTail"));
            out.put("bankName", stored.get("bankName"));
            out.put("accountName", stored.get("accountName"));
            out.put("cardNoTail", tail);
            out.put("cardNoMasked", "**** **** **** " + tail);
            out.put("reservedPhoneMasked", stored.get("reservedPhoneMasked"));
            return out;
        } catch (Exception e) {
            return out;
        }
    }

    private LocalDateTime now() { return LocalDateTime.ofInstant(clock.instant(), clock.getZone()); }
}
