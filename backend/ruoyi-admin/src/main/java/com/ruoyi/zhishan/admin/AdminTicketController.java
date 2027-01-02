package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** M11-TK047 工单与会话调阅：API-ADMIN-20~23。 */
@RestController
@RequestMapping("/admin")
public class AdminTicketController {
    private final AdminTicketService service;

    public AdminTicketController(AdminTicketService service) {
        this.service = service;
    }

    @GetMapping("/tickets")
    public ApiResponse<Map<String, Object>> tickets(@RequestParam(value = "status", required = false) String status,
                                                    @RequestParam(value = "type", required = false) String type,
                                                    @RequestParam(value = "sourceType", required = false) String sourceType,
                                                    @RequestParam(value = "orderId", required = false) String orderId,
                                                    @RequestParam(value = "page", required = false) String page,
                                                    HttpServletRequest http) {
        return ApiResponse.ok(service.listTickets(status, type, sourceType, orderId, page), WebSupport.trace(http));
    }

    @PostMapping("/tickets/{id}/actions")
    public ApiResponse<Map<String, Object>> ticketAction(@PathVariable("id") String id,
                                                         @RequestBody(required = false) Map<String, Object> body,
                                                         HttpServletRequest http) {
        return ApiResponse.ok(service.ticketAction(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    @PostMapping("/conversation-access")
    public ApiResponse<Map<String, Object>> createAccess(@RequestBody(required = false) Map<String, Object> body,
                                                         HttpServletRequest http) {
        return ApiResponse.ok(service.createAccessRequest(body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    @PostMapping("/conversation-access/{id}/review")
    public ApiResponse<Map<String, Object>> reviewAccess(@PathVariable("id") String id,
                                                         @RequestBody(required = false) Map<String, Object> body,
                                                         HttpServletRequest http) {
        return ApiResponse.ok(service.reviewAccessRequest(id, body, WebSupport.trace(http)), WebSupport.trace(http));
    }

    @GetMapping("/conversations/{id}/messages")
    public ApiResponse<Map<String, Object>> messages(@PathVariable("id") String id,
                                                     @RequestParam(value = "requestId", required = false) String requestId,
                                                     HttpServletRequest http) {
        String ip = clientIp(http);
        String ua = http.getHeader("User-Agent");
        return ApiResponse.ok(service.viewConversationMessages(id, requestId, ip, ua, WebSupport.trace(http)),
                WebSupport.trace(http));
    }

    private static String clientIp(HttpServletRequest http) {
        String forwarded = http.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
        }
        String real = http.getHeader("X-Real-IP");
        if (real != null && !real.isBlank()) return real.trim();
        return http.getRemoteAddr();
    }
}
