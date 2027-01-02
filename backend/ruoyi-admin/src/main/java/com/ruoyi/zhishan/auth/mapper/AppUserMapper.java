package com.ruoyi.zhishan.auth.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.ResultMap;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** user 表 Mapper（S1 持久化基线；S3 补齐 avatar / gender / age_range / city 列口径，见 db/migration/V1、V2）。 */
@Mapper
public interface AppUserMapper {

    @Select("SELECT * FROM `user` WHERE id = #{id}")
    @Results(id = "userRow", value = {
            @Result(column = "phone_cipher", property = "phoneCipher"),
            @Result(column = "phone_hash", property = "phoneHash"),
            @Result(column = "wechat_open_id", property = "wechatOpenId"),
            @Result(column = "privacy_version", property = "privacyVersion"),
            @Result(column = "age_range", property = "ageRange"),
            @Result(column = "agreed_at", property = "agreedAt"),
            @Result(column = "last_login_at", property = "lastLoginAt")
    })
    UserRow findById(long id);

    @Select("SELECT * FROM `user` WHERE phone_hash = #{phoneHash} LIMIT 1")
    @ResultMap("userRow")
    UserRow findByPhoneHash(String phoneHash);

    @Select("SELECT * FROM `user` WHERE wechat_open_id = #{openId} LIMIT 1")
    @ResultMap("userRow")
    UserRow findByWechatOpenId(String openId);

    @Insert("INSERT INTO `user` (phone_cipher, phone_hash, wechat_open_id, nickname, avatar, gender, age_range, city, "
            + "status, privacy_version, agreed_at, last_login_at) "
            + "VALUES (#{phoneCipher}, #{phoneHash}, #{wechatOpenId}, #{nickname}, #{avatar}, #{gender}, #{ageRange}, #{city}, "
            + "#{status}, #{privacyVersion}, #{agreedAt}, #{lastLoginAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(UserRow row);

    @Update("UPDATE `user` SET phone_cipher = #{phoneCipher}, nickname = #{nickname}, avatar = #{avatar}, "
            + "gender = #{gender}, age_range = #{ageRange}, city = #{city}, status = #{status}, "
            + "privacy_version = #{privacyVersion}, agreed_at = #{agreedAt}, last_login_at = #{lastLoginAt}, "
            + "wechat_open_id = #{wechatOpenId} WHERE id = #{id}")
    int update(UserRow row);
}