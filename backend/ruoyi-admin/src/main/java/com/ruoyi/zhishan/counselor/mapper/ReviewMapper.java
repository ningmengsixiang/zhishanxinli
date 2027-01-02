package com.ruoyi.zhishan.counselor.mapper;

import com.ruoyi.zhishan.counselor.ReviewLogRow;
import com.ruoyi.zhishan.counselor.ReviewTaskRow;
import java.time.Instant;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** review_task / review_log 表 Mapper（S3 认证审核任务与审核日志；只追加日志）。 */
@Mapper
public interface ReviewMapper {

    @Insert("INSERT INTO review_task (task_no, biz_type, biz_id, submitter_id, status, snapshot, version) "
            + "VALUES (#{taskNo}, #{bizType}, #{bizId}, #{submitterId}, #{status}, #{snapshot}, 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertTask(ReviewTaskRow row);

    /** 关闭 PENDING 审核任务（乐观：仅 PENDING 可改；返回 0 表示已被处理）。 */
    @Update("UPDATE review_task SET status = #{status}, assignee_admin_id = #{adminId}, reason_code = #{reasonCode}, "
            + "reason_text = #{reasonText}, reviewed_at = #{reviewedAt}, version = version + 1 "
            + "WHERE biz_type = #{bizType} AND biz_id = #{bizId} AND status = 'PENDING'")
    int decideTask(@Param("bizType") String bizType, @Param("bizId") long bizId, @Param("status") String status,
                   @Param("adminId") long adminId, @Param("reasonCode") String reasonCode,
                   @Param("reasonText") String reasonText, @Param("reviewedAt") Instant reviewedAt);

    @Select("SELECT id FROM review_task WHERE biz_type = #{bizType} AND biz_id = #{bizId} ORDER BY id DESC LIMIT 1")
    Long findLatestTaskId(@Param("bizType") String bizType, @Param("bizId") long bizId);

    @Insert("INSERT INTO review_log (task_id, action, admin_id, reason_code, reason_text, before_snapshot, "
            + "after_snapshot, created_at) VALUES (#{taskId}, #{action}, #{adminId}, #{reasonCode}, #{reasonText}, "
            + "#{beforeSnapshot}, #{afterSnapshot}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertLog(ReviewLogRow row);

    @Select("SELECT COUNT(*) FROM review_log WHERE task_id = #{taskId}")
    int countLogsByTask(long taskId);
}