package com.ruoyi.zhishan.m8;

import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AuthContextFilter;
import com.ruoyi.zhishan.m7.M7TestStack;
import com.ruoyi.zhishan.notify.MockNotifySmsGateway;
import com.ruoyi.zhishan.notify.MockPushGateway;
import com.ruoyi.zhishan.notify.NotificationController;
import com.ruoyi.zhishan.notify.NotificationService;
import com.ruoyi.zhishan.notify.NotifySmsGateway;
import com.ruoyi.zhishan.notify.PushGateway;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M8 通知中心测试装配：M7 测试栈（鉴权 token）+ 内存 NotifyMapper + Mock 推送/短信 + 独立 MockMvc。 */
public final class M8TestStack {
    public final M7TestStack m7;
    public final M8Fakes.NotifyMapperFake notifyMapper = new M8Fakes.NotifyMapperFake();
    public final MockPushGateway pushGateway = new MockPushGateway();
    public final MockNotifySmsGateway smsGateway = new MockNotifySmsGateway();
    public final Map<Long, String> phones = new HashMap<>();
    public final NotificationService notifications;
    public final MockMvc mvc;

    public M8TestStack() { this(Instant.parse("2026-12-28T02:00:00Z")); }

    public M8TestStack(Instant now) {
        this.m7 = new M7TestStack(now);
        this.notifications = buildService(true, Set.of(NotificationService.EVENT_CONSULT_CONFIRMED), pushGateway);
        this.mvc = MockMvcBuilders.standaloneSetup(new NotificationController(notifications))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AuthContextFilter(m7.m6.m4.im3.m2.s4.tokens))
                .build();
    }

    public NotificationService buildService(boolean pushEnabled, Set<String> smsEvents, PushGateway gateway) {
        PushGateway gw = gateway != null ? gateway : pushGateway;
        return new NotificationService(notifyMapper, userId -> phones.get(userId), gw, smsGateway,
                m7.m6.m4.im3.m2.s4.clock, pushEnabled, smsEvents);
    }

    public long newUser(String phone) {
        long id = m7.newUser(phone);
        phones.put(id, phone);
        return id;
    }

    public String token(long userId) { return m7.token(userId); }

    public LocalDateTime nowLocal() { return m7.nowLocal(); }

    public void advanceSeconds(long seconds) { m7.advanceSeconds(seconds); }

    public String pushEventType(NotifySmsGateway ignored) { return null; }
}
