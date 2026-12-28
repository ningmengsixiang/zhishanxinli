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

/** M11-TK046 订单/退款/派单管理：API-ADMIN-16~19。 */
@RestController
@RequestMapping("/admin")
public class AdminOrderController {
    private final AdminOrderService service;

    public AdminOrderController(AdminOrderService service) {
        this.service = service;
    }

    @GetMapping("/orders")
    public ApiResponse<Map<String, Object>> orders(@RequestParam(value = "orderNo", required = false) String orderNo,
                                                   @RequestParam(value = "type", required = false) String type,
                                                   @RequestParam(value = "status", required = false) String status,
                                                   @RequestParam(value = "phoneSuffix", required = false) String phoneSuffix,
                                                   @RequestParam(value = "page", required = false) String page,
                                                   HttpServletRequest http) {
        return ApiResponse.ok(service.listOrders(orderNo, type, status, phoneSuffix, page), WebSupport.trace(http));
    }

    @GetMapping("/orders/{id}")
    public ApiResponse<Map<String, Object>> orderDetail(@PathVariable("id") String id, HttpServletRequest http) {
        return ApiResponse.ok(service.orderDetail(id), WebSupport.trace(http));
    }

    @PostMapping("/refunds")
    public ApiResponse<Map<String, Object>> createRefund(@RequestBody(required = false) Map<String, Object> body,
                                                         HttpServletRequest http) {
        return ApiResponse.ok(service.createRefund(body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    @PostMapping("/refunds/{id}/review")
    public ApiResponse<Map<String, Object>> reviewRefund(@PathVariable("id") long id,
                                                         @RequestBody(required = false) Map<String, Object> body,
                                                         HttpServletRequest http) {
        return ApiResponse.ok(service.reviewRefund(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    @GetMapping("/dispatch-records")
    public ApiResponse<Map<String, Object>> dispatchRecords(@RequestParam(value = "status", required = false) String status,
                                                            @RequestParam(value = "counselorId", required = false) String counselorId,
                                                            @RequestParam(value = "timeRange", required = false) String timeRange,
                                                            @RequestParam(value = "page", required = false) String page,
                                                            HttpServletRequest http) {
        return ApiResponse.ok(service.listDispatchRecords(status, counselorId, timeRange, page), WebSupport.trace(http));
    }
}
