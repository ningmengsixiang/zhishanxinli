package com.ruoyi.zhishan.schedule;

import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 可约时间 / 日程 / 特殊约定（TK-014：API-COUNSELOR-05/09/10/11；PRD 5.7、5.15）。 */
@RestController
@RequestMapping("/api/v1/app")
public class CounselorScheduleController {
    private final ScheduleService schedule;

    public CounselorScheduleController(ScheduleService schedule) {
        this.schedule = schedule;
    }

    /** API-COUNSELOR-05：用户侧可约时段（仅 AVAILABLE 且晚于当前时间；空则返回「暂无可约时间」，TC-008 / TC-050）。 */
    @GetMapping("/counselors/{id}/slots")
    public ApiResponse<Map<String, Object>> userSlots(@PathVariable("id") long id,
                                                      @RequestParam(value = "from", required = false) String from,
                                                      @RequestParam(value = "to", required = false) String to,
                                                      HttpServletRequest http) {
        WebSupport.currentUser();
        return ApiResponse.ok(schedule.userSlots(id, from, to), WebSupport.trace(http));
    }

    /** API-COUNSELOR-09：日程月历与当日列表（上午 / 下午 / 晚上分组，TC-092）。 */
    @GetMapping("/counselor/schedule")
    public ApiResponse<Map<String, Object>> schedule(@RequestParam(value = "month", required = false) String month,
                                                     HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(schedule.schedule(ctx.userId(), month), WebSupport.trace(http));
    }

    /** API-COUNSELOR-10 GET：我的可约时间（from–to，含各状态）。 */
    @GetMapping("/counselor/slots")
    public ApiResponse<Map<String, Object>> mySlots(@RequestParam(value = "from", required = false) String from,
                                                    @RequestParam(value = "to", required = false) String to,
                                                    HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(schedule.mySlots(ctx.userId(), from, to), WebSupport.trace(http));
    }

    /** API-COUNSELOR-10 POST：新增可约时间（单日或批量；重叠与过去时间校验，TC-048 / TC-049）。 */
    @PostMapping("/counselor/slots")
    public ApiResponse<Map<String, Object>> addSlots(@RequestBody(required = false) Map<String, Object> body,
                                                     HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(schedule.addSlots(ctx.userId(), body), WebSupport.trace(http));
    }

    /** API-COUNSELOR-10 DELETE：删除可约时间（ids 或 date；已预约时段不可删）。 */
    @DeleteMapping("/counselor/slots")
    public ApiResponse<Map<String, Object>> deleteSlots(@RequestBody(required = false) Map<String, Object> body,
                                                        HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(schedule.deleteSlots(ctx.userId(), body), WebSupport.trace(http));
    }

    /** API-COUNSELOR-11 GET：特殊约定（平台约定固定开启 + 自拟约定）。 */
    @GetMapping("/counselor/agreements")
    public ApiResponse<Map<String, Object>> agreements(HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(schedule.agreements(ctx.userId()), WebSupport.trace(http));
    }

    /** API-COUNSELOR-11 PUT：保存自拟约定（主题必填、说明 ≤300 字、minSessions，TC-051）。 */
    @PutMapping("/counselor/agreements")
    public ApiResponse<Map<String, Object>> saveAgreements(@RequestBody(required = false) Map<String, Object> body,
                                                           HttpServletRequest http) {
        AuthContext ctx = WebSupport.currentUser();
        return ApiResponse.ok(schedule.saveAgreements(ctx.userId(), body), WebSupport.trace(http));
    }
}