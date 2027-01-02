package com.ruoyi.zhishan.counselor;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 咨询师认证（TK-008 / API-COUNSELOR-12-GET、API-COUNSELOR-12-POST；PRD 5.1）。 */
@RestController
@RequestMapping("/api/v1/app/counselor/certifications")
public class CounselorCertificationController {
    private final CounselorCertificationService certifications;

    public CounselorCertificationController(CounselorCertificationService certifications) {
        this.certifications = certifications;
    }

    /** API-COUNSELOR-12-GET：六类认证状态（可选 type 过滤）。 */
    @GetMapping
    public ApiResponse<Map<String, Object>> list(@RequestParam(value = "type", required = false) String type,
                                                 HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(certifications.list(ctx.userId(), type), WebSupport.trace(http));
    }

    /** API-COUNSELOR-12-POST：提交实名 / 职业认证（body: {type, payload}）。 */
    @PostMapping
    public ApiResponse<Map<String, Object>> submit(@RequestBody(required = false) Map<String, Object> req,
                                                   HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(certifications.submit(ctx.userId(), req), WebSupport.trace(http));
    }
}