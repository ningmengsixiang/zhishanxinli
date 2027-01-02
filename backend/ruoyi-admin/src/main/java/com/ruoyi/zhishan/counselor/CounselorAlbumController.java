package com.ruoyi.zhishan.counselor;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 我的相册（TK-009 / API-COUNSELOR-14-GET、POST、DELETE；PRD 5.11）。 */
@RestController
@RequestMapping("/api/v1/app/counselor/albums")
public class CounselorAlbumController {
    private final CounselorAlbumService albums;

    public CounselorAlbumController(CounselorAlbumService albums) {
        this.albums = albums;
    }

    /** API-COUNSELOR-14-GET：相册列表 + 封面。 */
    @GetMapping
    public ApiResponse<Map<String, Object>> list(HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(albums.list(ctx.userId()), WebSupport.trace(http));
    }

    /** API-COUNSELOR-14-POST：action=add（默认）/ sort / setCover / updateTitle。 */
    @PostMapping
    public ApiResponse<Map<String, Object>> post(@RequestBody(required = false) Map<String, Object> req,
                                                 HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(albums.post(ctx, req), WebSupport.trace(http));
    }

    /** API-COUNSELOR-14-DELETE：删除（body {ids:[...]} 或 query ids=1,2）。 */
    @DeleteMapping
    public ApiResponse<Map<String, Object>> delete(@RequestBody(required = false) Map<String, Object> req,
                                                   @RequestParam(value = "ids", required = false) String idsParam,
                                                   HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        List<Long> ids = new ArrayList<>();
        if (req != null && req.get("ids") instanceof List<?> list) {
            for (Object o : list) ids.add(toLong(o));
        } else if (req != null && req.get("id") != null) {
            ids.add(toLong(req.get("id")));
        } else if (idsParam != null && !idsParam.isBlank()) {
            for (String part : idsParam.split(",")) ids.add(toLong(part));
        }
        return ApiResponse.ok(albums.delete(ctx, ids), WebSupport.trace(http));
    }

    private static long toLong(Object raw) {
        if (raw instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "ids 格式不合法");
        }
    }
}