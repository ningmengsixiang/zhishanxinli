package com.ruoyi.zhishan.order;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 咨询订单接口（TK-016 / TK-018 / TK-019 / TK-020 / TK-021）：
 * API-ORDER-01 创建订单、02 发起支付、03 订单列表、04 订单详情、05 取消订单、06 确认接单、07 拒单、08 追加预约。
 */
@RestController
@RequestMapping("/api/v1/app")
public class OrderController {
    private final OrderService orders;
    private final PaymentService payments;
    private final OrderQueryService queries;

    public OrderController(OrderService orders, PaymentService payments, OrderQueryService queries) {
        this.orders = orders;
        this.payments = payments;
        this.queries = queries;
    }

    /** API-ORDER-01：选时段提交订单（同用户+同时段/同 Idempotency-Key 重复提交返回 ORDER_IDEMPOTENT_REPLAY）。 */
    @PostMapping("/consult-orders")
    public ApiResponse<Map<String, Object>> create(@RequestBody(required = false) Map<String, Object> body,
                                                   @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                                   HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(orders.createOrder(ctx.userId(), body, idempotencyKey), WebSupport.trace(http));
    }

    /** API-ORDER-02：发起支付（返回支付参数串 payParams 与过期时间 expireAt）。 */
    @PostMapping("/orders/{id}/pay")
    public ApiResponse<Map<String, Object>> pay(@PathVariable("id") long id,
                                                @RequestBody(required = false) Map<String, Object> body,
                                                HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        Object channel = body == null ? null : body.get("channel");
        return ApiResponse.ok(payments.payParams(ctx.userId(), id, channel == null ? null : String.valueOf(channel)),
                WebSupport.trace(http));
    }

    /** API-ORDER-03：我的订单列表（type / tab / cursor；咨询师视角附加 role=COUNSELOR，二级 tab 用 subTab）。 */
    @GetMapping("/orders")
    public ApiResponse<Map<String, Object>> list(@RequestParam(value = "type", required = false) String type,
                                                 @RequestParam(value = "tab", required = false) String tab,
                                                 @RequestParam(value = "cursor", required = false) String cursor,
                                                 @RequestParam(value = "role", required = false) String role,
                                                 @RequestParam(value = "subTab", required = false) String subTab,
                                                 HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(queries.list(ctx.userId(), role, type, tab, subTab, cursor), WebSupport.trace(http));
    }

    /** API-ORDER-04：订单详情（仅订单用户或该单咨询师本人可查看）。 */
    @GetMapping("/orders/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable("id") long id, HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(queries.detail(ctx.userId(), id), WebSupport.trace(http));
    }

    /** API-ORDER-05：用户取消订单（待付款直接取消；待确认/待咨询距开始 >24h 自助取消并全额退款，<24h 需协商）。 */
    @PostMapping("/orders/{id}/cancel")
    public ApiResponse<Map<String, Object>> cancel(@PathVariable("id") long id,
                                                   @RequestBody(required = false) Map<String, Object> body,
                                                   HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        Object reason = body == null ? null : body.get("reason");
        return ApiResponse.ok(orders.cancel(ctx.userId(), id, reason == null ? null : String.valueOf(reason)),
                WebSupport.trace(http));
    }

    /** API-ORDER-06：咨询师确认接单（待确认→待咨询、预约确认、创建订单会话、通知用户）。 */
    @PostMapping("/consult-orders/{id}/confirm")
    public ApiResponse<Map<String, Object>> confirm(@PathVariable("id") long id, HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(orders.confirm(ctx.userId(), id), WebSupport.trace(http));
    }

    /** API-ORDER-07：咨询师拒单（必填原因 → 已取消 + 全额退款 + 释放时段 + 通知双方）。 */
    @PostMapping("/consult-orders/{id}/reject")
    public ApiResponse<Map<String, Object>> reject(@PathVariable("id") long id,
                                                   @RequestBody(required = false) Map<String, Object> body,
                                                   HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        Object reasonCode = body == null ? null : body.get("reasonCode");
        Object reason = body == null ? null : body.get("reason");
        return ApiResponse.ok(orders.reject(ctx.userId(), id,
                        reasonCode == null ? null : String.valueOf(reasonCode),
                        reason == null ? null : String.valueOf(reason)),
                WebSupport.trace(http));
    }

    /** API-ORDER-08：多次订单追加预约（待咨询状态、剩余次数 >0、时段可用）。 */
    @PostMapping("/consult-orders/{id}/appointments")
    public ApiResponse<Map<String, Object>> addAppointment(@PathVariable("id") long id,
                                                           @RequestBody(required = false) Map<String, Object> body,
                                                           HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        Object slotId = body == null ? null : body.get("slotId");
        Long parsed = null;
        if (slotId instanceof Number n) parsed = n.longValue();
        else if (slotId != null) {
            try {
                parsed = Long.parseLong(String.valueOf(slotId).trim());
            } catch (NumberFormatException ignored) {
                parsed = null;
            }
        }
        return ApiResponse.ok(orders.addAppointment(ctx.userId(), id, parsed), WebSupport.trace(http));
    }
}