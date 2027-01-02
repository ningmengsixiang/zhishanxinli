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

/** M11 商品/内容/测评管理（TK-045）：API-ADMIN-12~15（13 为 GET/PUT，14 为 GET/POST，15 为 GET/POST）。 */
@RestController
@RequestMapping("/admin")
public class AdminCatalogController {
    private final AdminCatalogService service;

    public AdminCatalogController(AdminCatalogService service) {
        this.service = service;
    }

    @PostMapping("/products/{id}/force-off-shelf")
    public ApiResponse<Map<String, Object>> forceOffShelf(@PathVariable("id") long id,
                                                          @RequestBody(required = false) Map<String, Object> body,
                                                          HttpServletRequest http) {
        return ApiResponse.ok(service.forceOffShelf(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    @GetMapping("/home-slots")
    public ApiResponse<Map<String, Object>> homeSlots(@RequestParam(value = "cursor", required = false) String cursor,
                                                      HttpServletRequest http) {
        return ApiResponse.ok(service.listHomeSlots(cursor), WebSupport.trace(http));
    }

    @PutMapping("/home-slots/{id}")
    public ApiResponse<Map<String, Object>> updateHomeSlot(@PathVariable("id") long id,
                                                           @RequestBody(required = false) Map<String, Object> body,
                                                           HttpServletRequest http) {
        return ApiResponse.ok(service.updateHomeSlot(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    @GetMapping("/contents")
    public ApiResponse<Map<String, Object>> contents(@RequestParam(value = "type", required = false) String type,
                                                     @RequestParam(value = "status", required = false) String status,
                                                     @RequestParam(value = "cursor", required = false) String cursor,
                                                     HttpServletRequest http) {
        return ApiResponse.ok(service.listContents(type, status, cursor), WebSupport.trace(http));
    }

    @PostMapping("/contents/{id}/status")
    public ApiResponse<Map<String, Object>> contentStatus(@PathVariable("id") long id,
                                                          @RequestBody(required = false) Map<String, Object> body,
                                                          HttpServletRequest http) {
        return ApiResponse.ok(service.updateContentStatus(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    @GetMapping("/assessments")
    public ApiResponse<Map<String, Object>> assessments(@RequestParam(value = "status", required = false) String status,
                                                        @RequestParam(value = "cursor", required = false) String cursor,
                                                        HttpServletRequest http) {
        return ApiResponse.ok(service.listAssessments(status, cursor), WebSupport.trace(http));
    }

    @PostMapping("/assessments/{id}/status")
    public ApiResponse<Map<String, Object>> assessmentStatus(@PathVariable("id") long id,
                                                             @RequestBody(required = false) Map<String, Object> body,
                                                             HttpServletRequest http) {
        return ApiResponse.ok(service.updateAssessmentStatus(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }
}
