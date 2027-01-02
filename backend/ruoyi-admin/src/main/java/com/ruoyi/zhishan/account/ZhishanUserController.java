package com.ruoyi.zhishan.account;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AccessGuard;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.auth.AuthContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 账号与个人资料（TK-007 / API-USER-01-GET、API-USER-01-PATCH、API-USER-02）。
 * 仅本人可读写「我的」资源：AuthContextFilter 解析 token → AccessGuard.requireOwner 归属校验。
 */
@RestController
@RequestMapping("/api/v1/app/users")
public class ZhishanUserController {
    private final AccountProfileService accounts;

    public ZhishanUserController(AccountProfileService accounts) {
        this.accounts = accounts;
    }

    /** API-USER-01-GET：个人资料读取（昵称、头像、性别、年龄段、城市）。 */
    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> getMe(HttpServletRequest http) {
        AuthContext ctx = selfContext();
        return ApiResponse.ok(accounts.getProfile(ctx.userId()), trace(http));
    }

    /** API-USER-01-PATCH：个人资料修改。 */
    @PatchMapping("/me")
    public ApiResponse<Map<String, Object>> patchMe(@RequestBody(required = false) Map<String, Object> req,
                                                    HttpServletRequest http) {
        AuthContext ctx = selfContext();
        return ApiResponse.ok(accounts.updateProfile(ctx.userId(), req), trace(http));
    }

    /** API-USER-02：注销账号申请（body: {confirm:true}）。 */
    @PostMapping("/me/cancel")
    public ApiResponse<Map<String, Object>> cancelMe(@RequestBody(required = false) Map<String, Object> req,
                                                     HttpServletRequest http) {
        AuthContext ctx = selfContext();
        return ApiResponse.ok(accounts.cancelAccount(ctx.userId(), req), trace(http));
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