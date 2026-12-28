package com.ruoyi.zhishan.serving;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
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

/**
 * 在线服务运行时接口（TK-026 ~ TK-030）：
 * API-SESSION-07 发起语音 / 视频通话、API-SESSION-08 接听 / 拒绝 / 挂断、API-SESSION-09 通话记录、
 * API-SESSION-10 发起加时申请、API-SESSION-11 同意或拒绝加时、API-SESSION-12 结束服务、
 * API-ORDER-09 提交咨询记录、API-ORDER-10 查看咨询记录。
 */
@RestController
@RequestMapping("/api/v1/app")
public class ServingController {
    private final CallService calls;
    private final ExtraTimeService extraTime;
    private final EndService endService;

    public ServingController(CallService calls, ExtraTimeService extraTime, EndService endService) {
        this.calls = calls;
        this.extraTime = extraTime;
        this.endService = endService;
    }

    /** API-SESSION-07：发起语音 / 视频通话（callType=VOICE/VIDEO；出：callId, rtcToken）。 */
    @PostMapping("/sessions/{id}/calls")
    public ApiResponse<Map<String, Object>> startCall(@PathVariable("id") long id,
                                                      @RequestBody(required = false) Map<String, Object> body,
                                                      HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(calls.startCall(ctx.userId(), id, body), WebSupport.trace(http));
    }

    /** API-SESSION-08：接听 / 拒绝 / 取消 / 挂断（callId + action=ACCEPT/REJECT/CANCEL/HANGUP，按通话状态机校验）。 */
    @PostMapping("/hangup")
    public ApiResponse<Map<String, Object>> hangup(@RequestBody(required = false) Map<String, Object> body,
                                                   HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(calls.hangup(ctx.userId(), body), WebSupport.trace(http));
    }

    /** API-SESSION-09：通话记录（cursor=上一页最后一条 callId）。 */
    @GetMapping("/sessions/{id}/calls")
    public ApiResponse<Map<String, Object>> listCalls(@PathVariable("id") long id,
                                                      @RequestParam(value = "cursor", required = false) String cursor,
                                                      HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(calls.listCalls(ctx.userId(), id, cursor), WebSupport.trace(http));
    }

    /** API-SESSION-10：发起加时申请（minutes ∈ {15, 30}）。 */
    @PostMapping("/sessions/{id}/extra-time")
    public ApiResponse<Map<String, Object>> requestExtraTime(@PathVariable("id") long id,
                                                             @RequestBody(required = false) Map<String, Object> body,
                                                             HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(extraTime.request(ctx.userId(), id, body), WebSupport.trace(http));
    }

    /** API-SESSION-11：同意或拒绝加时（accept: true / false；仅对方可响应）。 */
    @PostMapping("/extra-time/{id}/respond")
    public ApiResponse<Map<String, Object>> respondExtraTime(@PathVariable("id") long id,
                                                             @RequestBody(required = false) Map<String, Object> body,
                                                             HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(extraTime.respond(ctx.userId(), id, body), WebSupport.trace(http));
    }

    /** API-SESSION-12：结束服务（咨询订单仅咨询师；倾听订单双方均可）。 */
    @PostMapping("/sessions/{id}/end")
    public ApiResponse<Map<String, Object>> end(@PathVariable("id") long id, HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(endService.end(ctx.userId(), id), WebSupport.trace(http));
    }

    /** API-ORDER-09：提交咨询记录（仅该订单咨询师；满足条件时订单转待评价）。 */
    @PostMapping("/consult-orders/{id}/records")
    public ApiResponse<Map<String, Object>> submitRecord(@PathVariable("id") long id,
                                                         @RequestBody(required = false) Map<String, Object> body,
                                                         HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(endService.submitRecord(ctx.userId(), id, body), WebSupport.trace(http));
    }

    /** API-ORDER-10：查看咨询记录（仅订单双方）。 */
    @GetMapping("/orders/{id}/records")
    public ApiResponse<Map<String, Object>> listRecords(@PathVariable("id") long id, HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(endService.listRecords(ctx.userId(), id), WebSupport.trace(http));
    }
}