package com.ruoyi.zhishan.admin.mapper;

import com.ruoyi.zhishan.assessment.AssessmentDefinitionRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** M11-TK045 测评管理只读列表与上下架（assessment_definition）。 */
@Mapper
public interface AdminCatalogMapper {
    String DEF_COLS = "id, title, description, price_cent AS priceCent, question_count AS questionCount, "
            + "estimated_minutes AS estimatedMinutes, status, disclaimer, result_template AS resultTemplate, "
            + "sort, created_at AS createdAt, updated_at AS updatedAt";

    @Select("<script>SELECT " + DEF_COLS + " FROM assessment_definition WHERE 1 = 1 "
            + "<if test='status != null'> AND status = #{status}</if> "
            + "ORDER BY sort ASC, id ASC LIMIT #{limit} OFFSET #{offset}</script>")
    List<AssessmentDefinitionRow> listAssessments(@Param("status") String status, @Param("offset") int offset,
                                                  @Param("limit") int limit);

    @Select("<script>SELECT COUNT(*) FROM assessment_definition WHERE 1 = 1 "
            + "<if test='status != null'> AND status = #{status}</if></script>")
    int countAssessments(@Param("status") String status);

    @Select("SELECT " + DEF_COLS + " FROM assessment_definition WHERE id = #{id}")
    AssessmentDefinitionRow findAssessment(@Param("id") long id);

    /** 乐观状态更新：仅当当前状态等于 expected 时生效，返回 0 表示状态已变化。 */
    @Update("UPDATE assessment_definition SET status = #{status}, updated_at = #{now} "
            + "WHERE id = #{id} AND status = #{expected}")
    int updateAssessmentStatus(@Param("id") long id, @Param("status") String status,
                               @Param("expected") String expected, @Param("now") LocalDateTime now);
}
