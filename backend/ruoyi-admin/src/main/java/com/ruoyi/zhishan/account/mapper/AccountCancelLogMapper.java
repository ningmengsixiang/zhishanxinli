package com.ruoyi.zhishan.account.mapper;

import com.ruoyi.zhishan.account.AccountCancelLogRow;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

/** account_cancel_log 表 Mapper（V2 迁移；S3 / TC-006）。 */
@Mapper
public interface AccountCancelLogMapper {

    @Insert("INSERT INTO account_cancel_log (user_id, phone_hash, reason, created_at) "
            + "VALUES (#{userId}, #{phoneHash}, #{reason}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AccountCancelLogRow row);

    @Select("SELECT COUNT(*) FROM account_cancel_log WHERE user_id = #{userId}")
    int countByUser(long userId);
}