package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** M11-TK048 提现审核、财务对账与受控导出：API-ADMIN-24~27。 */
@RestController
@RequestMapping("/admin")
public class AdminFinanceController {
    private final AdminFinanceService service;

    public AdminFinanceController(AdminFinanceService service) {
        this.service = service;
    }

    /** API-ADMIN-24：提现列表（status / timeRange / page；补充 minAmountCent / maxAmountCent 金额区间）。 */
    @GetMapping("/withdrawals")
    public ApiResponse<Map<String, Object>> withdrawals(
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "timeRange", required = false) String timeRange,
            @RequestParam(value = "page", required = false) String page,
            @RequestParam(value = "minAmountCent", required = false) String minAmountCent,
            @RequestParam(value = "maxAmountCent", required = false) String maxAmountCent,
            HttpServletRequest http) {
        return ApiResponse.ok(service.listWithdrawals(status, timeRange, page, minAmountCent, maxAmountCent),
                WebSupport.trace(http));
    }

    /** API-ADMIN-24：提现详情（id 支持数字或提现单号；脱敏银行卡、钱包余额/流水/历史提现）。 */
    @GetMapping("/withdrawals/{id}")
    public ApiResponse<Map<String, Object>> withdrawalDetail(@PathVariable("id") String id, HttpServletRequest http) {
        return ApiResponse.ok(service.withdrawalDetail(id), WebSupport.trace(http));
    }

    /** API-ADMIN-25：提现审核 / 复核（APPROVE / REJECT）。 */
    @PostMapping("/withdrawals/{id}/review")
    public ApiResponse<Map<String, Object>> reviewWithdrawal(@PathVariable("id") String id,
                                                             @RequestBody(required = false) Map<String, Object> body,
                                                             HttpServletRequest http) {
        return ApiResponse.ok(service.reviewWithdrawal(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    /** API-ADMIN-26：财务对账报表（period=yyyy-MM-dd / yyyy-MM，channel=ALL/WECHAT/ALIPAY）。 */
    @GetMapping("/finance/reconciliation")
    public ApiResponse<Map<String, Object>> reconciliation(
            @RequestParam(value = "period", required = false) String period,
            @RequestParam(value = "channel", required = false) String channel,
            HttpServletRequest http) {
        return ApiResponse.ok(service.reconciliation(period, channel), WebSupport.trace(http));
    }

    /** API-ADMIN-27：受控导出（reportType=DASHBOARD/RECONCILIATION/REVIEW_STATS，必填 reason）。 */
    @PostMapping("/exports")
    public ApiResponse<Map<String, Object>> exports(@RequestBody(required = false) Map<String, Object> body,
                                                    HttpServletRequest http) {
        return ApiResponse.ok(service.export(body, WebSupport.trace(http)), WebSupport.trace(http));
    }
}