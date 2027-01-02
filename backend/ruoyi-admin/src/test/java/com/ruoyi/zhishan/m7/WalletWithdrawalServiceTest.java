package com.ruoyi.zhishan.m7;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.wallet.WalletAccountRow;
import com.ruoyi.zhishan.wallet.WithdrawalRow;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M7 L2：TK-037 提现申请、冻结、银行卡完整性、余额校验、幂等与限流（TC-056 / TC-057）。 */
class WalletWithdrawalServiceTest {
    private M7TestStack s;
    private long counselorId;
    private long userId;

    @BeforeEach void setUp() {
        s = new M7TestStack();
        var acc = s.newCounselor("13900007002", "苏清和");
        counselorId = acc.id();
        userId = acc.userId();
        s.seedAccount(counselorId, 50000, 0, 0);
    }

    @Test void tc056_withdrawalFreezesBalanceAndCreatesPendingRecord() {
        Map<String, Object> out = s.wallet.createWithdrawal(userId, M7TestStack.withdrawReq(20000), null);
        assertEquals("PENDING", out.get("status"));
        assertEquals("审核中", out.get("statusLabel"));
        assertEquals("FIRST", out.get("reviewStage"));
        assertEquals(false, out.get("needSecondReview"));
        assertEquals(20000, ((Number) out.get("amountCent")).intValue());
        String no = (String) out.get("withdrawNo");
        assertNotNull(no);
        assertTrue(no.startsWith("WD"));

        WalletAccountRow a = s.walletMapper.findAccountByCounselorId(counselorId);
        assertEquals(30000, a.platform());
        assertEquals(0, a.wechat());
        assertEquals(20000, a.frozen());
        assertEquals(1, s.walletMapper.withdrawals.size());

        Map<String, Object> overview = s.wallet.overview(userId);
        assertEquals(30000, ((Number) overview.get("availableCent")).intValue());
        assertEquals(20000, ((Number) overview.get("frozenCent")).intValue());
        assertEquals(50000, ((Number) overview.get("totalBalanceCent")).intValue());

        // 流水：提现 -20000，状态随提现单为审核中
        assertEquals(1, s.walletMapper.transactions.size());
        var tx = s.walletMapper.transactions.values().iterator().next();
        assertEquals("WITHDRAW", tx.getBizType());
        assertEquals(-20000, tx.getAmountCent());
        assertEquals(30000, tx.getBalanceAfterCent());
        Map<String, Object> txPage = s.wallet.transactions(userId, null, null);
        @SuppressWarnings("unchecked") List<Map<String, Object>> items = (List<Map<String, Object>>) txPage.get("items");
        assertEquals("提现", items.get(0).get("typeLabel"));
        assertEquals("审核中", items.get(0).get("statusLabel"));
        assertEquals("OUT", items.get(0).get("direction"));

        // 提现记录脱敏：不回传完整卡号 / 手机号
        Map<String, Object> wdPage = s.wallet.withdrawals(userId, null);
        assertEquals(1L, ((Number) wdPage.get("total")).longValue());
        @SuppressWarnings("unchecked") List<Map<String, Object>> wdItems = (List<Map<String, Object>>) wdPage.get("items");
        @SuppressWarnings("unchecked") Map<String, Object> bank = (Map<String, Object>) wdItems.get(0).get("bankInfo");
        assertEquals("8888", bank.get("cardNoTail"));
        assertEquals("**** **** **** 8888", bank.get("cardNoMasked"));
        assertEquals("139****1234", bank.get("reservedPhoneMasked"));
        assertFalse(String.valueOf(bank).contains("6225880137778888"));
        assertFalse(String.valueOf(s.walletMapper.withdrawals.get(1L).getBankInfo()).contains("6225880137778888"));
    }

    @Test void tc057_missingOrInvalidBankInfoBlocksWithdrawalWithoutGeneratingRecord() {
        Map<String, Object> noBank = new java.util.LinkedHashMap<>();
        noBank.put("amountCent", 20000);
        ApiException ex = assertThrows(ApiException.class, () -> s.wallet.createWithdrawal(userId, noBank, null));
        assertEquals("COMMON_PARAM_INVALID", ex.errorCode());
        assertTrue(ex.getMessage().contains("银行卡"));

        Map<String, Object> badCard = M7TestStack.withdrawReq(20000);
        @SuppressWarnings("unchecked") Map<String, Object> bank = (Map<String, Object>) badCard.get("bankInfo");
        bank.put("cardNo", "1234");
        ApiException ex2 = assertThrows(ApiException.class, () -> s.wallet.createWithdrawal(userId, badCard, null));
        assertEquals("COMMON_PARAM_INVALID", ex2.errorCode());
        assertTrue(ex2.getMessage().contains("银行卡"));

        Map<String, Object> noPhone = M7TestStack.withdrawReq(20000);
        @SuppressWarnings("unchecked") Map<String, Object> bank2 = (Map<String, Object>) noPhone.get("bankInfo");
        bank2.remove("reservedPhone");
        assertEquals("COMMON_PARAM_INVALID", assertThrows(ApiException.class,
                () -> s.wallet.createWithdrawal(userId, noPhone, null)).errorCode());

        assertEquals(0, s.walletMapper.withdrawals.size());
        assertEquals(0, s.walletMapper.transactions.size());
        assertEquals(50000, s.walletMapper.findAccountByCounselorId(counselorId).platform());
        assertEquals(0, s.walletMapper.findAccountByCounselorId(counselorId).frozen());
    }

    @Test void minimumAmountInvalidAmountAndInsufficientBalanceRejected() {
        assertEquals("COMMON_PARAM_INVALID", assertThrows(ApiException.class,
                () -> s.wallet.createWithdrawal(userId, M7TestStack.withdrawReq(500), null)).errorCode());
        assertEquals("COMMON_PARAM_INVALID", assertThrows(ApiException.class,
                () -> s.wallet.createWithdrawal(userId, M7TestStack.withdrawReq(0), null)).errorCode());
        Map<String, Object> floatAmount = M7TestStack.withdrawReq(1000);
        floatAmount.put("amountCent", 1000.5);
        assertEquals("COMMON_PARAM_INVALID", assertThrows(ApiException.class,
                () -> s.wallet.createWithdrawal(userId, floatAmount, null)).errorCode());
        ApiException ex = assertThrows(ApiException.class,
                () -> s.wallet.createWithdrawal(userId, M7TestStack.withdrawReq(60000), null));
        assertEquals("WALLET_INSUFFICIENT", ex.errorCode());
        assertEquals(400, ex.httpStatus());
        assertEquals(0, s.walletMapper.withdrawals.size());
        assertEquals(50000, s.walletMapper.findAccountByCounselorId(counselorId).platform());
    }

    @Test void balanceSelectionPrefersPlatformThenFallsBackToWechat_andExplicitBalanceEnforced() {
        s.walletMapper.findAccountByCounselorId(counselorId).setPlatformBalanceCent(5000L);
        s.walletMapper.findAccountByCounselorId(counselorId).setWechatBalanceCent(20000L);
        Map<String, Object> out = s.wallet.createWithdrawal(userId, M7TestStack.withdrawReq(10000), null);
        assertEquals("WECHAT", out.get("balanceType"));
        WalletAccountRow a = s.walletMapper.findAccountByCounselorId(counselorId);
        assertEquals(5000, a.platform());
        assertEquals(10000, a.wechat());
        assertEquals(10000, a.frozen());

        Map<String, Object> explicitPlatform = M7TestStack.withdrawReq(6000);
        explicitPlatform.put("balanceType", "PLATFORM");
        assertEquals("WALLET_INSUFFICIENT", assertThrows(ApiException.class,
                () -> s.wallet.createWithdrawal(userId, explicitPlatform, null)).errorCode());
        Map<String, Object> badType = M7TestStack.withdrawReq(1000);
        badType.put("balanceType", "CASH");
        assertEquals("COMMON_PARAM_INVALID", assertThrows(ApiException.class,
                () -> s.wallet.createWithdrawal(userId, badType, null)).errorCode());
    }

    @Test void idempotencyKeyReturnsSameWithdrawalWithoutDoubleFreeze() {
        Map<String, Object> first = s.wallet.createWithdrawal(userId, M7TestStack.withdrawReq(20000), "k-1");
        Map<String, Object> second = s.wallet.createWithdrawal(userId, M7TestStack.withdrawReq(20000), "k-1");
        assertEquals(first.get("withdrawalId"), second.get("withdrawalId"));
        assertEquals(1, s.walletMapper.withdrawals.size());
        assertEquals(1, s.walletMapper.transactions.size());
        assertEquals(30000, s.walletMapper.findAccountByCounselorId(counselorId).platform());
        assertEquals(20000, s.walletMapper.findAccountByCounselorId(counselorId).frozen());
    }

    @Test void moreThanThreeApplicationsPerHourRateLimited() {
        s.walletMapper.findAccountByCounselorId(counselorId).setPlatformBalanceCent(200000L);
        for (int i = 0; i < 3; i++) s.wallet.createWithdrawal(userId, M7TestStack.withdrawReq(10000), null);
        ApiException ex = assertThrows(ApiException.class,
                () -> s.wallet.createWithdrawal(userId, M7TestStack.withdrawReq(10000), null));
        assertEquals("COMMON_RATE_LIMITED", ex.errorCode());
        assertEquals(429, ex.httpStatus());
        assertEquals(3, s.walletMapper.withdrawals.size());
        // 一小时后恢复额度
        s.advanceSeconds(3601);
        Map<String, Object> ok = s.wallet.createWithdrawal(userId, M7TestStack.withdrawReq(10000), null);
        assertEquals("PENDING", ok.get("status"));
    }

    @Test void largeAmountMarksNeedSecondReview() {
        s.walletMapper.findAccountByCounselorId(counselorId).setPlatformBalanceCent(60000L);
        Map<String, Object> out = s.wallet.createWithdrawal(userId, M7TestStack.withdrawReq(50000), null);
        assertEquals(true, out.get("needSecondReview"));
        assertEquals("PENDING", out.get("status"));
        assertEquals("FIRST", out.get("reviewStage"));
    }
}
