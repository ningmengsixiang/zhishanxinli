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

/** M11 用户与咨询师管理（TK-043）：API-ADMIN-04~08。 */
@RestController
@RequestMapping("/admin")
public class AdminAccountController {
    private final AdminAccountService service;

    public AdminAccountController(AdminAccountService service) {
        this.service = service;
    }

    @GetMapping("/users")
    public ApiResponse<Map<String, Object>> users(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "phoneSuffix", required = false) String phoneSuffix,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "page", required = false) String page,
            HttpServletRequest http) {
        return ApiResponse.ok(service.listUsers(keyword, phoneSuffix, status, page), WebSupport.trace(http));
    }

    @GetMapping("/users/{id}")
    public ApiResponse<Map<String, Object>> userDetail(@PathVariable("id") long id, HttpServletRequest http) {
        return ApiResponse.ok(service.userDetail(id), WebSupport.trace(http));
    }

    @PostMapping("/users/{id}/status")
    public ApiResponse<Map<String, Object>> userStatus(@PathVariable("id") long id,
                                                       @RequestBody(required = false) Map<String, Object> body,
                                                       HttpServletRequest http) {
        return ApiResponse.ok(service.userStatus(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    @GetMapping("/counselors")
    public ApiResponse<Map<String, Object>> counselors(
            @RequestParam(value = "certType", required = false) String certType,
            @RequestParam(value = "accountStatus", required = false) String accountStatus,
            @RequestParam(value = "page", required = false) String page,
            HttpServletRequest http) {
        return ApiResponse.ok(service.listCounselors(certType, accountStatus, page), WebSupport.trace(http));
    }

    @GetMapping("/counselors/{id}")
    public ApiResponse<Map<String, Object>> counselorDetail(@PathVariable("id") long id, HttpServletRequest http) {
        return ApiResponse.ok(service.counselorDetail(id), WebSupport.trace(http));
    }

    @PostMapping("/counselors/{id}/restrict")
    public ApiResponse<Map<String, Object>> counselorRestrict(@PathVariable("id") long id,
                                                              @RequestBody(required = false) Map<String, Object> body,
                                                              HttpServletRequest http) {
        return ApiResponse.ok(service.counselorRestrict(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }
}
