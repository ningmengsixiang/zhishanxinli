package com.ruoyi.zhishan.counselor;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 咨询师工作台（TK-010 / API-COUNSELOR-06、07、08；PRD 5.2、5.6）。 */
@RestController
@RequestMapping("/api/v1/app/counselor")
public class CounselorWorkbenchController {
    private final CounselorWorkbenchService workbench;
    private final CounselorAccountService accounts;

    public CounselorWorkbenchController(CounselorWorkbenchService workbench, CounselorAccountService accounts) {
        this.workbench = workbench;
        this.accounts = accounts;
    }

    /** API-COUNSELOR-06：工作台聚合（工作状态、三开关、咨询数据、今日预计收益、待办计数、快捷入口、聊天设置）。 */
    @GetMapping("/workbench")
    public ApiResponse<Map<String, Object>> workbench(HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(workbench.workbench(ctx.userId()), WebSupport.trace(http));
    }

    /** API-COUNSELOR-07：工作状态与三开关（workStatus、switchConsult、switchListen、switchDispatch）。 */
    @PatchMapping("/work-status")
    public ApiResponse<Map<String, Object>> workStatus(@RequestBody(required = false) Map<String, Object> req,
                                                       HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        Map<String, Object> body = req == null ? Map.of() : req;
        CounselorAccount counselor = accounts.ensureForUser(ctx.userId());
        String workStatus = body.get("workStatus") == null ? null : String.valueOf(body.get("workStatus"));
        accounts.updateWorkStatus(counselor.id(), workStatus,
                WebSupport.boolOrNull(body.get("switchConsult"), "switchConsult"),
                WebSupport.boolOrNull(body.get("switchListen"), "switchListen"),
                WebSupport.boolOrNull(body.get("switchDispatch"), "switchDispatch"));
        return ApiResponse.ok(workbench.workbench(ctx.userId()), WebSupport.trace(http));
    }

    /** API-COUNSELOR-08：聊天与消息设置（presaleEnabled、messageNotify、firstReply、offlineReply、消息提醒四项）。 */
    @PatchMapping("/chat-settings")
    public ApiResponse<Map<String, Object>> chatSettings(@RequestBody(required = false) Map<String, Object> req,
                                                         HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        Map<String, Object> body = req == null ? Map.of() : req;
        CounselorAccount counselor = accounts.ensureForUser(ctx.userId());
        accounts.updateChatSettings(counselor.id(),
                WebSupport.boolOrNull(body.get("presaleEnabled"), "presaleEnabled"),
                WebSupport.boolOrNull(body.get("messageNotify"), "messageNotify"),
                replyText(body.get("firstReply"), "firstReply"),
                replyText(body.get("offlineReply"), "offlineReply"),
                WebSupport.boolOrNull(body.get("notifyShowDetail"), "notifyShowDetail"),
                WebSupport.boolOrNull(body.get("notifyVisitorRemind"), "notifyVisitorRemind"),
                WebSupport.boolOrNull(body.get("notifySound"), "notifySound"),
                WebSupport.boolOrNull(body.get("notifyVibrate"), "notifyVibrate"));
        return ApiResponse.ok(workbench.workbench(ctx.userId()), WebSupport.trace(http));
    }

    /** 聊天设置读取（DCF-044）：返回首次私聊回复 / 离线自动回复 / 消息提醒四项 / presaleEnabled / messageNotify。 */
    @GetMapping("/chat-settings")
    public ApiResponse<Map<String, Object>> getChatSettings(HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        CounselorAccount counselor = accounts.ensureForUser(ctx.userId());
        return ApiResponse.ok(CounselorWorkbenchService.chatSettingsView(counselor), WebSupport.trace(http));
    }

    private static String replyText(Object raw, String field) {
        if (raw == null) return null;
        if (!(raw instanceof String s)) {
            throw new com.ruoyi.zhishan.common.ApiException(
                    com.ruoyi.zhishan.common.error.ErrorCode.COMMON_PARAM_INVALID, field + " 需为字符串");
        }
        return s;
    }
}