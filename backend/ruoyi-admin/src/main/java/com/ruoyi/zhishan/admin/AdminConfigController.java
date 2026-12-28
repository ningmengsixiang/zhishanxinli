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

/** M11-TK049 系统配置：API-ADMIN-28-GET / API-ADMIN-28-PUT / API-ADMIN-29-POST（publish / rollback）。 */
@RestController
@RequestMapping("/admin")
public class AdminConfigController {
    private final AdminConfigService service;

    public AdminConfigController(AdminConfigService service) {
        this.service = service;
    }

    /** API-ADMIN-28-GET：配置读取（分组、当前值/默认值/修改人/生效时间、版本历史、优惠券占位）。 */
    @GetMapping("/configs")
    public ApiResponse<Map<String, Object>> configs(
            @RequestParam(value = "value", required = false) String value,
            @RequestParam(value = "reason", required = false) String reason,
            HttpServletRequest http) {
        return ApiResponse.ok(service.listConfigs(), WebSupport.trace(http));
    }

    /** API-ADMIN-28-PUT：保存草稿（value, reason；生成新 DRAFT 版本，线上值不变）。 */
    @PutMapping("/configs/{id}")
    public ApiResponse<Map<String, Object>> saveDraft(@PathVariable("id") String id,
                                                      @RequestBody(required = false) Map<String, Object> body,
                                                      HttpServletRequest http) {
        return ApiResponse.ok(service.saveDraft(id, body), WebSupport.trace(http));
    }

    /** API-ADMIN-29-POST：配置发布 / 复核（decision=SUBMIT/APPROVE/REJECT；涉资金/计时/留存/审核开关需复核）。 */
    @PostMapping("/configs/{id}/publish")
    public ApiResponse<Map<String, Object>> publish(@PathVariable("id") String id,
                                                    @RequestBody(required = false) Map<String, Object> body,
                                                    HttpServletRequest http) {
        return ApiResponse.ok(service.publish(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    /** API-ADMIN-29-POST：配置回滚（以历史已发布版本生成新版本并生效，写 CONFIG_ROLLBACK 审计）。 */
    @PostMapping("/configs/{id}/rollback")
    public ApiResponse<Map<String, Object>> rollback(@PathVariable("id") String id,
                                                     @RequestBody(required = false) Map<String, Object> body,
                                                     HttpServletRequest http) {
        return ApiResponse.ok(service.rollback(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }
}