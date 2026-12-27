package com.ruoyi.zhishan.catalog;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 咨询商品（TK-013 / 用户侧 API-PRODUCT-01、02；PRD 5.14；TC-052–054 / TC-088）。 */
@RestController
@RequestMapping("/api/v1/app")
public class CounselorProductController {
    private final CounselorProductService products;

    public CounselorProductController(CounselorProductService products) {
        this.products = products;
    }

    /** API-PRODUCT-01：咨询师上架商品列表（标题、标签、价格、方式、时长）。 */
    @GetMapping("/counselors/{id}/products")
    public ApiResponse<Map<String, Object>> publicList(@PathVariable("id") long id, HttpServletRequest http) {
        WebSupport.currentUser();
        return ApiResponse.ok(products.publicList(id), WebSupport.trace(http));
    }

    /** API-PRODUCT-02：商品详情（说明、价格、方式、注意事项）。 */
    @GetMapping("/products/{id}")
    public ApiResponse<Map<String, Object>> publicDetail(@PathVariable("id") long id, HttpServletRequest http) {
        WebSupport.currentUser();
        return ApiResponse.ok(products.publicDetail(id), WebSupport.trace(http));
    }

    /** API-COUNSELOR-15 GET：我的商品（tab：ALL / ON_SALE 销售中 / PENDING 待上架 等；modes 过滤）。 */
    @GetMapping("/counselor/products")
    public ApiResponse<Map<String, Object>> myProducts(@RequestParam(value = "status", required = false) String status,
                                                       @RequestParam(value = "modes", required = false) String modes,
                                                       HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(products.myProducts(ctx.userId(), status, modes), WebSupport.trace(http));
    }

    /** API-COUNSELOR-15 POST：新建商品（保存为草稿 DRAFT）。 */
    @PostMapping("/counselor/products")
    public ApiResponse<Map<String, Object>> create(@RequestBody(required = false) Map<String, Object> body,
                                                   HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(products.create(ctx.userId(), body), WebSupport.trace(http));
    }

    /** API-COUNSELOR-15 PATCH：修改 / action=SAVE|SUBMIT|OFF_SHELF|RELIST。 */
    @PatchMapping("/counselor/products")
    public ApiResponse<Map<String, Object>> patch(@RequestBody(required = false) Map<String, Object> body,
                                                  HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(products.patch(ctx.userId(), body), WebSupport.trace(http));
    }
}