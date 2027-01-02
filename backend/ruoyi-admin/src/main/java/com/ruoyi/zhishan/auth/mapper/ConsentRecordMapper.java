package com.ruoyi.zhishan.auth.mapper;

import java.time.Instant;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** consent_record 表 Mapper（user_id + doc_type + version 唯一）。 */
@Mapper
public interface ConsentRecordMapper {

    @Insert("INSERT IGNORE INTO consent_record (user_id, doc_type, version, agreed_at, ip) "
            + "VALUES (#{userId}, #{docType}, #{version}, #{agreedAt}, #{ip})")
    int insertIgnore(@Param("userId") long userId, @Param("docType") String docType,
                     @Param("version") String version, @Param("agreedAt") Instant agreedAt, @Param("ip") String ip);

    @Select("SELECT COUNT(*) FROM consent_record WHERE user_id = #{userId} AND doc_type = #{docType} AND version = #{version}")
    int countExists(@Param("userId") long userId, @Param("docType") String docType, @Param("version") String version);
}