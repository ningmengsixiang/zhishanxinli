package com.ruoyi.zhishan.catalog;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 咨询师目录与关注（TK-011 / TK-012：API-COUNSELOR-01/02/03/04；PRD 4.3.1–4.3.4）。 */
@RestController
@RequestMapping("/api/v1/app")
public class CounselorCatalogController {
    private final CounselorCatalogService catalog;

    public CounselorCatalogController(CounselorCatalogService catalog) {
        this.catalog = catalog;
    }

    /** API-COUNSELOR-01：咨询师列表与筛选（category / city / mode / quickTag / sort / cursor）。 */
    @GetMapping("/counselors")
    public ApiResponse<Map<String, Object>> list(@RequestParam(value = "category", required = false) String category,
                                                 @RequestParam(value = "city", required = false) String city,
                                                 @RequestParam(value = "mode", required = false) String mode,
                                                 @RequestParam(value = "quickTag", required = false) String quickTag,
                                                 @RequestParam(value = "sort", required = false) String sort,
                                                 @RequestParam(value = "cursor", required = false) String cursor,
                                                 HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(catalog.list(ctx.userId(), category, city, mode, quickTag, sort, cursor), WebSupport.trace(http));
    }

    /** API-COUNSELOR-02-GET：咨询师搜索（keyword / type / cursor），同时记录搜索历史。 */
    @GetMapping("/search/counselors")
    public ApiResponse<Map<String, Object>> search(@RequestParam(value = "keyword", required = false) String keyword,
                                                   @RequestParam(value = "type", required = false) String type,
                                                   @RequestParam(value = "cursor", required = false) String cursor,
                                                   HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(catalog.search(ctx.userId(), keyword, type, cursor), WebSupport.trace(http));
    }

    /** API-COUNSELOR-02-GET：热门搜索 + 我的搜索历史。 */
    @GetMapping("/search/hot")
    public ApiResponse<Map<String, Object>> hot(HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(catalog.hot(ctx.userId()), WebSupport.trace(http));
    }

    /** API-COUNSELOR-03：咨询师详情（tab ∈ PROFILE / SERVICES / EVALUATIONS / ALBUM）。 */
    @GetMapping("/counselors/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable("id") long id,
                                                   @RequestParam(value = "tab", required = false) String tab,
                                                   HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(catalog.detail(ctx.userId(), id, tab), WebSupport.trace(http));
    }

    /** API-COUNSELOR-04：关注（幂等）。 */
    @PostMapping("/counselors/{id}/follow")
    public ApiResponse<Map<String, Object>> follow(@PathVariable("id") long id, HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(catalog.follow(ctx.userId(), id), WebSupport.trace(http));
    }

    /** API-COUNSELOR-04：取消关注（幂等）。 */
    @DeleteMapping("/counselors/{id}/follow")
    public ApiResponse<Map<String, Object>> unfollow(@PathVariable("id") long id, HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(catalog.unfollow(ctx.userId(), id), WebSupport.trace(http));
    }
}