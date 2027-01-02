package com.ruoyi.zhishan.notify;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** M8 通知中心接口（TK-038）：API-NOTIFY-01 通知列表与已读（GET /api/v1/app/notifications）。 */
@RestController
@RequestMapping("/api/v1/app")
public class NotificationController {
    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    /**
     * API-NOTIFY-01：通知列表与已读。
     * query：userType（USER / COUNSELOR，缺省按当前登录角色）、cursor（n:&lt;offset&gt;）、markRead（true 时当前页未读置为已读）。
     */
    @GetMapping("/notifications")
    public ApiResponse<Map<String, Object>> list(
            @RequestParam(value = "userType", required = false) String userType,
            @RequestParam(value = "cursor", required = false) String cursor,
            @RequestParam(value = "markRead", required = false) String markRead,
            HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        String resolvedType = userType == null || userType.isBlank()
                ? notifications.defaultUserType(ctx.role()) : userType;
        boolean mark = false;
        if (markRead != null && !markRead.isBlank()) {
            if ("true".equalsIgnoreCase(markRead.trim())) mark = true;
            else if (!"false".equalsIgnoreCase(markRead.trim())) {
                throw new com.ruoyi.zhishan.common.ApiException(
                        com.ruoyi.zhishan.common.error.ErrorCode.COMMON_PARAM_INVALID, "markRead 需为布尔值");
            }
        }
        return ApiResponse.ok(notifications.list(ctx.userId(), resolvedType, cursor, mark), WebSupport.trace(http));
    }
}
