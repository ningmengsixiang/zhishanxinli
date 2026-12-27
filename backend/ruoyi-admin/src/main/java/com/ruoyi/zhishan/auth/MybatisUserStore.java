package com.ruoyi.zhishan.auth;

import com.ruoyi.zhishan.auth.mapper.AppUserMapper;
import com.ruoyi.zhishan.auth.mapper.UserRow;
import java.util.Optional;
import java.util.Objects;

/** user 表的 MyBatis 实现（S1 持久化基线）。 */
public final class MybatisUserStore implements UserStore {
    private final AppUserMapper mapper;

    public MybatisUserStore(AppUserMapper mapper) {
        this.mapper = Objects.requireNonNull(mapper);
    }

    @Override
    public Optional<AppUser> findById(long id) {
        return Optional.ofNullable(mapper.findById(id)).map(UserRow::toAppUser);
    }

    @Override
    public Optional<AppUser> findByPhoneHash(String phoneHash) {
        if (phoneHash == null) return Optional.empty();
        return Optional.ofNullable(mapper.findByPhoneHash(phoneHash)).map(UserRow::toAppUser);
    }

    @Override
    public Optional<AppUser> findByWechatOpenId(String openId) {
        if (openId == null) return Optional.empty();
        return Optional.ofNullable(mapper.findByWechatOpenId(openId)).map(UserRow::toAppUser);
    }

    @Override
    public AppUser save(AppUser user) {
        UserRow row = UserRow.fromAppUser(user);
        if (user.id() == 0) {
            mapper.insert(row);
            return row.toAppUser();
        }
        mapper.update(row);
        return user;
    }
}