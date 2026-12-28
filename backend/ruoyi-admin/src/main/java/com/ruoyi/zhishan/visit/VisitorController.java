package com.ruoyi.zhishan.visit;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 来访管理（TK-054 / API-COUNSELOR-16；PRD 5.5、6.14；TC-095）：列表与来访主页共用同一 GET。 */
@RestController
@RequestMapping("/api/v1/app")
public class VisitorController {
    private final VisitorService visitors;

    public VisitorController(VisitorService visitors) {
        this.visitors = visitors;
    }

    /**
     * GET /api/v1/app/counselor/visitors：
     * 无 visitorId/userId 时为列表（keyword/progress/lastService/tag/sort/cursor，默认 pageSize 20）；
     * 传 visitorId（或 userId 别名）时为来访主页（非有服务关系来访者 404）。
     */
    @GetMapping("/counselor/visitors")
    public ApiResponse<Map<String, Object>> visitors(
            @RequestParam(value = "visitorId", required = false) String visitorIdRaw,
            @RequestParam(value = "userId", required = false) String userIdRaw,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "progress", required = false) String progress,
            @RequestParam(value = "lastService", required = false) String lastService,
            @RequestParam(value = "tag", required = false) String tag,
            @RequestParam(value = "sort", required = false) String sort,
            @RequestParam(value = "cursor", required = false) String cursor,
            HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        Long visitorId = parseVisitorId(visitorIdRaw, userIdRaw);
        return ApiResponse.ok(visitors.visitors(ctx.userId(), visitorId, keyword, progress, lastService, tag, sort, cursor),
                WebSupport.trace(http));
    }

    private static Long parseVisitorId(String raw, String alias) {
        String v = raw == null || raw.isBlank() ? alias : raw;
        if (v == null || v.isBlank()) return null;
        try {
            long id = Long.parseLong(v.trim());
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "visitorId 不合法");
        }
    }
}
