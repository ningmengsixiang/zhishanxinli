package com.ruoyi.zhishan.counselor;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 专业信息 / 执业档案（TK-009 / API-COUNSELOR-13-GET、API-COUNSELOR-13-PATCH；PRD 5.8–5.10、5.15）。 */
@RestController
@RequestMapping("/api/v1/app/counselor/profile")
public class CounselorProfileController {
    private final CounselorProfileService profiles;

    public CounselorProfileController(CounselorProfileService profiles) {
        this.profiles = profiles;
    }

    /** API-COUNSELOR-13-GET：专业信息、执业档案、数据卡、我的（category 可选）。 */
    @GetMapping
    public ApiResponse<Map<String, Object>> get(@RequestParam(value = "category", required = false) String category,
                                                HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(profiles.get(ctx.userId(), category), WebSupport.trace(http));
    }

    /** API-COUNSELOR-13-PATCH：新增 / 修改条目与档案（body: {category, id?, payload}）。 */
    @PatchMapping
    public ApiResponse<Map<String, Object>> save(@RequestBody(required = false) Map<String, Object> req,
                                                 HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(profiles.save(ctx, req), WebSupport.trace(http));
    }
}