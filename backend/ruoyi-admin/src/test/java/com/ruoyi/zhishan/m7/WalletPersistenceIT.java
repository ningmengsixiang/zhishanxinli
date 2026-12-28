package com.ruoyi.zhishan.m7;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.auth.MockSmsSender;
import com.ruoyi.zhishan.auth.SmsSender;
import com.ruoyi.zhishan.wallet.WalletService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * M7 钱包集成验收（TK-036 ~ TK-037；真实 MySQL + Redis + Flyway V1→V9 + Spring 全上下文 + 真实 HTTP）：
 * Flyway V9 三表断言 → 完成订单结算（微信/非微信双余额入账 + 幂等）→ GET /wallet → 提现申请冻结 + 脱敏存储 →
 * GET /wallet/withdrawals + /wallet/transactions → 银行卡不完整拦截 → 单审放款 PAID → 大额双人复核（同人 403 WALLET_SAME_REVIEWER）→
 * 驳回释放冻结写退回流水 → Idempotency-Key 重放 → 每小时 3 次限流 429 → 非咨询师 403。
 * 运行：scripts/verify-l3.sh 或 ZHISHAN_S1_IT=true mvn -q -pl ruoyi-admin -am -Dtest=WalletPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
 */
@EnabledIfEnvironmentVariable(named = "ZHISHAN_S1_IT", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.druid.master.url=${S1_IT_DB_URL:jdbc:mysql://127.0.0.1:3307/zhishanxinli?useUnicode=true&characterEncoding=utf8&zeroDateTimeBehavior=convertToNull&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai}",
        "spring.datasource.druid.master.username=${S1_IT_DB_USER:root}",
        "spring.datasource.druid.master.password=${S1_IT_DB_PASSWORD:}",
        "spring.data.redis.host=${S1_IT_REDIS_HOST:127.0.0.1}",
        "spring.data.redis.port=${S1_IT_REDIS_PORT:6380}",
        "spring.data.redis.database=0",
        "spring.data.redis.password=",
        "token.secret=s1-it-token-secret-0123456789abcdef",
        "spring.quartz.auto-startup=false",
        "zhishan.payment.callback-secret=s1-it-pay-secret"
})
class WalletPersistenceIT {
    private static final ObjectMapper JSON = new ObjectMapper();

    @LocalServerPort int port;
    @Autowired DataSource dataSource;
    @Autowired SmsSender smsSender;
    @Autowired WalletService walletService;

    private final HttpClient http = HttpClient.newHttpClient();
    private JdbcTemplate jdbc;

    private JdbcTemplate j() {
        if (jdbc == null) jdbc = new JdbcTemplate(dataSource);
        return jdbc;
    }

    private static String body(Object v) {
        try { return JSON.writeValueAsString(v); } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private HttpResponse<String> send(String method, String path, String json, String bearer, Map<String, String> headers) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (json != null) b.header("Content-Type", "application/json");
        if (bearer != null) b.header("Authorization", "Bearer " + bearer);
        if (headers != null) headers.forEach(b::header);
        b.method(method, json == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private record Session(long userId, String token) { }

    private Session loginNewUser(String phone) throws Exception {
        HttpResponse<String> sent = send("POST", "/api/v1/app/auth/sms/send", body(Map.of("phone", phone, "agreed", true)), null, null);
        assertEquals(200, sent.statusCode(), sent.body());
        String code = ((MockSmsSender) smsSender).lastCode(phone).orElseThrow();
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("phone", phone);
        req.put("code", code);
        req.put("agreed", true);
        req.put("privacyVersion", "2026-12");
        HttpResponse<String> res = send("POST", "/api/v1/app/auth/login/sms", body(req), null, null);
        assertEquals(200, res.statusCode(), res.body());
        long userId = ((Number) JsonPath.read(res.body(), "$.data.user.id")).longValue();
        return new Session(userId, JsonPath.read(res.body(), "$.data.token"));
    }

    private static String uniquePhone(String prefix) {
        return prefix + String.format("%08d", System.nanoTime() % 100_000_000L);
    }

    private long insertCounselor(long userId, String name) {
        j().update("INSERT INTO counselor (user_id, name, work_status, account_status) VALUES (?, ?, 'ONLINE', 'ACTIVE')", userId, name);
        return j().queryForObject("SELECT id FROM counselor WHERE user_id = ?", Long.class, userId);
    }

    private long insertCompletedOrder(long userId, long counselorId, long paidCent, int commissionBp, String channel) {
        j().update("INSERT INTO service_order (type, user_id, counselor_id, status, paid_amount_cent, commission_rate_bp, "
                        + "pay_channel, refund_status, created_at, updated_at) VALUES ('CONSULT', ?, ?, 'COMPLETED', ?, ?, ?, 'NONE', NOW(3), NOW(3))",
                userId, counselorId, paidCent, commissionBp, channel);
        return j().queryForObject("SELECT id FROM service_order WHERE counselor_id = ? ORDER BY id DESC LIMIT 1", Long.class, counselorId);
    }

    private Map<String, Object> withdrawBody(long amountCent) {
        Map<String, Object> bank = new LinkedHashMap<>();
        bank.put("bankName", "招商银行");
        bank.put("accountName", "苏清和");
        bank.put("cardNo", "6225880137778888");
        bank.put("reservedPhone", "13900001234");
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("amountCent", amountCent);
        req.put("bankInfo", bank);
        return req;
    }

    private Map<String, Object> account(long counselorId) {
        return j().queryForMap("SELECT platform_balance_cent, wechat_balance_cent, frozen_cent, version FROM wallet_account WHERE counselor_id = ?", counselorId);
    }

    private static long num(Map<String, Object> m, String key) {
        return ((Number) m.get(key)).longValue();
    }

    @Test void walletSettlementWithdrawalReviewEndToEnd() throws Exception {
        // 1. Flyway V9 三表与关键列
        assertEquals(3, j().queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                + "AND table_name IN ('wallet_account','wallet_transaction','withdrawal')", Integer.class));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() "
                + "AND table_name = 'withdrawal' AND column_name IN ('review_stage','need_second_review','balance_type','idempotency_key')", Integer.class) > 0 ? 1 : 0);
        assertTrue(j().queryForObject("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() "
                + "AND table_name = 'withdrawal' AND column_name IN ('review_stage','need_second_review','balance_type','idempotency_key')", Integer.class) == 4);

        Session counselorUser = loginNewUser(uniquePhone("136"));
        long counselorId = insertCounselor(counselorUser.userId(), "钱包测试咨询师");
        Session normalUser = loginNewUser(uniquePhone("137"));

        // 2. 完成订单结算：微信 20000/20% → 16000 入微信余额；非微信 5000/20% → 4000 入平台余额
        long wxOrder = insertCompletedOrder(counselorUser.userId(), counselorId, 20000, 2000, "WECHAT");
        long aliOrder = insertCompletedOrder(counselorUser.userId(), counselorId, 5000, 2000, "ALIPAY");
        // 全量 IT 共享库时其他用例可能遗留可结算订单：首批至少结算本用例 2 笔，随后再次扫描必须幂等为 0
        assertTrue(walletService.scanSettlement() >= 2);
        assertEquals(0, walletService.scanSettlement());
        Map<String, Object> acc = account(counselorId);
        assertEquals(4000, num(acc, "platform_balance_cent"));
        assertEquals(16000, num(acc, "wechat_balance_cent"));
        assertEquals(0, num(acc, "frozen_cent"));
        assertEquals(16000L, j().queryForObject("SELECT counselor_income_cent FROM service_order WHERE id = ?", Long.class, wxOrder));
        assertEquals(4000L, j().queryForObject("SELECT counselor_income_cent FROM service_order WHERE id = ?", Long.class, aliOrder));
        assertEquals(2, j().queryForObject("SELECT COUNT(*) FROM wallet_transaction WHERE order_id IN (?, ?) AND biz_type = 'SETTLEMENT_INCOME'", Integer.class, wxOrder, aliOrder));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM wallet_transaction WHERE idempotency_key = ?", Integer.class, "settle:" + wxOrder + ":INCOME"));

        // 3. GET /wallet
        HttpResponse<String> overview = send("GET", "/api/v1/app/wallet", null, counselorUser.token(), null);
        assertEquals(200, overview.statusCode(), overview.body());
        assertEquals(20000, ((Number) JsonPath.read(overview.body(), "$.data.totalBalanceCent")).intValue());
        assertEquals(16000, ((Number) JsonPath.read(overview.body(), "$.data.wechatBalanceCent")).intValue());
        assertEquals(4000, ((Number) JsonPath.read(overview.body(), "$.data.platformBalanceCent")).intValue());
        assertEquals(0, ((Number) JsonPath.read(overview.body(), "$.data.frozenCent")).intValue());

        // 非咨询师 403
        HttpResponse<String> forbidden = send("GET", "/api/v1/app/wallet", null, normalUser.token(), null);
        assertEquals(403, forbidden.statusCode(), forbidden.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(forbidden.body(), "$.code"));

        // 4. 提现 10000（默认优先平台不足 → 微信收付通余额），生成 PENDING 单并冻结
        HttpResponse<String> w1 = send("POST", "/api/v1/app/wallet/withdrawals", body(withdrawBody(10000)),
                counselorUser.token(), Map.of("Idempotency-Key", "it-k1"));
        assertEquals(200, w1.statusCode(), w1.body());
        assertEquals("PENDING", JsonPath.read(w1.body(), "$.data.status"));
        assertEquals("审核中", JsonPath.read(w1.body(), "$.data.statusLabel"));
        assertEquals("WECHAT", JsonPath.read(w1.body(), "$.data.balanceType"));
        assertEquals("**** **** **** 8888", JsonPath.read(w1.body(), "$.data.bankInfo.cardNoMasked"));
        assertEquals("139****1234", JsonPath.read(w1.body(), "$.data.bankInfo.reservedPhoneMasked"));
        long w1Id = ((Number) JsonPath.read(w1.body(), "$.data.withdrawalId")).longValue();
        String w1No = JsonPath.read(w1.body(), "$.data.withdrawNo");
        assertTrue(w1No.startsWith("WD"));

        acc = account(counselorId);
        assertEquals(4000, num(acc, "platform_balance_cent"));
        assertEquals(6000, num(acc, "wechat_balance_cent"));
        assertEquals(10000, num(acc, "frozen_cent"));
        String storedBank = j().queryForObject("SELECT bank_info FROM withdrawal WHERE id = ?", String.class, w1Id);
        assertFalse(storedBank.contains("6225880137778888"));
        assertFalse(storedBank.contains("13900001234"));
        assertTrue(storedBank.contains("cardNoCipher"));
        assertTrue(storedBank.contains("v1:"));

        // 5. 提现记录 + 收支明细
        HttpResponse<String> list = send("GET", "/api/v1/app/wallet/withdrawals", null, counselorUser.token(), null);
        assertEquals(200, list.statusCode(), list.body());
        assertEquals(1, ((Number) JsonPath.read(list.body(), "$.data.total")).intValue());
        assertEquals("审核中", JsonPath.read(list.body(), "$.data.items[0].statusLabel"));
        HttpResponse<String> txs = send("GET", "/api/v1/app/wallet/transactions", null, counselorUser.token(), null);
        assertEquals(200, txs.statusCode(), txs.body());
        assertEquals(3, ((Number) JsonPath.read(txs.body(), "$.data.total")).intValue());
        assertEquals("提现", JsonPath.read(txs.body(), "$.data.items[0].typeLabel"));
        assertEquals(-10000, ((Number) JsonPath.read(txs.body(), "$.data.items[0].amountCent")).intValue());
        assertEquals("审核中", JsonPath.read(txs.body(), "$.data.items[0].statusLabel"));
        HttpResponse<String> txWechat = send("GET", "/api/v1/app/wallet/transactions?balanceType=WECHAT", null, counselorUser.token(), null);
        assertEquals(2, ((Number) JsonPath.read(txWechat.body(), "$.data.total")).intValue());

        // 6. 银行卡信息不完整 → 400 COMMON_PARAM_INVALID，不生成提现单 / 不冻结
        Map<String, Object> noBank = new LinkedHashMap<>();
        noBank.put("amountCent", 1000);
        HttpResponse<String> bad = send("POST", "/api/v1/app/wallet/withdrawals", body(noBank), counselorUser.token(), null);
        assertEquals(400, bad.statusCode(), bad.body());
        assertEquals("COMMON_PARAM_INVALID", JsonPath.read(bad.body(), "$.code"));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM withdrawal WHERE counselor_id = ?", Integer.class, counselorId));
        assertEquals(10000, num(account(counselorId), "frozen_cent"));

        // 7. 单审放款：10000 < 50000 → 一名审核人通过即 PAID，核销冻结
        Map<String, Object> paid = walletService.review(9001L, w1Id, "APPROVE", null, null);
        assertEquals("PAID", paid.get("status"));
        assertEquals("提现成功", paid.get("statusLabel"));
        acc = account(counselorId);
        assertEquals(6000, num(acc, "wechat_balance_cent"));
        assertEquals(0, num(acc, "frozen_cent"));
        Map<String, Object> w1Row = j().queryForMap("SELECT status, first_reviewer_id, channel_txn_no, paid_at FROM withdrawal WHERE id = ?", w1Id);
        assertEquals("PAID", w1Row.get("status"));
        assertEquals(9001L, ((Number) w1Row.get("first_reviewer_id")).longValue());
        assertTrue(String.valueOf(w1Row.get("channel_txn_no")).startsWith("PAYWD"));

        // 8. 再次完成大额订单 100000 → 微信 106000；提现 50000 → 需双人复核
        insertCompletedOrder(counselorUser.userId(), counselorId, 100000, 0, "WECHAT");
        assertEquals(1, walletService.scanSettlement());
        assertEquals(106000, num(account(counselorId), "wechat_balance_cent"));
        HttpResponse<String> w2 = send("POST", "/api/v1/app/wallet/withdrawals", body(withdrawBody(50000)), counselorUser.token(), null);
        assertEquals(200, w2.statusCode(), w2.body());
        assertEquals(true, JsonPath.read(w2.body(), "$.data.needSecondReview"));
        long w2Id = ((Number) JsonPath.read(w2.body(), "$.data.withdrawalId")).longValue();

        Map<String, Object> firstApprove = walletService.review(9001L, w2Id, "APPROVE", null, null);
        assertEquals("PENDING", firstApprove.get("status"));
        assertEquals("SECOND", firstApprove.get("reviewStage"));
        assertEquals(50000, num(account(counselorId), "frozen_cent"));
        assertEquals(56000, num(account(counselorId), "wechat_balance_cent"));

        var same = assertThrows(com.ruoyi.zhishan.common.ApiException.class,
                () -> walletService.review(9001L, w2Id, "APPROVE", null, null));
        assertEquals("WALLET_SAME_REVIEWER", same.errorCode());
        assertEquals(403, same.httpStatus());
        // 冲突异常在 @Transactional 方法中是否导致事务标记回滚？仅异常被测试捕获；下一条使用独立事务复核
        Map<String, Object> secondApprove = walletService.review(9002L, w2Id, "APPROVE", null, null);
        assertEquals("PAID", secondApprove.get("status"));
        acc = account(counselorId);
        assertEquals(56000, num(acc, "wechat_balance_cent"));
        assertEquals(0, num(acc, "frozen_cent"));
        Map<String, Object> w2Row = j().queryForMap("SELECT first_reviewer_id, second_reviewer_id, status FROM withdrawal WHERE id = ?", w2Id);
        assertEquals(9001L, ((Number) w2Row.get("first_reviewer_id")).longValue());
        assertEquals(9002L, ((Number) w2Row.get("second_reviewer_id")).longValue());

        // 9. 提现 1000（默认平台余额）→ 驳回填写原因，释放冻结并写退回流水
        HttpResponse<String> w3 = send("POST", "/api/v1/app/wallet/withdrawals", body(withdrawBody(1000)), counselorUser.token(), null);
        assertEquals(200, w3.statusCode(), w3.body());
        assertEquals("PLATFORM", JsonPath.read(w3.body(), "$.data.balanceType"));
        long w3Id = ((Number) JsonPath.read(w3.body(), "$.data.withdrawalId")).longValue();
        assertEquals(3000, num(account(counselorId), "platform_balance_cent"));
        assertEquals(1000, num(account(counselorId), "frozen_cent"));
        String w3No = j().queryForObject("SELECT withdraw_no FROM withdrawal WHERE id = ?", String.class, w3Id);
        var noReason = assertThrows(com.ruoyi.zhishan.common.ApiException.class,
                () -> walletService.review(9001L, w3Id, "REJECT", null, null));
        assertEquals("REVIEW_REASON_REQUIRED", noReason.errorCode());
        Map<String, Object> rejected = walletService.review(9001L, w3Id, "REJECT", "BANK_MISMATCH", "银行卡信息有误");
        assertEquals("REJECTED", rejected.get("status"));
        assertEquals("提现失败", rejected.get("statusLabel"));
        assertEquals("银行卡信息有误", rejected.get("rejectReason"));
        acc = account(counselorId);
        assertEquals(4000, num(acc, "platform_balance_cent"));
        assertEquals(0, num(acc, "frozen_cent"));
        assertEquals(1, j().queryForObject("SELECT COUNT(*) FROM wallet_transaction WHERE idempotency_key = ?", Integer.class,
                "withdraw:" + w3No + ":release"));

        // 10. Idempotency-Key 重放返回原提现单，不重复冻结；新申请第 4 次被每小时 3 次限流拦截
        HttpResponse<String> replay = send("POST", "/api/v1/app/wallet/withdrawals", body(withdrawBody(10000)),
                counselorUser.token(), Map.of("Idempotency-Key", "it-k1"));
        assertEquals(200, replay.statusCode(), replay.body());
        assertEquals(w1Id, ((Number) JsonPath.read(replay.body(), "$.data.withdrawalId")).longValue());
        assertEquals("PAID", JsonPath.read(replay.body(), "$.data.status"));
        assertEquals(3, j().queryForObject("SELECT COUNT(*) FROM withdrawal WHERE counselor_id = ?", Integer.class, counselorId));
        HttpResponse<String> limited = send("POST", "/api/v1/app/wallet/withdrawals", body(withdrawBody(1000)),
                counselorUser.token(), Map.of("Idempotency-Key", "it-k4"));
        assertEquals(429, limited.statusCode(), limited.body());
        assertEquals("COMMON_RATE_LIMITED", JsonPath.read(limited.body(), "$.code"));
        assertEquals(3, j().queryForObject("SELECT COUNT(*) FROM withdrawal WHERE counselor_id = ?", Integer.class, counselorId));
        assertEquals(4000, num(account(counselorId), "platform_balance_cent"));

        // 流水排序与状态：最新为提现退回（已退回），且驳回的提现流水状态为提现失败
        HttpResponse<String> finalTx = send("GET", "/api/v1/app/wallet/transactions", null, counselorUser.token(), null);
        assertEquals(200, finalTx.statusCode(), finalTx.body());
        assertEquals("提现退回", JsonPath.read(finalTx.body(), "$.data.items[0].typeLabel"));
        assertEquals("已退回", JsonPath.read(finalTx.body(), "$.data.items[0].statusLabel"));
    }
}
