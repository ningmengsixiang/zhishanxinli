package com.ruoyi.zhishan.listen;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * M6 倾听接口（TK-032 ~ TK-035）：
 * API-LISTEN-01 倾诉列表与筛选（GET /listening/counselors）、
 * API-LISTEN-02 倾诉师详情与服务包（GET /listening/counselors/{id}）、
 * API-LISTEN-03 发起倾诉（POST /listening-orders）、
 * API-LISTEN-04 倾听师派单记录（GET /counselor/dispatch-records）、
 * API-LISTEN-05 接单（POST /dispatch/{id}/accept）。
 */
@RestController
@RequestMapping("/api/v1/app")
public class ListeningController {
    private final ListeningCatalogService catalog;
    private final ListeningOrderService orders;
    private final ListeningPackageService packages;

    /** 单测兼容构造（不测服务包路由时传 null）。 */
    public ListeningController(ListeningCatalogService catalog, ListeningOrderService orders) {
        this(catalog, orders, null);
    }

    @Autowired
    public ListeningController(ListeningCatalogService catalog, ListeningOrderService orders, ListeningPackageService packages) {
        this.catalog = catalog;
        this.orders = orders;
        this.packages = packages;
    }

    /** API-LISTEN-01：倾诉列表与筛选（sort / gender / ageRange / specialties / cursor=l:<offset>）。 */
    @GetMapping("/listening/counselors")
    public ApiResponse<Map<String, Object>> list(
            @RequestParam(value = "sort", required = false) String sort,
            @RequestParam(value = "gender", required = false) String gender,
            @RequestParam(value = "ageRange", required = false) String ageRange,
            @RequestParam(value = "specialties", required = false) String specialties,
            @RequestParam(value = "cursor", required = false) String cursor,
            HttpServletRequest http) {
        WebSupport.currentUser();
        return ApiResponse.ok(catalog.list(sort, gender, ageRange, specialties, cursor), WebSupport.trace(http));
    }

    /** API-LISTEN-02：倾诉师详情（简介、资质、服务包、评价列表）。 */
    @GetMapping("/listening/counselors/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable("id") long id, HttpServletRequest http) {
        WebSupport.currentUser();
        return ApiResponse.ok(catalog.detail(id), WebSupport.trace(http));
    }

    /** API-LISTEN-03：发起倾诉（packageId + serviceMode ∈ TEXT/VOICE/VIDEO；0 元公益包直接派单，付费包进入待付款）。 */
    @PostMapping("/listening-orders")
    public ApiResponse<Map<String, Object>> create(
            @RequestBody(required = false) Map<String, Object> body,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(orders.createOrder(ctx.userId(), body, idempotencyKey), WebSupport.trace(http));
    }

    /** API-LISTEN-04：倾听师派单记录（status / cursor=d:<offset>）。 */
    @GetMapping("/counselor/dispatch-records")
    public ApiResponse<Map<String, Object>> dispatchRecords(
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "cursor", required = false) String cursor,
            HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(orders.dispatchRecords(ctx.userId(), status, cursor), WebSupport.trace(http));
    }

    /** API-LISTEN-05：倾听师接单（WAITING → ACCEPTED；订单 PENDING_SERVE → SERVING 并创建会话开始计时）。 */
    @PostMapping("/dispatch/{id}/accept")
    public ApiResponse<Map<String, Object>> accept(@PathVariable("id") long id, HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(orders.accept(ctx.userId(), id), WebSupport.trace(http));
    }

    /** API-LISTEN-06：倾听师我的服务包列表（含下架，用于管理时长/价格）。 */
    @GetMapping("/counselor/listening-packages")
    public ApiResponse<Map<String, Object>> listPackages(HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(packages.list(ctx.userId()), WebSupport.trace(http));
    }

    /** API-LISTEN-07：新建倾听服务包（name / durationMin / priceCent / isWelfare / status）。 */
    @PostMapping("/counselor/listening-packages")
    public ApiResponse<Map<String, Object>> createPackage(@RequestBody(required = false) Map<String, Object> body,
                                                          HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(packages.create(ctx.userId(), body), WebSupport.trace(http));
    }

    /** API-LISTEN-08：修改倾听服务包（时长/价格/上下架）。 */
    @PatchMapping("/counselor/listening-packages/{id}")
    public ApiResponse<Map<String, Object>> updatePackage(@PathVariable("id") long id,
                                                          @RequestBody(required = false) Map<String, Object> body,
                                                          HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(packages.update(ctx.userId(), id, body), WebSupport.trace(http));
    }
}