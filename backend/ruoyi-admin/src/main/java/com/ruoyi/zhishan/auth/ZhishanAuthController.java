package com.ruoyi.zhishan.auth;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** L2 HTTP slice for TC-001..004. Plain demo wiring; persistence/auth integration not yet implemented. */
@RestController
@RequestMapping("/api/v1/app/auth")
public class ZhishanAuthController {
    private final AuthFlowService flow = new AuthFlowService();
    private final SmsCodeGuard guard = new SmsCodeGuard(p -> {});

    @PostMapping("/sms/send")
    public ResponseEntity<Map<String,Object>> sendSms(@RequestBody Map<String,Object> req) {
        String phone = String.valueOf(req.getOrDefault("phone", ""));
        boolean agreed = Boolean.TRUE.equals(req.get("agreed"));
        if (!agreed) return bad("AUTH_AGREEMENT_REQUIRED", SmsCodeGuard.AGREEMENT_REQUIRED_MESSAGE);
        guard.requestCode(phone, true);
        flow.issueCode(phone, "123456");
        return ResponseEntity.ok(Map.of("sent", true, "expiresIn", 300));
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String,Object>> login(@RequestBody Map<String,Object> req) {
        String phone = String.valueOf(req.getOrDefault("phone", ""));
        String code = String.valueOf(req.getOrDefault("code", ""));
        boolean agreed = Boolean.TRUE.equals(req.get("agreed"));
        if (!agreed) return bad("AUTH_AGREEMENT_REQUIRED", SmsCodeGuard.AGREEMENT_REQUIRED_MESSAGE);
        AuthFlowService.LoginResult r = flow.login(phone, code);
        if (r.success()) return ResponseEntity.ok(Map.of("token", r.token(), "isNew", r.isNew(), "home", r.home(),
                "profileGuide", r.profileGuide(), "loginLogCount", flow.loginLogCount(phone)));
        if (AuthFlowService.BAD_CODE.equals(r.message())) return bad("AUTH_CODE_INVALID", r.message());
        if (AuthFlowService.RATE_LIMITED.equals(r.message())) return ResponseEntity.status(429).body(Map.of("code", "COMMON_RATE_LIMITED", "msg", r.message()));
        String authCode = Map.of("账号已注销", "AUTH_ACCOUNT_CANCELED").getOrDefault(r.message(), "AUTH_FORBIDDEN");
        return ResponseEntity.status(403).body(Map.of("code", authCode, "msg", r.message()));
    }

    private ResponseEntity<Map<String,Object>> bad(String code, String msg) {
        return ResponseEntity.badRequest().body(Map.of("code", code, "msg", msg));
    }
}
