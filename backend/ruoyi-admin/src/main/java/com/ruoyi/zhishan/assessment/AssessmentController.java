package com.ruoyi.zhishan.assessment;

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
 * M9 在线测评接口（TK-039）：
 * API-ASSESS-01 测评列表与详情（GET /assessments、GET /assessments/{id}）、
 * API-ASSESS-02 创建测评订单并支付（POST /assessment-orders）、
 * API-ASSESS-03 提交答案生成报告（POST /assessment-orders/{id}/submit；answers 传部分题目即保存断点并返回当前进度）。
 */
@RestController
@RequestMapping("/api/v1/app")
public class AssessmentController {
    private final OnlineAssessmentService assessments;

    public AssessmentController(OnlineAssessmentService assessments) {
        this.assessments = assessments;
    }

    /** API-ASSESS-01：已发布测评列表（cursor=n:&lt;offset&gt;，PAGE_SIZE=20）。 */
    @GetMapping("/assessments")
    public ApiResponse<Map<String, Object>> list(@RequestParam(value = "cursor", required = false) String cursor,
                                                 HttpServletRequest http) {
        WebSupport.currentUser();
        return ApiResponse.ok(assessments.list(cursor), WebSupport.trace(http));
    }

    /** API-ASSESS-01：测评详情（含题目、免责声明、当前用户 myOrder 断点进度/报告）。 */
    @GetMapping("/assessments/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable("id") long id, HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(assessments.detail(ctx.userId(), id), WebSupport.trace(http));
    }

    /** API-ASSESS-02：创建测评订单并支付（body：assessmentId、channel=WECHAT/ALIPAY）。 */
    @PostMapping("/assessment-orders")
    public ApiResponse<Map<String, Object>> createOrder(@RequestBody(required = false) Map<String, Object> body,
                                                        HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(assessments.createOrder(ctx.userId(), body), WebSupport.trace(http));
    }

    /** API-ASSESS-03：提交答案（传部分题目保存答题断点；答完全部题目生成报告，含免责声明与求助入口）。 */
    @PostMapping("/assessment-orders/{id}/submit")
    public ApiResponse<Map<String, Object>> submit(@PathVariable("id") long id,
                                                   @RequestBody(required = false) Map<String, Object> body,
                                                   HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(assessments.submit(ctx.userId(), id, body), WebSupport.trace(http));
    }
}
