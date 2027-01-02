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

/** M11 审核队列（TK-044）：API-ADMIN-09/10/11。 */
@RestController
@RequestMapping("/admin")
public class AdminReviewController {
    private final AdminReviewService service;

    public AdminReviewController(AdminReviewService service) {
        this.service = service;
    }

    @GetMapping("/reviews")
    public ApiResponse<Map<String, Object>> reviews(
            @RequestParam(value = "targetType", required = false) String targetType,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "page", required = false) String page,
            @RequestParam(value = "type", required = false) String type,
            @RequestParam(value = "id", required = false) String id,
            HttpServletRequest http) {
        return ApiResponse.ok(service.list(targetType, status, page, type, id), WebSupport.trace(http));
    }

    @GetMapping("/reviews/{id}")
    public ApiResponse<Map<String, Object>> reviewDetail(@PathVariable("id") String id, HttpServletRequest http) {
        return ApiResponse.ok(service.detail(id), WebSupport.trace(http));
    }

    @PostMapping("/reviews/{id}/decision")
    public ApiResponse<Map<String, Object>> reviewDecision(@PathVariable("id") String id,
                                                           @RequestBody(required = false) Map<String, Object> body,
                                                           HttpServletRequest http) {
        return ApiResponse.ok(service.decide(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }
}
