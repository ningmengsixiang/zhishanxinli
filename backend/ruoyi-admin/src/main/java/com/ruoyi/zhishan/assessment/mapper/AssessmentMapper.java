package com.ruoyi.zhishan.assessment.mapper;

import com.ruoyi.zhishan.assessment.AssessmentDefinitionRow;
import com.ruoyi.zhishan.assessment.AssessmentOrderRow;
import com.ruoyi.zhishan.assessment.AssessmentQuestionRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** M9 在线测评 Mapper：assessment_definition / assessment_question / assessment_order。 */
@Mapper
public interface AssessmentMapper {

    String DEF_COLS = "id, title, description, price_cent AS priceCent, question_count AS questionCount, "
            + "estimated_minutes AS estimatedMinutes, status, disclaimer, result_template AS resultTemplate, "
            + "sort, created_at AS createdAt, updated_at AS updatedAt";
    String Q_COLS = "id, assessment_id AS assessmentId, seq, type, title, options, score_rule AS scoreRule, "
            + "created_at AS createdAt";
    String ORDER_COLS = "id, order_no AS orderNo, order_id AS orderId, user_id AS userId, "
            + "assessment_id AS assessmentId, status, answers, report, progress, amount_cent AS amountCent, "
            + "pay_channel AS payChannel, payment_no AS paymentNo, paid_at AS paidAt, "
            + "submitted_at AS submittedAt, created_at AS createdAt, updated_at AS updatedAt";

    @Select("SELECT " + DEF_COLS + " FROM assessment_definition WHERE status = 'PUBLISHED' "
            + "ORDER BY sort ASC, id ASC LIMIT #{limit} OFFSET #{offset}")
    List<AssessmentDefinitionRow> listPublished(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM assessment_definition WHERE status = 'PUBLISHED'")
    int countPublished();

    @Select("SELECT " + DEF_COLS + " FROM assessment_definition WHERE id = #{id}")
    AssessmentDefinitionRow findDefinition(long id);

    @Select("SELECT " + Q_COLS + " FROM assessment_question WHERE assessment_id = #{assessmentId} ORDER BY seq ASC, id ASC")
    List<AssessmentQuestionRow> listQuestions(long assessmentId);

    @Select("SELECT COUNT(*) FROM assessment_question WHERE assessment_id = #{assessmentId}")
    int countQuestions(long assessmentId);

    @Select("SELECT " + ORDER_COLS + " FROM assessment_order WHERE user_id = #{userId} AND assessment_id = #{assessmentId} "
            + "AND status IN ('IN_PROGRESS', 'COMPLETED') ORDER BY id DESC LIMIT 1")
    AssessmentOrderRow findLatestActiveOrder(@Param("userId") long userId, @Param("assessmentId") long assessmentId);

    @Select("SELECT " + ORDER_COLS + " FROM assessment_order WHERE user_id = #{userId} AND assessment_id = #{assessmentId} "
            + "AND status = 'IN_PROGRESS' ORDER BY id DESC LIMIT 1")
    AssessmentOrderRow findInProgressOrder(@Param("userId") long userId, @Param("assessmentId") long assessmentId);

    @Select("SELECT " + ORDER_COLS + " FROM assessment_order WHERE id = #{id}")
    AssessmentOrderRow findOrderById(long id);

    @Insert("INSERT INTO assessment_order (order_no, order_id, user_id, assessment_id, status, answers, report, progress, "
            + "amount_cent, pay_channel, payment_no, paid_at, submitted_at, created_at, updated_at) VALUES "
            + "(#{orderNo}, #{orderId}, #{userId}, #{assessmentId}, #{status}, #{answers}, #{report}, #{progress}, "
            + "#{amountCent}, #{payChannel}, #{paymentNo}, #{paidAt}, #{submittedAt}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertOrder(AssessmentOrderRow row);

    @Update("UPDATE assessment_order SET order_no = #{orderNo}, payment_no = #{paymentNo}, updated_at = #{now} WHERE id = #{id}")
    int updateOrderNoAndPaymentNo(@Param("id") long id, @Param("orderNo") String orderNo,
                                  @Param("paymentNo") String paymentNo, @Param("now") LocalDateTime now);

    @Update("UPDATE assessment_order SET answers = #{answers}, progress = #{progress}, updated_at = #{now} "
            + "WHERE id = #{id} AND status = 'IN_PROGRESS'")
    int saveDraft(@Param("id") long id, @Param("answers") String answers, @Param("progress") int progress,
                  @Param("now") LocalDateTime now);

    @Update("UPDATE assessment_order SET answers = #{answers}, report = #{report}, progress = #{progress}, "
            + "status = 'COMPLETED', submitted_at = #{now}, updated_at = #{now} WHERE id = #{id} AND status = 'IN_PROGRESS'")
    int completeOrder(@Param("id") long id, @Param("answers") String answers, @Param("report") String report,
                      @Param("progress") int progress, @Param("now") LocalDateTime now);
}
