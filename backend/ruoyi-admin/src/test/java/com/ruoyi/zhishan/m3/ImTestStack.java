package com.ruoyi.zhishan.m3;

import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AuthContextFilter;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.im.ImController;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.ImMessageService;
import com.ruoyi.zhishan.im.ImSessionService;
import com.ruoyi.zhishan.im.SessionGuard;
import com.ruoyi.zhishan.m2.M2TestStack;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M3-IM 测试装配：M2 测试栈（用户/认证/目录/商品/排期/订单）+ IM 服务 + 内存 ImMapper 假实现 + 真实鉴权过滤器 + MockMvc。 */
public final class ImTestStack {
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    public final M2TestStack m2;
    public final ImFakes.ImMapperFake imMapper = new ImFakes.ImMapperFake();
    public final SessionGuard guard;
    public final ImMessageService messages;
    public final ImSessionService sessions;
    public final MockMvc mvc;

    public ImTestStack() {
        this(com.ruoyi.zhishan.s4.S4TestStack.DEFAULT_NOW);
    }

    public ImTestStack(Instant now) {
        this.m2 = new M2TestStack(now);
        this.guard = new SessionGuard(imMapper, m2.s4.counselorMapper);
        this.sessions = new ImSessionService(imMapper, guard, m2.s4.counselorMapper, m2.s4.users, m2.orderMapper, 2, m2.s4.clock);
        this.messages = new ImMessageService(imMapper, guard, 2, 20, m2.s4.clock);
        this.mvc = MockMvcBuilders.standaloneSetup(new ImController(sessions, messages))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AuthContextFilter(m2.s4.tokens))
                .build();
    }

    public LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(m2.s4.clock.instant(), SHANGHAI);
    }

    public long newUser(String phone) { return m2.newUser(phone); }

    public String token(long userId) { return m2.token(userId); }

    public CounselorAccount newCounselor(String phone, String name) { return m2.newCounselor(phone, name); }

    public String counselorToken(CounselorAccount acc) { return m2.counselorToken(acc); }

    /** 售前私聊会话（OPEN、只读 0）。 */
    public long seedPresale(long userId, long counselorId) {
        ImConversationRow c = new ImConversationRow();
        c.setType(ImConversationRow.TYPE_PRESALE);
        c.setUserId(userId);
        c.setCounselorId(counselorId);
        c.setStatus(ImConversationRow.STATUS_OPEN);
        c.setReadOnly(false);
        c.setCreatedAt(nowLocal());
        c.setUpdatedAt(nowLocal());
        return imMapper.seedConversation(c);
    }

    public long seedOrder(long orderId, long userId, long counselorId, String status, LocalDateTime startedAt,
                          boolean readOnly, String baseSec, String extraSec) {
        ImConversationRow c = new ImConversationRow();
        c.setType(ImConversationRow.TYPE_ORDER);
        c.setOrderId(orderId);
        c.setUserId(userId);
        c.setCounselorId(counselorId);
        c.setStatus(status);
        c.setReadOnly(readOnly);
        c.setStartedAt(startedAt);
        c.setBaseDurationSec(baseSec);
        c.setExtraDurationSec(extraSec);
        c.setCreatedAt(nowLocal());
        c.setUpdatedAt(nowLocal());
        return imMapper.seedConversation(c);
    }

    public ImConversationRow conv(long sessionId) { return imMapper.conversation(sessionId); }

    /** 新建一条真实订单（M2 OrderService.createOrder，生成订单 + 快照 + 状态机记录）并返回 orderId。 */
    public long realOrder(long userId, long counselorId, String mode, int durationMin) {
        long productId = m2.onSaleProduct(counselorId, "图文咨询", mode, 10000, durationMin);
        var slot = m2.seedSlot(counselorId, nowLocal().plusDays(2), durationMin);
        return m2.createOrder(userId, productId, mode, 1, slot.getId());
    }
}