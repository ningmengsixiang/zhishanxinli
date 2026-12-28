package com.ruoyi.zhishan.evaluation.mapper;

import com.ruoyi.zhishan.evaluation.EvaluationRow;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** M5 评价 Mapper（evaluation；V7）：一单一评、回复仅一次、按咨询师分页与聚合。 */
@Mapper
public interface EvaluationMapper {

    String COLS = "id, order_id AS orderId, user_id AS userId, counselor_id AS counselorId, rating, tags, "
            + "content, anonymous, reply_content AS replyContent, replied_at AS repliedAt, created_at AS createdAt";

    @Select("SELECT " + COLS + " FROM evaluation WHERE id = #{id}")
    EvaluationRow findById(long id);

    @Select("SELECT " + COLS + " FROM evaluation WHERE order_id = #{orderId} LIMIT 1")
    EvaluationRow findByOrderId(long orderId);

    @Insert("INSERT INTO evaluation (order_id, user_id, counselor_id, rating, tags, content, anonymous, "
            + "reply_content, replied_at, created_at) VALUES (#{orderId}, #{userId}, #{counselorId}, #{rating}, "
            + "#{tags}, #{content}, #{anonymous}, #{replyContent}, #{repliedAt}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(EvaluationRow row);

    @Update("UPDATE evaluation SET reply_content = #{replyContent}, replied_at = #{repliedAt} "
            + "WHERE id = #{id} AND reply_content IS NULL")
    int markReplied(@Param("id") long id, @Param("replyContent") String replyContent,
                    @Param("repliedAt") LocalDateTime repliedAt);

    @Select("SELECT " + COLS + " FROM evaluation WHERE counselor_id = #{counselorId} "
            + "ORDER BY created_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}")
    List<EvaluationRow> listByCounselor(@Param("counselorId") long counselorId, @Param("offset") int offset,
                                        @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM evaluation WHERE counselor_id = #{counselorId}")
    int countByCounselor(long counselorId);

    @Select("SELECT AVG(rating) FROM evaluation WHERE counselor_id = #{counselorId}")
    Double avgRatingByCounselor(long counselorId);

    @Select("SELECT rating AS rating, COUNT(*) AS cnt FROM evaluation WHERE counselor_id = #{counselorId} GROUP BY rating")
    List<Map<String, Object>> countByRating(long counselorId);

    @Update("UPDATE counselor SET rating = #{rating} WHERE id = #{counselorId}")
    int updateCounselorRating(@Param("counselorId") long counselorId, @Param("rating") String rating);
}