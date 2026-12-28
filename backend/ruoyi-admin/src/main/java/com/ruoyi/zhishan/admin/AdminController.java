package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * M11 管理端底座接口（TK-041）：API-ADMIN-01/02（登录/退出/me）、API-ADMIN-30（审计日志）、
 * API-ADMIN-31（管理员账号）、API-ADMIN-32（角色与权限矩阵）。
 */
@RestController
@RequestMapping("/admin")
public class AdminController {
    private final AdminService admin;

    public AdminController(AdminService admin) {
        this.admin = admin;
    }

    @PostMapping("/auth/login")
    public ApiResponse<Map<String, Object>> login(@RequestBody(required = false) Map<String, Object> body,
                                                   HttpServletRequest http) {
        return ApiResponse.ok(admin.login(body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    @PostMapping("/auth/logout")
    public ApiResponse<Map<String, Object>> logout(HttpServletRequest http) {
        return ApiResponse.ok(admin.logout(WebSupport.trace(http)), WebSupport.trace(http));
    }

    @GetMapping("/auth/me")
    public ApiResponse<Map<String, Object>> me(HttpServletRequest http) {
        return ApiResponse.ok(admin.me(), WebSupport.trace(http));
    }

    @GetMapping("/audit-logs")
    public ApiResponse<Map<String, Object>> auditLogs(@RequestParam(value = "action", required = false) String action,
                                                       @RequestParam(value = "adminName", required = false) String adminName,
                                                       @RequestParam(value = "cursor", required = false) String cursor,
                                                       HttpServletRequest http) {
        return ApiResponse.ok(admin.listAudits(action, adminName, cursor), WebSupport.trace(http));
    }

    @GetMapping("/admins")
    public ApiResponse<Map<String, Object>> listAdmins(@RequestParam(value = "cursor", required = false) String cursor,
                                                        HttpServletRequest http) {
        return ApiResponse.ok(admin.listAdmins(cursor), WebSupport.trace(http));
    }

    @PostMapping("/admins")
    public ApiResponse<Map<String, Object>> createAdmin(@RequestBody(required = false) Map<String, Object> body,
                                                         HttpServletRequest http) {
        return ApiResponse.ok(admin.createAdmin(body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    @PostMapping("/admins/{id}/status")
    public ApiResponse<Map<String, Object>> updateAdminStatus(@PathVariable("id") long id,
                                                               @RequestBody(required = false) Map<String, Object> body,
                                                               HttpServletRequest http) {
        return ApiResponse.ok(admin.updateAdminStatus(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    @GetMapping("/roles")
    public ApiResponse<Map<String, Object>> listRoles(@RequestParam(value = "cursor", required = false) String cursor,
                                                       HttpServletRequest http) {
        return ApiResponse.ok(admin.listRoles(cursor), WebSupport.trace(http));
    }

    @PostMapping("/roles")
    public ApiResponse<Map<String, Object>> createRole(@RequestBody(required = false) Map<String, Object> body,
                                                        HttpServletRequest http) {
        return ApiResponse.ok(admin.createRole(body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    @PutMapping("/roles/{id}/permissions")
    public ApiResponse<Map<String, Object>> updateRolePermissions(@PathVariable("id") long id,
                                                                   @RequestBody(required = false) Map<String, Object> body,
                                                                   HttpServletRequest http) {
        return ApiResponse.ok(admin.updateRolePermissions(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }
}