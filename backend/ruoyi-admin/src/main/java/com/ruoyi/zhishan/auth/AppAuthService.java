package com.ruoyi.zhishan.auth;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.auth.AppTokenService;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/**
 * TK-006 移动端登录注册真实服务：验证码发码/登录（未注册手机号自动注册）、App 微信登录、
 * 小程序手机号授权登录、退出登录；登录日志只落 phone_hash，注册时把手机号以 AES-256-GCM 密文写入 user.phone_cipher，协议同意写 consent_record。
 */
public final class AppAuthService {
    public static final String AGREEMENT_REQUIRED_MESSAGE = SmsCodeService.AGREEMENT_REQUIRED_MESSAGE;
    public static final String DEFAULT_PRIVACY_VERSION = "2026-12";
    public static final String SMS_SCENE_LOGIN = "LOGIN";
    public static final String DOC_USER_AGREEMENT = "USER_AGREEMENT";
    public static final String DOC_PRIVACY_POLICY = "PRIVACY_POLICY";

    public static final String LOGIN_TYPE_SMS = "SMS";
    public static final String LOGIN_TYPE_WECHAT = "WECHAT";
    public static final String LOGIN_TYPE_MINIAPP = "MINIAPP";

    private static final String MSG_PHONE_INVALID = "请输入正确的手机号";
    private static final String MSG_FROZEN = "账号已被限制，请联系客服";
    private static final String MSG_CANCELED = "账号已注销";
    /** user_login_log.ua 列为 VARCHAR(255)；微信开发者工具等客户端的 User-Agent 常超长，入库前按字符截断。 */
    private static final int UA_MAX_LENGTH = 255;

    private final SmsCodeService smsCodes;
    private final UserStore users;
    private final LoginLogStore loginLogs;
    private final ConsentStore consents;
    private final AppTokenService tokens;
    private final WechatAuthPort wechat;
    private final MiniappPhonePort miniapp;
    private final PhoneHasher phones;
    private final PhoneCipher phoneCipher;
    private final Clock clock;

    public AppAuthService(SmsCodeService smsCodes, UserStore users, LoginLogStore loginLogs, ConsentStore consents,
                          AppTokenService tokens, WechatAuthPort wechat, MiniappPhonePort miniapp,
                          PhoneHasher phones, PhoneCipher phoneCipher, Clock clock) {
        this.smsCodes = Objects.requireNonNull(smsCodes);
        this.users = Objects.requireNonNull(users);
        this.loginLogs = Objects.requireNonNull(loginLogs);
        this.consents = Objects.requireNonNull(consents);
        this.tokens = Objects.requireNonNull(tokens);
        this.wechat = Objects.requireNonNull(wechat);
        this.miniapp = Objects.requireNonNull(miniapp);
        this.phones = Objects.requireNonNull(phones);
        this.phoneCipher = Objects.requireNonNull(phoneCipher);
        this.clock = Objects.requireNonNull(clock);
    }

    /** API-AUTH-01：发送登录验证码；未同意协议不发码。 */
    public SmsCodeService.SendResult sendLoginCode(String phone, boolean agreed) {
        requireAgreed(agreed);
        requireValidPhone(phone);
        return smsCodes.send(phone, SMS_SCENE_LOGIN, true);
    }

    /** API-AUTH-02：验证码登录；未注册手机号自动注册。 */
    public LoginResult loginBySms(String phone, String code, boolean agreed, String privacyVersion,
                                  String ip, String userAgent) {
        requireAgreed(agreed);
        requireValidPhone(phone);
        String phoneHash = phones.hash(phone);
        try {
            smsCodes.verify(phone, SMS_SCENE_LOGIN, code == null ? "" : code);
        } catch (ApiException e) {
            appendLog(0, phoneHash, LOGIN_TYPE_SMS, ip, userAgent, LoginLog.RESULT_FAIL, e.errorCode());
            throw e;
        }
        AppUser existing = users.findByPhoneHash(phoneHash).orElse(null);
        boolean isNew = existing == null;
        AppUser user = isNew ? registerByPhone(phone, phoneHash, privacyVersion, ip) : existing;
        if (!isNew) recordConsent(user.id(), privacyVersion, ip);
        return completeLogin(user, LOGIN_TYPE_SMS, isNew, ip, userAgent);
    }

    /** API-AUTH-03：App 微信登录（首次自动注册）。 */
    public LoginResult loginByWechat(String code, boolean agreed, String privacyVersion,
                                     String ip, String userAgent) {
        requireAgreed(agreed);
        WechatAuthPort.WechatIdentity identity = wechat.exchangeCode(code);
        AppUser existing = users.findByWechatOpenId(identity.openId()).orElse(null);
        boolean isNew = existing == null;
        AppUser user = isNew
                ? users.save(new AppUser(0, null, null, "微信用户" + suffix(identity.openId()), null, null, null, null,
                        AppUser.STATUS_ACTIVE, identity.openId(), versionOrDefault(privacyVersion), clock.instant(), null))
                : existing;
        recordConsent(user.id(), privacyVersion, ip);
        return completeLogin(user, LOGIN_TYPE_WECHAT, isNew, ip, userAgent);
    }

    /** API-AUTH-04：小程序手机号授权登录（首次自动注册）。 */
    public LoginResult loginByMiniappPhone(String code, String phoneCode, boolean agreed, String privacyVersion,
                                           String ip, String userAgent) {
        requireAgreed(agreed);
        String phone = miniapp.resolvePhone(code, phoneCode);
        requireValidPhone(phone);
        String phoneHash = phones.hash(phone);
        AppUser existing = users.findByPhoneHash(phoneHash).orElse(null);
        boolean isNew = existing == null;
        AppUser user = isNew ? registerByPhone(phone, phoneHash, privacyVersion, ip) : existing;
        if (!isNew) recordConsent(user.id(), privacyVersion, ip);
        return completeLogin(user, LOGIN_TYPE_MINIAPP, isNew, ip, userAgent);
    }

    /** API-AUTH-05：退出登录，使当前 token 立即失效。 */
    public boolean logout(String token) {
        if (token == null || token.isBlank()) {
            throw new ApiException("AUTH_FORBIDDEN", 403, "无权执行该操作");
        }
        tokens.revoke(token);
        return true;
    }

    public boolean isValidToken(String token) {
        return tokens.verify(token).isPresent();
    }

    public int loginLogCount(long userId) {
        return (int) loginLogs.byUserId(userId).stream()
                .filter(l -> LoginLog.RESULT_SUCCESS.equals(l.result())).count();
    }

    private AppUser registerByPhone(String phone, String phoneHash, String privacyVersion, String ip) {
        AppUser saved = users.save(new AppUser(0, phoneHash, phoneCipher.encrypt(phone), "用户" + phone.substring(phone.length() - 4),
                null, null, null, null, AppUser.STATUS_ACTIVE, null, versionOrDefault(privacyVersion), clock.instant(), null));
        recordConsent(saved.id(), privacyVersion, ip);
        return saved;
    }

    private LoginResult completeLogin(AppUser user, String loginType, boolean isNew, String ip, String userAgent) {
        if (AppUser.STATUS_FROZEN.equals(user.status())) {
            appendLog(user.id(), user.phoneHash(), loginType, ip, userAgent, LoginLog.RESULT_FAIL, "AUTH_ACCOUNT_FROZEN");
            throw new ApiException("AUTH_ACCOUNT_FROZEN", 403, MSG_FROZEN);
        }
        if (AppUser.STATUS_CANCELED.equals(user.status())) {
            appendLog(user.id(), user.phoneHash(), loginType, ip, userAgent, LoginLog.RESULT_FAIL, "AUTH_ACCOUNT_CANCELED");
            throw new ApiException("AUTH_ACCOUNT_CANCELED", 403, MSG_CANCELED);
        }
        Instant now = clock.instant();
        String token = tokens.issue(user.id(), AuthContext.ROLE_USER);
        AppUser saved = users.save(user.withLastLoginAt(now));
        appendLog(saved.id(), saved.phoneHash(), loginType, ip, userAgent, LoginLog.RESULT_SUCCESS, "");
        return new LoginResult(token, tokens.expiresInSeconds(), isNew, true, isNew,
                new UserView(saved.id(), saved.nickname(), isNew), loginLogCount(saved.id()));
    }

    private void recordConsent(long userId, String privacyVersion, String ip) {
        String version = versionOrDefault(privacyVersion);
        Instant now = clock.instant();
        consents.record(userId, DOC_USER_AGREEMENT, version, now, ip);
        consents.record(userId, DOC_PRIVACY_POLICY, version, now, ip);
    }

    private void appendLog(long userId, String phoneHash, String loginType, String ip, String userAgent,
                           String result, String reason) {
        loginLogs.append(new LoginLog(0, userId, phoneHash, loginType, ip, truncateUa(userAgent), result, reason,
                clock.instant()));
    }

    private static String truncateUa(String userAgent) {
        if (userAgent == null || userAgent.length() <= UA_MAX_LENGTH) {
            return userAgent;
        }
        return userAgent.substring(0, UA_MAX_LENGTH);
    }

    private static void requireAgreed(boolean agreed) {
        if (!agreed) throw new ApiException("AUTH_AGREEMENT_REQUIRED", 400, AGREEMENT_REQUIRED_MESSAGE);
    }

    private static void requireValidPhone(String phone) {
        if (!PhoneNumbers.isValid(phone)) {
            throw new ApiException("COMMON_PARAM_INVALID", 400, MSG_PHONE_INVALID);
        }
    }

    private static String versionOrDefault(String privacyVersion) {
        return privacyVersion == null || privacyVersion.isBlank() ? DEFAULT_PRIVACY_VERSION : privacyVersion;
    }

    private static String suffix(String openId) {
        String cleaned = openId == null ? "" : openId.replaceAll("[^A-Za-z0-9]", "");
        return cleaned.length() <= 4 ? cleaned : cleaned.substring(cleaned.length() - 4);
    }

    public record UserView(long id, String nickname, boolean isNew) {}

    public record LoginResult(String token, long expiresIn, boolean isNew, boolean home, boolean profileGuide,
                              UserView user, int loginLogCount) {}
}