package com.ruoyi.zhishan.common.error;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.TestPaths;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * L2 契约测试（TK-003/TK-005）：ErrorCode 注册表 ↔ API-001.openapi.yaml ↔ 业务代码字面量三方一致。
 * - enum(30) == info.x-error-codes(30)
 * - 每个 operation 的 x-error-codes 非空且 ⊆ enum；每个 enum 至少被一个 operation 引用
 * - 代码里 new ApiException("CODE"...) / ApiResponse.error("CODE"...) 的字面量必须在 enum 内
 */
class ErrorCodeContractTest {
    private static final Pattern CODE_LITERAL = Pattern.compile("(?:new ApiException\\(|ApiResponse\\.error\\()\\s*\"([A-Z][A-Z0-9_]+)\"");

    private static JsonNode api() throws Exception {
        return new ObjectMapper().readTree(TestPaths.docs("02-design/API-001.openapi.yaml").toFile());
    }

    @Test
    void enumMatchesContractErrorCodesExactly() throws Exception {
        JsonNode api = api();
        Set<String> contract = new HashSet<>();
        api.get("info").get("x-error-codes").forEach(n -> contract.add(n.asText()));
        Set<String> java = new HashSet<>();
        for (ErrorCode c : ErrorCode.values()) java.add(c.name());
        assertEquals(30, contract.size());
        assertEquals(contract, java, "ErrorCode 与 API-001 info.x-error-codes 不一致");
    }

    @Test
    void everyOperationHasNonEmptyValidErrorCodesAndAllCodesAreUsed() throws Exception {
        JsonNode api = api();
        Set<String> allowed = new HashSet<>();
        for (ErrorCode c : ErrorCode.values()) allowed.add(c.name());
        Set<String> used = new HashSet<>();
        int ops = 0;
        for (Iterator<Map.Entry<String, JsonNode>> it = api.get("paths").fields(); it.hasNext(); ) {
            Map.Entry<String, JsonNode> path = it.next();
            for (Iterator<Map.Entry<String, JsonNode>> mit = path.getValue().fields(); mit.hasNext(); ) {
                Map.Entry<String, JsonNode> op = mit.next();
                if (!List.of("get", "post", "put", "patch", "delete").contains(op.getKey())) continue;
                ops++;
                JsonNode codes = op.getValue().get("x-error-codes");
                String where = op.getKey().toUpperCase() + " " + path.getKey();
                assertNotNull(codes, where + " 缺少 x-error-codes");
                assertTrue(codes.isArray() && codes.size() > 0, where + " x-error-codes 为空");
                for (JsonNode n : codes) {
                    String c = n.asText();
                    assertTrue(allowed.contains(c), where + " 使用未注册错误码 " + c);
                    used.add(c);
                }
            }
        }
        assertEquals(127, ops, "API-001 应有 127 个 operation");
        assertEquals(allowed, used, "存在从未在任何 operation 出现的错误码");
    }

    @Test
    void aliasesResolveToRegisteredCodes() throws Exception {
        JsonNode aliases = api().get("info").get("x-error-code-aliases");
        assertNotNull(aliases, "缺少 x-error-code-aliases");
        Set<String> allowed = new HashSet<>();
        for (ErrorCode c : ErrorCode.values()) allowed.add(c.name());
        for (Iterator<Map.Entry<String, JsonNode>> it = aliases.fields(); it.hasNext(); ) {
            Map.Entry<String, JsonNode> e = it.next();
            assertTrue(allowed.contains(e.getValue().asText()), "别名 " + e.getKey() + " 指向未注册码");
            assertEquals(e.getValue().asText(), ErrorCode.resolve(e.getKey()).name());
        }
        assertEquals(ErrorCode.COMMON_RATE_LIMITED, ErrorCode.resolve("AUTH_RATE_LIMITED"));
    }

    @Test
    void httpStatusAndMessageAreValidForEveryCode() {
        for (ErrorCode c : ErrorCode.values()) {
            assertTrue(c.httpStatus() >= 200 && c.httpStatus() <= 599, c + " HTTP 状态非法");
            assertNotNull(c.defaultMessage());
            assertFalse(c.defaultMessage().isBlank(), c + " 缺少默认提示");
            ApiException ex = new ApiException(c);
            assertEquals(c.name(), ex.errorCode());
            assertEquals(c.httpStatus(), ex.httpStatus());
        }
        assertThrows(IllegalArgumentException.class, () -> ErrorCode.resolve("NOT_A_CODE"));
    }

    @Test
    void codeLiteralsInProductionSourcesAreRegistered() throws Exception {
        Set<String> allowed = new HashSet<>();
        for (ErrorCode c : ErrorCode.values()) allowed.add(c.name());
        Path root = TestPaths.repoRoot().resolve("backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan");
        Set<String> found = new LinkedHashSet<>();
        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String src = Files.readString(f, StandardCharsets.UTF_8);
                Matcher m = CODE_LITERAL.matcher(src);
                while (m.find()) {
                    found.add(m.group(1));
                    if (!allowed.contains(m.group(1))) violations.add(f.getFileName() + " -> " + m.group(1));
                }
            }
        }
        assertTrue(found.size() > 0, "应扫描到至少一个错误码字面量");
        assertTrue(violations.isEmpty(), "存在未在 ErrorCode 注册的错误码字面量: " + violations);
    }
}
