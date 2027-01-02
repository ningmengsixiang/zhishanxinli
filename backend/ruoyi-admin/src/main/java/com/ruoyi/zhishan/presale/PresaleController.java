package com.ruoyi.zhishan.presale;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 售前私聊（TK-015：API-PRESALE-01；PRD 7.2）。 */
@RestController
@RequestMapping("/api/v1/app")
public class PresaleController {
    private final PresaleChatService presale;

    public PresaleController(PresaleChatService presale) {
        this.presale = presale;
    }

    /** API-PRESALE-01：获取或创建售前会话（出 conversationId；受 presale_enabled 与每日条数限制）。 */
    @PostMapping("/counselors/{id}/presale-session")
    public ApiResponse<Map<String, Object>> openSession(@PathVariable("id") long id, HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(presale.openSession(ctx.userId(), id), WebSupport.trace(http));
    }
}