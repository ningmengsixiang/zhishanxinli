package com.ruoyi.zhishan.auth;

import java.util.Optional;

/** 用户账号存储端口（当前 InMemory 实现；后续替换为 MyBatis/MySQL 实现）。 */
public interface UserStore {
    Optional<AppUser> findById(long id);

    Optional<AppUser> findByPhoneHash(String phoneHash);

    Optional<AppUser> findByWechatOpenId(String openId);

    /** id 为 0 时分配新 id 并落库；否则覆盖已有记录。 */
    AppUser save(AppUser user);
}