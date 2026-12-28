package com.ruoyi.zhishan.m10;

import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AuthContextFilter;
import com.ruoyi.zhishan.content.ContentController;
import com.ruoyi.zhishan.content.ContentService;
import com.ruoyi.zhishan.content.HomeSlotRow;
import com.ruoyi.zhishan.m9.M9TestStack;
import java.time.Instant;
import java.time.LocalDateTime;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M10 内容测试装配：M9 测试栈 + 内存 ContentMapper + ContentService + 独立 MockMvc。 */
public final class M10TestStack {
    public final M9TestStack m9;
    public final M10Fakes.ContentMapperFake contentMapper = new M10Fakes.ContentMapperFake();
    public final ContentService content;
    public final MockMvc mvc;

    public M10TestStack() { this(Instant.parse("2026-12-28T02:00:00Z")); }

    public M10TestStack(Instant now) {
        this.m9 = new M9TestStack(now);
        this.content = new ContentService(contentMapper, m9.m8.m7.m6.m4.im3.m2.s4.clock);
        this.mvc = MockMvcBuilders.standaloneSetup(new ContentController(content))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AuthContextFilter(m9.m8.m7.m6.m4.im3.m2.s4.tokens))
                .build();
    }

    public long newUser(String phone) { return m9.newUser(phone); }

    public String token(long userId) { return m9.token(userId); }

    public LocalDateTime nowLocal() { return m9.nowLocal(); }

    public HomeSlotRow seedSlot(String code, String title, String status, int sort, LocalDateTime startAt, LocalDateTime endAt) {
        return contentMapper.seedSlot(code, title, status, sort, startAt, endAt);
    }
}