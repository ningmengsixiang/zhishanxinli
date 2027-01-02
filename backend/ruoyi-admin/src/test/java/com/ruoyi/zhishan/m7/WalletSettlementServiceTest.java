package com.ruoyi.zhishan.m7;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.wallet.WalletAccountRow;
import com.ruoyi.zhishan.order.OrderRow;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** M7 L2：TK-036 钱包账本 / 双余额入账 / 订单完成结算 / 流水与总览（TC-055）。 */
class WalletSettlementServiceTest {
    private M7TestStack s;
    private long counselorId;
    private long userId;

    @BeforeEach void setUp() {
        s = new M7TestStack();
        var acc = s.newCounselor("13900007001", "苏清和");
        counselorId = acc.id();
        userId = acc.userId();
    }

    @Test void tc055_completedOrderSettlesBySnapshotCommission_andIsIdempotent() {
        long orderId = s.seedOrder(counselorId, "CONSULT", "COMPLETED", 20000, 2000, "ALIPAY", "NONE");
        assertEquals(1, s.wallet.scanSettlement());
        WalletAccountRow a = s.walletMapper.findAccountByCounselorId(counselorId);
        assertEquals(16000, a.platform());
        assertEquals(0, a.wechat());
        assertEquals(16000, s.m6.m4.im3.m2.orderMapper.findById(orderId).getCounselorIncomeCent());
        var tx = s.walletMapper.findTransactionByIdempotencyKey("settle:" + orderId + ":INCOME");
        assertNotNull(tx);
        assertEquals(16000, tx.getAmountCent());
        assertEquals(16000, tx.getBalanceAfterCent());
        assertEquals("SETTLEMENT_INCOME", tx.getBizType());
        assertEquals("PLATFORM", tx.getBalanceType());
        assertEquals(orderId, tx.getOrderId());

        // 重复扫描不重复入账
        assertEquals(0, s.wallet.scanSettlement());
        assertFalse(s.wallet.settleOrder(orderId));
        assertEquals(16000, s.walletMapper.findAccountByCounselorId(counselorId).platform());
        assertEquals(1, s.walletMapper.transactions.size());

        Map<String, Object> txPage = s.wallet.transactions(userId, null, null);
        assertEquals(1L, ((Number) txPage.get("total")).longValue());
        @SuppressWarnings("unchecked") List<Map<String, Object>> items = (List<Map<String, Object>>) txPage.get("items");
        assertEquals("咨询订单-分账收入", items.get(0).get("typeLabel"));
        assertEquals("已入账", items.get(0).get("statusLabel"));
        assertEquals(16000, ((Number) items.get(0).get("amountCent")).intValue());
        assertEquals("IN", items.get(0).get("direction"));
    }

    @Test void wechatAndNonWechatOrdersGoToSeparateBalances() {
        long wx = s.seedOrder(counselorId, "CONSULT", "COMPLETED", 10000, 1000, "WECHAT", "NONE");
        long ali = s.seedOrder(counselorId, "LISTENING", "COMPLETED", 5000, 2000, "ALIPAY", "NONE");
        assertEquals(2, s.wallet.scanSettlement());
        WalletAccountRow a = s.walletMapper.findAccountByCounselorId(counselorId);
        assertEquals(9000, a.wechat());
        assertEquals(4000, a.platform());
        assertEquals("WECHAT", s.walletMapper.findTransactionByIdempotencyKey("settle:" + wx + ":INCOME").getBalanceType());
        assertEquals("PLATFORM", s.walletMapper.findTransactionByIdempotencyKey("settle:" + ali + ":INCOME").getBalanceType());

        Map<String, Object> wxOnly = s.wallet.transactions(userId, null, "WECHAT");
        assertEquals(1L, ((Number) wxOnly.get("total")).longValue());
        Map<String, Object> overview = s.wallet.overview(userId);
        assertEquals(13000, ((Number) overview.get("totalBalanceCent")).intValue());
        assertEquals(9000, ((Number) overview.get("wechatBalanceCent")).intValue());
        assertEquals(4000, ((Number) overview.get("platformBalanceCent")).intValue());
        assertEquals(1000, ((Number) overview.get("minWithdrawCent")).intValue());
        assertEquals(50000, ((Number) overview.get("secondReviewThresholdCent")).intValue());
    }

    @Test void onlyCompletedUnrefundedPaidOrdersSettle() {
        s.seedOrder(counselorId, "CONSULT", "PENDING_EVALUATE", 20000, 2000, "WECHAT", "NONE");
        s.seedOrder(counselorId, "CONSULT", "COMPLETED", 20000, 2000, "WECHAT", OrderRow.REFUND_REFUNDED);
        s.seedOrder(counselorId, "CONSULT", "COMPLETED", 0, 2000, "WECHAT", "NONE");
        s.seedOrder(counselorId, "CONSULT", "CANCELED", 20000, 2000, "WECHAT", "NONE");
        assertEquals(0, s.wallet.scanSettlement());
        assertNull(s.walletMapper.findAccountByCounselorId(counselorId));
        assertEquals(0L, s.wallet.transactions(userId, null, null).get("total"));
    }

    @Test void nonCounselorCannotAccessWallet() {
        long uid = s.newUser("13800007001");
        ApiException ex = assertThrows(ApiException.class, () -> s.wallet.overview(uid));
        assertEquals("AUTH_FORBIDDEN", ex.errorCode());
        assertEquals(403, ex.httpStatus());
        ApiException ex2 = assertThrows(ApiException.class, () -> s.wallet.transactions(uid, null, null));
        assertEquals("AUTH_FORBIDDEN", ex2.errorCode());
    }

    @Test void invalidCursorOrBalanceTypeRejected() {
        assertEquals("COMMON_PARAM_INVALID", assertThrows(ApiException.class,
                () -> s.wallet.transactions(userId, "bad", null)).errorCode());
        assertEquals("COMMON_PARAM_INVALID", assertThrows(ApiException.class,
                () -> s.wallet.transactions(userId, null, "CASH")).errorCode());
    }
}
