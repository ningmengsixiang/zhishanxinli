package com.ruoyi.zhishan.order;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 支付回调入口（TK-017；API-PAY-01）：/api/v1/payments/callback/{channel}。
 * 公开路径（不校验登录 token），以回调验签（PaymentSigner）作为身份校验；按 callback_no 幂等重放。
 */
@RestController
@RequestMapping("/api/v1/payments/callback")
public class PaymentCallbackController {
    private final PaymentService payments;

    public PaymentCallbackController(PaymentService payments) {
        this.payments = payments;
    }

    @PostMapping("/{channel}")
    public ApiResponse<Map<String, Object>> callback(@PathVariable("channel") String channel,
                                                     @RequestBody(required = false) Map<String, Object> body,
                                                     HttpServletRequest http) {
        return ApiResponse.ok(payments.callback(channel, body), WebSupport.trace(http));
    }
}