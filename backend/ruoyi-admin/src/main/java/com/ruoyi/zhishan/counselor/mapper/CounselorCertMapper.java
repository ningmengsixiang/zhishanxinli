package com.ruoyi.zhishan.counselor.mapper;

import com.ruoyi.zhishan.counselor.CounselorCertRow;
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

/** counselor_cert 表 Mapper（S3 / TK-008：六类认证提交与审核状态）。 */
@Mapper
public interface CounselorCertMapper {

    String COLS = "id, counselor_id, type, status, payload, reject_reason, reason_code, parent_id, notified, "
            + "submitted_at, approved_at, reviewed_at, created_at, updated_at";

    @Select("SELECT " + COLS + " FROM counselor_cert WHERE id = #{id}")
    @Results(id = "certRow", value = {
            @Result(column = "counselor_id", property = "counselorId"),
            @Result(column = "reject_reason", property = "rejectReason"),
            @Result(column = "reason_code", property = "reasonCode"),
            @Result(column = "parent_id", property = "parentId"),
            @Result(column = "submitted_at", property = "submittedAt"),
            @Result(column = "approved_at", property = "approvedAt"),
            @Result(column = "reviewed_at", property = "reviewedAt"),
            @Result(column = "created_at", property = "createdAt"),
            @Result(column = "updated_at", property = "updatedAt")
    })
    CounselorCertRow findById(long id);

    @Select("SELECT " + COLS + " FROM counselor_cert WHERE counselor_id = #{counselorId} AND type = #{type} "
            + "ORDER BY id DESC LIMIT 1")
    @ResultMap("certRow")
    CounselorCertRow findLatest(@Param("counselorId") long counselorId, @Param("type") String type);

    @Select("SELECT " + COLS + " FROM counselor_cert WHERE counselor_id = #{counselorId} ORDER BY id ASC")
    @ResultMap("certRow")
    List<CounselorCertRow> findByCounselor(long counselorId);

    @Insert("INSERT INTO counselor_cert (counselor_id, type, status, payload, parent_id, notified, submitted_at, "
            + "created_at, updated_at) VALUES (#{counselorId}, #{type}, #{status}, #{payload}, #{parentId}, "
            + "#{notified}, #{submittedAt}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(CounselorCertRow row);

    /** 审核决定（乐观锁：仅 PENDING 可更新；返回 0 表示状态已变化，不重复写审核日志）。 */
    @Update("UPDATE counselor_cert SET status = #{status}, reject_reason = #{rejectReason}, "
            + "reason_code = #{reasonCode}, approved_at = #{approvedAt}, reviewed_at = #{reviewedAt}, "
            + "notified = #{notified}, updated_at = #{updatedAt} WHERE id = #{id} AND status = 'PENDING'")
    int decide(@Param("id") long id, @Param("status") String status, @Param("rejectReason") String rejectReason,
               @Param("reasonCode") String reasonCode, @Param("approvedAt") Instant approvedAt,
               @Param("reviewedAt") Instant reviewedAt, @Param("notified") int notified,
               @Param("updatedAt") Instant updatedAt);
}