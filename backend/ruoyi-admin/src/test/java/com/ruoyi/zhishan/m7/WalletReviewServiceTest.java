package com.ruoyi.zhishan.m7;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.wallet.PayoutResult;
import com.ruoyi.zhishan.wallet.WalletAccountRow;
import com.ruoyi.zhishan.wallet.WithdrawalRow;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M7 L2：TK-037 提现审核 / 复核 / 放款 / 驳回 / 失败退回（SDD §5.4）。 */
class WalletReviewServiceTest {
    private M7TestStack s;
    private long counselorId;
    private long userId;

    @BeforeEach void setUp() {
        s = new M7TestStack();
        var acc = s.newCounselor("13900007003", "苏清和");
        counselorId = acc.id();
        userId = acc.userId();
        s.seedAccount(counselorId, 60000, 0, 0);
    }

    private long createWithdrawal(long amount) {
        Map<String, Object> out = s.wallet.createWithdrawal(userId, M7TestStack.withdrawReq(amount), null);
        return ((Number) out.get("withdrawalId")).longValue();
    }

    @Test void smallWithdrawalSingleApprovalPaysAndConsumesFrozen() {
        long id = createWithdrawal(20000);
        Map<String, Object> paid = s.wallet.review(101L, id, "APPROVE", null, null);
        assertEquals("PAID", paid.get("status"));
        assertEquals("提现成功", paid.get("statusLabel"));
        assertEquals("DONE", paid.get("reviewStage"));
        assertNotNull(paid.get("paidAt"));
        WithdrawalRow row = s.walletMapper.withdrawals.get(id);
        assertEquals(101L, row.getFirstReviewerId());
        assertTrue(row.getChannelTxnNo().startsWith("PAYWD"));
        WalletAccountRow a = s.walletMapper.findAccountByCounselorId(counselorId);
        assertEquals(40000, a.platform());
        assertEquals(0, a.frozen());
        assertEquals(1, s.walletMapper.transactions.size()); // 只有申请冻结流水，放款不再写收入流水

        // 重复审核 → 状态冲突
        assertEquals("REVIEW_STATE_CONFLICT", assertThrows(ApiException.class,
                () -> s.wallet.review(102L, id, "APPROVE", null, null)).errorCode());
    }

    @Test void rejectRequiresReasonThenReleasesFrozenAndWritesReturnLedger() {
        long id = createWithdrawal(20000);
        ApiException noReason = assertThrows(ApiException.class, () -> s.wallet.review(101L, id, "REJECT", null, " "));
        assertEquals("REVIEW_REASON_REQUIRED", noReason.errorCode());
        assertEquals(400, noReason.httpStatus());

        Map<String, Object> rejected = s.wallet.review(101L, id, "REJECT", null, "银行卡信息有误");
        assertEquals("REJECTED", rejected.get("status"));
        assertEquals("提现失败", rejected.get("statusLabel"));
        assertEquals("银行卡信息有误", rejected.get("rejectReason"));
        WalletAccountRow a = s.walletMapper.findAccountByCounselorId(counselorId);
        assertEquals(60000, a.platform());
        assertEquals(0, a.frozen());
        assertEquals(2, s.walletMapper.transactions.size());
        assertNotNull(s.walletMapper.findTransactionByIdempotencyKey("withdraw:" + s.walletMapper.withdrawals.get(id).getWithdrawNo() + ":release"));

        Map<String, Object> txPage = s.wallet.transactions(userId, null, null);
        @SuppressWarnings("unchecked") List<Map<String, Object>> items = (List<Map<String, Object>>) txPage.get("items");
        assertEquals("提现退回", items.get(0).get("typeLabel"));
        assertEquals(20000, ((Number) items.get(0).get("amountCent")).intValue());
        assertEquals("已退回", items.get(0).get("statusLabel"));
        assertEquals("提现失败", items.get(1).get("statusLabel"));
    }

    @Test void largeWithdrawalNeedsTwoDistinctReviewers() {
        long id = createWithdrawal(50000);
        Map<String, Object> first = s.wallet.review(101L, id, "APPROVE", null, null);
        assertEquals("PENDING", first.get("status"));
        assertEquals("SECOND", first.get("reviewStage"));
        assertEquals("审核中", first.get("statusLabel"));
        assertEquals(10000, s.walletMapper.findAccountByCounselorId(counselorId).platform());
        assertEquals(50000, s.walletMapper.findAccountByCounselorId(counselorId).frozen());

        ApiException same = assertThrows(ApiException.class, () -> s.wallet.review(101L, id, "APPROVE", null, null));
        assertEquals("WALLET_SAME_REVIEWER", same.errorCode());
        assertEquals(403, same.httpStatus());
        assertEquals("SECOND", s.walletMapper.withdrawals.get(id).getReviewStage());

        Map<String, Object> paid = s.wallet.review(102L, id, "APPROVE", null, null);
        assertEquals("PAID", paid.get("status"));
        WithdrawalRow row = s.walletMapper.withdrawals.get(id);
        assertEquals(101L, row.getFirstReviewerId());
        assertEquals(102L, row.getSecondReviewerId());
        WalletAccountRow a = s.walletMapper.findAccountByCounselorId(counselorId);
        assertEquals(10000, a.platform());
        assertEquals(0, a.frozen());
    }

    @Test void secondReviewerCanRejectAfterFirstApprovalAndReleaseFunds() {
        long id = createWithdrawal(50000);
        assertEquals("SECOND", s.wallet.review(101L, id, "APPROVE", null, null).get("reviewStage"));
        Map<String, Object> rejected = s.wallet.review(102L, id, "REJECT", "RISK", null);
        assertEquals("REJECTED", rejected.get("status"));
        WithdrawalRow row = s.walletMapper.withdrawals.get(id);
        assertEquals(101L, row.getFirstReviewerId());
        assertEquals(102L, row.getSecondReviewerId());
        assertEquals("RISK", row.getRejectReason());
        assertEquals(60000, s.walletMapper.findAccountByCounselorId(counselorId).platform());
        assertEquals(0, s.walletMapper.findAccountByCounselorId(counselorId).frozen());
    }

    @Test void payoutFailureMarksFailedAndReturnsBalance() {
        var failing = s.buildService(w -> PayoutResult.failure("渠道拒绝"));
        long id = ((Number) failing.createWithdrawal(userId, M7TestStack.withdrawReq(20000), null).get("withdrawalId")).longValue();
        Map<String, Object> out = failing.review(101L, id, "APPROVE", null, null);
        assertEquals("FAILED", out.get("status"));
        assertEquals("提现失败", out.get("statusLabel"));
        assertEquals("渠道拒绝", out.get("rejectReason"));
        WalletAccountRow a = s.walletMapper.findAccountByCounselorId(counselorId);
        assertEquals(60000, a.platform());
        assertEquals(0, a.frozen());
        assertEquals(2, s.walletMapper.transactions.size());
    }

    @Test void payoutExceptionMarksFailedAndUnknownWithdrawalConflicts() {
        var throwing = s.buildService(w -> { throw new IllegalStateException("timeout"); });
        long id = ((Number) throwing.createWithdrawal(userId, M7TestStack.withdrawReq(20000), null).get("withdrawalId")).longValue();
        Map<String, Object> out = throwing.review(101L, id, "APPROVE", null, null);
        assertEquals("FAILED", out.get("status"));
        assertEquals(60000, s.walletMapper.findAccountByCounselorId(counselorId).platform());
        assertEquals("REVIEW_STATE_CONFLICT", assertThrows(ApiException.class,
                () -> throwing.review(101L, 99999L, "APPROVE", null, null)).errorCode());
        assertEquals("COMMON_PARAM_INVALID", assertThrows(ApiException.class,
                () -> throwing.review(101L, createWithdrawal(10000), "MAYBE", null, null)).errorCode());
    }
}
