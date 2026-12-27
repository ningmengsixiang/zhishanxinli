package com.ruoyi.zhishan.auth.mapper;

import com.ruoyi.zhishan.auth.AppUser;
import java.time.Instant;

/** user 表行对象（MyBatis 映射用）。 */
public class UserRow {
    private Long id;
    private String phoneCipher;
    private String phoneHash;
    private String wechatOpenId;
    private String nickname;
    private String status;
    private String privacyVersion;
    private Instant agreedAt;
    private Instant lastLoginAt;

    public AppUser toAppUser() {
        return new AppUser(id == null ? 0 : id, phoneHash, phoneCipher, nickname, status, wechatOpenId,
                privacyVersion, agreedAt, lastLoginAt);
    }

    public static UserRow fromAppUser(AppUser user) {
        UserRow row = new UserRow();
        row.id = user.id() == 0 ? null : user.id();
        row.phoneCipher = user.phoneCipher();
        row.phoneHash = user.phoneHash();
        row.wechatOpenId = user.wechatOpenId();
        row.nickname = user.nickname();
        row.status = user.status();
        row.privacyVersion = user.privacyVersion();
        row.agreedAt = user.agreedAt();
        row.lastLoginAt = user.lastLoginAt();
        return row;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPhoneCipher() { return phoneCipher; }
    public void setPhoneCipher(String phoneCipher) { this.phoneCipher = phoneCipher; }
    public String getPhoneHash() { return phoneHash; }
    public void setPhoneHash(String phoneHash) { this.phoneHash = phoneHash; }
    public String getWechatOpenId() { return wechatOpenId; }
    public void setWechatOpenId(String wechatOpenId) { this.wechatOpenId = wechatOpenId; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPrivacyVersion() { return privacyVersion; }
    public void setPrivacyVersion(String privacyVersion) { this.privacyVersion = privacyVersion; }
    public Instant getAgreedAt() { return agreedAt; }
    public void setAgreedAt(Instant agreedAt) { this.agreedAt = agreedAt; }
    public Instant getLastLoginAt() { return lastLoginAt; }
    public void setLastLoginAt(Instant lastLoginAt) { this.lastLoginAt = lastLoginAt; }
}