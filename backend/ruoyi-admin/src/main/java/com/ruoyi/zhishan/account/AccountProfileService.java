package com.ruoyi.zhishan.account;

import com.ruoyi.zhishan.account.mapper.AccountCancelLogMapper;
import com.ruoyi.zhishan.account.mapper.UnfinishedOrderMapper;
import com.ruoyi.zhishan.auth.AppUser;
import com.ruoyi.zhishan.auth.UserStore;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.auth.AppTokenService;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 账号与个人资料（TK-007 / API-USER-01-GET、API-USER-01-PATCH、API-USER-02；PRD 4.8 / 4.1）。
 * - 资料字段：昵称、头像、性别、年龄段、城市（user 表 avatar / gender / age_range / city）。
 * - 注销（TC-005 / TC-006）：存在未完成订单则拒绝并提示「存在未完成订单，暂不能注销」；
 *   通过二次确认后：状态置 CANCELED、清除手机号密文/微信绑定/可删资料、写入 account_cancel_log、
 *   使该用户全部已签发令牌失效（AppTokenService.revokeAllForUser），交易与 IM 记录不做删除。
 */
public final class AccountProfileService {
    public static final Set<String> GENDERS = Set.of("MALE", "FEMALE", "UNKNOWN");
    public static final Set<String> AGE_RANGES = Set.of(
            "BELOW_18", "AGE_18_25", "AGE_26_35", "AGE_36_45", "AGE_46_55", "ABOVE_55");
    /** 未完成订单状态并集：咨询 / 倾听 / 测评三类订单的非终态（PENDING_*、SERVING、IN_PROGRESS）。 */
    public static final List<String> UNFINISHED_ORDER_STATUSES = List.of(
            "PENDING_PAY", "PENDING_CONFIRM", "PENDING_SERVE", "PENDING_CONSULT",
            "SERVING", "IN_PROGRESS", "PENDING_EVALUATE");
    public static final String CANCEL_BLOCKED_MESSAGE = "存在未完成订单，暂不能注销";
    public static final String CANCELED_NICKNAME = "已注销用户";
    private static final int NICKNAME_MAX = 20;
    private static final int AVATAR_MAX = 255;
    private static final int CITY_MAX = 32;

    private final UserStore users;
    private final UnfinishedOrderMapper unfinishedOrders;
    private final AccountCancelLogMapper cancelLogs;
    private final AppTokenService tokens;
    private final PhoneCipher phoneCipher;
    private final Clock clock;

    public AccountProfileService(UserStore users, UnfinishedOrderMapper unfinishedOrders,
                                 AccountCancelLogMapper cancelLogs, AppTokenService tokens,
                                 PhoneCipher phoneCipher, Clock clock) {
        this.users = Objects.requireNonNull(users);
        this.unfinishedOrders = Objects.requireNonNull(unfinishedOrders);
        this.cancelLogs = Objects.requireNonNull(cancelLogs);
        this.tokens = Objects.requireNonNull(tokens);
        this.phoneCipher = Objects.requireNonNull(phoneCipher);
        this.clock = Objects.requireNonNull(clock);
    }

    /** API-USER-01-GET：读取当前用户资料。 */
    public Map<String, Object> getProfile(long userId) {
        return view(requireUser(userId));
    }

    /** API-USER-01-PATCH：修改昵称 / 头像 / 性别 / 年龄段 / 城市（至少一项）。 */
    public Map<String, Object> updateProfile(long userId, Map<String, Object> req) {
        AppUser user = requireUser(userId);
        if (AppUser.STATUS_CANCELED.equals(user.status())) throw new ApiException(ErrorCode.AUTH_ACCOUNT_CANCELED);
        Map<String, Object> body = req == null ? Map.of() : req;
        boolean changed = false;

        String nickname = user.nickname();
        if (body.containsKey("nickname")) {
            String value = requireText(body.get("nickname"), "昵称");
            if (value.isEmpty() || value.length() > NICKNAME_MAX) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "昵称需为 1-20 个字符");
            }
            nickname = value;
            changed = true;
        }
        String avatar = user.avatar();
        if (body.containsKey("avatar")) {
            avatar = optionalText(body.get("avatar"), "头像", AVATAR_MAX);
            changed = true;
        }
        String gender = user.gender();
        if (body.containsKey("gender")) {
            String value = optionalText(body.get("gender"), "性别", 16);
            if (value != null && !GENDERS.contains(value)) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "性别取值不合法");
            }
            gender = value;
            changed = true;
        }
        String ageRange = user.ageRange();
        if (body.containsKey("ageRange")) {
            String value = optionalText(body.get("ageRange"), "年龄段", 16);
            if (value != null && !AGE_RANGES.contains(value)) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "年龄段取值不合法");
            }
            ageRange = value;
            changed = true;
        }
        String city = user.city();
        if (body.containsKey("city")) {
            city = optionalText(body.get("city"), "城市", CITY_MAX);
            changed = true;
        }
        if (!changed) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "缺少可更新字段（昵称、头像、性别、年龄段、城市）");
        AppUser saved = users.save(user.withProfile(nickname, avatar, gender, ageRange, city));
        return view(saved);
    }

    /**
     * API-USER-02：注销账号。body 需 {@code confirm=true}（二次确认凭证）。
     * 返回 canceled/status/canceledAt/logId。
     */
    public Map<String, Object> cancelAccount(long userId, Map<String, Object> req) {
        AppUser user = requireUser(userId);
        if (AppUser.STATUS_CANCELED.equals(user.status())) throw new ApiException(ErrorCode.AUTH_ACCOUNT_CANCELED);
        Object confirm = req == null ? null : req.get("confirm");
        if (!(Boolean.TRUE.equals(confirm) || "true".equalsIgnoreCase(String.valueOf(confirm)))) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请完成二次确认后再注销");
        }
        int unfinished = unfinishedOrders.countUnfinished(userId, UNFINISHED_ORDER_STATUSES);
        if (unfinished > 0) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, CANCEL_BLOCKED_MESSAGE);
        }
        Instant now = clock.instant();
        AppUser saved = users.save(user.canceled(CANCELED_NICKNAME));
        AccountCancelLogRow log = AccountCancelLogRow.of(userId, user.phoneHash(), "USER_INITIATED", now);
        cancelLogs.insert(log);
        tokens.revokeAllForUser(userId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("canceled", true);
        out.put("status", saved.status());
        out.put("canceledAt", now.toString());
        out.put("logId", log.getId());
        return out;
    }

    private AppUser requireUser(long userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权执行该操作"));
    }

    private Map<String, Object> view(AppUser user) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", user.id());
        out.put("nickname", user.nickname());
        out.put("avatar", user.avatar());
        out.put("gender", user.gender());
        out.put("ageRange", user.ageRange());
        out.put("city", user.city());
        out.put("status", user.status());
        out.put("phoneMasked", maskPhone(user.phoneCipher()));
        return out;
    }

    private String maskPhone(String stored) {
        if (stored == null || stored.isBlank()) return null;
        try {
            String plain = phoneCipher.decrypt(stored);
            if (plain == null || plain.length() < 7) return null;
            return plain.substring(0, 3) + "****" + plain.substring(plain.length() - 4);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String requireText(Object raw, String label) {
        if (!(raw instanceof String s)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "格式不合法");
        return s.trim();
    }

    /** 可清空字段：null 或空串 → null；超长 → 400。 */
    private static String optionalText(Object raw, String label, int max) {
        if (raw == null) return null;
        if (!(raw instanceof String s)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "格式不合法");
        String value = s.trim();
        if (value.isEmpty()) return null;
        if (value.length() > max) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "长度不能超过 " + max + " 个字符");
        return value;
    }
}