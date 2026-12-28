package com.ruoyi.zhishan.m8;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** M8 L2 HTTP：API-NOTIFY-01 通知列表与已读（鉴权 / userType / cursor / markRead / 双方隔离）。 */
class NotifyHttpControllersTest {
    private M8TestStack s;
    private MockMvc mvc;
    private long user;
    private String token;

    @BeforeEach void setUp() {
        s = new M8TestStack();
        mvc = s.mvc;
        user = s.newUser("13800008001");
        token = s.token(user);
    }

    private MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + token);
    }

    @Test void notifications_requiresAuthAndDefaultsToUserInbox() throws Exception {
        mvc.perform(get("/api/v1/app/notifications"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

        for (int i = 1; i <= 21; i++) {
            s.notifyMapper.seed(user, "USER", "TEST_NOTICE", "通知" + i, s.nowLocal().plusSeconds(i), null);
        }
        s.notifyMapper.seed(user, "COUNSELOR", "COUNSELOR_NOTICE", "咨询师通知", s.nowLocal(), null);

        mvc.perform(withToken(get("/api/v1/app/notifications")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.userType").value("USER"))
                .andExpect(jsonPath("$.data.total").value(21))
                .andExpect(jsonPath("$.data.unreadTotal").value(21))
                .andExpect(jsonPath("$.data.pageSize").value(20))
                .andExpect(jsonPath("$.data.hasMore").value(true))
                .andExpect(jsonPath("$.data.nextCursor").value("n:20"))
                .andExpect(jsonPath("$.data.items.length()").value(20))
                .andExpect(jsonPath("$.data.items[0].title").value("通知21"))
                .andExpect(jsonPath("$.data.items[0].read").value(false))
                .andExpect(jsonPath("$.data.items[0].type").value("TEST_NOTICE"));

        mvc.perform(withToken(get("/api/v1/app/notifications").param("userType", "COUNSELOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].title").value("咨询师通知"));
    }

    @Test void notifications_markReadAndCursorWork() throws Exception {
        for (int i = 1; i <= 23; i++) {
            s.notifyMapper.seed(user, "USER", "TEST_NOTICE", "通知" + i, s.nowLocal().plusSeconds(i), null);
        }
        mvc.perform(withToken(get("/api/v1/app/notifications").param("markRead", "true")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updatedCount").value(20))
                .andExpect(jsonPath("$.data.unreadTotal").value(3))
                .andExpect(jsonPath("$.data.items[0].read").value(true));
        mvc.perform(withToken(get("/api/v1/app/notifications").param("cursor", "n:20").param("markRead", "true")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(3))
                .andExpect(jsonPath("$.data.updatedCount").value(3))
                .andExpect(jsonPath("$.data.unreadTotal").value(0))
                .andExpect(jsonPath("$.data.hasMore").value(false));
    }

    @Test void notifications_validationErrorsReturn400() throws Exception {
        mvc.perform(withToken(get("/api/v1/app/notifications").param("cursor", "bad")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        mvc.perform(withToken(get("/api/v1/app/notifications").param("cursor", "n:abc")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        mvc.perform(withToken(get("/api/v1/app/notifications").param("userType", "ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
        mvc.perform(withToken(get("/api/v1/app/notifications").param("markRead", "maybe")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_PARAM_INVALID"));
    }

    @Test void notifications_otherUsersCannotSeeInbox() throws Exception {
        long other = s.newUser("13800008002");
        s.notifyMapper.seed(other, "USER", "TEST_NOTICE", "别人的通知", s.nowLocal(), null);
        mvc.perform(withToken(get("/api/v1/app/notifications")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.items.length()").value(0));
    }
}
