package com.ruoyi.zhishan.wallet;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * M7 钱包接口（TK-036 / TK-037）：
 * API-WALLET-01 我的钱包总览（GET /wallet）、
 * API-WALLET-02 提现申请（POST /wallet/withdrawals）、
 * API-WALLET-03 收支明细（GET /wallet/transactions）、
 * API-WALLET-04 提现记录（GET /wallet/withdrawals）。
 */
@RestController
@RequestMapping("/api/v1/app")
public class WalletController {
    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    /** API-WALLET-01：两个余额、冻结金额、最低提现金额与双人复核阈值。 */
    @GetMapping("/wallet")
    public ApiResponse<Map<String, Object>> overview(HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(walletService.overview(ctx.userId()), WebSupport.trace(http));
    }

    /** API-WALLET-02：提现申请（amountCent + bankInfo{bankName,accountName,cardNo,reservedPhone}；可选 balanceType）。 */
    @PostMapping("/wallet/withdrawals")
    public ApiResponse<Map<String, Object>> createWithdrawal(
            @RequestBody(required = false) Map<String, Object> body,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(walletService.createWithdrawal(ctx.userId(), body, idempotencyKey), WebSupport.trace(http));
    }

    /** API-WALLET-04：提现记录（cursor=w:<offset>）。 */
    @GetMapping("/wallet/withdrawals")
    public ApiResponse<Map<String, Object>> withdrawals(
            @RequestParam(value = "cursor", required = false) String cursor,
            HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(walletService.withdrawals(ctx.userId(), cursor), WebSupport.trace(http));
    }

    /** API-WALLET-03：收支明细（cursor=t:<offset>；balanceType=PLATFORM/WECHAT）。 */
    @GetMapping("/wallet/transactions")
    public ApiResponse<Map<String, Object>> transactions(
            @RequestParam(value = "cursor", required = false) String cursor,
            @RequestParam(value = "balanceType", required = false) String balanceType,
            HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(walletService.transactions(ctx.userId(), cursor, balanceType), WebSupport.trace(http));
    }
}
