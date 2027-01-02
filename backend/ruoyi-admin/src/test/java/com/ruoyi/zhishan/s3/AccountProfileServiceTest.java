package com.ruoyi.zhishan.s3;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.account.AccountProfileService;
import com.ruoyi.zhishan.account.AccountCancelLogRow;
import com.ruoyi.zhishan.auth.AppUser;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.auth.AppTokenService;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** TK-007 / TC-005 / TC-006：个人资料、账号设置、注销（未完成订单拦截、二次确认、匿名化、会话失效、注销日志）。 */
class AccountProfileServiceTest {
    private S3TestStack stack;
    private long userId;

    @BeforeEach void setUp() {
        stack = new S3TestStack();
        userId = stack.newUser("13800001234");
    }

    @Test void profilePatchUpdatesAllowedFieldsAndReturnsMaskedPhone() {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("nickname", "猛爷");
        req.put("avatar", "https://cdn.example.com/a.png");
        req.put("gender", "MALE");
        req.put("ageRange", "AGE_26_35");
        req.put("city", "济宁");
        Map<String, Object> out = stack.accounts.updateProfile(userId, req);
        assertEquals("猛爷", out.get("nickname"));
        assertEquals("https://cdn.example.com/a.png", out.get("avatar"));
        assertEquals("MALE", out.get("gender"));
        assertEquals("AGE_26_35", out.get("ageRange"));
        assertEquals("济宁", out.get("city"));
        assertEquals("138****1234", out.get("phoneMasked"));
        assertEquals("ACTIVE", out.get("status"));
        AppUser saved = stack.users.findById(userId).orElseThrow();
        assertEquals("猛爷", saved.nickname());
        assertEquals("济宁", saved.city());
    }

    @Test void profilePatchValidatesEveryField() {
        ApiException empty = S3TestStack.expectApiError(() -> stack.accounts.updateProfile(userId, Map.of()));
        assertEquals("COMMON_PARAM_INVALID", empty.errorCode());
        assertEquals(400, empty.httpStatus());

        assertEquals("昵称需为 1-20 个字符", S3TestStack.expectApiError(
                () -> stack.accounts.updateProfile(userId, Map.of("nickname", "  "))).getMessage());
        assertEquals("昵称需为 1-20 个字符", S3TestStack.expectApiError(
                () -> stack.accounts.updateProfile(userId, Map.of("nickname", "一".repeat(21)))).getMessage());
        assertEquals("性别取值不合法", S3TestStack.expectApiError(
                () -> stack.accounts.updateProfile(userId, Map.of("gender", "X"))).getMessage());
        assertEquals("年龄段取值不合法", S3TestStack.expectApiError(
                () -> stack.accounts.updateProfile(userId, Map.of("ageRange", "99-100"))).getMessage());
        assertEquals("城市长度不能超过 32 个字符", S3TestStack.expectApiError(
                () -> stack.accounts.updateProfile(userId, Map.of("city", "城".repeat(33)))).getMessage());
        assertEquals("缺少可更新字段（昵称、头像、性别、年龄段、城市）", S3TestStack.expectApiError(
                () -> stack.accounts.updateProfile(userId, Map.of("unknown", "x"))).getMessage());
        // 未变更：昵称仍是初始值
        assertEquals("用户1234", stack.accounts.getProfile(userId).get("nickname"));
    }

    @Test void tc006_cancelRequiresSecondConfirmation() {
        ApiException err = S3TestStack.expectApiError(() -> stack.accounts.cancelAccount(userId, Map.of()));
        assertEquals("COMMON_PARAM_INVALID", err.errorCode());
        assertEquals("请完成二次确认后再注销", err.getMessage());
        assertEquals(AppUser.STATUS_ACTIVE, stack.users.findById(userId).orElseThrow().status());
        assertEquals(0, stack.cancelLogs.rows.size());
    }

    @Test void tc005_unfinishedOrderBlocksCancel() {
        stack.unfinishedOrders.unfinished = 1;
        String token = stack.token(userId);
        ApiException err = S3TestStack.expectApiError(
                () -> stack.accounts.cancelAccount(userId, Map.of("confirm", true)));
        assertEquals("COMMON_PARAM_INVALID", err.errorCode());
        assertEquals("存在未完成订单，暂不能注销", err.getMessage());
        AppUser user = stack.users.findById(userId).orElseThrow();
        assertEquals(AppUser.STATUS_ACTIVE, user.status());
        assertEquals(0, stack.cancelLogs.rows.size());
        assertTrue(stack.tokens.verify(token).isPresent(), "拦截注销不得使会话失效");
    }

    @Test void tc006_cancelAnonymizesDataRevokesAllSessionsAndWritesLog() {
        String tokenA = stack.token(userId);
        stack.clock.advanceSeconds(1);
        String tokenB = stack.token(userId);
        assertTrue(stack.tokens.verify(tokenA).isPresent());
        assertTrue(stack.tokens.verify(tokenB).isPresent());

        Map<String, Object> out = stack.accounts.cancelAccount(userId, Map.of("confirm", true));
        assertEquals(true, out.get("canceled"));
        assertEquals("CANCELED", out.get("status"));
        assertNotNull(out.get("canceledAt"));
        assertNotNull(out.get("logId"));

        AppUser user = stack.users.findById(userId).orElseThrow();
        assertEquals(AppUser.STATUS_CANCELED, user.status());
        assertNull(user.phoneCipher(), "手机号密文必须清除");
        assertNull(user.avatar());
        assertEquals("已注销用户", user.nickname());
        assertNotNull(user.phoneHash(), "保留手机号哈希用于阻止同一手机号再次登录");

        assertEquals(1, stack.cancelLogs.countByUser(userId));
        AccountCancelLogRow log = stack.cancelLogs.rows.get(0);
        assertEquals(userId, log.getUserId());
        assertEquals(user.phoneHash(), log.getPhoneHash());
        assertEquals("USER_INITIATED", log.getReason());

        assertTrue(stack.tokens.verify(tokenA).isEmpty(), "注销后此前签发的会话（设备 A）必须失效");
        assertTrue(stack.tokens.verify(tokenB).isEmpty(), "注销后此前签发的会话（设备 B）必须失效");

        ApiException again = S3TestStack.expectApiError(
                () -> stack.accounts.cancelAccount(userId, Map.of("confirm", true)));
        assertEquals("AUTH_ACCOUNT_CANCELED", again.errorCode());
        assertEquals(403, again.httpStatus());
        assertEquals(1, stack.cancelLogs.rows.size(), "重复注销不得重复写日志");
    }

    @Test void tc006_tokenIssuedAfterRevocationBoundaryIsValid() {
        S3TestStack.MutableClock clock = new S3TestStack.MutableClock(stack.clock.now);
        AppTokenService svc = new AppTokenService("test-secret-1234567890", Duration.ofDays(7), clock);
        String before = svc.issue(userId, "USER");
        assertTrue(svc.verify(before).isPresent());
        svc.revokeAllForUser(userId);
        assertTrue(svc.verify(before).isEmpty());
        clock.advanceSeconds(1);
        String after = svc.issue(userId, "USER");
        assertTrue(svc.verify(after).isPresent(), "水位之后签发的令牌仍有效");
    }
}