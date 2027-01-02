package com.ruoyi.zhishan.auth.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

/** user_login_log 表 Mapper（只追加；不落明文手机号）。 */
@Mapper
public interface UserLoginLogMapper {

    @Insert("INSERT INTO user_login_log (user_id, phone_hash, login_type, ip, ua, result, reason, created_at) "
            + "VALUES (#{userId}, #{phoneHash}, #{loginType}, #{ip}, #{ua}, #{result}, #{reason}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(LoginLogRow row);

    @Select("SELECT * FROM user_login_log WHERE user_id = #{userId} ORDER BY id")
    @Results(id = "loginLogRow", value = {
            @Result(column = "user_id", property = "userId"),
            @Result(column = "phone_hash", property = "phoneHash"),
            @Result(column = "login_type", property = "loginType"),
            @Result(column = "ua", property = "ua"),
            @Result(column = "created_at", property = "createdAt")
    })
    List<LoginLogRow> findByUserId(long userId);

    @Select("SELECT COUNT(*) FROM user_login_log WHERE user_id = #{userId} AND result = 'SUCCESS'")
    int countSuccessByUserId(long userId);
}