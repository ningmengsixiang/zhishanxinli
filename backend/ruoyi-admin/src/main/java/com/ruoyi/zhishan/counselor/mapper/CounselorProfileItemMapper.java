package com.ruoyi.zhishan.counselor.mapper;

import com.ruoyi.zhishan.counselor.CounselorProfileItemRow;
import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.ResultMap;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** counselor_profile_item 表 Mapper（S3 / TK-009：专业信息与执业档案条目）。 */
@Mapper
public interface CounselorProfileItemMapper {
    String COLS = "id, counselor_id, category, payload, audit_status, sort, reject_reason, reason_code, created_at, updated_at";

    @Select("SELECT " + COLS + " FROM counselor_profile_item WHERE id = #{id}")
    @Results(id = "profileItemRow", value = {
            @Result(column = "counselor_id", property = "counselorId"),
            @Result(column = "audit_status", property = "auditStatus"),
            @Result(column = "reject_reason", property = "rejectReason"),
            @Result(column = "reason_code", property = "reasonCode"),
            @Result(column = "created_at", property = "createdAt"),
            @Result(column = "updated_at", property = "updatedAt")
    })
    CounselorProfileItemRow findById(long id);

    @Select("SELECT " + COLS + " FROM counselor_profile_item WHERE counselor_id = #{counselorId} "
            + "ORDER BY category ASC, sort ASC, id ASC")
    @ResultMap("profileItemRow")
    List<CounselorProfileItemRow> findByCounselor(long counselorId);

    @Insert("INSERT INTO counselor_profile_item (counselor_id, category, payload, audit_status, sort, created_at, updated_at) "
            + "VALUES (#{counselorId}, #{category}, #{payload}, #{auditStatus}, #{sort}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(CounselorProfileItemRow row);

    @Update("UPDATE counselor_profile_item SET payload = #{payload}, audit_status = #{auditStatus}, "
            + "reject_reason = NULL, reason_code = NULL, updated_at = #{updatedAt} WHERE id = #{id}")
    int updateContent(@Param("id") long id, @Param("payload") String payload, @Param("auditStatus") String auditStatus,
                      @Param("updatedAt") Instant updatedAt);

    /** 审核决定（乐观：仅 PENDING 可更新；0 表示状态已变化）。 */
    @Update("UPDATE counselor_profile_item SET audit_status = #{auditStatus}, reject_reason = #{rejectReason}, "
            + "reason_code = #{reasonCode}, updated_at = #{updatedAt} WHERE id = #{id} AND audit_status = 'PENDING'")
    int decide(@Param("id") long id, @Param("auditStatus") String auditStatus, @Param("rejectReason") String rejectReason,
               @Param("reasonCode") String reasonCode, @Param("updatedAt") Instant updatedAt);
}