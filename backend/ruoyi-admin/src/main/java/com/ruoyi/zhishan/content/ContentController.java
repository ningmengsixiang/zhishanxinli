package com.ruoyi.zhishan.content;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * M10 心理百科与首页运营位接口（TK-040）：
 * API-CONTENT-01 GET /api/v1/app/meditations（首页运营位 + 心理百科内容分类/分页）。
 */
@RestController
@RequestMapping("/api/v1/app")
public class ContentController {
    private final ContentService content;

    public ContentController(ContentService content) {
        this.content = content;
    }

    @GetMapping("/meditations")
    public ApiResponse<Map<String, Object>> meditations(@RequestParam(value = "cursor", required = false) String cursor,
                                                         @RequestParam(value = "type", required = false) String type,
                                                         @RequestParam(value = "category", required = false) String category,
                                                         HttpServletRequest http) {
        WebSupport.currentUser();
        return ApiResponse.ok(content.meditations(cursor, type, category), WebSupport.trace(http));
    }
}