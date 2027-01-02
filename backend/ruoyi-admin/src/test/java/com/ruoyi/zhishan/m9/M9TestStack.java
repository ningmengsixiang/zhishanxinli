package com.ruoyi.zhishan.m9;

import com.ruoyi.zhishan.assessment.AssessmentController;
import com.ruoyi.zhishan.assessment.AssessmentDefinitionRow;
import com.ruoyi.zhishan.assessment.OnlineAssessmentService;
import com.ruoyi.zhishan.common.ApiExceptionHandler;
import com.ruoyi.zhishan.common.TraceIdFilter;
import com.ruoyi.zhishan.common.auth.AuthContextFilter;
import com.ruoyi.zhishan.m8.M8TestStack;
import java.time.Instant;
import java.time.LocalDateTime;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** M9 在线测评测试装配：M8 测试栈（鉴权 token）+ 内存 AssessmentMapper + OnlineAssessmentService + 独立 MockMvc。 */
public final class M9TestStack {
    public final M8TestStack m8;
    public final M9Fakes.AssessmentMapperFake assessmentMapper = new M9Fakes.AssessmentMapperFake();
    public final OnlineAssessmentService assessments;
    public final MockMvc mvc;

    public M9TestStack() { this(Instant.parse("2026-12-28T02:00:00Z")); }

    public M9TestStack(Instant now) {
        this.m8 = new M8TestStack(now);
        this.assessments = new OnlineAssessmentService(assessmentMapper, m8.m7.m6.m4.im3.m2.s4.clock);
        this.mvc = MockMvcBuilders.standaloneSetup(new AssessmentController(assessments))
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new TraceIdFilter(), new AuthContextFilter(m8.m7.m6.m4.im3.m2.s4.tokens))
                .build();
    }

    public long newUser(String phone) { return m8.newUser(phone); }

    public String token(long userId) { return m8.token(userId); }

    public LocalDateTime nowLocal() { return m8.nowLocal(); }

    public AssessmentDefinitionRow seedAssessment(String title, long priceCent, String status, int questionCount) {
        return assessmentMapper.seedWithQuestions(title, priceCent, status, questionCount);
    }
}
