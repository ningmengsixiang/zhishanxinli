package com.ruoyi.zhishan.auth;

import static org.junit.jupiter.api.Assertions.*;

import com.jayway.jsonpath.JsonPath;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.auth.AuthContextHolder;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * S1 持久化基线集成验收（真实 MySQL + Redis + Flyway 迁移 + Spring 全上下文）：
 * 发码 → 验证码登录自动注册 → 核对 user / user_login_log / consent_record 三表 → 退出 → Redis 撤销黑名单 → 撤销后访问 403。
 * 需外部依赖：scripts/dev-deps.sh start && scripts/dev-deps.sh init-db；运行：
 * ZHISHAN_S1_IT=true mvn -q -pl ruoyi-admin -am -Dtest=AuthPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
 */
@EnabledIfEnvironmentVariable(named = "ZHISHAN_S1_IT", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.druid.master.url=${S1_IT_DB_URL:jdbc:mysql://127.0.0.1:3307/zhishanxinli?useUnicode=true&characterEncoding=utf8&zeroDateTimeBehavior=convertToNull&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai}",
        "spring.datasource.druid.master.username=${S1_IT_DB_USER:root}",
        "spring.datasource.druid.master.password=${S1_IT_DB_PASSWORD:}",
        "spring.data.redis.host=${S1_IT_REDIS_HOST:127.0.0.1}",
        "spring.data.redis.port=${S1_IT_REDIS_PORT:6380}",
        "spring.data.redis.database=0",
        "spring.data.redis.password=",
        "token.secret=s1-it-token-secret-0123456789abcdef",
        "spring.quartz.auto-startup=false"
})
@Import(AuthPersistenceIT.ProbeConfig.class)
class AuthPersistenceIT {
    @LocalServerPort int port;
    @Autowired DataSource dataSource;
    @Autowired StringRedisTemplate redis;
    @Autowired SmsSender smsSender;
    @Autowired com.ruoyi.zhishan.common.pii.PhoneCipher phoneCipher;

    private final HttpClient http = HttpClient.newHttpClient();

    @TestConfiguration
    static class ProbeConfig {
        @Bean
        ProbeController probeController() { return new ProbeController(); }
    }

    @RestController
    static class ProbeController {
        @GetMapping("/api/v1/it/probe")
        public Map<String, Object> probe() {
            AuthContext ctx = AuthContextHolder.require();
            return Map.of("userId", ctx.userId(), "role", ctx.role());
        }
    }

    private HttpResponse<String> post(String path, String json, String bearer) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (bearer != null) b.header("Authorization", "Bearer " + bearer);
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path, String bearer) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET();
        if (bearer != null) b.header("Authorization", "Bearer " + bearer);
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void smsLoginPersistsAndLogoutRevokesTokenInRedis() throws Exception {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        String phone = "139" + String.format("%08d", System.nanoTime() % 100_000_000L);

        // 1) 发码（真实链路）
        HttpResponse<String> sendRes = post("/api/v1/app/auth/sms/send",
                "{\"phone\":\"" + phone + "\",\"agreed\":true}", null);
        assertEquals(200, sendRes.statusCode(), sendRes.body());
        String traceId = sendRes.headers().firstValue("X-Trace-Id").orElse("");
        assertFalse(traceId.isBlank(), "TraceIdFilter 必须在真实应用注册");
        assertEquals(traceId, JsonPath.read(sendRes.body(), "$.traceId"));

        // 2) 验证码登录 → 自动注册
        String code = ((MockSmsSender) smsSender).lastCode(phone).orElseThrow();
        HttpResponse<String> loginRes = post("/api/v1/app/auth/login/sms",
                "{\"phone\":\"" + phone + "\",\"code\":\"" + code + "\",\"agreed\":true,\"privacyVersion\":\"2026-12\"}", null);
        assertEquals(200, loginRes.statusCode(), loginRes.body());
        String body = loginRes.body();
        String token = JsonPath.read(body, "$.data.token");
        int userId = ((Number) JsonPath.read(body, "$.data.user.id")).intValue();
        assertTrue((Boolean) JsonPath.read(body, "$.data.isNew"));
        assertTrue((Boolean) JsonPath.read(body, "$.data.home"));

        // 3) user 行：not null phone_hash 且非明文；phone_cipher 为 AES-256-GCM 密文（可解回原手机号）；昵称 = 用户+后4位
        Map<String, Object> userRow = jdbc.queryForMap(
                "SELECT phone_hash, phone_cipher, nickname, status, privacy_version FROM `user` WHERE id = ?", userId);
        assertNotNull(userRow.get("phone_hash"));
        assertNotEquals(phone, userRow.get("phone_hash"));
        String storedCipher = (String) userRow.get("phone_cipher");
        assertNotNull(storedCipher, "注册时必须写入 phone_cipher");
        assertTrue(storedCipher.startsWith(com.ruoyi.zhishan.common.pii.PhoneCipher.PREFIX), storedCipher);
        assertFalse(storedCipher.contains(phone), "phone_cipher 不得含明文手机号");
        assertEquals(phone, phoneCipher.decrypt(storedCipher), "phone_cipher 必须能用应用密钥解回原手机号");
        assertEquals("用户" + phone.substring(phone.length() - 4), userRow.get("nickname"));
        assertEquals("ACTIVE", userRow.get("status"));
        assertEquals("2026-12", userRow.get("privacy_version"));

        // 4) 登录日志：SUCCESS 1 条，phone_hash 一致，库内不得出现明文手机号
        List<Map<String, Object>> logs = jdbc.queryForList(
                "SELECT * FROM user_login_log WHERE user_id = ? ORDER BY id", userId);
        assertEquals(1, logs.size());
        Map<String, Object> log = logs.get(0);
        assertEquals("SUCCESS", log.get("result"));
        assertEquals("SMS", log.get("login_type"));
        assertEquals(userRow.get("phone_hash"), log.get("phone_hash"));
        for (Object v : log.values()) {
            assertFalse(String.valueOf(v).contains(phone), "登录日志不得含明文手机号");
        }

        // 5) 协议同意：USER_AGREEMENT + PRIVACY_POLICY 各一条（version 字符串 2026-12）
        Integer consents = jdbc.queryForObject(
                "SELECT COUNT(*) FROM consent_record WHERE user_id = ? AND version = '2026-12'", Integer.class, userId);
        assertEquals(2, consents);

        // 6) 受保护路径：无 token 403；有效 token 200
        HttpResponse<String> noToken = get("/api/v1/it/probe", null);
        assertEquals(403, noToken.statusCode(), noToken.body());
        assertEquals("AUTH_FORBIDDEN", JsonPath.read(noToken.body(), "$.code"));
        HttpResponse<String> withToken = get("/api/v1/it/probe", token);
        assertEquals(200, withToken.statusCode(), withToken.body());
        assertEquals(userId, ((Number) JsonPath.read(withToken.body(), "$.userId")).intValue());
        assertEquals("USER", JsonPath.read(withToken.body(), "$.role"));

        // 7) 退出 → Redis 撤销黑名单键存在且 TTL 合理
        HttpResponse<String> logoutRes = post("/api/v1/app/auth/logout", "{}", token);
        assertEquals(200, logoutRes.statusCode(), logoutRes.body());
        String payload = new String(Base64.getUrlDecoder().decode(token.substring(0, token.indexOf('.'))),
                StandardCharsets.UTF_8);
        String jti = payload.split("\\|")[3];
        String key = "zhishan:token:revoked:" + jti;
        assertEquals(Boolean.TRUE, redis.hasKey(key), "退出后 jti 必须进入 Redis 撤销黑名单");
        Long ttl = redis.getExpire(key);
        assertTrue(ttl != null && ttl > 0 && ttl <= 604800, "TTL 应为令牌剩余有效期，实际 " + ttl);

        // 8) 已撤销 token 再访问受保护路径 → 403（Redis 黑名单生效）
        HttpResponse<String> afterLogout = get("/api/v1/it/probe", token);
        assertEquals(403, afterLogout.statusCode(), afterLogout.body());

        // 9) Flyway 历史表有 V1 成功记录，且 9 张首批表存在
        Integer applied = jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success = 1", Integer.class);
        assertEquals(1, applied);
        for (String table : List.of("user", "user_login_log", "consent_record", "counselor",
                "counselor_cert", "counselor_product", "schedule_slot", "service_order", "state_transition_log")) {
            Integer n = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ?",
                    Integer.class, table);
            assertEquals(1, n, "缺少表 " + table);
        }
    }
}