package com.ruoyi.zhishan.im;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.web.WebSupport;
import com.ruoyi.zhishan.safety.ContentSafetyService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * IM 会话与消息接口（TK-022 ~ TK-025）：
 * API-SESSION-01 会话列表与未读数、API-SESSION-02 会话详情与状态、API-SESSION-03 消息列表、
 * API-SESSION-04 发送消息（clientMsgId / Idempotency-Key 幂等）、API-SESSION-05 撤回消息、API-SESSION-06 标记已读。
 */
@RestController
@RequestMapping("/api/v1/app")
public class ImController {
    private final ImSessionService sessions;
    private final ImMessageService messages;
    private final ContentSafetyService safety;

    public ImController(ImSessionService sessions, ImMessageService messages) {
        this(sessions, messages, null);
    }

    @Autowired
    public ImController(ImSessionService sessions, ImMessageService messages, ContentSafetyService safety) {
        this.sessions = sessions;
        this.messages = messages;
        this.safety = safety;
    }

    /** API-SESSION-01：会话列表与未读数（type=ORDER/PRESALE；cursor=s:<offset>）。 */
    @GetMapping("/sessions")
    public ApiResponse<Map<String, Object>> list(@RequestParam(value = "type", required = false) String type,
                                                 @RequestParam(value = "cursor", required = false) String cursor,
                                                 HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(sessions.list(ctx.userId(), type, cursor), WebSupport.trace(http));
    }

    /** API-SESSION-02：会话详情与状态（仅参与方可见）。 */
    @GetMapping("/sessions/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable("id") long id, HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(sessions.detail(ctx.userId(), id), WebSupport.trace(http));
    }

    /** API-SESSION-03：消息列表（cursor=m:<seq> 向前翻页；seq=<n> 增量拉取；limit 默认 20 最大 50）。 */
    @GetMapping("/sessions/{id}/messages")
    public ApiResponse<Map<String, Object>> messages(@PathVariable("id") long id,
                                                     @RequestParam(value = "cursor", required = false) String cursor,
                                                     @RequestParam(value = "limit", required = false) String limit,
                                                     @RequestParam(value = "seq", required = false) String seq,
                                                     HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(messages.list(ctx.userId(), id, cursor, limit, seq), WebSupport.trace(http));
    }

    /** API-SESSION-04：发送消息（TEXT / IMAGE / VOICE；clientMsgId 或 Idempotency-Key 幂等；只读/非服务时段拒绝）。 */
    @PostMapping("/sessions/{id}/messages")
    public ApiResponse<Map<String, Object>> send(@PathVariable("id") long id,
                                                 @RequestBody(required = false) Map<String, Object> body,
                                                 @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                                 HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(messages.send(ctx.userId(), id, body, idempotencyKey), WebSupport.trace(http));
    }

    /** API-SESSION-05：撤回消息（仅发送者、2 分钟内、TEXT / IMAGE / VOICE）。 */
    @PostMapping("/messages/{id}/recall")
    public ApiResponse<Map<String, Object>> recall(@PathVariable("id") long id, HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(messages.recall(ctx.userId(), id), WebSupport.trace(http));
    }

    /** API-SESSION-13：投诉 / 举报（仅会话参与方；body: reason 必填，evidence 可选；落 complaint_ticket + ticket_event）。 */
    @PostMapping("/sessions/{id}/complaints")
    public ApiResponse<Map<String, Object>> complaint(@PathVariable("id") long id,
                                                      @RequestBody(required = false) Map<String, Object> body,
                                                      HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(safety.submitComplaint(ctx.userId(), id, body), WebSupport.trace(http));
    }

    /** API-SESSION-06：标记已读（lastSeq；只增不减）。 */
    @PostMapping("/sessions/{id}/read")
    public ApiResponse<Map<String, Object>> read(@PathVariable("id") long id,
                                                 @RequestBody(required = false) Map<String, Object> body,
                                                 HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        Object lastSeq = body == null ? null : body.get("lastSeq");
        return ApiResponse.ok(messages.markRead(ctx.userId(), id, lastSeq), WebSupport.trace(http));
    }
}