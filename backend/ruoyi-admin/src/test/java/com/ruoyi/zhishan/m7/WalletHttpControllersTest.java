package com.ruoyi.zhishan.m7;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** M7 L2 HTTP：钱包 4 个接口（API-WALLET-01~04）+ 鉴权 / 参数校验 / 脱敏。 */
class WalletHttpControllersTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private M7TestStack s;
    private MockMvc mvc;
    private CounselorAccount counselor;
    private String counselorToken;
    private long user;
    private String userToken;

    @BeforeEach void setUp() {
        s = new M7TestStack();
        mvc = s.mvc;
        counselor = s.newCounselor("13900007004", "苏清和");
        counselorToken = s.counselorToken(counselor);
        user = s.newUser("13800007004");
        userToken = s.token(user);
    }

    private static String body(Object v) {
        try { return JSON.writeValueAsString(v); } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder b, String token) {
        return token == null ? b : b.header("Authorization", "Bearer " + token);
    }

    @Test void walletOverview_requiresAuthAndCounselorRole() throws Exception {
        mvc.perform(get("/api/v1/app/wallet"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
        mvc.perform(withToken(get("/api/v1/app/wallet"), userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

        long orderId = s.seedOrder(counselor.id(), "CONSULT", "COMPLETED", 20000, 2000, "WECHAT", "NONE");
        assertEquals(1, s.wallet.scanSettlement());
        assertTrue(orderId > 0);
        mvc.perform(withToken(get("/api/v1/app/wallet"), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalBalanceCent").value(16000))
                .andExpect(jsonPath("$.data.availableCent").value(16000))
                .andExpect(jsonPath("$.data.wechatBalanceCent").value(16000))
                .andExpect(jsonPath("$.data.platformBalanceCent").value(0))
                .andExpect(jsonPath("$.data.frozenCent").value(0))
                .andExpect(jsonPath("$.data.minWithdrawCent").value(1000))
                .andExpect(jsonPath("$.data.secondReviewThresholdCent").value(50000));
    }

    @Test void createWithdrawal_validatesBank_thenFreezesAndListsRecordsAndTransactions() throws Exception {
        s.seedAccount(counselor.id(), 50000, 0, 0);

        mvc.perform(withToken(post("/api/v1/app/wallet/withdrawals"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("amountCent", 20000))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));

        mvc.perform(withToken(post("/api/v1/app/wallet/withdrawals"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "http-k1")
                        .content(body(M7TestStack.withdrawReq(20000))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.statusLabel").value("审核中"))
                .andExpect(jsonPath("$.data.bankInfo.cardNoMasked").value("**** **** **** 8888"))
                .andExpect(jsonPath("$.data.bankInfo.reservedPhoneMasked").value("139****1234"));

        // 同 Idempotency-Key 重放不重复冻结
        mvc.perform(withToken(post("/api/v1/app/wallet/withdrawals"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "http-k1")
                        .content(body(M7TestStack.withdrawReq(20000))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.withdrawNo").isNotEmpty());
        assertEquals(1, s.walletMapper.withdrawals.size());

        mvc.perform(withToken(get("/api/v1/app/wallet/withdrawals"), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].amountCent").value(20000))
                .andExpect(jsonPath("$.data.items[0].status").value("PENDING"));

        mvc.perform(withToken(get("/api/v1/app/wallet/transactions"), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].typeLabel").value("提现"))
                .andExpect(jsonPath("$.data.items[0].amountCent").value(-20000))
                .andExpect(jsonPath("$.data.items[0].statusLabel").value("审核中"));

        mvc.perform(withToken(get("/api/v1/app/wallet/transactions").param("balanceType", "WECHAT"), counselorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(withToken(get("/api/v1/app/wallet/transactions").param("cursor", "bad"), counselorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        mvc.perform(withToken(get("/api/v1/app/wallet/withdrawals").param("cursor", "t:0"), counselorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
    }

    @Test void insufficientBalanceReturnsWalletInsufficient() throws Exception {
        s.seedAccount(counselor.id(), 5000, 0, 0);
        mvc.perform(withToken(post("/api/v1/app/wallet/withdrawals"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(M7TestStack.withdrawReq(20000))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WALLET_INSUFFICIENT"));
        mvc.perform(withToken(post("/api/v1/app/wallet/withdrawals"), counselorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(M7TestStack.withdrawReq(500))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
    }
}
