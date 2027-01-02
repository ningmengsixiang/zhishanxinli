package com.ruoyi.zhishan.m4;

import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AuthContextFilter;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.im.ImController;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.ImSessionService;
import com.ruoyi.zhishan.m3.ImTestStack;
import com.ruoyi.zhishan.order.OrderAppointmentRow;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.order.OrderSnapshotRow;
import com.ruoyi.zhishan.s4.S4TestStack;
import com.ruoyi.zhishan.serving.CallService;
import com.ruoyi.zhishan.serving.EndService;
import com.ruoyi.zhishan.serving.ExtraTimeService;
import com.ruoyi.zhishan.serving.ServiceTimerService;
import com.ruoyi.zhishan.serving.ServingController;
import java.time.Instant;
import java.time.LocalDateTime;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M4 在线服务测试装配：M3 测试栈 + 内存 ServiceSessionMapper + 计时 / 通话 / 加时 / 结束服务 + MockMvc。 */
public final class M4TestStack {
    public final ImTestStack im3;
    public final ServingFakes.ServiceSessionMapperFake servingMapper;
    public final ServiceTimerService timer;
    public final CallService calls;
    public final ExtraTimeService extraTime;
    public final EndService endService;
    public final ImSessionService sessions;
    public final MockMvc mvc;

    public M4TestStack() {
        this(S4TestStack.DEFAULT_NOW);
    }

    public M4TestStack(Instant now) {
        this.im3 = new ImTestStack(now);
        this.servingMapper = new ServingFakes.ServiceSessionMapperFake(im3.imMapper, im3.m2.orderMapper);
        this.timer = new ServiceTimerService(servingMapper, im3.imMapper, im3.m2.orderMapper, 5, im3.m2.s4.clock, im3.m2.s4.counselorMapper);
        this.calls = new CallService(servingMapper, im3.imMapper, im3.guard, timer, 60, im3.m2.s4.clock);
        this.extraTime = new ExtraTimeService(servingMapper, im3.imMapper, im3.guard, timer, 120, 1500L, im3.m2.s4.clock);
        this.endService = new EndService(servingMapper, im3.imMapper, im3.m2.orderMapper, im3.guard, timer,
                im3.m2.s4.counselorMapper, im3.m2.s4.clock);
        this.sessions = new ImSessionService(im3.imMapper, im3.guard, im3.m2.s4.counselorMapper, im3.m2.s4.users,
                im3.m2.orderMapper, 2, timer, im3.m2.s4.clock);
        this.mvc = MockMvcBuilders.standaloneSetup(new ServingController(calls, extraTime, endService), new ImController(sessions, im3.messages))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AuthContextFilter(im3.m2.s4.tokens))
                .build();
    }

    public LocalDateTime nowLocal() { return im3.nowLocal(); }

    public void advanceSeconds(long seconds) { im3.m2.s4.clock.advanceSeconds(seconds); }

    public long newUser(String phone) { return im3.newUser(phone); }

    public String token(long userId) { return im3.token(userId); }

    public CounselorAccount newCounselor(String phone, String name) { return im3.newCounselor(phone, name); }

    public String counselorToken(CounselorAccount acc) { return im3.counselorToken(acc); }

    public ImConversationRow conv(long sessionId) { return im3.imMapper.conversation(sessionId); }

    public OrderRow order(long orderId) { return im3.m2.orderMapper.findById(orderId); }

    public record Seeded(long orderId, long appointmentId, long sessionId) {}

    /** 直接种一笔咨询订单（PENDING_CONSULT）+ 快照 + 预约 + 订单会话（不经过支付 / 确认状态机）。 */
    public Seeded seedConsult(long userId, CounselorAccount counselor, String apptStatus, LocalDateTime apptStart,
                              int durationMin, String convStatus) {
        OrderRow o = new OrderRow();
        o.setType("CONSULT");
        o.setOrderNo("ZC" + System.nanoTime());
        o.setUserId(userId);
        o.setCounselorId(counselor.id());
        o.setServiceMode("VIDEO");
        o.setQuantity("1");
        o.setUsedCount("0");
        o.setStatus("PENDING_CONSULT");
        o.setSubStatus("PENDING_SERVE");
        o.setVersion(0);
        o.setCreatedAt(nowLocal());
        o.setUpdatedAt(nowLocal());
        im3.m2.orderMapper.insert(o);
        long orderId = o.getId();

        OrderSnapshotRow snap = new OrderSnapshotRow();
        snap.setOrderId(orderId);
        snap.setProductName("视频咨询");
        snap.setPriceCent(10000L);
        snap.setDurationMin(durationMin);
        snap.setServiceMode("VIDEO");
        snap.setCommissionRateBp(2000);
        snap.setCreatedAt(nowLocal());
        im3.m2.orderMapper.insertSnapshot(snap);

        OrderAppointmentRow a = new OrderAppointmentRow();
        a.setOrderId(orderId);
        a.setSeq(1);
        a.setStartAt(apptStart);
        a.setEndAt(apptStart.plusMinutes(durationMin));
        a.setStatus(apptStatus);
        a.setCreatedAt(nowLocal());
        a.setUpdatedAt(nowLocal());
        im3.m2.orderMapper.insertAppointment(a);
        long apptId = a.getId();

        ImConversationRow c = new ImConversationRow();
        c.setType(ImConversationRow.TYPE_ORDER);
        c.setOrderId(orderId);
        c.setUserId(userId);
        c.setCounselorId(counselor.id());
        c.setStatus(convStatus);
        c.setReadOnly(ImConversationRow.STATUS_ENDED.equals(convStatus));
        if (ImConversationRow.STATUS_SERVING.equals(convStatus)) {
            c.setStartedAt(apptStart);
            c.setBaseDurationSec(String.valueOf(durationMin * 60));
            c.setExtraDurationSec("0");
        }
        c.setCreatedAt(nowLocal());
        c.setUpdatedAt(nowLocal());
        long sessionId = im3.imMapper.seedConversation(c);
        return new Seeded(orderId, apptId, sessionId);
    }

    /** 种一笔服务中的咨询订单（预约 SERVING、会话 SERVING、startedAt=now，时长 durationMin）。 */
    public Seeded seedServing(long userId, CounselorAccount counselor, int durationMin) {
        return seedServingAt(userId, counselor, nowLocal(), durationMin);
    }

    public Seeded seedServingAt(long userId, CounselorAccount counselor, LocalDateTime startedAt, int durationMin) {
        Seeded s = seedConsult(userId, counselor, "SERVING", startedAt, durationMin, ImConversationRow.STATUS_PENDING);
        // 手工置为服务中（会话 startedAt 精确到 startedAt）
        ImConversationRow c = im3.imMapper.conversations.get(s.sessionId());
        c.setStatus(ImConversationRow.STATUS_SERVING);
        c.setStartedAt(startedAt);
        c.setBaseDurationSec(String.valueOf(durationMin * 60));
        c.setExtraDurationSec("0");
        return s;
    }

    /** 种一笔服务中的倾听订单（status=SERVING，无预约）。 */
    public Seeded seedListeningServing(long userId, CounselorAccount counselor, int durationMin) {
        OrderRow o = new OrderRow();
        o.setType("LISTENING");
        o.setOrderNo("ZL" + System.nanoTime());
        o.setUserId(userId);
        o.setCounselorId(counselor.id());
        o.setServiceMode("VOICE");
        o.setQuantity("1");
        o.setUsedCount("0");
        o.setStatus("SERVING");
        o.setVersion(0);
        o.setCreatedAt(nowLocal());
        o.setUpdatedAt(nowLocal());
        im3.m2.orderMapper.insert(o);
        long orderId = o.getId();
        ImConversationRow c = new ImConversationRow();
        c.setType(ImConversationRow.TYPE_ORDER);
        c.setOrderId(orderId);
        c.setUserId(userId);
        c.setCounselorId(counselor.id());
        c.setStatus(ImConversationRow.STATUS_SERVING);
        c.setReadOnly(false);
        c.setStartedAt(nowLocal());
        c.setBaseDurationSec(String.valueOf(durationMin * 60));
        c.setExtraDurationSec("0");
        c.setCreatedAt(nowLocal());
        c.setUpdatedAt(nowLocal());
        long sessionId = im3.imMapper.seedConversation(c);
        return new Seeded(orderId, 0L, sessionId);
    }
}