package com.ruoyi.zhishan.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** L2 HTTP contract-level tests for TC-001..004. */
class ZhishanAuthControllerTest {
    private MockMvc mvc;
    @BeforeEach void setUp() { mvc = MockMvcBuilders.standaloneSetup(new ZhishanAuthController()).build(); }

    @Test void tc001_unagreedSmsSendReturnsAgreementError() throws Exception {
        mvc.perform(post("/api/v1/app/auth/sms/send").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"13800001234\",\"agreed\":false}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("AUTH_AGREEMENT_REQUIRED"))
            .andExpect(jsonPath("$.msg").value("请先阅读并同意《用户协议》《隐私政策》"));
    }

    @Test void tc002_newPhoneLoginReturnsTokenNewUserHomeAndLoginLog() throws Exception {
        mvc.perform(post("/api/v1/app/auth/sms/send").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"13800001234\",\"agreed\":true}")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/app/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"13800001234\",\"code\":\"123456\",\"agreed\":true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.isNew").value(true))
            .andExpect(jsonPath("$.home").value(true))
            .andExpect(jsonPath("$.profileGuide").value(true))
            .andExpect(jsonPath("$.loginLogCount").value(1));
    }

    @Test void tc003_wrongCodeReturnsBadCodeMessageAndNoToken() throws Exception {
        mvc.perform(post("/api/v1/app/auth/sms/send").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"13800001234\",\"agreed\":true}")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/app/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"13800001234\",\"code\":\"000000\",\"agreed\":true}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("AUTH_CODE_INVALID"))
            .andExpect(jsonPath("$.msg").value("验证码错误，请重新输入"))
            .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test void tc004_sixthLoginAfterFiveFailuresReturnsRateLimited() throws Exception {
        mvc.perform(post("/api/v1/app/auth/sms/send").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"13800001234\",\"agreed\":true}")).andExpect(status().isOk());
        for (int i=0;i<5;i++) mvc.perform(post("/api/v1/app/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"13800001234\",\"code\":\"000000\",\"agreed\":true}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/app/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"13800001234\",\"code\":\"123456\",\"agreed\":true}"))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.code").value("COMMON_RATE_LIMITED"))
            .andExpect(jsonPath("$.msg").value("操作过于频繁，请稍后再试"));
    }

    @Test void nfr201_unagreedLoginRejectedWithNoToken() throws Exception {
        mvc.perform(post("/api/v1/app/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"13800001234\",\"code\":\"123456\",\"agreed\":false}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("AUTH_AGREEMENT_REQUIRED"))
            .andExpect(jsonPath("$.token").doesNotExist());
    }
}
