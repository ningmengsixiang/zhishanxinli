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

/** 管理端倾听服务包管理（时长/价格/上下架）。 */
@RestController
@RequestMapping("/admin")
public class AdminListeningPackageController {
    private final AdminListeningPackageService service;

    public AdminListeningPackageController(AdminListeningPackageService service) {
        this.service = service;
    }

    @GetMapping("/listening-packages")
    public ApiResponse<Map<String, Object>> list(@RequestParam(value = "keyword", required = false) String keyword,
                                                 @RequestParam(value = "status", required = false) String status,
                                                 @RequestParam(value = "cursor", required = false) String cursor,
                                                 HttpServletRequest http) {
        return ApiResponse.ok(service.list(keyword, status, cursor), WebSupport.trace(http));
    }

    @PostMapping("/listening-packages/{id}/status")
    public ApiResponse<Map<String, Object>> updateStatus(@PathVariable("id") long id,
                                                         @RequestBody(required = false) Map<String, Object> body,
                                                         HttpServletRequest http) {
        return ApiResponse.ok(service.updateStatus(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }
}
