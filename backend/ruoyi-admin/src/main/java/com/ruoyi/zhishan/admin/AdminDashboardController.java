package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** M11 管理工作台接口（TK-042 / TK-050）：API-ADMIN-03 GET /admin/dashboard（待办 + 区间指标 + 专项看板）。 */
@RestController
@RequestMapping("/admin")
public class AdminDashboardController {
    private final AdminDashboardService dashboard;

    public AdminDashboardController(AdminDashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping("/dashboard")
    public ApiResponse<Map<String, Object>> dashboard(
            @RequestParam(value = "type", required = false) String type,
            @RequestParam(value = "urgency", required = false) String urgency,
            @RequestParam(value = "range", required = false) String range,
            @RequestParam(value = "from", required = false) String from,
            @RequestParam(value = "to", required = false) String to,
            @RequestParam(value = "bizType", required = false) String bizType,
            @RequestParam(value = "serviceMode", required = false) String serviceMode,
            @RequestParam(value = "channel", required = false) String channel,
            HttpServletRequest http) {
        return ApiResponse.ok(dashboard.dashboard(type, urgency, range, from, to, bizType, serviceMode, channel), WebSupport.trace(http));
    }
}
