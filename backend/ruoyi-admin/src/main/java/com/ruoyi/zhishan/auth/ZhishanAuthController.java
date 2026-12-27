package com.ruoyi.zhishan.auth;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AuthContextFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 移动端登录注册真实实现（TK-006 / API-AUTH-01..05）：
 * 统一响应 ApiResponse + TraceIdFilter + ApiExceptionHandler；错误码见 SDD §11 / ERROR-CODES-001。
 * /login 为 SDD §5.1 旧路径别名，主路径为 API-001 的 /login/sms（DCF-002）。
 */
@RestController
@RequestMapping("/api/v1/app/auth")
public class ZhishanAuthController {
    private final AppAuthService auth;

    public ZhishanAuthController(AppAuthService auth) {
        this.auth = auth;
    }

    /** API-AUTH-01 发送短信验证码。 */
    @PostMapping("/sms/send")
    public ApiResponse<Map<String, Object>> sendSms(@RequestBody Map<String, Object> req, HttpServletRequest http) {
        boolean agreed = Boolean.TRUE.equals(req.get("agreed"));
        SmsCodeService.SendResult result = auth.sendLoginCode(str(req.get("phone")), agreed);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sent", result.sent());
        body.put("expiresIn", result.expiresIn());
        body.put("expiresInSec", result.expiresIn());
        body.put("nextSendIn", result.nextSendIn());
        return ApiResponse.ok(body, trace(http));
    }

    /** API-AUTH-02 验证码登录（唯一主路径，API-001 事实源）。 */
    @PostMapping("/login/sms")
    public ApiResponse<Map<String, Object>> loginSms(@RequestBody Map<String, Object> req, HttpServletRequest http) {
        AppAuthService.LoginResult result = auth.loginBySms(
                str(req.get("phone")), str(req.get("code")), Boolean.TRUE.equals(req.get("agreed")),
                optional(req.get("privacyVersion")), clientIp(http), http.getHeader("User-Agent"));
        return ApiResponse.ok(loginBody(result), trace(http));
    }

    /**
     * 已废弃：SDD §5.1 旧路径别名，仅保留兼容至 M2 结束（DCF-002，2026-12-27 用户确认以 API-001 为唯一事实源）。
     */
    @Deprecated
    @PostMapping("/login")
    public ApiResponse<Map<String, Object>> loginSmsLegacy(@RequestBody Map<String, Object> req, HttpServletRequest http) {
        return loginSms(req, http);
    }

    /** API-AUTH-03 App 微信登录。 */
    @PostMapping("/login/wechat")
    public ApiResponse<Map<String, Object>> loginWechat(@RequestBody Map<String, Object> req, HttpServletRequest http) {
        AppAuthService.LoginResult result = auth.loginByWechat(
                str(req.get("code")), Boolean.TRUE.equals(req.get("agreed")),
                optional(req.get("privacyVersion")), clientIp(http), http.getHeader("User-Agent"));
        return ApiResponse.ok(loginBody(result), trace(http));
    }

    /** API-AUTH-04 小程序手机号授权登录。 */
    @PostMapping("/login/miniapp-phone")
    public ApiResponse<Map<String, Object>> loginMiniappPhone(@RequestBody Map<String, Object> req, HttpServletRequest http) {
        AppAuthService.LoginResult result = auth.loginByMiniappPhone(
                str(req.get("code")), str(req.get("phoneCode")), Boolean.TRUE.equals(req.get("agreed")),
                optional(req.get("privacyVersion")), clientIp(http), http.getHeader("User-Agent"));
        return ApiResponse.ok(loginBody(result), trace(http));
    }

    /** API-AUTH-05 退出登录：当前 token 立即失效。 */
    @PostMapping("/logout")
    public ApiResponse<Map<String, Object>> logout(
            @RequestHeader(value = AuthContextFilter.AUTHORIZATION_HEADER, required = false) String authorization,
            HttpServletRequest http) {
        auth.logout(bearer(authorization));
        return ApiResponse.ok(Map.of("loggedOut", true), trace(http));
    }

    private static Map<String, Object> loginBody(AppAuthService.LoginResult result) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("token", result.token());
        body.put("accessToken", result.token());
        body.put("expiresIn", result.expiresIn());
        body.put("isNew", result.isNew());
        body.put("home", result.home());
        body.put("profileGuide", result.profileGuide());
        body.put("loginLogCount", result.loginLogCount());
        body.put("user", Map.of("id", result.user().id(), "nickname", result.user().nickname(),
                "isNew", result.user().isNew()));
        return body;
    }

    private static String bearer(String authorization) {
        if (authorization == null || !authorization.startsWith(AuthContextFilter.BEARER_PREFIX)) return null;
        return authorization.substring(AuthContextFilter.BEARER_PREFIX.length()).trim();
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String optional(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String trace(HttpServletRequest http) {
        Object value = http.getAttribute(TraceIdFilter.ATTRIBUTE);
        return value == null ? "" : value.toString();
    }

    private static String clientIp(HttpServletRequest http) {
        String forwarded = http.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
        return http.getRemoteAddr();
    }
}