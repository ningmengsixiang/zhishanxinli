package com.ruoyi.zhishan.evaluation;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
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

/**
 * M5 评价接口（TK-031）：
 * API-ORDER-11 提交评价（POST /orders/{id}/evaluation）、
 * API-ORDER-12 咨询师回复评价（POST /evaluations/{id}/reply，≤500 字仅一次）、
 * API-ORDER-13 咨询师评价列表（GET /counselors/{id}/evaluations?cursor=e:<offset>）。
 */
@RestController
@RequestMapping("/api/v1/app")
public class EvaluationController {
    private final OrderEvaluationService service;

    public EvaluationController(OrderEvaluationService service) {
        this.service = service;
    }

    /** API-ORDER-11：提交评价（rating 1-5 / tags / content ≤500 字 / anonymous）。 */
    @PostMapping("/orders/{id}/evaluation")
    public ApiResponse<Map<String, Object>> submit(@PathVariable("id") long id,
                                                   @RequestBody(required = false) Map<String, Object> body,
                                                   HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(service.submit(ctx.userId(), id, body), WebSupport.trace(http));
    }

    /** API-ORDER-12：咨询师回复评价（content ≤500 字，仅一次）。 */
    @PostMapping("/evaluations/{id}/reply")
    public ApiResponse<Map<String, Object>> reply(@PathVariable("id") long id,
                                                  @RequestBody(required = false) Map<String, Object> body,
                                                  HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(service.reply(ctx.userId(), id, body), WebSupport.trace(http));
    }

    /** API-ORDER-13：咨询师评价列表（cursor=e:<offset>，含平均分 / 总数 / 好评·中评·差评）。 */
    @GetMapping("/counselors/{id}/evaluations")
    public ApiResponse<Map<String, Object>> list(@PathVariable("id") long id,
                                                 @RequestParam(value = "cursor", required = false) String cursor,
                                                 HttpServletRequest http) {
        return ApiResponse.ok(service.list(id, cursor), WebSupport.trace(http));
    }
}