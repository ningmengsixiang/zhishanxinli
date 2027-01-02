package com.ruoyi.zhishan.feedback;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AccessGuard;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.auth.AuthContextHolder;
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
 * M11-TK056 意见反馈与关于我们（PRD 5.16 / TC-099）：
 * - POST /api/v1/app/feedback 提交意见反馈或投诉建议
 * - GET  /api/v1/app/feedback 反馈记录（仅本人，分页）
 * - GET  /api/v1/app/feedback/{id} 反馈记录详情（仅本人）
 * - GET  /api/v1/app/about 关于我们与帮助入口
 * 说明：API-001（1.0.0 冻结）无意见反馈 / 关于我们 op，本组接口为运行期补充，见 DCF-030。
 */
@RestController
@RequestMapping("/api/v1/app")
public class FeedbackController {
    private final FeedbackService feedback;

    public FeedbackController(FeedbackService feedback) {
        this.feedback = feedback;
    }

    @PostMapping("/feedback")
    public ApiResponse<Map<String, Object>> submit(@RequestBody(required = false) Map<String, Object> body,
                                                   HttpServletRequest http) {
        AuthContext ctx = selfContext();
        return ApiResponse.ok(feedback.submit(ctx.userId(), body), trace(http));
    }

    @GetMapping("/feedback")
    public ApiResponse<Map<String, Object>> list(@RequestParam(required = false) String page, HttpServletRequest http) {
        AuthContext ctx = selfContext();
        return ApiResponse.ok(feedback.list(ctx.userId(), page), trace(http));
    }

    @GetMapping("/feedback/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable String id, HttpServletRequest http) {
        AuthContext ctx = selfContext();
        return ApiResponse.ok(feedback.detail(ctx.userId(), id), trace(http));
    }

    @GetMapping("/about")
    public ApiResponse<Map<String, Object>> about(HttpServletRequest http) {
        AuthContext ctx = selfContext();
        return ApiResponse.ok(feedback.about(ctx.userId()), trace(http));
    }

    private static AuthContext selfContext() {
        AuthContext ctx = AuthContextHolder.require();
        AccessGuard.requireOwner(ctx, ctx.userId());
        return ctx;
    }

    private static String trace(HttpServletRequest http) {
        Object value = http.getAttribute(TraceIdFilter.ATTRIBUTE);
        return value == null ? "" : value.toString();
    }
}